package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What can be built only beyond the Wall. When the light comes to it, the block lets go of the ground and lies there as an item. */
public final class NightBlocks {
    /** The light has reached it: true if the block is gone. */
    private static boolean leaves(ServerLevel level, BlockPos pos) {
        return level == level.getServer().overworld() && Umbra.lit(level.getServer(), pos.getCenter()) && level.destroyBlock(pos, true);
    }

    /** Can be put down only where it can stay. */
    public static class Placed extends BlockItem {
        private final String[] text;

        public Placed(Block block, Properties p, String... text) {
            super(block, p);
            this.text = text;
        }

        @Override
        public InteractionResult place(BlockPlaceContext c) {
            if (c.getPlayer() instanceof ServerPlayer p && !Umbra.dark(p.serverLevel(), c.getClickedPos().getCenter())) {
                p.displayClientMessage(LightFolk.quiet("Здесь слишком светло. Место этому за Стеной."), true);
                p.inventoryMenu.sendAllDataToRemote();
                return InteractionResult.FAIL;
            }
            return super.place(c);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            for (String t : text) tip.add(Component.literal(t).withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Ставится только за Стеной").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Keeps the things of whoever opens it, everyone sees only their own; and calls the one who gave it. */
    public static class Nook extends HorizontalDirectionalBlock {
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15.5, 15);

        public Nook(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player who, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (who instanceof ServerPlayer p) {
                if (leaves(p.serverLevel(), pos)) return InteractionResult.CONSUME;
                if (p.isShiftKeyDown()) Umbra.called(p, pos);
                else Umbra.open(p, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
            leaves(level, pos);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(4) == 0) level.addParticle(ModParticles.DARK_WISP.get(), pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 0.3, pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.01, 0);
        }
    }

    /** FILL: 0 empty, 1 something lies in it, 2 it may be taken. */
    public static class Pool extends BaseEntityBlock {
        public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 2);
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 5.5, 15);
        /** Four minutes. */
        static final int TIME = 4 * 60 * 20;

        public Pool(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FILL, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FILL);
        }

        @Override
        public RenderShape getRenderShape(BlockState s) {
            return RenderShape.MODEL;
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new NightPoolBlockEntity(pos, s);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player who, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (who instanceof ServerPlayer p && !leaves(p.serverLevel(), pos) && level.getBlockEntity(pos) instanceof NightPoolBlockEntity pool) pool.used(p);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
            if (level.getBlockEntity(pos) instanceof NightPoolBlockEntity pool) pool.ripen();
        }

        @Override
        public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
            if (!leaves(level, pos) && level.getBlockEntity(pos) instanceof NightPoolBlockEntity pool) pool.ripen();
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos pos, BlockState to, boolean moving) {
            if (!to.is(this) && level.getBlockEntity(pos) instanceof NightPoolBlockEntity pool) {
                for (ItemStack i : pool.take()) Block.popResource(level, pos, i);
            }
            super.onRemove(s, level, pos, to, moving);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (s.getValue(FILL) > 0 && r.nextInt(s.getValue(FILL) == 2 ? 2 : 6) == 0)
                level.addParticle(s.getValue(FILL) == 2 ? ModParticles.LIGHT_MOTE.get() : ModParticles.DARK_WISP.get(), pos.getX() + 0.25 + r.nextDouble() * 0.5, pos.getY() + 0.35, pos.getZ() + 0.25 + r.nextDouble() * 0.5, 0, 0.015, 0);
        }
    }

    /** Cloth for players, a wall for everyone else. */
    public static class Curtain extends Block {
        public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
        public static final BooleanProperty HEM = BooleanProperty.create("hem");
        private static final VoxelShape X = Block.box(0, 0, 6.5, 16, 16, 9.5), Z = Block.box(6.5, 0, 0, 9.5, 16, 16);

        public Curtain(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(HEM, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(AXIS, HEM);
        }

        /** Continues the piece it is put against, otherwise hangs across the look. */
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            BlockState on = c.getLevel().getBlockState(c.getClickedPos().relative(c.getClickedFace().getOpposite()));
            Direction.Axis a = on.is(this) ? on.getValue(AXIS) : c.getHorizontalDirection().getClockWise().getAxis();
            return defaultBlockState().setValue(AXIS, a).setValue(HEM, !c.getLevel().getBlockState(c.getClickedPos().below()).is(this));
        }

        @Override
        public BlockState updateShape(BlockState s, Direction d, BlockState o, LevelAccessor l, BlockPos p, BlockPos q) {
            return d == Direction.DOWN ? s.setValue(HEM, !o.is(this)) : s;
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(AXIS) == Direction.Axis.X ? X : Z;
        }

        @Override
        public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return c instanceof EntityCollisionContext e && e.getEntity() instanceof Player ? Shapes.empty() : getShape(s, l, p, c);
        }

        @Override
        public boolean isPathfindable(BlockState s, BlockGetter l, BlockPos p, PathComputationType t) {
            return false;
        }

        @Override
        public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
            leaves(level, pos);
        }
    }

    private NightBlocks() {}
}
