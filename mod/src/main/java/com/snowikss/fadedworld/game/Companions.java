package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.client.model.WispFace;
import com.snowikss.fadedworld.client.model.WispHue;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.ShadowEcho;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.OrePointPacket;
import com.snowikss.fadedworld.network.WispGuardPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** The companions: a small light that learns from its Keeper, and the one that walks behind. */
public final class Companions {
    private static final Random RANDOM = new Random();
    private static final double[] WISP_XP = {0, 3, 8, 15, 25, 40};
    private static final int ECHO_DELAY = 40;
    /** It never comes nearer to its owner than this, and still reaches the foe before them. */
    private static final double ECHO_NEAR = 3, ECHO_REACH = 7;

    private static final Map<UUID, EmberWisp> WISPS = new HashMap<>();
    private static final Map<UUID, ShadowEcho> ECHOES = new HashMap<>();
    private static final Map<UUID, ArrayDeque<double[]>> TRAILS = new HashMap<>();
    private static final Map<UUID, Integer> EXPLORE_TICKS = new HashMap<>();
    private static int seconds;

    /** The light of this player, or null when it is not around. */
    static EmberWisp wispOf(ServerPlayer p) {
        EmberWisp w = WISPS.get(p.getUUID());
        return w == null || w.isRemoved() ? null : w;
    }

    public static void clear() {
        WISPS.clear();
        SENT.clear();
        SPARKS.clear();
        HURT.clear();
        RESTS.clear();
        WispGifts.clear();
        PULLED.clear();
        GIFTED_AT.clear();
        ECHOES.clear();
        TRAILS.clear();
        EXPLORE_TICKS.clear();
    }

    private static PlayerRecord rec(ServerPlayer p) {
        return WorldState.get(p.server).player(p.getUUID());
    }

    // ------------------------------------------------------------------ the small light

    public static int wispLevel(PlayerRecord r) {
        int max = Rays.has(r, "b7") ? 6 : 5;
        int lvl = 1;
        for (int i = 1; i < WISP_XP.length; i++) if (r.wispXp >= WISP_XP[i]) lvl = i + 1;
        return Math.min(max, lvl);
    }

    /** Percent of the way to the next step, 100 at the last one. */
    public static int wispProgress(PlayerRecord r) {
        if (!r.hasWisp) return 0;
        int lvl = wispLevel(r);
        if (lvl >= (Rays.has(r, "b7") ? 6 : 5)) return 100;
        double lo = WISP_XP[lvl - 1], hi = WISP_XP[lvl];
        return (int) Mth.clamp((r.wispXp - lo) / (hi - lo) * 100, 0, 99);
    }

    /** Rank of a skill of the small light, 0 when it is not open or the light is not around. */
    public static int wispSkill(PlayerRecord r, String id) {
        EmberWisp w = r != null && r.hasWisp ? WISPS.get(r.id) : null;
        return w == null || w.isGrey() || w.mind.away ? 0 : WispTree.rank(r, id);
    }

    private static void giveXp(ServerPlayer p, PlayerRecord r, double xp, EmberWisp w) {
        int before = wispLevel(r);
        r.wispXp += xp * (1 + Rays.stat(r, "bond") / 100.0);
        int after = wispLevel(r);
        WorldState.get(p.server).setDirty();
        if (w != null) w.setWispLevel(after);
        if (after > before && w != null) {
            ServerLevel l = p.serverLevel();
            l.sendParticles(ModParticles.LIGHT_MOTE.get(), w.getX(), w.getY() + 0.2, w.getZ(), 30, 0.2, 0.2, 0.2, 0.08);
            l.playSound(null, w.blockPosition(), ModSounds.WISP_GROW.get(), SoundSource.NEUTRAL, 1.0F, 0.9F + after * 0.05F);
            w.loopTicks = 60;
            WispMoods.moment(w, WispFace.PROUD, 100);
            l.sendParticles(ParticleTypes.FLAME, w.getX(), w.getY() + 0.2, w.getZ(), 24, 0.35, 0.35, 0.35, 0.03);
            l.sendParticles(ParticleTypes.FLASH, w.getX(), w.getY() + 0.2, w.getZ(), 1, 0, 0, 0, 0);
            p.displayClientMessage(Component.literal("✦ Огонёк вырос: ступень " + after + " ✦").withStyle(ChatFormatting.GOLD), true);
            p.sendSystemMessage(Component.literal("Огонёк стал ярче. Теперь он на ступени " + after + ". Подробнее в Книге Хранителя (J).").withStyle(ChatFormatting.GOLD));
            if (after >= 5 && !r.wispSpoke) {
                r.wispSpoke = true;
                Scheduler.later(60, () -> Voices.sayTo(p, "wisp", "...я помню, как было светло. Не как сейчас. По-настоящему.", 120));
            }
            if (after >= 6 && !r.wispSpoke2) {
                r.wispSpoke2 = true;
                w.setPale(true);
                Scheduler.later(60, () -> Voices.sayTo(p, "wisp", "Если он когда-нибудь погаснет... я ведь тоже умею светить?", 140));
            }
        }
    }

    public static void onTaskDone(ServerPlayer p, PlayerRecord r) {
        if (r.hasWisp) return;
        r.hasWisp = true;
        WorldState state = WorldState.get(p.server);
        state.setDirty();
        Scheduler.later(80, () -> {
            ServerPlayer pp = p.server.getPlayerList().getPlayer(r.id);
            if (pp == null || state.corePos == null) return;
            ServerLevel l = pp.serverLevel();
            BlockPos c = state.corePos;
            l.sendParticles(ParticleTypes.FLAME, c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5, 25, 0.2, 0.3, 0.2, 0.05);
            l.playSound(null, c, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.8F);
            EmberWisp w = spawnWisp(pp, r, Vec3.atCenterOf(c).add(0, 0.8, 0));
            if (w != null) w.loopTicks = 80;
            Voices.sayTo(pp, "core", "Ой. Кажется, от меня что-то откололось. Оно... смотрит на тебя.", 120);
        });
    }

    private static EmberWisp spawnWisp(ServerPlayer p, PlayerRecord r, Vec3 at) {
        EmberWisp w = ModEntities.EMBER_WISP.get().create(p.serverLevel());
        if (w == null) return null;
        w.owner = p.getUUID();
        w.moveTo(at.x, at.y, at.z, 0, 0);
        w.setWispLevel(wispLevel(r));
        w.setPale(r.wispSpoke2);
        dress(w, r);
        w.setWear(r.wispWear);
        p.serverLevel().addFreshEntity(w);
        WISPS.put(p.getUUID(), w);
        return w;
    }

    /** What its class and its skills make of its looks. */
    private static void dress(EmberWisp w, PlayerRecord r) {
        w.setHue(WispTree.hue(r.rayClass));
        w.setLearned(EmberWisp.learned(r.rayClass, r.wispNodes));
        w.setGlow(w.hue() == WispHue.SHADOW ? 6 + WispTree.glowBlocks(WispTree.rank(r, "glow")) : w.hue() == WispHue.LIGHT ? 5 : 0);
    }

