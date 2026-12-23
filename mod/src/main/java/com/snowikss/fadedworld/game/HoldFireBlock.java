package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An old lamp of the places beyond the Wall: a bowl on a pillar, out or burning. See {@link Holds}. */
public class HoldFireBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 14, 13);

    public HoldFireBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) Holds.touch(sp, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
        if (s.getValue(LIT)) level.addParticle(ModParticles.LIGHT_MOTE.get(), p.getX() + 0.3 + r.nextDouble() * 0.4, p.getY() + 1, p.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.03, 0);
        else if (r.nextInt(4) == 0) level.addParticle(ModParticles.DARK_WISP.get(), p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, 0, 0.01, 0);
    }
}
