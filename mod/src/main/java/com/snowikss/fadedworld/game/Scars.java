package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Dark ground that something laid down and left behind: the place beyond the Wall when it steps back, the foot of a Root's heart.
 * Once the light has grown over such a spot it is ordinary ground again. Every chunk is looked at once, when the light covers it whole,
 * so worlds where these spots were already left get rid of them too.
 * Darkness that came with the land goes several blocks deep, a laid floor is one block thin: that is how they are told apart.
 */
public final class Scars {
    private static final int NEAR = 5, ENOUGH = 12, CHUNKS = 3, DEEP = 8;

    public static final class Data extends SavedData {
        final LongOpenHashSet seen = new LongOpenHashSet();

        static Data load(CompoundTag t) {
            Data d = new Data();
            for (long l : t.getLongArray("chunks")) d.seen.add(l);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putLongArray("chunks", seen.toLongArray());
            return t;
        }
    }

    public static void everySecond(MinecraftServer server, WorldState s) {
        if (s.corePos == null || s.radius < 16) return;
        ServerLevel level = server.overworld();
        Data d = level.getDataStorage().computeIfAbsent(Data::load, Data::new, "fadedworld_scars");
        int cx = s.corePos.getX(), cz = s.corePos.getZ(), r = (int) s.radius, budget = CHUNKS;
        List<int[]> keep = null;
        for (int x = cx - r >> 4; x <= cx + r >> 4; x++) for (int z = cz - r >> 4; z <= cz + r >> 4; z++) {
            long l = ChunkPos.asLong(x, z);
            if (d.seen.contains(l) || !covered(x, z, cx, cz, r) || !loaded(level, x, z)) continue;
            if (keep == null) keep = keep(level, s);
            int healed = sweep(level, new ChunkPos(x, z), keep);
            if (healed > 0) FadedWorld.LOGGER.info("Old dark ground under the light at chunk {} {}: {} blocks healed", x, z, healed);
            d.seen.add(l);
            d.setDirty();
            if (--budget == 0) return;
        }
    }

    private static boolean covered(int x, int z, int cx, int cz, double r) {
        double fx = Math.max(Math.abs((x << 4) - cx), Math.abs((x << 4) + 15 - cx)), fz = Math.max(Math.abs((z << 4) - cz), Math.abs((z << 4) + 15 - cz));
        return fx * fx + fz * fz <= r * r;
    }

    private static boolean loaded(ServerLevel level, int x, int z) {
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (level.getChunkSource().getChunkNow(x + i, z + k) == null) return false;
        return true;
    }

    /** Places whose dark floors belong there: x, z, radius. */
    private static List<int[]> keep(ServerLevel level, WorldState s) {
        List<int[]> out = new ArrayList<>(Holds.circles(level));
        for (int i = 0; i < Citadels.count(); i++) {
            BlockPos p = Citadels.position(level, s, i);
            out.add(new int[]{p.getX(), p.getZ(), 20});
        }
        if (s.keySite != null) out.add(new int[]{s.keySite.getX(), s.keySite.getZ(), 7});
        BlockPos quiet = Quiet.center(s);
        if (quiet != null) out.add(new int[]{quiet.getX(), quiet.getZ(), Quiet.RADIUS + 2});
        return out;
    }

    /** Finds laid dark floors that reach into this chunk and heals them. Returns the number of blocks healed. */
    static int sweep(ServerLevel level, ChunkPos c, List<int[]> keep) {
        int side = 16 + 2 * NEAR, x0 = c.getMinBlockX() - NEAR, z0 = c.getMinBlockZ() - NEAR, healed = 0;
        for (int turn = 0; turn < 3; turn++) {
            int[] at = new int[side * side];
            for (int i = 0; i < at.length; i++) at[i] = thin(level, x0 + i % side, z0 + i / side, keep);
            int most = 0;
            BlockPos best = null;
            for (int z = NEAR; z < NEAR + 16; z++) for (int x = NEAR; x < NEAR + 16; x++) {
                int y = at[z * side + x], n = 0;
                if (y == Integer.MIN_VALUE) continue;
                for (int dz = -NEAR; dz <= NEAR; dz++) for (int dx = -NEAR; dx <= NEAR; dx++) {
                    int o = at[(z + dz) * side + x + dx];
                    if (dx * dx + dz * dz <= NEAR * NEAR && o != Integer.MIN_VALUE && Math.abs(o - y) <= 1) n++;
                }
                if (n > most) {
                    most = n;
                    best = new BlockPos(x0 + x, y + 1, z0 + z);
                }
            }
            if (most < ENOUGH) return healed;
            healed += heal(level, best, Quiet.RADIUS, keep);
        }
        return healed;
    }

    /** The height of a dark block lying on ordinary ground in this column, or MIN_VALUE. */
    private static int thin(ServerLevel level, int x, int z, List<int[]> keep) {
        if (inside(keep, x, z)) return Integer.MIN_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        for (int i = 0; i < DEEP; i++, m.move(0, -1, 0)) {
            if (!(level.getBlockState(m).getBlock() instanceof DarknessBlock)) continue;
            int y = m.getY();
            BlockState under = level.getBlockState(m.move(0, -1, 0));
            return under.getBlock() instanceof DarknessBlock || under.isAir() ? Integer.MIN_VALUE : y;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean inside(List<int[]> circles, int x, int z) {
        for (int[] c : circles) if ((x - c[0]) * (x - c[0]) + (z - c[1]) * (z - c[1]) <= c[2] * c[2]) return true;
        return false;
    }

    /** Every dark block of the ground around becomes what it was, and what a lantern has burned there does not come back. */
    static int heal(ServerLevel level, BlockPos o, int radius, List<int[]> keep) {
        int n = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x * x + z * z > radius * radius || inside(keep, o.getX() + x, o.getZ() + z)) continue;
            for (int y = 6; y >= -8; y--) {
                BlockState st = level.getBlockState(m.setWithOffset(o, x, y, z));
                if (!(st.getBlock() instanceof DarknessBlock dark)) continue;
                level.setBlock(m, dark.cleanState(), 2);
                n++;
            }
        }
        DarknessGrowth.forgetReverts(o, radius);
        return n;
    }

    private Scars() {}
}
