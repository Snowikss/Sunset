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

/** Draws a whole house (kinds 0 to 2; it lies in the middle of the roof) or a street lamp (3; its head). */
public class CandleHouseBlock extends BaseEntityBlock {
    public static final int LAMP = 3, ROOF = 4, HEAD = 2;
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 3);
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
        return s.getValue(KIND) == LAMP ? 0 : 15;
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
            return new AABB(worldPosition).inflate(getBlockState().getValue(KIND) == LAMP ? 3 : 8);
        }
    }
}
