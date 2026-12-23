package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Locale;

/**
 * Sick land beyond the Wall. Every block remembers what it was: it drops the same things and turns back into it when the light comes
 * (see game/Blight).
 */
public final class BlightBlocks {
    /** Far from the light the sickness is worse; only the look differs. */
    public static final BooleanProperty HEAVY = BooleanProperty.create("heavy");

    /** What lies on top of sick soil, so the land is not one colour. Only the look: the block under it is the same. */
    public enum Look implements StringRepresentable {
        PLAIN, BARE, STONE, RUBBLE, LITTER;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Look> LOOK = EnumProperty.create("look", Look.class);

    public interface Infected {
        /** The block this one was before. */
        BlockState healed(BlockState s);
    }

    public interface Origin extends StringRepresentable {
        Block block();
    }

    public enum Soil implements Origin {
        GRASS(Blocks.GRASS_BLOCK), PODZOL(Blocks.PODZOL), MYCELIUM(Blocks.MYCELIUM), DIRT(Blocks.DIRT), COARSE(Blocks.COARSE_DIRT), ROOTED(Blocks.ROOTED_DIRT), MOSS(Blocks.MOSS_BLOCK);
        private final Block block;
        Soil(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum Loose implements Origin {
        SAND(Blocks.SAND), RED_SAND(Blocks.RED_SAND), GRAVEL(Blocks.GRAVEL), CLAY(Blocks.CLAY);
        private final Block block;
        Loose(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum Rock implements Origin {
        STONE(Blocks.STONE), ANDESITE(Blocks.ANDESITE), DIORITE(Blocks.DIORITE), GRANITE(Blocks.GRANITE), TUFF(Blocks.TUFF);
        private final Block block;
        Rock(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum Trunk implements Origin {
        OAK(Blocks.OAK_LOG), SPRUCE(Blocks.SPRUCE_LOG), BIRCH(Blocks.BIRCH_LOG), JUNGLE(Blocks.JUNGLE_LOG), ACACIA(Blocks.ACACIA_LOG),
        DARK_OAK(Blocks.DARK_OAK_LOG), MANGROVE(Blocks.MANGROVE_LOG), CHERRY(Blocks.CHERRY_LOG);
        private final Block block;
        Trunk(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum Leaf implements Origin {
        OAK(Blocks.OAK_LEAVES), SPRUCE(Blocks.SPRUCE_LEAVES), BIRCH(Blocks.BIRCH_LEAVES), JUNGLE(Blocks.JUNGLE_LEAVES), ACACIA(Blocks.ACACIA_LEAVES),
        DARK_OAK(Blocks.DARK_OAK_LEAVES), MANGROVE(Blocks.MANGROVE_LEAVES), CHERRY(Blocks.CHERRY_LEAVES), AZALEA(Blocks.AZALEA_LEAVES),
        FLOWERING_AZALEA(Blocks.FLOWERING_AZALEA_LEAVES);
        private final Block block;
        Leaf(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Those that were AIR came with the sickness and leave with it. */
    public enum Herb implements Origin {
        NOTHING(Blocks.AIR), GRASS(Blocks.GRASS), FERN(Blocks.FERN), DEAD_BUSH(Blocks.DEAD_BUSH), DANDELION(Blocks.DANDELION), POPPY(Blocks.POPPY),
        BLUE_ORCHID(Blocks.BLUE_ORCHID), ALLIUM(Blocks.ALLIUM), AZURE_BLUET(Blocks.AZURE_BLUET), RED_TULIP(Blocks.RED_TULIP),
        ORANGE_TULIP(Blocks.ORANGE_TULIP), WHITE_TULIP(Blocks.WHITE_TULIP), PINK_TULIP(Blocks.PINK_TULIP), OXEYE_DAISY(Blocks.OXEYE_DAISY),
        CORNFLOWER(Blocks.CORNFLOWER), LILY(Blocks.LILY_OF_THE_VALLEY), TUFT(Blocks.AIR), BUSH(Blocks.AIR), PEBBLES(Blocks.AIR);
        private final Block block;
        Herb(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum TallHerb implements Origin {
        GRASS(Blocks.TALL_GRASS), FERN(Blocks.LARGE_FERN), SUNFLOWER(Blocks.SUNFLOWER), LILAC(Blocks.LILAC), ROSE(Blocks.ROSE_BUSH), PEONY(Blocks.PEONY);
        private final Block block;
        TallHerb(Block b) { block = b; }
        @Override public Block block() { return block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Soil> SOIL = EnumProperty.create("was", Soil.class);
    public static final EnumProperty<Loose> LOOSE = EnumProperty.create("was", Loose.class);
    public static final EnumProperty<Rock> ROCK = EnumProperty.create("was", Rock.class);
    public static final EnumProperty<Trunk> TRUNK = EnumProperty.create("was", Trunk.class);
    public static final EnumProperty<Leaf> LEAF = EnumProperty.create("was", Leaf.class);
    public static final EnumProperty<Herb> HERB = EnumProperty.create("was", Herb.class);
    public static final EnumProperty<TallHerb> TALL_HERB = EnumProperty.create("was", TallHerb.class);

    private static ItemStack itemOf(BlockState s) {
        return new ItemStack(((Infected) s.getBlock()).healed(s).getBlock());
    }

    /** Ground: soil, sand and stone. */
    public abstract static class Ground<K extends Enum<K> & Origin> extends Block implements Infected {
        Ground(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HEAVY, false));
        }

        /** Asked while the block is still being built, so it must return a constant. */
        abstract EnumProperty<K> was();

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(was(), HEAVY);
        }

        @Override
        public BlockState healed(BlockState s) {
            return s.getValue(was()).block().defaultBlockState();
        }

        @Override
        public List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
            return healed(s).getDrops(params);
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
            return itemOf(s);
        }
    }

    public static class SickSoil extends Ground<Soil> {
        public SickSoil(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(LOOK, Look.PLAIN));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(LOOK);
        }

        @Override EnumProperty<Soil> was() { return SOIL; }
    }

    public static class SickSand extends Ground<Loose> {
        public SickSand(Properties p) { super(p); }
        @Override EnumProperty<Loose> was() { return LOOSE; }
    }

    public static class SickStone extends Ground<Rock> {
        public SickStone(Properties p) { super(p); }
        @Override EnumProperty<Rock> was() { return ROCK; }
    }

    public static class SickLog extends RotatedPillarBlock implements Infected {
        public SickLog(Properties p) {
            super(p);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(TRUNK);
        }

        @Override
        public BlockState healed(BlockState s) {
            return s.getValue(TRUNK).block().defaultBlockState().setValue(AXIS, s.getValue(AXIS));
        }

        @Override
        public List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
            return healed(s).getDrops(params);
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
            return itemOf(s);
        }
    }

    public static class SickLeaves extends LeavesBlock implements Infected {
        public SickLeaves(Properties p) {
            super(p);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(LEAF);
        }

        @Override
        public BlockState healed(BlockState s) {
            return leaves(s.getValue(LEAF).block().defaultBlockState(), s);
        }

        /** The same leaves in another block: distance to the trunk and the rest stay as they were. */
        static BlockState leaves(BlockState to, BlockState from) {
            return to.setValue(DISTANCE, from.getValue(DISTANCE)).setValue(PERSISTENT, from.getValue(PERSISTENT)).setValue(WATERLOGGED, from.getValue(WATERLOGGED));
        }

        @Override
        public List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
            return healed(s).getDrops(params);
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
            return itemOf(s);
        }
    }

    /** Vines hold on to the same sides; they do not grow while they are sick. */
    public static class SickVine extends VineBlock implements Infected {
        public SickVine(Properties p) {
            super(p);
        }

        static BlockState vine(BlockState to, BlockState from) {
            for (var side : List.of(UP, NORTH, EAST, SOUTH, WEST)) to = to.setValue(side, from.getValue(side));
            return to;
        }

        @Override
        public BlockState healed(BlockState s) {
            return vine(Blocks.VINE.defaultBlockState(), s);
        }

        @Override
        public void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        }

        @Override
        public List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
            return healed(s).getDrops(params);
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
            return itemOf(s);
        }
    }

    public static class SickHerb extends Block implements Infected {
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 11, 13);

        public SickHerb(Properties p) {
            super(p);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(HERB);
        }

        @Override
        public BlockState healed(BlockState s) {
            return s.getValue(HERB).block().defaultBlockState();
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
            return l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
        }

        @Override
        public BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos p, BlockPos q) {
            return d == Direction.DOWN && !canSurvive(s, l, p) ? Blocks.AIR.defaultBlockState() : s;
        }

        @Override
        public List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
            return s.getValue(HERB).block() == Blocks.AIR ? List.of() : healed(s).getDrops(params);
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
            return itemOf(s);
        }
    }

    public static class SickTallHerb extends Block implements Infected {
        public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

        public SickTallHerb(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(TALL_HERB, HALF);
        }

        @Override
        public BlockState healed(BlockState s) {
            return s.getValue(TALL_HERB).block().defaultBlockState().setValue(DoublePlantBlock.HALF, s.getValue(HALF));
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
            BlockState under = l.getBlockState(p.below());
            return s.getValue(HALF) == DoubleBlockHalf.UPPER ? under.is(this) : under.isFaceSturdy(l, p.below(), Direction.UP);
        }

        @Override
        public BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos p, BlockPos q) {
            boolean lower = s.getValue(HALF) == DoubleBlockHalf.LOWER;
            if (d == Direction.UP && lower && !other.is(this) || d == Direction.DOWN && !canSurvive(s, l, p)) return Blocks.AIR.defaultBlockState();
            return s;
        }

        @Override
        public List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
            return healed(s).getDrops(params);
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
            return itemOf(s);
        }
    }

    private BlightBlocks() {}
}
