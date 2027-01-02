package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Draws a whole house (kinds 0 to 2; it lies in the middle of the roof), a street lamp (3; its head), the heart (4; on top of it) or another thing of the village. */
public class CandleHouseBlock extends BaseEntityBlock {
    public static final int LAMP = 3, HEART = 4, HAY = 5, CHEST = 6, CHEST_EMPTY = 7, TREE = 8, LAUNDRY = 12, GARLAND = 13, CRATES = 15, FESTOON = 16, ROOF = 4;
    private static final VoxelShape POST = Block.box(5, 0, 5, 11, 16, 11);
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 16);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public CandleHouseBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(KIND, 0).setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(KIND, FACING, LIT);
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public int getLightBlock(BlockState s, BlockGetter g, BlockPos p) {
        int kind = s.getValue(KIND);
        return kind == LAMP || kind == TREE || airy(kind) ? 0 : 15;
    }

    /** How high above the ground its block lies. */
    public static int height(int kind) {
        return kind < LAMP ? ROOF : kind <= HEART ? 2 : 0;
    }

    /** It hangs between posts, its middle is empty air. */
    private static boolean airy(int kind) {
        return kind == LAUNDRY || kind == GARLAND || kind == FESTOON;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        int kind = s.getValue(KIND);
        return airy(kind) ? Shapes.empty() : kind == TREE ? POST : Shapes.block();
    }

    @Override
    public float getShadeBrightness(BlockState s, BlockGetter g, BlockPos p) {
        return 1;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new Body(p, s);
    }

    /** Keeps nothing, only gives the renderer a place. */
    public static class Body extends BlockEntity {
        public Body(BlockPos p, BlockState s) {
            super(ModBlockEntities.CANDLE_HOUSE.get(), p, s);
        }

        @Override
        public AABB getRenderBoundingBox() {
            return new AABB(worldPosition).inflate(getBlockState().getValue(KIND) < LAMP ? 8 : 5);
        }
    }
}
