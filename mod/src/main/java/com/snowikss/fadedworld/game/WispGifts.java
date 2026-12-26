package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.client.model.WispFace;
import com.snowikss.fadedworld.client.model.WispHue;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.OrePointPacket;
import com.snowikss.fadedworld.network.WispGuardPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the small light can do only for a Keeper of a certain class, from the very start: its key skill and its own ways. */
public final class WispGifts {
    /** Seconds of {@link Companions#seconds()} until which each of these lasts. */
    private static final Map<UUID, Integer> GREY = new HashMap<>(), BLOW = new HashMap<>(), THORNS = new HashMap<>();
    /** Game time until which nothing can hurt them. */
    private static final Map<UUID, Long> DOME = new HashMap<>();
    /** So far behind the Wall its Keeper is still waited for in sight. */
    private static final double NEAR = 40;

    static void clear() {
        GREY.clear();
        BLOW.clear();
        THORNS.clear();
        DOME.clear();
    }

    private static PlayerRecord rec(ServerPlayer p) {
        return WorldState.get(p.server).player(p.getUUID());
    }

    /** The light of this player when it is of this colour, by its Keeper's side and able to do anything. */
    private static EmberWisp awake(ServerPlayer p, int hue) {
        EmberWisp w = Companions.wispOf(p);
        return w == null || w.hue() != hue || w.isGrey() || w.mind.away ? null : w;
    }

    private static boolean lasts(Map<UUID, Integer> what, ServerPlayer p) {
        return what.getOrDefault(p.getUUID(), 0) > Companions.seconds();
    }

    /** Tells the player's own screen: a flame around the hearts. */
    static void show(ServerPlayer p, int what, int ticks) {
        Net.to(p, new WispGuardPacket(what, WispTree.hue(rec(p).rayClass), ticks));
    }

    private static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    // ------------------------------------------------------------------ the blue one stays at home

    static boolean stays(ServerPlayer p, PlayerRecord r) {
        if (WispTree.hue(r.rayClass) != WispHue.KEEPER || p.level().dimension() != Level.OVERWORLD) return false;
        WorldState s = WorldState.get(p.server);
        return s.corePos != null && Border.distToCenter(s, p.position()) > s.radius;
    }

