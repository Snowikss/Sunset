package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.Act1Map.Tile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Sets a {@link RaidLand} into the world of the raids, some columns a tick, over the one that was there. */
final class RaidBuild {
    private static final int GROUND = 64, LOW = -3, TOP = 44, FLAGS = 2 | 16, ALL = (RaidLand.SIDE * 2 + 1) * (RaidLand.SIDE * 2 + 1);

    private final ServerLevel level;
    private final RaidLand land;
    private int next;

    RaidBuild(ServerLevel level, RaidLand land) {
        this.level = level;
        this.land = land;
    }

    RaidLand land() {
        return land;
    }

    /** Some more columns. True when the land stands. */
    boolean work(int columns) {
        int side = RaidLand.SIDE * 2 + 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < columns && next < ALL; n++, next++) {
            int x = next / side - RaidLand.SIDE, z = next % side - RaidLand.SIDE, h = land.height(x, z);
            boolean wall = Math.round(Math.hypot(x, z)) == RaidLand.REACH;
            for (int y = LOW; y < TOP; y++) {
                BlockState want;
                if (y < h) want = y == h - 1 ? skin(land.skin(x, z), x, z) : y < h - 4 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                else {
                    Spot s = new Spot(x, y, z);
                    Tile t = land.tiles.get(s);
                    RaidLand.Deco d = t == null ? land.deco.get(s) : null;
                    want = t != null ? Act1.look(t) : d != null ? look(d) : wall && y < h + 14 ? Blocks.BARRIER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                }
                p.set(x, GROUND + y, z);
                if (level.getBlockState(p) != want) level.setBlock(p, want, FLAGS);
            }
        }
        if (next < ALL) return false;
        if (next++ == ALL) finish();
        return true;
    }

    /** What hangs on other blocks: the rails join, the houses and things get their looks. */
    private void finish() {
        land.deco.forEach((s, d) -> {
            if (d != RaidLand.Deco.RAIL) return;
            BlockPos p = at(s);
            level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 2);
        });
        for (int i = 0; i < land.houses.size(); i++) {
            Act1Map.Home h = land.houses.get(i);
            level.setBlock(new BlockPos(h.x(), GROUND + land.height(h.x(), h.z()) + CandleHouseBlock.ROOF, h.z()), Act1.thing(i % 3).setValue(CandleHouseBlock.FACING, Direction.fromDelta(h.dx(), 0, h.dz())), FLAGS);
        }
        for (Act1Map.Prop t : land.props) level.setBlock(new BlockPos(t.x(), GROUND + land.height(t.x(), t.z()), t.z()), Act1.thing(t.kind()).setValue(CandleHouseBlock.FACING, Direction.fromDelta(t.dx(), 0, t.dz())), FLAGS);
        land.tiles.forEach((s, t) -> {
            if (t == Tile.HAY && s.y() == land.height(s.x(), s.z())) level.setBlock(at(s), Act1.thing(Math.floorMod(s.x() * 5 + s.z() * 3, 3) == 0 ? CandleHouseBlock.CRATES : CandleHouseBlock.HAY).setValue(CandleHouseBlock.FACING, Act1.side(s)), FLAGS);
        });
        for (Spot s : land.chests) level.setBlock(at(s), Act1.chest(s, false), FLAGS);
    }

    private static BlockPos at(Spot s) {
        return new BlockPos(s.x(), GROUND + s.y(), s.z());
    }

    private static BlockState skin(RaidLand.Skin s, int x, int z) {
        int n = Math.floorMod(x * 734287 + z * 912931 + x * z * 31, 17);
        return (switch (s) {
            case GRASS, MEADOW -> Blocks.GRASS_BLOCK;
            case MOSS -> Blocks.MOSS_BLOCK;
            case WOODS -> n < 3 ? Blocks.COARSE_DIRT : n < 8 ? Blocks.GRASS_BLOCK : Blocks.PODZOL;
            case ROAD -> Blocks.DIRT_PATH;
            case STONES -> n < 6 ? Blocks.PACKED_MUD : n < 9 ? Blocks.COARSE_DIRT : Blocks.MUD_BRICKS;
            case PAVED -> Blocks.MUD_BRICKS;
            case RIM -> Blocks.BRICKS;
            case SOIL -> Blocks.ROOTED_DIRT;
            case SAND -> n < 5 ? Blocks.COARSE_DIRT : n < 8 ? Blocks.GRAVEL : Blocks.GRASS_BLOCK;
            case BED -> n < 5 ? Blocks.CLAY : Blocks.GRAVEL;
            case FLOOR -> Blocks.SPRUCE_PLANKS;
            case ROCK -> n < 8 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE_BRICKS;
        }).defaultBlockState();
    }

    private static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    private static BlockState look(RaidLand.Deco d) {
        return switch (d) {
            case WATER -> Blocks.WATER.defaultBlockState();
            case DECK -> Blocks.SPRUCE_PLANKS.defaultBlockState();
            case RAIL -> Blocks.SPRUCE_FENCE.defaultBlockState();
            case STONE -> Blocks.STONE_BRICKS.defaultBlockState();
            case MOSSY -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case OAK_LOG -> Blocks.OAK_LOG.defaultBlockState();
            case BIRCH_LOG -> Blocks.BIRCH_LOG.defaultBlockState();
            case DARK_LOG -> Blocks.DARK_OAK_LOG.defaultBlockState();
            case OAK -> leaves(Blocks.OAK_LEAVES);
            case BIRCH -> leaves(Blocks.BIRCH_LEAVES);
            case DARK -> leaves(Blocks.DARK_OAK_LEAVES);
            case BLOSSOM -> leaves(Blocks.CHERRY_LEAVES);
            case GRASS -> Blocks.GRASS.defaultBlockState();
            case TALL -> Blocks.TALL_GRASS.defaultBlockState();
            case TALL_TOP -> Act1.upper(Blocks.TALL_GRASS);
            case FERN -> Blocks.LARGE_FERN.defaultBlockState();
            case FERN_TOP -> Act1.upper(Blocks.LARGE_FERN);
            case WHEAT -> Act1.look(Garden.Plant.WHEAT);
            case SUN -> Blocks.SUNFLOWER.defaultBlockState();
            case SUN_TOP -> Act1.upper(Blocks.SUNFLOWER);
            case DAISY -> Blocks.OXEYE_DAISY.defaultBlockState();
            case POPPY -> Blocks.POPPY.defaultBlockState();
            case CORNFLOWER -> Blocks.CORNFLOWER.defaultBlockState();
            case DANDELION -> Blocks.DANDELION.defaultBlockState();
            case ALLIUM -> Blocks.ALLIUM.defaultBlockState();
            case TULIP -> Blocks.ORANGE_TULIP.defaultBlockState();
            case LILAC -> Blocks.LILAC.defaultBlockState();
            case LILAC_TOP -> Act1.upper(Blocks.LILAC);
            case ROSE -> Blocks.ROSE_BUSH.defaultBlockState();
            case ROSE_TOP -> Act1.upper(Blocks.ROSE_BUSH);
            case MUSHROOM -> Blocks.BROWN_MUSHROOM.defaultBlockState();
            case LILY -> Blocks.LILY_PAD.defaultBlockState();
            case REED -> Blocks.SUGAR_CANE.defaultBlockState();
        };
    }

    /** For the films: the whole land at once. */
    static RaidLand film(net.minecraft.server.MinecraftServer server, int seed) {
        ServerLevel level = server.getLevel(Act1.RAID);
        RaidLand land = new RaidLand(seed, 2);
        new RaidBuild(level, land).work(Integer.MAX_VALUE);
        return land;
    }
}
