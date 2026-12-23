package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/** What is left of a rare beast, for the wall at home. Touched, it still answers a little. */
public class TrophyBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape N = Block.box(1, 1, 10, 15, 15, 16), S = Block.box(1, 1, 0, 15, 15, 6), W = Block.box(10, 1, 1, 16, 15, 15), E = Block.box(0, 1, 1, 6, 15, 15);
    private final Supplier<SoundEvent> sound;
    private final Supplier<? extends ParticleOptions> dust;

    public TrophyBlock(Properties p, Supplier<SoundEvent> sound, Supplier<? extends ParticleOptions> dust) {
        super(p);
        this.sound = sound;
        this.dust = dust;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getClickedFace();
        return defaultBlockState().setValue(FACING, f.getAxis().isHorizontal() ? f : c.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case SOUTH -> S;
            case WEST -> W;
            case EAST -> E;
            default -> N;
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, 0.6F, 1.25F);
            sl.sendParticles(dust.get(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.01);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
