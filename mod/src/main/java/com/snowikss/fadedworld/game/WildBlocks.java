package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tells wild trees and ore from anything built, for the small light's errands. Strict on purpose: when in doubt it is
 * somebody's house, and the light leaves it alone.
 */
public final class WildBlocks {
    private static final int MAX_LOGS = 40;

    /** Something the world makes by itself. */
    private static boolean natural(BlockState s) {
        if (s.isAir() || s.is(BlockTags.LOGS) || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)
                || s.is(Tags.Blocks.ORES) || s.getBlock() instanceof BushBlock || s.canBeReplaced()) return true;
        if (s.getBlock() instanceof LeavesBlock) return !s.getValue(LeavesBlock.PERSISTENT);
        if (s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.BEE_NEST) || s.is(Blocks.COCOA) || s.is(Blocks.TUFF)
                || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.CALCITE) || s.is(Blocks.SANDSTONE)) return true;
        var id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if (!id.getNamespace().equals(FadedWorld.MODID)) return false;
        String n = id.getPath();
        return n.equals("ash_soil") || n.equals("gloom_grass") || n.equals("shaded_stone") || n.equals("dark_ore") || n.equals("light_ore") || n.startsWith("sick_");
    }

    /** All logs of the wild tree this log belongs to, the top ones first; null when it is not surely a wild tree. */
    public static List<BlockPos> tree(ServerLevel l, BlockPos log) {
        Set<BlockPos> logs = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        logs.add(log.immutable());
        next.add(log.immutable());
        while (!next.isEmpty()) {
            BlockPos q = next.poll();
            for (BlockPos o : BlockPos.betweenClosed(q.offset(-1, -1, -1), q.offset(1, 1, 1))) {
                if (!l.isLoaded(o) || !l.getBlockState(o).is(BlockTags.LOGS) || !logs.add(o.immutable())) continue;
                if (logs.size() > MAX_LOGS) return null;
                next.add(o.immutable());
            }
        }
        int low = Integer.MAX_VALUE;
        for (BlockPos q : logs) low = Math.min(low, q.getY());
        Set<BlockPos> leaves = new HashSet<>();
        int feet = 0;
        for (BlockPos q : logs) {
            if (q.getY() == low) {
                feet++;
                if (!l.getBlockState(q.below()).is(BlockTags.DIRT)) return null;
            }
            for (BlockPos o : BlockPos.betweenClosed(q.offset(-1, 0, -1), q.offset(1, 1, 1))) {
                BlockState s = l.getBlockState(o);
                if (!natural(s)) return null;
                if (s.getBlock() instanceof LeavesBlock) leaves.add(o.immutable());
            }
        }
        if (feet > 4 || leaves.size() < 5) return null;
        List<BlockPos> out = new ArrayList<>(logs);
        out.sort(Comparator.comparingInt((BlockPos q) -> -q.getY()));
        return out;
    }

    /** The nearest wild tree, or null. */
    public static List<BlockPos> nearestTree(ServerLevel l, BlockPos c, int reach) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-reach, -6, -reach), c.offset(reach, 8, reach))) {
            if (l.isLoaded(q) && l.getBlockState(q).is(BlockTags.LOGS)) found.add(q.immutable());
        }
        found.sort(Comparator.comparingDouble(q -> q.distSqr(c)));
        Set<BlockPos> seen = new HashSet<>();
        int tries = 0;
        for (BlockPos q : found) {
            if (seen.contains(q)) continue;
            List<BlockPos> tree = tree(l, q);
            if (tree != null) return tree;
            seen.add(q);
            if (++tries >= 60) break;
        }
        return null;
    }

    /** Ore the light may bring: ordinary, and with nothing built against it. */
    public static boolean ore(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (!s.is(Tags.Blocks.ORES) || s.is(Tags.Blocks.ORES_DIAMOND) || s.is(Tags.Blocks.ORES_EMERALD) || s.is(Tags.Blocks.ORES_NETHERITE_SCRAP)
                || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals(FadedWorld.MODID)) return false;
        for (Direction d : Direction.values()) if (!natural(l.getBlockState(p.relative(d)))) return false;
        return true;
    }

    /** The nearest such ore with its neighbours of the same kind, at most so many. */
    public static List<BlockPos> nearestOre(ServerLevel l, BlockPos c, int reach, int limit, java.util.Collection<String> kinds) {
        BlockPos best = null;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-reach, -5, -reach), c.offset(reach, 5, reach))) {
            if ((best == null || q.distSqr(c) < best.distSqr(c)) && l.isLoaded(q) && ore(l, q) && kinds.contains(WispTree.oreKind(l.getBlockState(q)))) best = q.immutable();
        }
        List<BlockPos> out = new ArrayList<>();
        if (best == null) return out;
        Block kind = l.getBlockState(best).getBlock();
        out.add(best);
        for (int i = 0; i < out.size() && out.size() < limit; i++) {
            for (BlockPos o : BlockPos.betweenClosed(out.get(i).offset(-1, -1, -1), out.get(i).offset(1, 1, 1))) {
                if (out.size() < limit && l.getBlockState(o).is(kind) && !out.contains(o) && ore(l, o)) out.add(o.immutable());
            }
        }
        return out;
    }

    /** Ripe crops of the garden around, one after another so that the light does not fly to and fro. Only for the order to harvest. */
    public static List<BlockPos> ripe(ServerLevel l, BlockPos c, int reach, int limit) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-reach, -4, -reach), c.offset(reach, 4, reach))) {
            if (l.isLoaded(q) && isRipe(l.getBlockState(q))) found.add(q.immutable());
        }
        List<BlockPos> out = new ArrayList<>();
        BlockPos at = c;
        while (!found.isEmpty() && out.size() < limit) {
            BlockPos from = at;
            at = java.util.Collections.min(found, Comparator.comparingDouble(q -> q.distSqr(from)));
            found.remove(at);
            out.add(at);
        }
        return out;
    }

    private static boolean isRipe(BlockState s) {
        return s.getBlock() instanceof CropBlock crop ? crop.isMaxAge(s) : s.is(Blocks.NETHER_WART) && s.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
    }

    /** Takes a ripe crop and plants it again at once, for one seed out of the harvest. Empty when it is not ripe any more. */
    public static List<ItemStack> reap(ServerLevel l, BlockPos at, Entity who) {
        BlockState s = l.getBlockState(at);
        if (!isRipe(s)) return List.of();
        List<ItemStack> drops = Block.getDrops(s, l, at, null, who, ItemStack.EMPTY);
        ItemStack seed = s.getBlock().getCloneItemStack(l, at, s);
        for (ItemStack d : drops) {
            if (d.is(seed.getItem())) {
                d.shrink(1);
                break;
            }
        }
        l.levelEvent(2001, at, Block.getId(s));
        l.setBlock(at, s.getBlock() instanceof CropBlock crop ? crop.getStateForAge(0) : s.setValue(NetherWartBlock.AGE, 0), 2);
        return drops.stream().filter(d -> !d.isEmpty()).toList();
    }

    /** Server console check, high in the air: two ripe beds of three are taken and planted again. */
    private static String gardenTest(ServerLevel l, BlockPos near) {
        BlockPos b = new BlockPos(near.getX(), 260, near.getZ());
        CropBlock wheat = (CropBlock) Blocks.WHEAT, carrots = (CropBlock) Blocks.CARROTS;
        for (int i = 0; i < 3; i++) l.setBlock(b.offset(i, -1, 0), Blocks.FARMLAND.defaultBlockState(), 2);
        l.setBlock(b, wheat.getStateForAge(wheat.getMaxAge()), 2);
        l.setBlock(b.east(), wheat.getStateForAge(3), 2);
        l.setBlock(b.east(2), carrots.getStateForAge(carrots.getMaxAge()), 2);
        List<BlockPos> ripe = ripe(l, b, 4, 20);
        int got = 0;
        for (BlockPos q : ripe) if (!reap(l, q, null).isEmpty()) got++;
        boolean young = l.getBlockState(b.east()).equals(wheat.getStateForAge(3));
        boolean kept = l.getBlockState(b).equals(wheat.getStateForAge(0)) && l.getBlockState(b.east(2)).equals(carrots.getStateForAge(0));
        for (int i = 0; i < 3; i++) {
            l.setBlock(b.offset(i, 0, 0), Blocks.AIR.defaultBlockState(), 2);
            l.setBlock(b.offset(i, -1, 0), Blocks.AIR.defaultBlockState(), 2);
        }
        return "Garden test: ripe " + got + ", young left " + young + ", seed kept " + kept;
    }

    /** Server console check, high in the air: a tree is a tree, the same tree with a plank wall is a house. */
    public static String selfTest(ServerLevel l, BlockPos near) {
        BlockPos b = new BlockPos(near.getX(), 250, near.getZ());
        l.setBlock(b, Blocks.DIRT.defaultBlockState(), 2);
        for (int i = 1; i <= 5; i++) l.setBlock(b.above(i), Blocks.OAK_LOG.defaultBlockState(), 2);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-1, 4, -1), b.offset(1, 6, 1))) {
            if (l.getBlockState(q).isAir()) l.setBlock(q, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1), 2);
        }
        List<BlockPos> wild = tree(l, b.above(2));
        l.setBlock(b.offset(1, 2, 0), Blocks.OAK_PLANKS.defaultBlockState(), 2);
        List<BlockPos> house = tree(l, b.above(2));
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-1, 0, -1), b.offset(1, 6, 1))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        return "Wild tree test: logs " + (wild == null ? 0 : wild.size()) + ", house left alone " + (house == null) + ". " + gardenTest(l, near);
    }

    private WildBlocks() {}
}
