package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** A stake with a ribbon: here something will be built. The pile beside it grows as blocks are given. */
public class StakeBlock extends Block {
    public static final IntegerProperty PILE = IntegerProperty.create("pile", 0, 3);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 14, 13);

    public StakeBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(PILE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PILE);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity who, ItemStack stack) {
        if (level instanceof ServerLevel sl && !Village.onStakePlaced(sl, pos, who instanceof Player p ? p : null)) {
            // Next tick: the item is only taken from the hand after this call.
            Scheduler.later(1, () -> {
                if (sl.getBlockState(pos).is(this)) sl.destroyBlock(pos, !(who instanceof Player p && p.isCreative()));
            });
        }
    }

    @Override
    public InteractionResult use(BlockState bs, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            WorldState s = WorldState.get(sp.server);
            if (!Village.accept(sp, s, sp.getMainHandItem())) Village.status(sp, s);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
