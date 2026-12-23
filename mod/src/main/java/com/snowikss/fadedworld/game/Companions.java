package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.ShadowEcho;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispPacket;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

    private static final Map<UUID, EmberWisp> WISPS = new HashMap<>();
    private static final Map<UUID, ShadowEcho> ECHOES = new HashMap<>();
    private static final Map<UUID, ArrayDeque<double[]>> TRAILS = new HashMap<>();
    private static final Map<UUID, Integer> EXPLORE_TICKS = new HashMap<>();
    private static int seconds;

    public static void clear() {
        WISPS.clear();
        SENT.clear();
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

    /** Traits it has picked up from watching its Keeper, strongest first, as many as its level allows. */
    public static List<String> traits(PlayerRecord r) {
        List<String[]> all = new ArrayList<>();
        int need = Rays.has(r, "bl2") ? 5 : 10;
        if (r.wispMine >= need) all.add(new String[]{"mine", String.valueOf(r.wispMine)});
        if (r.wispFight >= 10) all.add(new String[]{"fight", String.valueOf(r.wispFight)});
        if (r.wispExplore >= 10) all.add(new String[]{"explore", String.valueOf(r.wispExplore)});
        all.sort((a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
        int lvl = wispLevel(r);
        int slots = lvl >= 5 ? 3 : lvl >= 4 ? 2 : lvl >= 2 ? 1 : (Rays.has(r, "bl2") ? 1 : 0);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(slots, all.size()); i++) out.add(all.get(i)[0]);
        return out;
    }

    public static boolean wispTrait(PlayerRecord r, String trait) {
        return r != null && r.hasWisp && WISPS.containsKey(r.id) && traits(r).contains(trait);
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
        p.serverLevel().addFreshEntity(w);
        WISPS.put(p.getUUID(), w);
        return w;
    }

    public static void tickWisp(EmberWisp w) {
        if (!(w.level() instanceof ServerLevel level)) return;
        ServerPlayer p = w.owner == null ? null : level.getServer().getPlayerList().getPlayer(w.owner);
        if (p == null || p.level() != level || WISPS.get(w.owner) != w) {
            w.discard();
            return;
        }
        PlayerRecord r = rec(p);
        if (w.lookCooldown > 0) w.lookCooldown--;
        if (w.abilityCooldown > 0) w.abilityCooldown--;
        int t = w.tickCount;
        Vec3 target;
        if (w.pointTicks > 0 && w.pointAt != null) {
            w.pointTicks--;
            target = Vec3.atCenterOf(w.pointAt).add(0, 0.6 + Math.sin(t * 0.3) * 0.15, 0);
            if (t % 4 == 0) level.sendParticles(ModParticles.LIGHT_MOTE.get(), w.getX(), w.getY(), w.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        } else if (w.lookTicks > 0 && lookedAt(p, w)) {
            // It notices being looked at: stops circling and hangs in front of its Keeper, flickering.
            target = w.position();
            if (t % 6 == 0) level.sendParticles(ParticleTypes.SMALL_FLAME, w.getX(), w.getY() + 0.2, w.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        } else {
            boolean crouch = p.isShiftKeyDown();
            double speed = w.loopTicks > 0 ? 0.22 : 0.05;
            double rad = w.loopTicks > 0 ? 0.7 : 1.1;
            double a = t * speed;
            double y = p.getEyeY() + (crouch ? -0.9 : 0.25) + Math.sin(t * 0.11) * 0.15;
            target = new Vec3(p.getX() + Math.cos(a) * rad, y, p.getZ() + Math.sin(a) * rad);
            if (w.loopTicks > 0) w.loopTicks--;
        }
        w.glideTo(target, 0.25);
        // It notices being looked at.
        if (lookedAt(p, w)) {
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

    private static boolean lookedAt(ServerPlayer p, EmberWisp w) {
        Vec3 to = w.position().add(0, 0.15, 0).subtract(p.getEyePosition());
        double dist = to.length();
        return dist < 10 && dist > 0.3 && p.getViewVector(1.0F).dot(to.normalize()) > 0.975;
    }

    private static final Map<UUID, String> SENT = new HashMap<>();

    /** Tells the player once about each new thing the light picked up, and keeps the Keeper's Book page fresh. */
    private static void wispNews(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        List<String> tr = r.hasWisp ? traits(r) : List.of();
        for (String t : tr) {
            if (("," + r.wispSeen + ",").contains("," + t + ",")) continue;
            r.wispSeen = r.wispSeen.isEmpty() ? t : r.wispSeen + "," + t;
            WorldState.get(p.server).setDirty();
            p.sendSystemMessage(Component.literal("Огонёк кое-чему научился, глядя на тебя: " + traitName(t) + ".").withStyle(ChatFormatting.GOLD));
            if (w != null) {
                w.loopTicks = 50;
                w.chirp(1.7F);
                p.serverLevel().sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + 0.2, w.getZ(), 20, 0.15, 0.15, 0.15, 0.06);
            }
        }
        int lvl = r.hasWisp ? wispLevel(r) : 0;
        int progress = 0;
        if (lvl > 0 && lvl < WISP_XP.length) {
            double lo = WISP_XP[lvl - 1], hi = WISP_XP[lvl];
            progress = (int) Mth.clamp((r.wispXp - lo) / (hi - lo) * 100, 0, 99);
        }
        String key = lvl + "|" + progress + "|" + tr;
        if (key.equals(SENT.get(p.getUUID()))) return;
        SENT.put(p.getUUID(), key);
        Net.to(p, new WispPacket(lvl, lvl >= WISP_XP.length ? 100 : progress, tr));
    }

    public static String traitName(String t) {
        return switch (t) {
            case "mine" -> "ищет руду рядом с тобой";
            case "fight" -> "бросается на теней";
            case "explore" -> "бережёт снаряжение за Стеной";
            default -> t;
        };
    }

    /** Right click on the light. It always answers: eats embers (and, poorly, coal), refuses everything else. */
    public static boolean feedWisp(ServerPlayer p, EmberWisp w, ItemStack s) {
        ServerLevel l = p.serverLevel();
        if (!p.getUUID().equals(w.owner)) {
            w.chirp(0.7F);
            p.displayClientMessage(Component.literal("Огонёк смотрит на тебя и прячется за своего Хранителя.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        PlayerRecord r = rec(p);
        if (s.is(ModItems.SMOLDERING_EMBER.get())) {
            s.shrink(1);
            giveXp(p, r, 1.5, w);
            w.loopTicks = 30;
            w.chirp(1.6F);
            l.sendParticles(ParticleTypes.FLAME, w.getX(), w.getY() + 0.2, w.getZ(), 10, 0.12, 0.12, 0.12, 0.03);
            p.displayClientMessage(Component.literal("Огонёк жадно съел уголёк и разгорелся.").withStyle(ChatFormatting.GOLD), true);
            return true;
        }
        if (s.is(net.minecraft.world.item.Items.COAL) || s.is(net.minecraft.world.item.Items.CHARCOAL)) {
            s.shrink(1);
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
            p.displayClientMessage(Component.literal("Огонёк отворачивается. Слишком ярко.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        if (s.isEmpty()) {
            w.loopTicks = 20;
            w.chirp(1.0F + wispLevel(r) * 0.1F);
            l.sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + 0.2, w.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
            return true;
        }
        // Anything else: a puff of smoke and a clear no.
        w.chirp(0.55F);
        l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.2, w.getZ(), 8, 0.08, 0.08, 0.08, 0.02);
        p.displayClientMessage(Component.literal("Огонёк фыркает дымом: это он не ест.").withStyle(ChatFormatting.GRAY), true);
        return true;
    }

    private static void wispAbilities(ServerPlayer p, PlayerRecord r, EmberWisp w) {
        List<String> tr = traits(r);
        int cdMul = Rays.has(r, "b5") ? 1 : 2;
        if (tr.contains("mine") && w.abilityCooldown == 0 && w.pointTicks == 0) {
            BlockPos ore = findOre(p, Rays.has(r, "bl2"));
            if (ore != null) {
                w.pointAt = ore;
                w.pointTicks = 120;
                w.abilityCooldown = 20 * 20 * cdMul;
                w.chirp(1.8F);
            }
        }
        if (Rays.has(r, "kb2") && p.getHealth() < p.getMaxHealth() * 0.5F && seconds % 10 == 0) {
            p.heal(1.0F);
            p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getEyeY() + 0.4, p.getZ(), 1, 0.1, 0.1, 0.1, 0);
        }
    }

    private static BlockPos findOre(ServerPlayer p, boolean light) {
        BlockPos c = p.blockPosition();
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-7, -5, -7), c.offset(7, 5, 7))) {
            BlockState s = p.level().getBlockState(q);
            boolean ore = s.is(Tags.Blocks.ORES) || s.is(ModBlocks.DARK_ORE.get()) || (light && s.is(ModBlocks.LIGHT_ORE.get()));
            if (!ore) continue;
            double d = q.distSqr(c);
            if (d < bd) {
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
            for (int i = 0; i < 3 && trail.size() > ECHO_DELAY; i++) q = trail.pollFirst();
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
            if (victim.isAlive() && victim.distanceToSqr(e) < 5 * 5) victim.hurt(e.damageSources().mobAttack(e), dmg);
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
        if (w != null && traits(r).contains("fight") && w.abilityCooldown == 0) {
            w.abilityCooldown = 20 * (Rays.has(r, "b5") ? 8 : 15);
            w.setPos(attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.6, attacker.getZ());
            attacker.hurt(p.damageSources().indirectMagic(w, p), 2 + wispLevel(r));
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            p.serverLevel().sendParticles(ParticleTypes.FLAME, attacker.getX(), attacker.getY() + 1, attacker.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
            w.chirp(0.7F);
        }
        return mult;
    }

    public static void onShadowKill(ServerPlayer p, boolean blade) {
        PlayerRecord r = rec(p);
        r.wispFight++;
        if (blade) r.bladeKills++;
        WorldState.get(p.server).setDirty();
    }

    public static void onBreak(ServerPlayer p, BlockState s) {
        if (s.is(Tags.Blocks.ORES) || s.is(ModBlocks.DARK_ORE.get()) || s.is(ModBlocks.LIGHT_ORE.get())) {
            PlayerRecord r = rec(p);
            r.wispMine++;
            WorldState.get(p.server).setDirty();
        }
    }

    public static void onLogout(ServerPlayer p) {
        SENT.remove(p.getUUID());
        EmberWisp w = WISPS.remove(p.getUUID());
        if (w != null) w.discard();
        ShadowEcho e = ECHOES.remove(p.getUUID());
        if (e != null) e.discard();
        TRAILS.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ every second

    public static void everySecond(MinecraftServer server, WorldState state) {
        seconds++;
        if (state.corePos == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            PlayerRecord r = state.player(p.getUUID());
            boolean beyond = Border.distToCenter(state, p.position()) > state.radius;

            // The light.
            if (r.hasWisp) {
                EmberWisp w = WISPS.get(p.getUUID());
                if (w == null || w.isRemoved() || w.level() != p.level()) w = spawnWisp(p, r, p.getEyePosition().add(0, 0.5, 0));
                if (w != null) {
                    w.setWispLevel(wispLevel(r));
                    if (beyond) {
                        int t = EXPLORE_TICKS.merge(p.getUUID(), 1, Integer::sum);
                        if (t % 10 == 0) r.wispExplore++;
                    }
                    wispAbilities(p, r, w);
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
                    if (pp != null && !ECHOES.containsKey(r.id)) spawnEcho(pp);
                });
                continue;
            }
            if (r.hasEcho) {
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