    /** Where it waits: the point of the light nearest to its Keeper. Null when they have gone too far. */
    static Vec3 gate(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null) return null;
        Vec3 core = Vec3.atCenterOf(s.corePos), way = p.position().subtract(core).multiply(1, 0, 1);
        if (way.length() > s.radius + NEAR) return null;
        Vec3 at = core.add(way.normalize().scale(Math.max(1, s.radius - 1.5)));
        ServerLevel l = p.serverLevel();
        BlockPos b = BlockPos.containing(at);
        if (!l.isLoaded(b)) return null;
        double ground = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ());
        // On the ground, or in a tunnel at the height of its Keeper.
        return new Vec3(at.x, p.getY() < ground - 4 ? p.getEyeY() : ground + 1.4, at.z);
    }

    // ------------------------------------------------------------------ grey

    static boolean grey(ServerPlayer p) {
        return lasts(GREY, p);
    }

    static int greyLeft(ServerPlayer p) {
        return Math.max(0, GREY.getOrDefault(p.getUUID(), 0) - Companions.seconds());
    }

    private static void burnOut(ServerPlayer p) {
        BLOW.remove(p.getUUID());
        GREY.put(p.getUUID(), Companions.seconds() + WispTree.GREY);
        show(p, WispGuardPacket.BLOW, 0);
        EmberWisp w = Companions.wispOf(p);
        if (w == null) return;
        w.setGrey(true);
        w.job.clear();
        w.fetchTicks = 0;
        w.pointTicks = 0;
        p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, w.getX(), w.getY() + 0.2, w.getZ(), 12, 0.12, 0.12, 0.12, 0.01);
        p.serverLevel().playSound(null, w.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.5F, 0.8F);
        say(p, "Огонёк отдал всё и посерел. Минуту он ничего не сможет.", ChatFormatting.GRAY);
    }

    /** Once a second for every light: the strength given away fades by itself, and then the light burns out. */
    static void wane(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        Integer blow = BLOW.get(p.getUUID());
        if (blow != null && blow <= Companions.seconds()) burnOut(p);
        Integer grey = GREY.get(p.getUUID());
        if (grey != null && grey <= Companions.seconds()) {
            GREY.remove(p.getUUID());
            w.setGrey(false);
            w.loopTicks = 40;
            w.chirp(1.6F);
            WispMoods.moment(w, WispFace.JOY, 40);
            say(p, "Огонёк снова разгорелся.", ChatFormatting.AQUA);
        }
    }

    // ------------------------------------------------------------------ the key skill

    public static void key(ServerPlayer p) {
        PlayerRecord r = rec(p);
        EmberWisp w = Companions.wispOf(p);
        if (!r.hasWisp || p.isSpectator() || Rescue.isFallen(p.getUUID())) return;
        int hue = WispTree.hue(r.rayClass);
        if (hue == WispHue.FIRE) {
            say(p, "Свой главный навык Огонёк получит вместе с твоим классом.", ChatFormatting.GRAY);
            return;
        }
        if (grey(p)) {
            say(p, "Огонёк серый и пока ничего не может, ещё " + greyLeft(p) + " с.", ChatFormatting.GRAY);
            return;
        }
        if (w == null || w.mind.away) {
            say(p, "Огонёк остался у Стены и ждёт тебя дома.", ChatFormatting.GRAY);
            return;
        }
        if (hue == WispHue.SHADOW || hue == WispHue.BINDER) {
            Companions.answer(p, w, hue == WispHue.SHADOW ? "Огонёк и так светит тебе во Тьме, просить не надо." : "Огонёк и так при деле: возьми в руку цветок, и он полечит.", true);
            return;
        }
        int dome = WispTree.rank(r, "dome"), bless = WispTree.rank(r, "bless");
        int rest = hue == WispHue.LIGHT ? WispTree.KEY_LIGHT_REST : WispTree.blessRest(bless), left = Companions.left(p, "key", rest);
        if (left > 0) {
            Companions.answer(p, w, "Огонёк ещё не собрался с силами: " + left + " с.", false);
            return;
        }
        WorldState s = WorldState.get(p.server);
        ServerLevel l = p.serverLevel();
        if (hue == WispHue.LIGHT) {
            int ticks = WispTree.domeTicks(dome);
            for (ServerPlayer o : l.players()) {
                if (o == p || dome > 0 && !o.isSpectator() && o.distanceToSqr(p) < WispTree.domeRadius(dome) * WispTree.domeRadius(dome)) cover(o, ticks);
            }
            w.chirp(1.3F);
            WispMoods.moment(w, WispFace.PROUD, ticks);
            w.loopTicks = ticks;
            say(p, "Огонёк укрыл тебя нерушимым светом.", ChatFormatting.GOLD);
            WispTree.used(p, r, "dome", 1);
        } else {
            if (s.corePos == null || Border.distToCenter(s, p) > s.radius) {
                Companions.answer(p, w, "Такое он может только в свете Ядра.", false);
                return;
            }
            p.setHealth(p.getMaxHealth());
            BLOW.put(p.getUUID(), Companions.seconds() + WispTree.blessSeconds(bless));
            show(p, WispGuardPacket.BLOW, WispTree.blessSeconds(bless) * 20);
            l.sendParticles(ParticleTypes.HEART, p.getX(), p.getEyeY() + 0.3, p.getZ(), 6, 0.4, 0.3, 0.4, 0);
            l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.04);
            l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.4F);
            WispMoods.moment(w, WispFace.PROUD, 60);
            say(p, "Огонёк отдал тебе весь свой огонь. Бей: один удар твой.", ChatFormatting.AQUA);
            WispTree.used(p, r, "bless", 1);
        }
        Companions.rest(p, "key");
        show(p, WispGuardPacket.REST, rest * 20);
    }

    private static void cover(ServerPlayer p, int ticks) {
        ServerLevel l = p.serverLevel();
        DOME.put(p.getUUID(), l.getGameTime() + ticks);
        Net.to(p, new WispGuardPacket(WispGuardPacket.DOME, WispHue.LIGHT, ticks));
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            for (int k = 0; k < 2; k++) l.sendParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 1.1, p.getY() + 0.3 + k * 1.2, p.getZ() + Math.sin(a) * 1.1, 1, 0, 0.05, 0, 0.005);
        }
        l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.7F);
    }

    /** Nothing gets through the light while it holds, except the void and commands. */
    public static boolean guarded(ServerPlayer p, DamageSource s) {
        Long until = DOME.get(p.getUUID());
        if (until == null) return false;
        if (until < p.level().getGameTime()) {
            DOME.remove(p.getUUID());
            return false;
        }
        return !s.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** The golden one catches its Keeper at the last moment, once in a minute or two. */
    public static boolean saves(ServerPlayer p, DamageSource s) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Rescue.isFallen(p.getUUID())) return false;
        EmberWisp w = awake(p, WispHue.LIGHT);
        PlayerRecord r = rec(p);
        if (w == null || !Companions.ready(p, "saver", WispTree.saverSeconds(WispTree.rank(r, "saver")))) return false;
        Companions.rest(p, "saver");
        p.setHealth(Math.min(p.getMaxHealth(), 8));
        cover(p, 40);
        w.setPos(p.getX(), p.getEyeY() + 0.3, p.getZ());
        w.loopTicks = 40;
        w.chirp(0.8F);
        p.serverLevel().sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.7, 0.4, 0.06);
        say(p, "Огонёк не дал тебе умереть.", ChatFormatting.GOLD);
        return true;
    }

    /** A blow by the Keeper's own hand while they hold all the fire of the blue one: the last for an ordinary foe, a heavy one for a great beast. */
    public static float strike(ServerPlayer p, LivingEntity foe, float amount) {
        if (!BLOW.containsKey(p.getUUID()) || !lasts(BLOW, p) || !(foe instanceof Enemy)) return amount;
        p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, foe.getX(), foe.getY() + foe.getBbHeight() / 2, foe.getZ(), 50, 0.4, 0.6, 0.4, 0.12);
        p.serverLevel().sendParticles(ParticleTypes.FLASH, foe.getX(), foe.getY() + foe.getBbHeight() / 2, foe.getZ(), 1, 0, 0, 0, 0);
        p.serverLevel().playSound(null, foe.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.35F, 1.8F);
        burnOut(p);
        return foe.getMaxHealth() >= 100 ? amount + 40 : Math.max(amount, foe.getMaxHealth() * 30);
    }

    // ------------------------------------------------------------------ thorns of the green one

    /** Somebody has hit the Keeper: the first blow wakes the thorns, the next ones run into them. */
    public static void struck(ServerPlayer p, LivingEntity by) {
        if (by == p) return;
        EmberWisp w = awake(p, WispHue.BINDER);
        if (w == null) return;
        PlayerRecord r = rec(p);
        int prick = WispTree.rank(r, "prick"), thorn = WispTree.rank(r, "thorn");
        if (lasts(THORNS, p)) {
            if (by.hurt(p.damageSources().thorns(p), WispTree.prickDamage(prick))) {
                WispTree.used(p, r, "prick", 1);
                p.serverLevel().sendParticles(ParticleTypes.CRIT, by.getX(), by.getY() + by.getBbHeight() / 2, by.getZ(), 8, 0.2, 0.3, 0.2, 0.1);
            }
        } else if (Companions.ready(p, "thorn", WispTree.thornRest(thorn))) {
            Companions.rest(p, "thorn");
            int sec = WispTree.thornSeconds(thorn);
            THORNS.put(p.getUUID(), Companions.seconds() + sec);
            show(p, WispGuardPacket.THORNS, sec * 20);
            p.serverLevel().sendParticles(EmberWisp.spark(WispHue.BINDER), p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.7, 0.4, 0);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.PLAYERS, 1, 0.8F);
            w.chirp(0.9F);
            WispTree.used(p, r, "thorn", 1);
        }
    }

    /** A flower, a sapling, leaves: anything that grows. */
    static boolean greenery(ItemStack s) {
        return s.is(ItemTags.FLOWERS) || s.is(ItemTags.SAPLINGS) || s.is(ItemTags.LEAVES)
                || s.getItem() instanceof BlockItem b && (b.getBlock() instanceof BushBlock || b.getBlock() instanceof VineBlock || b.getBlock().defaultBlockState().is(BlockTags.CROPS));
    }

    // ------------------------------------------------------------------ once a second, by the Keeper's side

    static void everySecond(ServerPlayer p, PlayerRecord r, EmberWisp w, boolean beyond) {
        switch (w.hue()) {
            case WispHue.SHADOW -> {
                int stash = WispTree.rank(r, "stash");
                if (stash > 0 && beyond && w.pointTicks == 0 && w.fetchTicks == 0 && w.job.isEmpty() && w.mood() == EmberWisp.CALM
                        && Companions.ready(p, "stash", WispTree.stashSeconds(stash))) seek(p, r, w, stash);
            }
            case WispHue.KEEPER -> {
                if (!beyond && Companions.seconds() % 5 == 0) warm(p, r, w);
            }
            case WispHue.BINDER -> {
                int grow = WispTree.rank(r, "grow");
                if (grow > 0) garden(p, r, grow);
                int petal = WispTree.rank(r, "petal");
                if (p.getHealth() < p.getMaxHealth() && Companions.sinceHurt(p) >= 3 && (greenery(p.getMainHandItem()) || greenery(p.getOffhandItem()))
                        && Companions.ready(p, "petal", WispTree.petalSeconds(petal))) {
                    Companions.rest(p, "petal");
                    p.heal(1);
                    p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 5, 0.35, 0.5, 0.35, 0);
                    WispTree.used(p, r, "petal", 1);
                }
            }
            default -> { }
        }
    }

    /** Everybody in the light of the Core slowly gets rid of distortion and concern. */
    private static void warm(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || p.level().dimension() != Level.OVERWORLD) return;
        float k = 0.25F * (1 + WispTree.auraPercent(WispTree.rank(r, "aura")) / 100F);
        boolean helped = false;
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o.isSpectator() || Border.distToCenter(s, o) > s.radius) continue;
            PlayerRecord q = s.player(o.getUUID());
            if (q.concern <= 0 && Distortion.worst(o) <= 0) continue;
            q.concern = Math.max(0, q.concern - k);
            Distortion.cleanAll(o, k);
            helped = true;
            if (Companions.seconds() % 15 == 0) p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, o.getX(), o.getY() + 1, o.getZ(), 3, 0.3, 0.5, 0.3, 0.005);
        }
        if (!helped) return;
        s.setDirty();
        WispTree.used(p, r, "aura", 1);
    }

    private static void garden(ServerPlayer p, PlayerRecord r, int grow) {
        ServerLevel l = p.serverLevel();
        int reach = WispTree.growRadius(grow);
        BlockPos c = p.blockPosition();
        for (int i = 0; i < 4 + grow * 2; i++) {
            BlockPos b = c.offset(Mth.nextInt(l.random, -reach, reach), Mth.nextInt(l.random, -1, 1), Mth.nextInt(l.random, -reach, reach));
            if (!l.isLoaded(b)) continue;
            BlockState s = l.getBlockState(b);
            if (!(s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock) || !s.isRandomlyTicking()) continue;
            s.randomTick(l, b, l.random);
            if (l.getBlockState(b) != s) {
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.25, 0.2, 0.25, 0);
                WispTree.used(p, r, "grow", 1);
            }
        }
    }

    /** The nearest chest it has not told of yet. */
    private static void seek(ServerPlayer p, PlayerRecord r, EmberWisp w, int rank) {
        Companions.rest(p, "stash");
        ServerLevel l = p.serverLevel();
        int reach = WispTree.stashRadius(rank);
        BlockPos c = p.blockPosition(), best = null;
        for (int x = c.getX() - reach >> 4; x <= c.getX() + reach >> 4; x++) for (int z = c.getZ() - reach >> 4; z <= c.getZ() + reach >> 4; z++) {
            LevelChunk chunk = l.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
                BlockPos b = e.getKey();
                if (!(e.getValue() instanceof RandomizableContainerBlockEntity) || b.distSqr(c) > reach * reach || best != null && b.distSqr(c) >= best.distSqr(c)) continue;
                if (w.mind.told.contains(b) || !LootChests.personal(l, b) && !LootChests.unrolled(e.getValue())) continue;
                best = b.immutable();
            }
        }
        if (best == null) return;
        Companions.told(w, best);
        w.pointAt = best;
        w.pointOre = true;
        w.pointTicks = 300;
        Net.to(p, new OrePointPacket(best, w.pointTicks));
        Companions.answer(p, w, "Огонёк почуял чей-то тайник.", true);
        WispTree.used(p, r, "stash", 1);
    }

    private WispGifts() {}
}
