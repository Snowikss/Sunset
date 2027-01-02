package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.HomeLand.Bit;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Sets the {@link HomeLand} into the world, column by column: pale and bare where the light has burnt it, deep blue and in bloom where it is ours. */
final class HomeBuild {
    private static final int GROUND = 64, LOW = -4, TOP = 46, FLAGS = 2 | 16;

    /** The whole column at this place. `taken`: a bit for each part that is ours; `ring`: where the wall of the light stands. */
    static void column(ServerLevel level, HomeLand land, int x, int z, int taken, int ring, boolean fresh) {
        int part = land.part(x, z), h = land.height(x, z);
        boolean ours = part == 0 || (taken >> part - 1 & 1) != 0, wall = ring > 0 && Math.round(Math.hypot(x, z)) == ring;
        HomeLand.Thing thing = land.thing(x, z);
        int kind = thing == null ? -1 : ours || thing.kind() == HomeLand.MENHIR ? thing.kind() : thing.kind() == HomeLand.FIR || thing.kind() == HomeLand.OAK || thing.kind() == HomeLand.WILLOW ? HomeLand.SCORCHED : -1;
        int sign = kind < 0 ? LOW - 1 : h + CandleHouseBlock.height(kind);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = LOW; y < TOP; y++) {
            BlockState want;
            if (y == sign) want = Act1.thing(kind).setValue(CandleHouseBlock.FACING, Direction.from2DDataValue(thing.turn())).setValue(CandleHouseBlock.LIT, kind == HomeLand.CAP);
            else if (y < h) want = y == h - 1 ? skin(land.skin(x, z), ours, x, z) : y < h - 4 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.ROOTED_DIRT.defaultBlockState();
            else {
                Bit b = land.bits.get(new Spot(x, y, z));
                if (b == Bit.THING && !ours && thing != null && thing.kind() == HomeLand.CAP) b = null;
                want = b == null ? Blocks.AIR.defaultBlockState() : look(b, ours, x, y, z);
                if (want.isAir() && wall && y < h + 16) want = Blocks.BARRIER.defaultBlockState();
                // the burnt land is as bright as on a summer noon
                else if (want.isAir() && !ours && y == h + 1 && Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0) want = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11);
            }
            p.set(x, GROUND + y, z);
            BlockState is = level.getBlockState(p);
            // the drawn things stay where they are while the land around them changes
            if (!fresh && !want.is(ModBlocks.CANDLE_HOUSE.get()) && !(thing != null && y == h + CandleHouseBlock.height(thing.kind())) && (is.is(ModBlocks.CANDLE_WALL.get()) || is.is(ModBlocks.CANDLE_HOUSE.get()))) continue;
            if (is != want) level.setBlock(p, want, FLAGS);
        }
    }

    private static BlockState skin(HomeLand.Skin s, boolean ours, int x, int z) {
        double n = HomeLand.hash(x, z, 50), wide = HomeLand.noise(x / 9.0, z / 9.0, 53);
        Block b = ours ? switch (s) {
            case GRASS, MOSS -> wide + n * 0.12 < 0.22 ? ModBlocks.GLOOM_GRASS.get() : wide + n * 0.12 < 0.64 ? Blocks.WARPED_NYLIUM : Blocks.MYCELIUM;
            case PATH -> n < 0.25 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT;
            case PAVED -> n < 0.4 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_TILES;
            case FLOOR -> Blocks.DARK_OAK_PLANKS;
            case SHORE -> n < 0.5 ? Blocks.GRAVEL : Blocks.CLAY;
            case BED -> n < 0.4 ? Blocks.CLAY : Blocks.DEEPSLATE;
            case ROCK -> n < 0.35 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case SOIL -> Blocks.SOUL_SOIL;
        } : switch (s) {
            case GRASS, MOSS, SOIL -> wide + n * 0.10 < 0.50 ? Blocks.SMOOTH_SANDSTONE : wide + n * 0.10 < 0.76 ? Blocks.END_STONE : ModBlocks.ASH_SOIL.get();
            case PATH -> n < 0.4 ? Blocks.SMOOTH_SANDSTONE : Blocks.PACKED_MUD;
            case PAVED -> n < 0.4 ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE;
            case FLOOR -> Blocks.STRIPPED_BIRCH_WOOD;
            case SHORE, BED -> n < 0.35 ? Blocks.SMOOTH_SANDSTONE : Blocks.PACKED_MUD;
            case ROCK -> n < 0.35 ? Blocks.CALCITE : Blocks.DIORITE;
        };
        return b.defaultBlockState();
    }

    private static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private static BlockState look(Bit b, boolean ours, int x, int y, int z) {
        if (b == Bit.THING) return ModBlocks.CANDLE_WALL.get().defaultBlockState();
        if (!ours) return (switch (b) {
            case TRUNK, ROOT -> Blocks.STRIPPED_BIRCH_WOOD;
            case ROCK, MOSSY -> HomeLand.hash(x + y, z, 51) < 0.3 ? Blocks.CALCITE : Blocks.DIORITE;
            case BRICK, PILLAR, TILE -> Blocks.CUT_SANDSTONE;
            case BROKEN -> Blocks.SMOOTH_SANDSTONE;
            case PLANK -> Blocks.BIRCH_PLANKS;
            case RAIL -> Blocks.SANDSTONE_WALL;
            case SLAB -> Blocks.BIRCH_SLAB;
            case STEM, CAP, PICKLE -> Blocks.BONE_BLOCK;
            case FERN -> Blocks.DEAD_BUSH;
            case BUSH -> Blocks.DEAD_BUSH;
            default -> Blocks.AIR;
        }).defaultBlockState();
        return switch (b) {
            case TRUNK -> Blocks.DARK_OAK_WOOD.defaultBlockState();
            case ROOT -> Blocks.DARK_OAK_WOOD.defaultBlockState();
            case ROCK -> (HomeLand.hash(x + y, z, 51) < 0.3 ? Blocks.TUFF : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
            case MOSSY -> Blocks.MOSS_BLOCK.defaultBlockState();
            case BRICK -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            case BROKEN -> Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
            case PILLAR -> Blocks.CHISELED_DEEPSLATE.defaultBlockState();
            case TILE -> Blocks.DEEPSLATE_TILES.defaultBlockState();
            case PLANK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case RAIL -> Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
            case WEB -> AIR;
            case STEM -> Blocks.MUSHROOM_STEM.defaultBlockState();
            case CAP -> Blocks.WARPED_WART_BLOCK.defaultBlockState();
            case PICKLE -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
            case LEAF -> leaves(Blocks.DARK_OAK_LEAVES);
            case BLOOM -> leaves(HomeLand.hash(x + y, z, 52) < 0.5 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.DARK_OAK_LEAVES);
            case WATER -> Blocks.WATER.defaultBlockState();
            case LILY -> Blocks.LILY_PAD.defaultBlockState();
            case REED -> Blocks.SUGAR_CANE.defaultBlockState();
            case GRASS -> Blocks.GRASS.defaultBlockState();
            case FERN -> Blocks.LARGE_FERN.defaultBlockState();
            case FERN_TOP -> Act1.upper(Blocks.LARGE_FERN);
            case SPROUT -> Blocks.NETHER_SPROUTS.defaultBlockState();
            case ROOTS -> Blocks.WARPED_ROOTS.defaultBlockState();
            case ALLIUM -> Blocks.ALLIUM.defaultBlockState();
            case ORCHID -> Blocks.BLUE_ORCHID.defaultBlockState();
            case BELL -> Blocks.LILY_OF_THE_VALLEY.defaultBlockState();
            case CRYSTAL -> Blocks.AMETHYST_CLUSTER.defaultBlockState();
            case BUSH -> Blocks.AZALEA.defaultBlockState();
            case VINE -> leaves(Blocks.DARK_OAK_LEAVES);
            case SLAB -> Blocks.DARK_OAK_SLAB.defaultBlockState();
            case THING -> ModBlocks.CANDLE_WALL.get().defaultBlockState();
        };
    }

    /** All of it at once, for a world that has never seen it. */
    static void all(ServerLevel level, HomeLand land, int taken, int ring) {
        for (int x = -HomeLand.SIDE; x <= HomeLand.SIDE; x++) for (int z = -HomeLand.SIDE; z <= HomeLand.SIDE; z++) column(level, land, x, z, taken, ring, true);
        rails(level, land);
    }

    /** What joins hands with its neighbours. */
    static void rails(ServerLevel level, HomeLand land) {
        land.bits.forEach((s, b) -> {
            if (b != Bit.RAIL) return;
            BlockPos p = new BlockPos(s.x(), GROUND + s.y(), s.z());
            level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 2);
        });
    }

    private HomeBuild() {}
}