    public static void tickWisp(EmberWisp w) {
        if (!(w.level() instanceof ServerLevel level)) return;
        ServerPlayer p = w.owner == null ? null : level.getServer().getPlayerList().getPlayer(w.owner);
        if (p == null || p.level() != level || WISPS.get(w.owner) != w) {
            spill(w);
            w.discard();
            return;
        }
        PlayerRecord r = rec(p);
        if (w.lookCooldown > 0) w.lookCooldown--;
        if (w.abilityCooldown > 0) w.abilityCooldown--;
        int t = w.tickCount;
        if (KeeperWatch.watching(p)) {      // looking through the Core: it stays by the body
            w.setDeltaMovement(Vec3.ZERO);
            return;
        }
        w.setGrey(WispGifts.grey(p));
        if (WispGifts.stays(p, r)) {
            Vec3 gate = WispGifts.gate(p);
            if (gate == null) {     // its Keeper is too far away for it to wait in sight
                spill(w);
                w.discard();
                WISPS.remove(w.owner);
                return;
            }
            WispMoods.wait(w, p, gate);
            return;
        }
        w.mind.away = false;
        if (w.isGrey()) {
            WispMoods.burnt(w, p);
            return;
        }
        // It was left at the Wall with its hands full.
        if (w.job.isEmpty() && w.fetchTicks == 0 && !w.loot.isEmpty()) w.fetchTicks = 100;
        Vec3 target;
        boolean errand = true;
        if (!w.job.isEmpty()) {
            target = work(p, r, w, level);
        } else if (w.fetchTicks > 0) {
            target = fetchTrip(p, r, w, level);
        } else if (w.pointTicks > 0 && w.pointAt != null && w.pointOre) {
            // Hangs before its Keeper, on the straight way to the ore; the way itself is drawn on the owner's screen.
            w.pointTicks--;
            Vec3 way = Vec3.atCenterOf(w.pointAt).subtract(p.getEyePosition());
            double dist = way.length();
            target = p.getEyePosition().add(way.scale(pointDistance(dist) / Math.max(dist, 0.01))).add(0, -0.75 + Math.sin(t * 0.3) * 0.04, 0); // below the line of sight, not to hide the ore
            if (level.getBlockState(w.pointAt).isAir() || dist > 40) {
                w.pointTicks = 0;
                w.loopTicks = 20;
                Net.to(p, new OrePointPacket(w.pointAt, 0));
            }
        } else if (w.pointTicks > 0 && w.pointAt != null) {
            w.pointTicks--;
            target = Vec3.atCenterOf(w.pointAt).add(0, 0.6 + Math.sin(t * 0.3) * 0.15, 0);
            if (t % 4 == 0) level.sendParticles(ModParticles.LIGHT_MOTE.get(), w.getX(), w.getY(), w.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        } else {
            errand = false;
            // Null: it notices being looked at, stops and hangs before its Keeper, flickering.
            Vec3 wish = WispMoods.wish(w, p, level, w.lookTicks > 0 && lookedAt(p, w));
            target = wish != null ? wish : w.position();
            if (wish == null && t % 6 == 0) level.sendParticles(ParticleTypes.SMALL_FLAME, w.getX(), w.getY() + 0.2, w.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        }
        if (errand) {
            w.setMood(EmberWisp.CALM);
            w.lookAt(!w.job.isEmpty() ? Vec3.atCenterOf(w.job.peek()) : w.pointTicks > 0 && w.pointAt != null && w.pointOre ? Vec3.atCenterOf(w.pointAt) : null);
        }
        if (w.job.isEmpty()) target = WispMoods.apart(w, p, level, target);
        w.setFeel(WispMoods.feeling(w, p, errand));
        w.setLow(WispMoods.low(w, p));
        w.glideTo(target, errand ? 0.25 : WispMoods.pace(w, target));
        // It notices being looked at.
        if (w.mood() == EmberWisp.CALM && lookedAt(p, w)) {
            w.lookTicks++;
            if (w.lookTicks % 20 == 0) w.chirp(1.2F + w.lookTicks / 60F);
            if (w.lookTicks >= 60 && w.lookCooldown == 0) {
                w.lookTicks = 0;
                w.loopTicks = 40;
                w.lookCooldown = Rays.has(r, "b2") ? 600 : 1200;
                giveXp(p, r, 1, w);
            }
        } else if (w.lookTicks > 0) {
            w.lookTicks--;
        }
    }

    /** How far from its Keeper's eyes the light hangs while it points at something that far away. */
    public static double pointDistance(double dist) {
        return Math.max(0.6, Math.min(2.2, dist - 0.9));
    }

    private static boolean lookedAt(ServerPlayer p, EmberWisp w) {
        Vec3 to = w.position().add(0, 0.15, 0).subtract(p.getEyePosition());
        double dist = to.length();
        return dist < 10 && dist > 0.3 && p.getViewVector(1.0F).dot(to.normalize()) > 0.975;
    }

    private static final Map<UUID, String> SENT = new HashMap<>();
    private static final Map<UUID, Integer> SPARKS = new HashMap<>(), HURT = new HashMap<>();
    /** Where the last gift was handed over. */
    private static final Map<UUID, Vec3> GIFTED_AT = new HashMap<>();
    /** Player + skill -> the second it last worked. */
    private static final Map<String, Integer> RESTS = new HashMap<>();
    /** Items already counted for the pull, so one stuck item does not train it forever. */
    private static final java.util.Set<UUID> PULLED = new java.util.HashSet<>();

    /** Opens what the light has learned by watching, tells about it and about new sparks, keeps the screens fresh. */
    private static void wispNews(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        int sparks = 0;
        if (r.hasWisp) {
            if (r.wispMine >= (Rays.has(r, "bl2") ? 5 : 10)) learn(p, r, w, "ore", "mine", r.wispMine / 4.0);
            WispTree.Tree tree = WispTree.tree(r);
            if (r.wispFight >= 10) learn(p, r, w, tree.root(WispTree.Path.FERVOR).id(), "fight", r.wispFight / 4.0);
            if (r.wispExplore >= 10) learn(p, r, w, tree.root(WispTree.Path.WARD).id(), "explore", r.wispExplore);
            sparks = WispTree.sparks(r);
        }
        String key = (r.hasWisp ? wispLevel(r) : 0) + "|" + wispProgress(r) + "|" + sparks + "|" + r.wispNodes + "|" + r.wispFree + "|" + r.wispUse + "|" + r.rayClass + "|" + r.hasEcho + r.echoAway;
        if (key.equals(SENT.put(p.getUUID(), key))) return;
        Integer before = SPARKS.put(p.getUUID(), sparks);
        if (sparks > (before == null ? 0 : before)) WispTree.announceSparks(p, sparks);
        WispTree.sync(p, r, 0);
    }

    private static void learn(ServerPlayer p, PlayerRecord r, EmberWisp w, String id, String trait, double practice) {
        if (r.wispFree.contains(id)) return;
        boolean fresh = WispTree.learn(r, id, practice);
        WorldState.get(p.server).setDirty();
        if (("," + r.wispSeen + ",").contains("," + trait + ",")) return;
        r.wispSeen = r.wispSeen.isEmpty() ? trait : r.wispSeen + "," + trait;
        String title = WispTree.skill(id).title();
        p.sendSystemMessage(Component.literal(fresh ? "Огонёк кое-чему научился, глядя на тебя: «" + title + "»."
                : "Огонёк освоил «" + title + "», глядя на тебя. Искра вернулась.").withStyle(ChatFormatting.GOLD));
        if (w != null) {
            w.loopTicks = 50;
            w.chirp(1.7F);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + 0.2, w.getZ(), 20, 0.15, 0.15, 0.15, 0.06);
        }
    }

    /** A spark taken back by hand is no news. */
    static void sparksKnown(ServerPlayer p, int n) {
        SPARKS.put(p.getUUID(), n);
    }

    /** A skill reached a new rank: the light is glad and grows a little itself. */
    static void wispCheer(ServerPlayer p, PlayerRecord r) {
        EmberWisp w = WISPS.get(p.getUUID());
        if (w != null) {
            w.loopTicks = 40;
            w.chirp(1.5F);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + 0.2, w.getZ(), 12, 0.15, 0.15, 0.15, 0.05);
        }
        giveXp(p, r, 1, w);
    }

    /** Right click on the light. It always answers: eats embers (and, poorly, coal), refuses everything else. */
    /** Takes off what the small light wears and returns it to its Keeper. */
    public static void undressWisp(ServerPlayer p) {
        PlayerRecord r = rec(p);
        int before = r.wispWear;
        if (before == 0) return;
        wear(p, r, 0);
        giveBack(p, before);
        WispTree.sync(p, r, 0);
    }

