package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.ExtinctEntity;
import com.snowikss.fadedworld.network.FadePacket;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. The end of the Epoch. When everything on the Path is done a door opens beside the Core; behind it, in a place of its own,
 * waits the one who went out before. It can be tried as often as one likes: nothing is lost there, and its wounds stay.
 */
public final class Finale {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("finale"));
    /** The free block in the middle of the floor. */
    public static final BlockPos CENTER = new BlockPos(0, 100, 0);
    private static final int HALF = 21, TALL = 16, BOWLS = 6, WARM = 40, FLAGS = 2 | 16;
    private static final double BOWL_AT = 15.5, RUIN_AT = 9.5;
    private static final String STATE = "finale";

    private static BlockPos door;
    private static ExtinctEntity foe;
    private static final int[] WARMED = new int[BOWLS];
    private static final Map<UUID, Integer> CROUCH = new HashMap<>();
    private static final Set<UUID> MOVING = new HashSet<>();
    private static int calm;

    public static boolean isHere(Level level) {
        return level.dimension() == DIMENSION;
    }

    static void clear() {
        door = null;
        foe = null;
        CROUCH.clear();
        MOVING.clear();
        java.util.Arrays.fill(WARMED, 0);
        calm = 0;
    }

    private static CompoundTag data(WorldState s) {
        CompoundTag t = s.beasts.getCompound(STATE);
        s.beasts.put(STATE, t);
        return t;
    }

    static boolean done(WorldState s) {
        return s.beasts.getCompound(STATE).getBoolean("done");
    }

    /** The door stands open: everything else is done and it has not been won yet. */
    static boolean open(WorldState s) {
        return Config.FINALE.get() && s.corePos != null && !done(s) && (Path.ready(s) || s.beasts.getCompound(STATE).getBoolean("forced"));
    }

    static BlockPos door(MinecraftServer server, WorldState s) {
        if (!open(s)) return null;
        if (door == null) door = Memory.doorSpot(server.overworld(), s);
        return door;
    }

    private static ServerLevel level(MinecraftServer server) {
        return server.getLevel(DIMENSION);
    }

    private static BlockPos start() {
        return CENTER.offset(0, 0, 18);
    }

    // ------------------------------------------------------------------ time

    static void everySecond(MinecraftServer server, WorldState s) {
        CompoundTag t = s.beasts.getCompound(STATE);
        if (!open(s) || t.getBoolean("told")) {
            calm = 0;
            return;
        }
        // the last deed has its own words first
        if (NightEvents.isActive() || server.getPlayerList().getPlayers().isEmpty() || ++calm < 20) return;
        data(s).putBoolean("told", true);
        s.setDirty();
        CoreManager.sayAll(server, "finale.open", Map.of());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal("Рядом с Ядром открылась дверь. Встань в неё и присядь, чтобы войти. Там ничего нельзя потерять, и вернуться можно в любой миг.").withStyle(ChatFormatting.GOLD));
        }
    }

    static void tick(MinecraftServer server) {
        ServerLevel here = level(server);
        if (here == null) return;
        WorldState s = WorldState.get(server);
        int t = server.getTickCount();
        if (s.corePos != null) doorway(server, s, t);
        if (here.players().isEmpty()) {
            if (foe != null) foe.discard();         // it is not saved with the world
            foe = null;
            return;
        }
        for (ServerPlayer p : new ArrayList<>(here.players())) {
            if (MOVING.contains(p.getUUID()) || p.isSpectator()) continue;
            if (p.getY() < CENTER.getY() - 14) {
                p.fallDistance = 0;
                arrive(p, here);
                continue;
            }
            if (t % 6 == 0) pillar(here, Vec3.atBottomCenterOf(start().south(2)), ModParticles.LIGHT_MOTE.get());
            if (p.distanceToSqr(Vec3.atBottomCenterOf(start().south(2))) < 1.6 * 1.6 && held(p, "Присядь, чтобы вернуться к Ядру")) step(p, () -> home(p));
        }
        if (done(s)) return;
        if (foe == null || foe.isRemoved()) {
            if (here.isPositionEntityTicking(CENTER)) summon(here, s);
            return;
        }
        if (!foe.fading()) {
            if (t % 20 == 0) {
                data(s).putFloat("wound", foe.getHealth() / foe.getMaxHealth());
                s.setDirty();
            }
            bowls(here, t);
        }
    }

    private static void doorway(MinecraftServer server, WorldState s, int t) {
        if (!open(s)) {
            door = null;
            return;
        }
        if (!s.beasts.getCompound(STATE).getBoolean("told")) return;
        ServerLevel level = server.overworld();
        Vec3 c = Vec3.atBottomCenterOf(door(server, s));
        if (t % 3 == 0) for (int i = 0; i < 4; i++) {
            double a = -t * 0.07 + i * Math.PI / 2, y = c.y + (t % 50) / 50.0 * 3;
            spark(level, i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD, c.x + Math.cos(a) * 1.1, y, c.z + Math.sin(a) * 1.1, 1, 0);
            spark(level, ParticleTypes.SMOKE, c.x, c.y + 0.4 + i * 0.7, c.z, 1, 0.25);
        }
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || MOVING.contains(p.getUUID()) || Rescue.isFallen(p.getUUID()) || p.distanceToSqr(c) > 1.7 * 1.7) continue;
            if (held(p, "Присядь, чтобы войти")) step(p, () -> enter(p));
        }
    }

    private static boolean held(ServerPlayer p, String hint) {
        if (!p.isCrouching()) {
            CROUCH.remove(p.getUUID());
            if (p.tickCount % 20 == 0) p.displayClientMessage(Component.literal(hint).withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        return CROUCH.merge(p.getUUID(), 1, Integer::sum) >= 25;
    }

    /** The screen goes dark, then the step is made. */
    private static void step(ServerPlayer p, Runnable to) {
        if (!MOVING.add(p.getUUID())) return;
        MinecraftServer server = p.server;
        UUID id = p.getUUID();
        Net.to(p, new FadePacket(1.0F, 12));
        Scheduler.later(14, () -> {
            MOVING.remove(id);
            CROUCH.remove(id);
            ServerPlayer now = server.getPlayerList().getPlayer(id);
            if (now != p) return;
            if (p.isAlive()) to.run();
            Net.to(p, new FadePacket(0.0F, 25));
        });
    }

    static void enter(ServerPlayer p) {
        ServerLevel here = level(p.server);
        if (here == null) return;
        build(here, false);
        arrive(p, here);
    }

    private static void arrive(ServerPlayer p, ServerLevel here) {
        BlockPos at = start();
        p.fallDistance = 0;
        p.teleportTo(here, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, -4);
    }

    static void home(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        ServerLevel level = p.server.overworld();
        BlockPos c = s.corePos != null ? s.corePos : level.getSharedSpawnPos();
        BlockPos at = s.corePos == null ? c : door != null ? door : Memory.doorSpot(level, s);
        float yaw = (float) Math.toDegrees(Math.atan2(c.getZ() - at.getZ(), c.getX() - at.getX())) - 90;
        p.fallDistance = 0;
        p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
    }

    // ------------------------------------------------------------------ the fight

    private static void summon(ServerLevel here, WorldState s) {
        ExtinctEntity e = ModEntities.EXTINCT.get().create(here);
        if (e == null) return;
        e.settle(CENTER, HALF, HALF, TALL);
        e.moveTo(CENTER.getX() + 0.5, CENTER.getY(), CENTER.getZ() + 0.5, 0, 0);
        e.setYBodyRot(0);
        e.setYHeadRot(0);
        float left = data(s).contains("wound") ? data(s).getFloat("wound") : 1;
        // it stands up again at the end of the quarter it was left in
        e.setHealth(e.getMaxHealth() * Math.max(0.25F, (float) Math.ceil(left * 4 - 0.01) / 4));
        here.addFreshEntity(e);
        foe = e;
        for (int i = 0; i < BOWLS; i++) bowl(here, i, false);
    }

    private static BlockPos bowlAt(int i) {
        double a = (i + 0.5) * Math.PI * 2 / BOWLS;
        return CENTER.offset((int) Math.round(Math.cos(a) * BOWL_AT), 0, (int) Math.round(Math.sin(a) * BOWL_AT));
    }

    private static boolean lit(ServerLevel here, int i) {
        BlockState b = here.getBlockState(bowlAt(i));
        return b.is(ModBlocks.LURE_BOWL.get()) && b.getValue(LureBowlBlock.LIT);
    }

    private static void bowl(ServerLevel here, int i, boolean lit) {
        WARMED[i] = 0;
        here.setBlock(bowlAt(i), ModBlocks.LURE_BOWL.get().defaultBlockState().setValue(LureBowlBlock.LIT, lit), 3);
    }

    /** Only those who still stand count, so a fallen partner makes it no harder. */
    private static int needed(ServerLevel here) {
        int n = 0;
        for (ServerPlayer p : here.players()) if (!p.isSpectator() && !Rescue.isFallen(p.getUUID())) n++;
        return Crowd.finaleBowls(Crowd.of(n));
    }

    /** Whoever stands beside a cold bowl warms it. When enough of them burn, their light throws it down and they go out. */
    private static void bowls(ServerLevel here, int t) {
        if (!foe.fighting() || foe.isOpen()) return;
        int burning = 0, need = needed(here);
        for (int i = 0; i < BOWLS; i++) {
            if (lit(here, i)) {
                burning++;
                continue;
            }
            Vec3 c = Vec3.atBottomCenterOf(bowlAt(i));
            ServerPlayer by = null;
            for (ServerPlayer p : here.players()) if (!p.isSpectator() && !Rescue.isFallen(p.getUUID()) && p.distanceToSqr(c) < 2.6 * 2.6) by = p;
            if (by == null) {
                if (WARMED[i] > 0 && t % 2 == 0) WARMED[i]--;
                if (t % 30 == i * 5) spark(here, ParticleTypes.SMOKE, c.x, c.y + 0.8, c.z, 3, 0.15);
                continue;
            }
            WARMED[i]++;
            if (t % 3 == 0) spark(here, ParticleTypes.FLAME, c.x, c.y + 0.7, c.z, 1 + WARMED[i] / 12, 0.2);
            if (WARMED[i] < WARM) continue;
            bowl(here, i, true);
            burning++;
            here.playSound(null, bowlAt(i), ModSounds.GUIDE_LAMP.get(), SoundSource.BLOCKS, 2, 0.8F);
            Ambience.fx(here, FxPacket.Kind.LIGHT_RING, bowlAt(i), 4, 48);
            if (burning < need) for (ServerPlayer p : here.players()) p.displayClientMessage(LightFolk.quiet("Горит чаш: " + burning + " из " + need), true);
        }
        if (burning >= need) flare(here);
    }

    private static void flare(ServerLevel here) {
        if (!foe.dazzle(here)) return;
        Vec3 to = foe.sun();
        for (int i = 0; i < BOWLS; i++) {
            if (!lit(here, i)) continue;
            Vec3 from = Vec3.atCenterOf(bowlAt(i)).add(0, 0.5, 0);
            for (int k = 0; k <= 24; k++) {
                Vec3 q = from.lerp(to, k / 24.0);
                spark(here, ParticleTypes.END_ROD, q.x, q.y, q.z, 2, 0.06);
            }
            bowl(here, i, false);
        }
        for (ServerPlayer p : here.players()) p.displayClientMessage(Component.literal("Свет бьёт в него. Сейчас!").withStyle(ChatFormatting.GOLD), true);
    }

    /** It is over. Called once, from the body. */
    public static void won(ServerLevel level, ExtinctEntity e, Set<UUID> fighters) {
        if (!isHere(level) || e != foe) return;      // called by hand somewhere else
        MinecraftServer server = level.getServer();
        WorldState s = WorldState.get(server);
        boolean forced = !Path.ready(s);
        CompoundTag t = data(s);
        t.putBoolean("done", true);
        t.remove("wound");
        s.addJournal("За дверью у Ядра стало тихо.");
        s.setDirty();
        Set<UUID> all = new HashSet<>(fighters);
        level.players().forEach(p -> all.add(p.getUUID()));
        for (UUID id : all) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            if (Rescue.isFallen(id)) Rescue.release(p);
            LightFolk.gift(p, "extinct", p.level() == level && p.distanceToSqr(e) < 40 * 40 ? e.position().add(0, 1.4, 0) : p.position().add(0, 0.5, 0));
            LightFolk.ray(p, "тот, кто погас");
            LightFolk.ray(p, "тот, кто погас");
        }
        for (int i = 0; i < BOWLS; i++) bowl(level, i, true);
        CoreManager.sayAll(server, "finale.won", Map.of());
        for (ServerPlayer p : level.players()) p.sendSystemMessage(Component.literal("Столб света у края ведёт домой.").withStyle(ChatFormatting.GOLD));
        Scheduler.later(200, () -> {
            if (!forced) Path.milestone(server, s);
            else CoreManager.sayAll(server, "chapter.done", Map.of());
            Ambience.fx(server.overworld(), FxPacket.Kind.LIGHT_WAVE, s.corePos, (float) s.radius, 256);
        });
        // whoever does not find the way is led home
        Scheduler.later(20 * 90, () -> List.copyOf(level.players()).forEach(p -> step(p, () -> home(p))));
    }

    /** @return true if this was no death: nobody dies there, the last one to fall wakes up at the Core and so do the others. */
    static boolean onDeath(ServerPlayer p) {
        if (!isHere(p.level())) return false;
        for (ServerPlayer o : p.serverLevel().players()) if (o != p && !o.isSpectator() && o.isAlive() && !Rescue.isFallen(o.getUUID())) return false;
        for (ServerPlayer o : List.copyOf(p.serverLevel().players())) {
            if (o.isSpectator()) continue;
            if (Rescue.isFallen(o.getUUID())) Rescue.release(o);
            o.setHealth(o.getMaxHealth());
            o.removeAllEffects();
            o.clearFire();
            // not in the middle of the blow
            Scheduler.later(1, () -> {
                if (!isHere(o.level())) return;
                home(o);
                Net.to(o, new FadePacket(1.0F, 0));
                Net.to(o, new FadePacket(0.0F, 40));
            });
        }
        CoreManager.sayAll(p.server, "finale.back", Map.of());
        return true;
    }

    // ------------------------------------------------------------------ the place

    /** A round floor of ash and slag, broken columns to hide behind, cold bowls, and the husk of a circle like ours. */
    static void build(ServerLevel level, boolean anew) {
        if (!anew && !level.getBlockState(CENTER.below()).isAir()) return;
        Random r = new Random(77);
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            double a = Math.atan2(dz, dx), d = Math.hypot(dx, dz), edge = 20.4 + Math.sin(a * 5) * 0.5 + Math.sin(a * 11 + 1) * 0.5;
            if (d > edge) continue;
            int deep = 2 + (int) ((1 - d / edge) * 13 + r.nextDouble() * 2.5);
            for (int y = 1; y <= deep; y++) {
                boolean ring = Math.abs(d - 6) < 0.6 || Math.abs(d - 13) < 0.5;
                Block b = y > 1 ? r.nextInt(4) == 0 ? Blocks.BASALT : Blocks.BLACKSTONE
                        : d < 2.2 ? Blocks.CHISELED_POLISHED_BLACKSTONE
                        : ring ? r.nextInt(7) == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS
                        : r.nextInt(5) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : r.nextInt(3) == 0 ? ModBlocks.ASH_SOIL.get() : ModBlocks.SHADED_STONE.get();
                level.setBlock(CENTER.offset(dx, -y, dz), b.defaultBlockState(), FLAGS);
            }
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            BlockPos at = CENTER.offset((int) Math.round(Math.cos(a) * RUIN_AT), 0, (int) Math.round(Math.sin(a) * RUIN_AT));
            int h = new int[]{7, 4, 9, 5, 8, 4}[i];
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                int top = h - r.nextInt(3);
                for (int y = 0; y < top; y++) level.setBlock(at.offset(x, y, z), (y == 0 || y == h - 3 ? Blocks.CHISELED_POLISHED_BLACKSTONE : r.nextInt(4) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState(), FLAGS);
            }
        }
        // pieces of the same floor hang around, too far to reach
        for (int i = 0; i < 16; i++) {
            double a = i * 2.4, d = 30 + r.nextInt(22);
            BlockPos at = CENTER.offset((int) (Math.cos(a) * d), r.nextInt(26) - 9, (int) (Math.sin(a) * d));
            int s = 1 + r.nextInt(4);
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-s, -s, -s), at.offset(s, 0, s))) {
                double k = Math.hypot(Math.hypot(q.getX() - at.getX(), q.getZ() - at.getZ()), (q.getY() - at.getY()) * 1.2);
                if (k <= s + 0.3) level.setBlock(q, (r.nextInt(9) == 0 ? Blocks.MAGMA_BLOCK : r.nextInt(3) == 0 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState(), FLAGS);
            }
        }
        for (int i = 0; i < BOWLS; i++) bowl(level, i, false);
        // a little cold light, so that the floor can be seen
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            BlockPos q = CENTER.offset((int) Math.round(Math.cos(a) * 18.5), 0, (int) Math.round(Math.sin(a) * 18.5));
            if (q.distManhattan(start()) < 4) continue;
            level.setBlock(q, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), FLAGS);
            level.setBlock(q.above(), Blocks.SOUL_LANTERN.defaultBlockState(), FLAGS);
        }
    }

    private static void pillar(ServerLevel level, Vec3 c, ParticleOptions what) {
        for (int y = 0; y < 6; y++) spark(level, what, c.x, c.y + y * 0.7, c.z, 1, 0.14);
    }

    private static void spark(ServerLevel level, ParticleOptions what, double x, double y, double z, int n, double spread) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(x, y, z) < 96 * 96) level.sendParticles(p, what, true, x, y, z, n, spread, spread, spread, 0.003);
    }

    // ------------------------------------------------------------------ admin and tests

    /** "open" opens the door in any world, "enter" goes in at once, "reset" forgets that it was won. */
    public static String admin(ServerPlayer p, String what) {
        WorldState s = WorldState.get(p.server);
        CompoundTag t = data(s);
        switch (what) {
            case "open" -> {
                t.remove("done");
                t.putBoolean("forced", true);
                t.putBoolean("told", true);
            }
            case "enter" -> {
                t.remove("done");
                t.putBoolean("forced", true);
                t.putBoolean("told", true);
                enter(p);
            }
            case "home" -> home(p);
            case "reset" -> {
                s.beasts.remove(STATE);
                door = null;
            }
            default -> {
                return "open | enter | home | reset";
            }
        }
        s.setDirty();
        return "Finale: " + what;
    }

    public static ExtinctEntity foe() {
        return foe;
    }

    public static BlockPos bowlSpot(int i) {
        return bowlAt(i);
    }

    /** Server test without players: the place stands, the words and the gifts exist, the door opens only after everything else. */
    public static String selfTest(MinecraftServer server) {
        ServerLevel level = level(server);
        if (level == null) return "Finale: no dimension";
        WorldState s = WorldState.get(server);
        build(level, true);
        int bowls = 0;
        for (int i = 0; i < BOWLS; i++) if (level.getBlockState(bowlAt(i)).is(ModBlocks.LURE_BOWL.get()) && level.getBlockState(bowlAt(i).above()).isAir()) bowls++;
        BlockPos in = start();
        boolean safe = !level.getBlockState(in.below()).isAir() && level.getBlockState(in).isAir() && level.getBlockState(in.south(2)).isAir() && !level.getBlockState(in.south(2).below()).isAir();
        boolean lines = Lines.INSTANCE.has("finale.open") && Lines.INSTANCE.has("finale.back") && Lines.INSTANCE.has("finale.won");
        boolean gifts = server.getLootData().getLootTable(FadedWorld.id("gifts/extinct")) != net.minecraft.world.level.storage.loot.LootTable.EMPTY;
        CompoundTag kept = s.beasts;
        s.beasts = new CompoundTag();
        var phase = s.phase;
        var citadels = s.citadels;
        s.citadels = new CompoundTag();
        s.phase = com.snowikss.fadedworld.data.Phase.CHAPTER_DONE;
        boolean shut = !open(s) && !Path.complete(s);
        data(s).putBoolean("forced", true);
        boolean opens = open(s);
        data(s).putBoolean("done", true);
        boolean after = !open(s);
        s.phase = phase;
        s.citadels = citadels;
        s.beasts = kept;
        return "Finale: bowls " + bowls + ", way " + safe + ", lines " + lines + ", gifts " + gifts + ", door " + shut + " " + opens + " " + after;
    }

    private Finale() {}
}
