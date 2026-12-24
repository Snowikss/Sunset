package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Darkness has its own level that grows all the time the server runs (being online often pays off), and every ignition makes it answer a bit
 * stronger. Stage 1 "Spots": at night single Darkness blocks appear near the edge of the light.
 * Stage 2 "Roots": Darkness creeps into lit places nobody has visited for a while.
 * Stage 3 "Rot" is where tier-1 Light beacons stop holding it back.
 */
public final class DarknessGrowth {
    private static final Random RANDOM = new Random();
    /** Seconds of online time per stage (first guess). */
    public static final long SECONDS_PER_STAGE = 90 * 60;
    public static final int MAX_STAGE = 5;

    private record Revert(BlockPos pos, BlockState dark, BlockState clean, long due) {}
    private static final List<Revert> REVERTS = new ArrayList<>();
    private static long seconds;
    private static int lastAnnouncedStage = -1;

    public static int stage(WorldState state) {
        return (int) Math.min(MAX_STAGE, 1 + state.darkSeconds / SECONDS_PER_STAGE);
    }

    public static void onIgnition(WorldState state) {
        state.darkSeconds += 20 * 60;
        state.setDirty();
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        seconds++;
        ServerLevel level = server.overworld();
        int before = stage(state);
        long add = 1;
        for (ServerPlayer p : level.players()) if (LightItems.holdingDarkLantern(p)) add++;
        state.darkSeconds += add;
        int st = stage(state);
        if (st > before && lastAnnouncedStage != st && !level.players().isEmpty()) {
            lastAnnouncedStage = st;
            List<ServerPlayer> ps = level.players();
            ServerPlayer t = ps.get(RANDOM.nextInt(ps.size()));
            Voices.say(server, Lines.INSTANCE.pick("darkness.stage" + Math.min(st, 3)), List.of(t), Map.of("name", t.getGameProfile().getName()));
        }

        processReverts(level, state);

        int interval = Math.max(15, 70 - st * 10);
        if (seconds % interval != 0) return;
        int attempts = 1 + st;
        for (int i = 0; i < attempts; i++) {
            growOnce(level, state, st);
        }
    }

    private static void growOnce(ServerLevel level, WorldState state, int st) {
        BlockPos c = state.corePos;
        double r = state.radius;
        double safe = CoreManager.safeRadius(state, r);
        boolean nobody = level.players().isEmpty();
        double dist;
        if (nobody) {
            // Offline Darkness only creeps up to the safe zone, never inside it.
            dist = safe + RANDOM.nextDouble() * Math.max(1, r + 8 - safe);
        } else if (st >= 2 && RANDOM.nextDouble() < 0.5) {
            dist = safe + RANDOM.nextDouble() * Math.max(1, r - safe);
        } else {
            if (!level.isNight()) return;
            dist = Math.max(safe, r - RANDOM.nextDouble() * 6);
        }
        double a = RANDOM.nextDouble() * Math.PI * 2;
        int x = (int) Math.floor(c.getX() + 0.5 + Math.cos(a) * dist);
        int z = (int) Math.floor(c.getZ() + 0.5 + Math.sin(a) * dist);
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) return;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, p.getY(), z) < 16 * 16) return; // it grows where nobody looks
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos pos = new BlockPos(x, y, z);
        if (isWarded(level, pos, st)) return;
        BlockState now = level.getBlockState(pos);
        Block dark = darkFor(now);
        if (dark == null) return;
        level.setBlock(pos, dark.defaultBlockState(), 3);
        level.sendParticles(ModParticles.DARK_WISP.get(), x + 0.5, y + 1.1, z + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
        level.playSound(null, pos, ModSounds.DARK_SPREAD.get(), SoundSource.BLOCKS, 0.8F, 0.9F);
    }

    /** Light blocks always ward 4 blocks around them; placed Light beacons ward their radius while Darkness is not stronger than them. */
    public static boolean isWarded(ServerLevel level, BlockPos pos, int darkStage) {
        int r = LightBeaconBlock.MAX_RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -3, -r), pos.offset(r, 3, r))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.LIGHT_BLOCK.get()) && p.distManhattan(pos) <= 6) return true;
            if (s.is(ModBlocks.LIGHT_BEACON.get())) {
                int tier = s.getValue(LightBeaconBlock.TIER);
                if (darkStage <= tier + 1 && p.distSqr(pos) <= LightBeaconBlock.radiusFor(tier) * LightBeaconBlock.radiusFor(tier)) return true;
            }
        }
        return false;
    }

    public static Block darkFor(BlockState s) {
        s = Blight.healed(s);
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM)) return ModBlocks.GLOOM_GRASS.get();
        if (s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT)) return ModBlocks.ASH_SOIL.get();
        if (s.is(Blocks.STONE) || s.is(Blocks.ANDESITE) || s.is(Blocks.DIORITE) || s.is(Blocks.GRANITE)
                || s.is(Blocks.DEEPSLATE) || s.is(Blocks.TUFF) || s.is(Blocks.COBBLESTONE)) return ModBlocks.SHADED_STONE.get();
        return null;
    }

    /** Light lantern in hand burns Darkness away only for a while; inside the safe zone it does not return. */
    public static void burnTemporarily(ServerLevel level, BlockPos pos, BlockState dark, BlockState clean, int seconds) {
        level.setBlock(pos, clean, 3);
        REVERTS.add(new Revert(pos.immutable(), dark, clean, DarknessGrowth.seconds + seconds));
    }

    private static void processReverts(ServerLevel level, WorldState state) {
        for (Iterator<Revert> it = REVERTS.iterator(); it.hasNext(); ) {
            Revert r = it.next();
            if (r.due > seconds) continue;
            it.remove();
            if (!level.isLoaded(r.pos)) continue;
            if (level.getBlockState(r.pos) != r.clean) continue;
            if (isWarded(level, r.pos, 0)) continue;
            // Darkness has no way into the safe zone, so what was burned there is gone for good.
            if (state.corePos != null && Border.distToCenter(state, Vec3.atCenterOf(r.pos)) < CoreManager.safeRadius(state, state.radius)) continue;
            level.setBlock(r.pos, r.dark, 3);
            level.sendParticles(ModParticles.DARK_WISP.get(), r.pos.getX() + 0.5, r.pos.getY() + 1.1, r.pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.01);
        }
    }

    /** A permanent cleanse also cancels pending returns at that spot. */
    public static void forgetRevert(BlockPos pos) {
        REVERTS.removeIf(r -> r.pos.equals(pos));
    }

    static void forgetReverts(BlockPos center, int radius) {
        REVERTS.removeIf(r -> r.pos.distToCenterSqr(center.getX() + 0.5, r.pos.getY() + 0.5, center.getZ() + 0.5) <= radius * radius && Math.abs(r.pos.getY() - center.getY()) <= 8);
    }

    public static void clear() {
        REVERTS.clear();
    }

    private DarknessGrowth() {}
}
