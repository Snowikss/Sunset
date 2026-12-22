package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/** SPOILERS. What grows in the quiet place (see Quiet). The blocks only show things and pass clicks on. */
public final class QuietBlocks {
    static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.66F, 0.78F, 0.95F), 0.8F);

    /** Trunk. EYE: 0 plain bark, 1 a closed eye, 2 an open one. */
    public static class Wood extends Block {
        public static final IntegerProperty EYE = IntegerProperty.create("eye", 0, 2);

        public Wood(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(EYE, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(EYE);
        }
    }

    public static class Crown extends LeavesBlock {
        public Crown(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(PERSISTENT, true));
        }
    }

    /** Pale threads that hang from the branches. PART: 0 goes on below, 1 the loose ends, 2 a stalk that holds a fruit. */
    public static class Veil extends Block {
        public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

        public Veil(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(PART, 1));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(PART);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }
    }

    /** STAGE: 0 picked, 1 closed, 2 open. */
    public static class Bloom extends Block {
        public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);

        public Bloom(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(STAGE, 1));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(STAGE);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (s.getValue(STAGE) != 2) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) Quiet.pickBloom(sp, pos, s);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (s.getValue(STAGE) == 2 && r.nextInt(6) == 0) {
                level.addParticle(PALE, pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 0.8, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.02, 0);
            }
        }
    }

    /** One of three that ripen together. */
    public static class Fruit extends Block {
        public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 2);
        private static final VoxelShape SHAPE = Block.box(4, 2, 4, 12, 16, 12);

        public Fruit(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(KIND, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(KIND);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) Quiet.touchFruit(sp, pos);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** The dark opening in the trunk. */
    public static class Hollow extends HorizontalDirectionalBlock {
        public Hollow(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) Quiet.touchHollow(sp, pos, player.getItemInHand(hand));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** A cutting that a player plants: a small quiet spot of one's own. */
    public static class Sprout extends Block {
        private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 13, 12);

        public Sprout(Properties p) {
            super(p);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public boolean canSurvive(BlockState s, net.minecraft.world.level.LevelReader l, BlockPos p) {
            return l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
        }

        @Override
        public BlockState updateShape(BlockState s, Direction d, BlockState o, net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockPos q) {
            return d == Direction.DOWN && !canSurvive(s, l, p) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : s;
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
            if (level instanceof ServerLevel sl) Quiet.sproutPlaced(sl, pos, by instanceof ServerPlayer sp ? sp : null);
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moving) {
            if (level instanceof ServerLevel sl && !now.is(this)) Quiet.sproutGone(sl, pos);
            super.onRemove(s, level, pos, now, moving);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            double a = r.nextDouble() * Math.PI * 2;
            level.addParticle(PALE, pos.getX() + 0.5 + Math.cos(a) * 1.2, pos.getY() + 0.2 + r.nextDouble(), pos.getZ() + 0.5 + Math.sin(a) * 1.2, 0, 0.01, 0);
        }
    }

    public static class Petal extends Item {
        public Petal(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                Quiet.breathe(sp);
                if (!player.isCreative()) s.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 20 * 60);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Прохладный. Если вдохнуть, страх отступает").withStyle(net.minecraft.ChatFormatting.GRAY));
            tip.add(Component.literal("Четыре лепестка вокруг осколка Тьмы хотят прорасти").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
    }

    private QuietBlocks() {}
}