    private static void wear(ServerPlayer p, PlayerRecord r, int kind) {
        r.wispWear = kind;
        WorldState.get(p.server).setDirty();
        EmberWisp w = WISPS.get(p.getUUID());
        if (w != null) w.setWear(kind);
        p.playNotifySound(SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8F, 1.5F);
    }

    /** Into the bag, or to the feet when the bag is full. */
    private static void giveBack(ServerPlayer p, int kind) {
        ItemStack s = WispWearItem.stack(kind);
        if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
    }

    public static boolean feedWisp(ServerPlayer p, EmberWisp w, ItemStack s) {
        ServerLevel l = p.serverLevel();
        if (!p.getUUID().equals(w.owner)) {
            w.chirp(0.7F);
            p.displayClientMessage(Component.literal("Огонёк смотрит на тебя и прячется за своего Хранителя.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        if (p.isShiftKeyDown()) {
            WispTree.openMenu(p);
            w.chirp(1.3F);
            return true;
        }
        PlayerRecord r = rec(p);
        if (w.isGrey()) {
            p.displayClientMessage(Component.literal("Огонёк серый и холодный. Дай ему отлежаться.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        if (s.getItem() instanceof WispWearItem thing) {
            if (r.wispWear == thing.kind) {
                w.chirp(0.9F);
                p.displayClientMessage(Component.literal("Такое на нём уже надето.").withStyle(ChatFormatting.GRAY), true);
                return true;
            }
            int before = r.wispWear;
            s.shrink(1);
            wear(p, r, thing.kind);
            giveBack(p, before);
            w.loopTicks = 40;
            w.chirp(1.5F);
            p.displayClientMessage(Component.literal("Огонёк крутится, чтобы ты рассмотрел обновку.").withStyle(ChatFormatting.GOLD), true);
            return true;
        }
        if (s.is(ModItems.SMOLDERING_EMBER.get())) {
            s.shrink(1);
            r.wispTired = Math.max(0, r.wispTired - 60);
            giveXp(p, r, 1.5, w);
            w.loopTicks = 30;
            w.chirp(1.6F);
            l.sendParticles(ParticleTypes.FLAME, w.getX(), w.getY() + 0.2, w.getZ(), 10, 0.12, 0.12, 0.12, 0.03);
            p.displayClientMessage(Component.literal("Огонёк жадно съел уголёк и разгорелся.").withStyle(ChatFormatting.GOLD), true);
            return true;
        }
        if (s.is(net.minecraft.world.item.Items.COAL) || s.is(net.minecraft.world.item.Items.CHARCOAL)) {
            s.shrink(1);
            r.wispTired = Math.max(0, r.wispTired - 25);
            giveXp(p, r, 0.2, w);
            w.loopTicks = 15;
            w.chirp(1.2F);
            l.sendParticles(ParticleTypes.SMALL_FLAME, w.getX(), w.getY() + 0.2, w.getZ(), 6, 0.1, 0.1, 0.1, 0.01);
            l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.3, w.getZ(), 4, 0.05, 0.05, 0.05, 0.01);
            p.displayClientMessage(Component.literal("Огонёк съел уголь. Сытно, но не то: ему бы тлеющий уголёк.").withStyle(ChatFormatting.YELLOW), true);
            return true;
        }
        if (s.is(ModItems.LIGHT_SHARD.get())) {
            w.chirp(0.6F);
            WispMoods.moment(w, WispFace.BORED, 40);
            p.displayClientMessage(Component.literal("Огонёк отворачивается. Слишком ярко.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        boolean mitt = s.is(ModItems.EMBER_MITT.get()) || p.getOffhandItem().is(ModItems.EMBER_MITT.get());
        if (!s.is(ModItems.EMBER_MITT.get()) && WispPlay.offer(p, r, w, s)) return true;
        if (!s.isEdible()) {
            stroke(p, r, w, mitt);
            return true;
        }
        // Food of people: a puff of smoke and a clear no.
        w.chirp(0.55F);
        WispMoods.moment(w, WispFace.BORED, 40);
        l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.2, w.getZ(), 8, 0.08, 0.08, 0.08, 0.02);
        p.displayClientMessage(Component.literal("Огонёк фыркает дымом: это он не ест.").withStyle(ChatFormatting.GRAY), true);
        return true;
    }

    /** How often it was stroked before it learned to burn low for a hand. */
    private static final int TRUST = 3;

    /** Strokes: at first too hot, then it learns to burn low, and with a mitt it need not. Each way brings them closer, once in a while. */
    private static void stroke(ServerPlayer p, PlayerRecord r, EmberWisp w, boolean mitt) {
        int how = mitt ? WispMoods.MITT : r.wispPets < TRUST ? WispMoods.HOT : WispMoods.SOFT;
        if (!WispMoods.pet(w, p, how) || !ready(p, "pet", how == WispMoods.HOT ? 8 : 60)) return;
        rest(p, "pet");
        r.wispPets++;
        giveXp(p, r, how == WispMoods.MITT ? 1.5 : how == WispMoods.SOFT ? 0.6 : 0.2, w);
        if (how == WispMoods.HOT && r.wispPets == TRUST) {
            Scheduler.later(50, () -> p.sendSystemMessage(Component.literal("Огонёк понял, что обжигает, и научился притухать, когда ты протягиваешь руку. "
                    + "А будь у тебя толстая рукавица, ему и притухать бы не пришлось.").withStyle(ChatFormatting.GOLD)));
        }
    }

    /** A small treat for playing with it, not more often than once a minute for each game. */
    static void played(ServerPlayer p, PlayerRecord r, EmberWisp w, String game) {
        if (!ready(p, "play" + game, 60)) return;
        rest(p, "play" + game);
        giveXp(p, r, 0.5, w);
    }

    /** 0..100. */
    static double tired(ServerPlayer p) {
        return rec(p).wispTired;
    }

    /** Skills that work by themselves, once a second. Each use makes the skill a little better. */
    private static void wispAbilities(ServerPlayer p, PlayerRecord r, EmberWisp w, boolean beyond) {
        ServerLevel l = p.serverLevel();
        WorldState state = WorldState.get(p.server);
        boolean quick = Rays.has(r, "b5");
        int ore = WispTree.rank(r, "ore");
        if (ore > 0 && w.mind.scent <= 0.35F && w.fetchTicks == 0 && w.job.isEmpty() && w.abilityCooldown == 0 && w.pointTicks == 0 && w.mood() == EmberWisp.CALM) {
            BlockPos at = findOre(p, WispTree.oreRadius(ore), Rays.has(r, "bl2"), r.wispOres, w.mind.told);
            if (at != null) {
                WispTree.used(p, r, "ore", 1);
                told(w, at);
                w.pointAt = at;
                w.pointOre = true;
                w.pointTicks = WispTree.oreSeconds(ore) * 20;
                Net.to(p, new OrePointPacket(at, w.pointTicks));
                w.abilityCooldown = WispTree.ORE_REST * 20 / (quick ? 2 : 1);
                w.chirp(1.8F);
            }
        }
        if (beyond && seconds % 10 == 0) {
            WispTree.used(p, r, "ward", 1);
            WispTree.used(p, r, "glow", 1);
        }
        WispGifts.everySecond(p, r, w, beyond);
        if (r.wispTired > 0 && w.job.isEmpty()) r.wispTired = Math.max(0, r.wispTired - WispTree.recovery(wispLevel(r)));

        // Never near the Core: things are thrown there on purpose, to be fused.
        int pull = WispTree.rank(r, "pull");
        if (pull > 0 && !p.isShiftKeyDown() && !Rescue.isFallen(p.getUUID()) && !CoreManager.nearCore(p, state, 12)) {
            int n = 0;
            for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(WispTree.pullRadius(pull)))) {
                if (n >= 8) break;
                if (it.hasPickUpDelay() || it.getOwner() != null || it.distanceToSqr(p) < 2.5) continue;
                if (l.getNearestPlayer(it, 16) != p || p.getInventory().getSlotWithRemainingSpace(it.getItem()) < 0 && p.getInventory().getFreeSlot() < 0) continue;
                Vec3 d = p.position().add(0, 0.4, 0).subtract(it.position());
                it.setDeltaMovement(d.normalize().scale(Math.min(0.5, 0.15 + d.length() * 0.06)).add(0, 0.12, 0));
                it.hasImpulse = true;
                l.sendParticles(ParticleTypes.SMALL_FLAME, it.getX(), it.getY() + 0.2, it.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
                if (PULLED.size() > 2000) PULLED.clear();
                if (PULLED.add(it.getUUID())) WispTree.used(p, r, "pull", 1);
                n++;
            }
        }

        maybeFetch(p, r, w);

        int mark = WispTree.rank(r, "mark");
        if (mark > 0 && ready(p, "mark", quick ? 12 : 20)) {
            List<DarkMonster> near = l.getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(WispTree.markRadius(mark)));
            if (!near.isEmpty()) {
                rest(p, "mark");
                for (DarkMonster m : near) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
                w.chirp(0.8F);
                w.loopTicks = 30;
                WispTree.used(p, r, "mark", 1);
            }
        }

        int warmth = WispTree.rank(r, "warmth");
        if (warmth > 0 && p.getHealth() < p.getMaxHealth() && !Rescue.isFallen(p.getUUID())
                && sinceHurt(p) >= 5 && ready(p, "warmth", WispTree.warmthSeconds(warmth))) {
            rest(p, "warmth");
            p.heal(2.0F);
            l.sendParticles(ParticleTypes.HEART, w.getX(), w.getY() + 0.3, w.getZ(), 1, 0.05, 0.05, 0.05, 0);
            WispTree.used(p, r, "warmth", 1);
        }

        if (Rays.has(r, "kb2") && p.getHealth() < p.getMaxHealth() * 0.5F && seconds % 10 == 0) {
            p.heal(1.0F);
            l.sendParticles(ParticleTypes.HEART, p.getX(), p.getEyeY() + 0.4, p.getZ(), 1, 0.1, 0.1, 0.1, 0);
        }
    }

    /** Now and then, in a quiet moment, the light goes off for a gift. Not while its Keeper just stands there: it is no farm. */
    private static void maybeFetch(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        int fetch = WispTree.rank(r, "fetch");
        if (fetch == 0 || w.fetchTicks > 0 || !w.job.isEmpty() || w.pointTicks > 0 || w.mind.scent > 0 || w.mood() != EmberWisp.CALM) return;
        // The first trip comes a minute after it has learned to, or after its Keeper came in.
        RESTS.putIfAbsent(p.getUUID() + "fetch", seconds - WispTree.fetchMinutes(fetch) * 60 + 60);
        if (!ready(p, "fetch", WispTree.fetchMinutes(fetch) * 60)) return;
        Vec3 last = GIFTED_AT.get(p.getUUID());
        if (last != null && last.distanceToSqr(p.position()) < 6 * 6) return;
        if (p.isShiftKeyDown() || Rescue.isFallen(p.getUUID()) || seconds - HURT.getOrDefault(p.getUUID(), -100) < 15) return;
        rest(p, "fetch");
        BlockPos tree = p.level().canSeeSky(p.blockPosition()) ? findLog(p) : null;
        double a = RANDOM.nextDouble() * Math.PI * 2;
        w.fetchAt = tree != null ? Vec3.atCenterOf(tree) : p.position().add(Math.cos(a) * 11, p.level().canSeeSky(p.blockPosition()) ? 2 : 0, Math.sin(a) * 11);
        w.fetchTicks = 200;
        w.chirp(1.5F);
    }

    /** 200..100: to the place; at 100 it has found something; then back to its Keeper. Nothing in the world is broken. */
    private static Vec3 fetchTrip(ServerPlayer p, PlayerRecord r, EmberWisp w, ServerLevel level) {
        w.fetchTicks--;
        if (w.fetchTicks > 100) {
            Vec3 way = w.fetchAt.subtract(w.position());
            if (w.fetchTicks < 130) level.sendParticles(ParticleTypes.SMALL_FLAME, w.getX(), w.getY() + 0.1, w.getZ(), 1, 0.2, 0.2, 0.2, 0.01);
            return w.position().add(way.scale(Math.min(1, 1.6 / Math.max(way.length(), 0.01))));
        }
        if (w.carried().isEmpty()) {
            w.carry(gift(p, level, BlockPos.containing(w.fetchAt), Math.max(1, WispTree.rank(r, "fetch"))));
            w.chirp(1.3F);
        }
        Vec3 home = p.getEyePosition().add(p.getViewVector(1.0F).multiply(1, 0, 1).normalize().scale(1.2)).add(0, -0.2, 0);
        Vec3 way = home.subtract(w.position());
        if (way.length() < 0.6 || w.fetchTicks <= 0) {
            if (!w.loot.isEmpty()) {
                handOver(p, r, w);
                return home;
            }
            ItemStack s = w.carried().copy();
            w.carry(ItemStack.EMPTY);
            w.fetchTicks = 0;
            w.loopTicks = 40;
            WispMoods.moment(w, WispFace.PROUD, 60);
            w.chirp(1.8F);
            p.displayClientMessage(Component.literal("Огонёк принёс тебе: ").append(s.getHoverName()).append(" ×" + s.getCount()).withStyle(ChatFormatting.GOLD), true);
            if (!p.getInventory().add(s) && !s.isEmpty()) Block.popResource(level, p.blockPosition(), s);
            GIFTED_AT.put(p.getUUID(), p.position());
            WispTree.used(p, r, "fetch", 1);
        }
        return w.position().add(way.scale(Math.min(1, 1.6 / Math.max(way.length(), 0.01))));
    }

    /** An order from the menu. Every answer is said aloud, a refusal too. */
    public static void order(ServerPlayer p, String what) {
        PlayerRecord r = rec(p);
        EmberWisp w = WISPS.get(p.getUUID());
        if (w == null || w.isRemoved() || Rescue.isFallen(p.getUUID()) || p.isSpectator()) return;
        ServerLevel l = p.serverLevel();
        if (w.isGrey() || w.mind.away) {
            p.displayClientMessage(Component.literal(w.isGrey() ? "Огонёк серый и пока ничего не может, ещё " + WispGifts.greyLeft(p) + " с." : "Огонёк остался у Стены и ждёт тебя дома.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (what.equals("follow")) {
            w.job.clear();
            if (w.pointTicks > 0 && w.pointOre) Net.to(p, new OrePointPacket(w.pointAt, 0));
            w.pointTicks = 0;
            if (w.loot.isEmpty() && w.carried().isEmpty()) w.fetchTicks = 0;
            else w.fetchTicks = Math.min(100, Math.max(1, w.fetchTicks));
            w.loopTicks = 30;
            answer(p, w, "Огонёк летит к тебе.", true);
            return;
        }
        if (!w.job.isEmpty() || w.fetchTicks > 0) {
            answer(p, w, "Огонёк уже занят делом.", false);
            return;
        }
        if (what.equals("home")) {
            showHome(p, r, w);
            return;
        }
        int ore = WispTree.rank(r, "ore"), fetch = WispTree.rank(r, "fetch");
        if (what.equals("find") && ore > 0) {
            int wait = WispTree.FIND_REST - (seconds - RESTS.getOrDefault(p.getUUID() + "find", -1000));
            if (wait > 0) {
                answer(p, w, "Огонёк переводит дух, ещё " + wait + " с.", false);
                return;
            }
            BlockPos at = findOre(p, WispTree.oreRadius(ore), Rays.has(r, "bl2"), r.wispOres, List.of());
            if (at == null) {
                answer(p, w, r.wispOres.isEmpty() ? "Огонёк не знает, что искать: выбери руды в меню." : "Огонёк принюхался: нужной руды рядом нет.", false);
                return;
            }
            rest(p, "find");
            told(w, at);
            w.pointAt = at;
            w.pointOre = true;
            w.pointTicks = WispTree.oreSeconds(ore) * 20;
            w.abilityCooldown = WispTree.ORE_REST * 20 / (Rays.has(r, "b5") ? 2 : 1);
            Net.to(p, new OrePointPacket(at, w.pointTicks));
            answer(p, w, "Огонёк что-то учуял!", true);
            return;
        }
        boolean wood = what.equals("wood"), crop = what.equals("crop");
        if (fetch == 0 || !wood && !crop && !what.equals("mine")) return;
        int level = wispLevel(r);
        // The green one never tires of the garden and the wood, it only catches its breath.
        boolean garden = w.hue() == WispHue.BINDER && (wood || crop);
        if (garden && !ready(p, "garden", WispTree.GARDEN_REST)) {
            answer(p, w, "Огонёк переводит дух, ещё " + left(p, "garden", WispTree.GARDEN_REST) + " с.", false);
            return;
        }
        double cost = garden ? 0 : WispTree.errandCost(level, fetch) * (w.mind.fear > 0.3 ? 1.3 : 1);     // fear is tiring
        if (!garden && r.wispTired + cost > 100) {
            int wait = (int) Math.ceil((r.wispTired + cost - 100) / WispTree.recovery(level));
            answer(p, w, "Огонёк выдохся, ещё " + wait + " с. Уголёк вернёт ему силы быстрее.", false);
            return;
        }
        List<BlockPos> blocks = crop ? WildBlocks.ripe(l, p.blockPosition(), 12, WispTree.cropLimit(fetch))
                : wood ? WildBlocks.nearestTree(l, p.blockPosition(), 14)
                : WildBlocks.nearestOre(l, p.blockPosition(), WispTree.oreRadius(Math.max(1, ore)), WispTree.mineLimit(fetch), r.wispOres);
        if (blocks == null || blocks.isEmpty()) {
            answer(p, w, crop ? "Огонёк облетел округу: спелого рядом нет." : wood ? "Огонёк не нашёл рядом дикого дерева." : "Огонёк не нашёл рядом подходящей руды.", false);
            return;
        }
        r.wispTired += cost;
        if (garden) rest(p, "garden");
        w.jobWood = wood;
        w.jobCrop = crop;
        w.jobFoot = null;
        int trees = WispTree.rank(r, "trees"), limit = wood ? WispTree.woodLimit(fetch) + (trees > 0 ? WispTree.treesMore(trees) : 0) : blocks.size();
        // The whole tree fits: it will plant a new one in its place.
        if (wood && blocks.size() <= limit) w.jobFoot = blocks.get(blocks.size() - 1);
        w.job.addAll(blocks.subList(0, Math.min(limit, blocks.size())));
        w.pointTicks = 0;
        answer(p, w, crop ? "Огонёк полетел на грядки." : wood ? "Огонёк полетел за деревом." : "Огонёк полетел за рудой.", true);
    }

    /** The way home, only when asked: crouching is for digging. */
    private static void showHome(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        ServerLevel l = p.serverLevel();
        WorldState state = WorldState.get(p.server);
        int home = WispTree.rank(r, "home");
        if (home == 0) {
            answer(p, w, "Огонёк пока не умеет искать дорогу домой.", false);
            return;
        }
        if (state.corePos == null || l.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            answer(p, w, "Огонёк крутится на месте: дома он отсюда не чует.", false);
            return;
        }
        double fromCore = Border.distToCenter(state, p);
        if (fromCore <= CoreManager.safeRadius(state, state.radius)) {
            answer(p, w, "Огонёк удивился: ты уже дома.", false);
            return;
        }
        if (!ready(p, "home", WispTree.HOME_REST)) return;
        rest(p, "home");
        Vec3 dir = Vec3.atCenterOf(state.corePos).subtract(p.position()).multiply(1, 0, 1).normalize();
        Vec3 from = p.position().add(0, 1.0, 0);
        int len = WispTree.homeLength(home);
        for (int i = 2; i <= len * 2; i++) {
            Vec3 q = from.add(dir.scale(i * 0.5));
            Scheduler.later(i, () -> l.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0.0));
        }
        if (w.pointTicks > 0 && w.pointOre) Net.to(p, new OrePointPacket(w.pointAt, 0));
        w.pointAt = BlockPos.containing(from.add(dir.scale(2.5)));
        w.pointOre = false;
        w.pointTicks = 60;
        answer(p, w, "Огонёк тянется к дому: " + Math.round(fromCore) + " бл.", true);
        WispTree.used(p, r, "home", 1);
    }

    static void answer(ServerPlayer p, EmberWisp w, String text, boolean yes) {
        w.chirp(yes ? 1.6F : 0.7F);
        WispMoods.moment(w, yes ? WispFace.JOY : WispFace.BORED, 30);
        p.displayClientMessage(Component.literal(text).withStyle(yes ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
    }

    /** Flies to the next block of the order and takes it; each block is looked at again right before that. */
    private static Vec3 work(ServerPlayer p, PlayerRecord r, EmberWisp w, ServerLevel level) {
        BlockPos at = w.job.peek();
        if (!level.isLoaded(at) || p.distanceToSqr(Vec3.atCenterOf(at)) > 40 * 40) {
            w.job.clear();
            w.fetchTicks = w.loot.isEmpty() ? 0 : 100;
            return w.position();
        }
        Vec3 way = Vec3.atCenterOf(at).subtract(w.position());
        if (way.length() > 1.3) return w.position().add(way.scale(Math.min(1, 1.6 / way.length())));
        if (w.tickCount % (w.jobCrop ? 4 : 8) != 0) return w.position();
        w.job.poll();
        BlockState s = level.getBlockState(at);
        if (w.jobCrop) {
            List<ItemStack> crops = WildBlocks.reap(level, at, w);
            for (ItemStack d : crops) gather(w, d);
            int rich = WispTree.rank(r, "rich");
            if (rich > 0 && !crops.isEmpty() && RANDOM.nextInt(100) < WispTree.richPercent(rich)) {
                for (ItemStack d : crops) gather(w, d);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
                WispTree.used(p, r, "rich", 1);
            }
        } else if (w.jobWood ? s.is(BlockTags.LOGS) : WildBlocks.ore(level, at)) {
            List<ItemStack> drops = w.jobWood ? List.of(new ItemStack(s.getBlock().asItem()))
                    : Block.getDrops(s, level, at, null, w, new ItemStack(Items.IRON_PICKAXE));
            level.destroyBlock(at, false);
            level.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
            for (ItemStack d : drops) gather(w, d);
            if (at.equals(w.jobFoot)) replant(level, at, s);
        }
        if (w.job.isEmpty()) w.fetchTicks = w.loot.isEmpty() ? 0 : 100;
        return w.position();
    }

    private static void gather(EmberWisp w, ItemStack d) {
        for (ItemStack o : w.loot) {
            if (ItemStack.isSameItemSameTags(o, d) && o.getCount() + d.getCount() <= o.getMaxStackSize()) {
                o.grow(d.getCount());
                return;
            }
        }
        if (d.isEmpty()) return;
        w.loot.add(d.copy());
        if (w.carried().isEmpty()) w.carry(d.copyWithCount(1));
    }

    private static void replant(ServerLevel l, BlockPos at, BlockState log) {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(log.getBlock());
        var sapling = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                new net.minecraft.resources.ResourceLocation(id.getNamespace(), id.getPath().replace("_log", "_sapling")));
        BlockState s = sapling.defaultBlockState();
        if (s.is(BlockTags.SAPLINGS) && s.canSurvive(l, at)) l.setBlock(at, s, 3);
    }

    private static void handOver(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        net.minecraft.network.chat.MutableComponent text = Component.literal("Огонёк принёс тебе: ");
        int n = 0;
        for (ItemStack s : w.loot) {
            text.append(n++ > 0 ? ", " : "").append(s.getHoverName()).append(" ×" + s.getCount());
            if (!p.getInventory().add(s) && !s.isEmpty()) Block.popResource(p.serverLevel(), p.blockPosition(), s);
        }
        w.loot.clear();
        w.carry(ItemStack.EMPTY);
        w.fetchTicks = 0;
        w.loopTicks = 40;
        WispMoods.moment(w, WispFace.PROUD, 60);
        w.chirp(1.8F);
        p.displayClientMessage(text.withStyle(ChatFormatting.GOLD), true);
        WispTree.used(p, r, "fetch", 1);
        if (w.jobWood) WispTree.used(p, r, "trees", 1);
        int feast = w.jobCrop ? WispTree.rank(r, "feast") : 0;
        if (feast > 0 && p.getFoodData().needsFood()) {
            p.getFoodData().eat(WispTree.feastFood(feast), 0.5F);
            p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, w.getX(), w.getY() + 0.3, w.getZ(), 2, 0.05, 0.05, 0.05, 0.01);
            WispTree.used(p, r, "feast", 1);
        }
    }

    /** Leaving in the middle of an errand: what was gathered is left on the spot, not lost. */
    private static void spill(EmberWisp w) {
        for (ItemStack s : w.loot) Block.popResource(w.level(), w.blockPosition(), s);
        w.loot.clear();
        w.job.clear();
    }

    /** A small ordinary thing, by the place: a log of the tree it flew to, something from the stone, or a trifle from the grass. */
    private static ItemStack gift(ServerPlayer p, ServerLevel level, BlockPos at, int rank) {
        BlockState s = level.getBlockState(at);
        if (s.is(BlockTags.LOGS)) return new ItemStack(s.getBlock().asItem(), 2 + rank);
        int roll = RANDOM.nextInt(10);
        if (!level.canSeeSky(p.blockPosition())) {
            return roll < 5 ? new ItemStack(Items.COAL, 2 + rank) : roll < 8 ? new ItemStack(Items.RAW_COPPER, 2 + rank) : new ItemStack(Items.RAW_IRON, 1 + rank / 2);
        }
        return roll < 4 ? new ItemStack(Items.STICK, 2 + rank) : roll < 7 ? new ItemStack(Items.APPLE, 1 + rank / 2) : new ItemStack(Items.FLINT, 1 + rank / 2);
    }

    /** A tree nearby: a log with leaves around it, so that it does not visit houses. */
    private static BlockPos findLog(ServerPlayer p) {
        BlockPos c = p.blockPosition();
        for (int i = 0; i < 400; i++) {
            BlockPos q = c.offset(RANDOM.nextInt(25) - 12, RANDOM.nextInt(10) - 2, RANDOM.nextInt(25) - 12);
            if (!p.level().isLoaded(q) || !p.level().getBlockState(q).is(BlockTags.LOGS)) continue;
            for (BlockPos l : BlockPos.betweenClosed(q.offset(-2, 0, -2), q.offset(2, 4, 2))) {
                if (p.level().getBlockState(l).is(BlockTags.LEAVES)) return q;
            }
        }
        return null;
    }

    /** Seconds since its Keeper was last hurt. */
    static int sinceHurt(ServerPlayer p) {
        return seconds - HURT.getOrDefault(p.getUUID(), -100);
    }

    static int seconds() {
        return seconds;
    }

    /** Seconds until the skill is rested, 0 when it is. */
    static int left(ServerPlayer p, String skill, int restSeconds) {
        Integer last = RESTS.get(p.getUUID() + skill);
        return last == null ? 0 : Math.max(0, restSeconds - (seconds - last));
    }

    static boolean ready(ServerPlayer p, String skill, int restSeconds) {
        Integer last = RESTS.get(p.getUUID() + skill);
        return last == null || seconds - last >= restSeconds;
    }

    static void rest(ServerPlayer p, String skill) {
        RESTS.put(p.getUUID() + skill, seconds);
    }

    /** The light saves a second of the Dark lantern now and then. */
    static boolean sparesLantern(ServerPlayer p) {
        PlayerRecord r = rec(p);
        int wick = wispSkill(r, "wick");
        if (wick == 0 || p.getRandom().nextInt(100) >= WispTree.wickPercent(wick)) return false;
        WispTree.used(p, r, "wick", 1);
        return true;
    }

    public static void noteHurt(ServerPlayer p) {
        HURT.put(p.getUUID(), seconds);
    }

    static void told(EmberWisp w, BlockPos at) {
        w.mind.told.addLast(at);
        if (w.mind.told.size() > 60) w.mind.told.removeFirst();
    }

    private static BlockPos findOre(ServerPlayer p, int reach, boolean light, java.util.Collection<String> kinds, java.util.Collection<BlockPos> told) {
        BlockPos c = p.blockPosition();
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-reach, -5, -reach), c.offset(reach, 5, reach))) {
            BlockState s = p.level().getBlockState(q);
            boolean ore = s.is(Tags.Blocks.ORES) || s.is(ModBlocks.DARK_ORE.get()) || (light && s.is(ModBlocks.LIGHT_ORE.get()));
            if (!ore || !kinds.contains(WispTree.oreKind(s))) continue;
            double d = q.distSqr(c);
            if (d < bd && told.stream().noneMatch(o -> o.distSqr(q) < 5 * 5)) {
                bd = d;
                best = q.immutable();
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ the one behind

    private static double echoMistake(PlayerRecord r) {
        if (Rays.has(r, "b7")) return 0.02;
        double m = Math.max(0.05, 0.35 - r.echoGrowth * 0.03);
        if (Rays.has(r, "b2")) m *= 0.5;
        return m;
    }

    private static ShadowEcho spawnEcho(ServerPlayer p) {
        ShadowEcho e = ModEntities.SHADOW_ECHO.get().create(p.serverLevel());
        if (e == null) return null;
        e.owner = p.getUUID();
        Vec3 back = p.position().subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(3));
        e.moveTo(back.x, p.getY(), back.z, p.getYRot(), 0);
        e.finalizeSpawn(p.serverLevel(), p.serverLevel().getCurrentDifficultyAt(p.blockPosition()), MobSpawnType.EVENT, null, null);
        p.serverLevel().addFreshEntity(e);
        p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 20, 0.3, 0.8, 0.3, 0.01);
        ECHOES.put(p.getUUID(), e);
        TRAILS.put(p.getUUID(), new ArrayDeque<>());
        return e;
    }

    /** Sent away by its owner it stays away, also after a restart, until it is called again. */
    public static void toggleEcho(ServerPlayer p) {
        PlayerRecord r = rec(p);
        if (!r.hasEcho) {
            p.displayClientMessage(Component.literal("За тобой пока никто не ходит.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        r.echoAway = !r.echoAway;
        WorldState.get(p.server).setDirty();
        if (r.echoAway) {
            ShadowEcho e = ECHOES.remove(p.getUUID());
            TRAILS.remove(p.getUUID());
            if (e != null && !e.isRemoved()) {
                p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 20, 0.3, 0.8, 0.3, 0.01);
                e.discard();
            }
        } else if (!r.echoBroken) spawnEcho(p);
        String text = r.echoAway ? "Отражение ушло. Удары за тебя оно больше не примет. Позвать обратно: меню Огонька или /core echo"
                : r.echoBroken ? "Отражение услышало. Оно вернётся, когда соберётся заново." : "Отражение снова идёт следом.";
        p.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GRAY));
        WispTree.sync(p, r, 0);
    }

    /** Every tick: the echo walks the owner's path a couple of seconds late. */
    public static void tick(MinecraftServer server) {
        for (var it = ECHOES.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            ShadowEcho e = en.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            if (p == null || e.isRemoved() || p.level() != e.level()) {
                e.discard();
                it.remove();
                continue;
            }
            ArrayDeque<double[]> trail = TRAILS.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
            trail.addLast(new double[]{p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), p.isShiftKeyDown() ? 1 : 0});
            if (e.stareTicks > 0) {
                e.stareTicks--;
                WorldState s = WorldState.get(server);
                if (s.corePos != null) {
                    double dx = s.corePos.getX() + 0.5 - e.getX(), dz = s.corePos.getZ() + 0.5 - e.getZ();
                    float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
                    e.setYRot(yaw);
                    e.setYHeadRot(yaw);
                    e.yBodyRot = yaw;
                }
                while (trail.size() > ECHO_DELAY + 200) trail.pollFirst();
                continue;
            }
            // After a stop it hurries along the same path instead of jumping to its end.
            double[] q = null;
            for (int i = 0; i < 3 && trail.size() > ECHO_DELAY; i++) {
                double[] next = trail.peekFirst();
                if (p.distanceToSqr(next[0], next[1], next[2]) < ECHO_NEAR * ECHO_NEAR) {
                    // It waits at a distance until the owner walks on.
                    while (trail.size() > ECHO_DELAY + 200) trail.pollFirst();
                    break;
                }
                q = trail.pollFirst();
            }
            if (q != null) {
                e.moveTo(q[0], q[1], q[2], (float) q[3], (float) q[4]);
                e.setYHeadRot((float) q[3]);
                e.yBodyRot = (float) q[3];
                e.setShiftKeyDown(q[5] > 0);
            }
        }
    }

    public static void onOwnerAttack(ServerPlayer p, Entity target) {
        if (!(target instanceof LivingEntity victim) || target instanceof Player) return;
        ShadowEcho e = ECHOES.get(p.getUUID());
        if (e == null) return;
        PlayerRecord r = rec(p);
        double mistake = echoMistake(r);
        Scheduler.later(ECHO_DELAY, () -> {
            if (e.isRemoved()) return;
            e.swing(InteractionHand.MAIN_HAND);
            float dmg = (float) Math.min(6, 2 + r.echoGrowth * 0.3);
            if (RANDOM.nextDouble() < mistake) {
                if (RANDOM.nextBoolean()) {
                    List<Animal> near = e.level().getEntitiesOfClass(Animal.class, e.getBoundingBox().inflate(5));
                    if (!near.isEmpty()) near.get(0).hurt(e.damageSources().mobAttack(e), 1.0F);
                }
                return;
            }
            if (victim.isAlive() && victim.distanceToSqr(e) < ECHO_REACH * ECHO_REACH) victim.hurt(e.damageSources().mobAttack(e), dmg);
        });
    }

    /** Owner hurt by a shadow: the echo takes part of it; the light may strike back. Returns the new multiplier. */
    public static float onOwnerHurt(ServerPlayer p, DarkMonster attacker, float mult, float amount) {
        PlayerRecord r = rec(p);
        ShadowEcho e = ECHOES.get(p.getUUID());
        if (e != null && !e.isRemoved()) {
            float share = Rays.has(r, "b3") ? 0.5F : 0.3F;
            r.echoHp -= amount * mult * share;
            mult *= 1 - share;
            p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + 1, e.getZ(), 6, 0.2, 0.5, 0.2, 0.01);
            if (r.echoHp <= 0) {
                r.echoBroken = true;
                r.echoHp = 20;
                r.echoReturnAt = Rays.has(r, "b4") ? System.currentTimeMillis() + 120_000L : 0;
                p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 40, 0.4, 0.9, 0.4, 0.04);
                p.serverLevel().playSound(null, e.blockPosition(), ModSounds.ECHO_BREAK.get(), SoundSource.HOSTILE, 0.9F, 1.0F);
                e.discard();
                ECHOES.remove(p.getUUID());
            }
            WorldState.get(p.server).setDirty();
        }
        EmberWisp w = WISPS.get(p.getUUID());
        int dash = wispSkill(r, "dash");
        boolean quick = Rays.has(r, "b5");
        if (dash > 0 && ready(p, "dash", quick ? Math.min(8, WispTree.dashCooldown(dash)) : WispTree.dashCooldown(dash))) {
            rest(p, "dash");
            w.setPos(attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.6, attacker.getZ());
            float dmg = WispTree.dashDamage(dash);
            singe(p, w, attacker, dmg);
            w.chirp(0.7F);
            WispTree.used(p, r, "dash", 1);
            scatter(p, r, w, attacker, dmg);
        }
        int mail = wispSkill(r, "mail");
        if (mail > 0) {
            mult *= 1 - WispTree.mailPercent(mail) / 100F;
            WispGifts.show(p, WispGuardPacket.MAIL, 30);
            WispTree.used(p, r, "mail", 1);
        }
        int shield = wispSkill(r, "shield");
        if (shield > 0 && p.getHealth() - amount * mult < p.getMaxHealth() * 0.5F
                && ready(p, "shield", quick ? WispTree.shieldCooldown(shield) / 2 : WispTree.shieldCooldown(shield))) {
            rest(p, "shield");
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, WispTree.shieldHearts(shield) / 2 - 1, false, false));
            p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 24, 0.5, 0.7, 0.5, 0.01);
            w.chirp(1.0F);
            WispGifts.show(p, WispGuardPacket.SHIELD, 100);
            WispTree.used(p, r, "shield", 1);
        }
        return mult;
    }

    public static void onShadowKill(ServerPlayer p, boolean blade) {
        PlayerRecord r = rec(p);
        r.wispFight++;
        if (blade) r.bladeKills++;
        WispTree.used(p, r, "saver", 1);
        WorldState.get(p.server).setDirty();
    }

    /** A spit of fire at the foe of its Keeper, when it can, has rested and sees the foe. Up close it would rather ram. */
    static void throwBolt(EmberWisp w, ServerPlayer p, LivingEntity foe) {
        PlayerRecord r = rec(p);
        int rank = wispSkill(r, "balls");
        if (rank == 0 || !(foe instanceof net.minecraft.world.entity.monster.Enemy) || !ready(p, "balls", WispTree.ballSeconds(rank)) || !w.hasLineOfSight(foe) || canRam(w, p, foe)) return;
        rest(p, "balls");
        com.snowikss.fadedworld.entity.EmberBolt b = ModEntities.EMBER_BOLT.get().create(p.serverLevel());
        if (b == null) return;
        b.setPos(w.getX(), w.getY() + 0.2, w.getZ());
        b.aim(w, foe, WispTree.ballDamage(rank));
        p.serverLevel().addFreshEntity(b);
        p.serverLevel().playSound(null, w.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 0.25F, 1.9F);
    }

    public static void boltHit(EmberWisp w, LivingEntity foe, float damage) {
        if (w == null) {        // thrown by the Core itself
            foe.hurt(foe.damageSources().magic(), damage);
            return;
        }
        ServerPlayer p = w.getServer() == null || w.owner == null ? null : w.getServer().getPlayerList().getPlayer(w.owner);
        if (p != null && blow(p, w, foe, damage, false)) WispTree.used(p, rec(p), "balls", 1);
    }

    /** From how near to its Keeper a foe is rammed. */
    private static final double RAM = 5.5;

    static boolean canRam(EmberWisp w, ServerPlayer p, LivingEntity foe) {
        int rank = wispSkill(rec(p), "ram");
        return rank > 0 && foe instanceof net.minecraft.world.entity.monster.Enemy && foe.distanceToSqr(p) < RAM * RAM && w.hasLineOfSight(foe)
                && ready(p, "ram", (int) Math.ceil(WispTree.ramSeconds(rank)));
    }

    /** It has flown into the foe at a run. */
    static void rammed(EmberWisp w, ServerPlayer p, LivingEntity foe) {
        PlayerRecord r = rec(p);
        rest(p, "ram");
        ServerLevel l = p.serverLevel();
        Vec3 at = foe.position().add(0, foe.getBbHeight() * 0.6, 0);
        l.sendParticles(EmberWisp.spark(w.hue()), at.x, at.y, at.z, 26, 0.25, 0.3, 0.25, 0.08);
        l.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 5, 0.1, 0.1, 0.1, 0);
        l.playSound(null, w.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.5F, 1.5F);
        float dmg = WispTree.ramDamage(WispTree.rank(r, "ram"));
        if (!blow(p, w, foe, dmg, true)) return;
        WispTree.used(p, r, "ram", 1);
        Vec3 away = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        foe.knockback(0.45, -away.x, -away.z);
        scatter(p, r, w, foe, dmg);
    }

    /** Sparks of a blow fly on to others beside. */
    private static void scatter(ServerPlayer p, PlayerRecord r, EmberWisp w, LivingEntity hit, float dmg) {
        int sheaf = wispSkill(r, "sheaf");
        if (sheaf == 0) return;
        int left = WispTree.sheafTargets(sheaf);
        for (DarkMonster m : p.serverLevel().getEntitiesOfClass(DarkMonster.class, hit.getBoundingBox().inflate(5))) {
            if (m == hit || !m.isAlive()) continue;
            if (left-- <= 0) break;
            singe(p, w, m, dmg * 0.6F);
            WispTree.used(p, r, "sheaf", 1);
        }
    }

    /**
     * Any blow of the small light. It grows with the steps of the light and with «Белый жар»; the violet one hits harder than the rest.
     *
     * @param fire whether it also sets the foe on fire
     */
    private static boolean blow(ServerPlayer p, EmberWisp w, LivingEntity foe, float damage, boolean fire) {
        PlayerRecord r = rec(p);
        int heat = wispSkill(r, "heat"), finish = wispSkill(r, "finish"), burn = wispSkill(r, "burn");
        damage *= 1 + 0.08F * (wispLevel(r) - 1);
        if (heat > 0) damage *= 1 + WispTree.heatPercent(heat) / 100F;
        if (w.hue() == WispHue.SHADOW) damage *= 1.25F;
        boolean hurt = finish > 0 && foe.getHealth() < foe.getMaxHealth() * 0.4F;
        if (hurt) damage *= 1 + WispTree.finishPercent(finish) / 100F;
        if (fire && foe.fireImmune()) damage += WispTree.burnSeconds(burn) * 0.5F;
        // It must neither be swallowed by the Keeper's last blow nor swallow the next one.
        int shielded = foe.invulnerableTime;
        foe.invulnerableTime = 0;
        boolean hit = foe.hurt(p.damageSources().indirectMagic(w, p), damage);
        foe.invulnerableTime = shielded;
        if (!hit) return false;
        if (heat > 0) WispTree.used(p, r, "heat", 1);
        if (hurt) WispTree.used(p, r, "finish", 1);
        if (fire) {
            foe.setSecondsOnFire(WispTree.burnSeconds(burn));
            if (burn > 0) WispTree.used(p, r, "burn", 1);
        }
        return true;
    }

    private static void singe(ServerPlayer p, EmberWisp w, DarkMonster m, float dmg) {
        blow(p, w, m, dmg, true);
        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        p.serverLevel().sendParticles(EmberWisp.spark(w.hue()), m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
    }

    public static void onBreak(ServerPlayer p, BlockState s, BlockPos at) {
        boolean ore = s.is(Tags.Blocks.ORES) || s.is(ModBlocks.DARK_ORE.get()) || s.is(ModBlocks.LIGHT_ORE.get());
        WispMoods.broke(p, at, ore);
        if (!ore) return;
        PlayerRecord r = rec(p);
        ItemStack tool = p.getMainHandItem();
        r.wispMine++;
        WorldState.get(p.server).setDirty();
        // The skills need ore that was really mined: silk touch would let one block be mined forever.
        if (p.isCreative() || !p.hasCorrectToolForDrops(s) || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) return;
        int zeal = wispSkill(r, "zeal");
        if (zeal > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, WispTree.zealSeconds(zeal) * 20, 0, false, false, true));
            WispTree.used(p, r, "zeal", 1);
        }
        int vein = wispSkill(r, "vein");
        if (vein > 0 && p.getRandom().nextInt(100) < WispTree.veinPercent(vein)) {
            List<ItemStack> drops = Block.getDrops(s, p.serverLevel(), at, null, p, tool);
            if (!drops.isEmpty()) {
                Block.popResource(p.serverLevel(), at, drops.get(0).copyWithCount(1));
                p.serverLevel().sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
                WispTree.used(p, r, "vein", 1);
            }
        }
    }

    public static void onLogout(ServerPlayer p) {
        SENT.remove(p.getUUID());
        SPARKS.remove(p.getUUID());
        EmberWisp w = WISPS.remove(p.getUUID());
        if (w != null) {
            spill(w);
            w.discard();
        }
        ShadowEcho e = ECHOES.remove(p.getUUID());
        if (e != null) e.discard();
        TRAILS.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ every second

    public static void everySecond(MinecraftServer server, WorldState state) {
        seconds++;
        if (state.corePos == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || com.snowikss.fadedworld.act1.Act1.isHere(p.level())) continue;       // nobody of act 0 follows into act 1
            PlayerRecord r = state.player(p.getUUID());
            boolean beyond = Border.distToCenter(state, p) > state.radius;

            // The light.
            if (r.hasWisp) {
                boolean had = !r.wispNodes.isEmpty() || r.wispXp > 0;
                if (WispTree.replant(r)) {
                    state.setDirty();
                    if (had) p.sendSystemMessage(Component.literal("Огонёк переменился вслед за тобой, и древо у него теперь другое. Всё, что он нажил, при нём: свободных искр "
                            + WispTree.sparks(r) + "." + (WispTree.tree(r).key() == null ? "" : " Его главный навык: «" + WispTree.tree(r).key().title() + "», подробнее в древе (U).")).withStyle(ChatFormatting.GOLD));
                    sparksKnown(p, WispTree.sparks(r));
                }
                EmberWisp w = WISPS.get(p.getUUID());
                if ((w == null || w.isRemoved() || w.level() != p.level()) && !(WispGifts.stays(p, r) && WispGifts.gate(p) == null)) w = spawnWisp(p, r, p.getEyePosition().add(0, 0.5, 0));
                if (w != null && !w.isRemoved()) {
                    w.setWispLevel(wispLevel(r));
                    dress(w, r);
                    if (beyond) {
                        int t = EXPLORE_TICKS.merge(p.getUUID(), 1, Integer::sum);
                        if (t % 10 == 0) r.wispExplore++;
                    }
                    WispGifts.wane(p, r, w);
                    if (w.mind.away || w.isGrey()) r.wispTired = Math.max(0, r.wispTired - WispTree.recovery(wispLevel(r)));
                    else wispAbilities(p, r, w, beyond);
                }
            }
            wispNews(p, r, WISPS.get(p.getUUID()));

            // The one behind.
            if (!r.hasEcho && (r.concern >= 40 || r.bladeKills >= 10)) {
                r.hasEcho = true;
                state.setDirty();
                Voices.sayTo(p, "darkness", "Ты оставляешь следы. Кто-то идёт по ним.", 100);
                Scheduler.later(200, () -> {
                    ServerPlayer pp = server.getPlayerList().getPlayer(r.id);
                    if (pp != null && !r.echoAway && !ECHOES.containsKey(r.id)) spawnEcho(pp);
                });
                continue;
            }
            if (r.hasEcho && !r.echoAway) {
                ShadowEcho e = ECHOES.get(p.getUUID());
                if (e == null && r.echoBroken) {
                    boolean back = r.echoReturnAt > 0 ? System.currentTimeMillis() >= r.echoReturnAt : p.serverLevel().isNight();
                    if (back) {
                        r.echoBroken = false;
                        state.setDirty();
                        spawnEcho(p);
                    }
                } else if (e == null) {
                    spawnEcho(p);
                } else {
                    if (beyond && seconds % 120 == 0) {
                        r.echoGrowth += 1 + Rays.stat(r, "bond") / 100.0;
                        state.setDirty();
                    }
                    if (p.serverLevel().isNight() && e.stareTicks == 0 && RANDOM.nextInt(240) == 0) e.stareTicks = 100;
                }
            }
        }
    }

    private Companions() {}
}
