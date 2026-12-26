package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Small blocks used by the night events and the Citadels. */
public final class EventBlocks {

    /** A creeping root of the Darkness. Break it to cut the root back. */
    public static class Root extends Block {
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 6, 15);

        public Root(Properties p) {
            super(p);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
            if (!level.isClientSide && !newState.is(this)) NightEvents.onRootBroken((ServerLevel) level, pos);
            super.onRemove(state, level, pos, newState, moving);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(4) == 0) level.addParticle(ModParticles.DARK_WISP.get(), pos.getX() + r.nextDouble(), pos.getY() + 0.4, pos.getZ() + r.nextDouble(), 0, 0.01, 0);
        }
    }

    /** The heart of a Root, far in the Darkness. Destroy it and the whole root withers. */
    public static class RootHeart extends Block {
        public RootHeart(Properties p) {
            super(p);
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
            if (!level.isClientSide && !newState.is(this)) NightEvents.onHeartDestroyed((ServerLevel) level, pos);
            super.onRemove(state, level, pos, newState, moving);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            level.addParticle(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.03, 0);
        }
    }

    /** Light Warden: holds a Root that reaches it for two minutes, then burns out. */
    public static class LightWarden extends Block {
        public LightWarden(Properties p) {
            super(p);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(2) == 0) level.addParticle(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.03, 0);
        }
    }

    /** A rift of the Split: stand next to it to seal it. */
    public static class Rift extends Block implements net.minecraft.world.level.block.EntityBlock {
        public static final int STEPS = 6;
        /** How much of the work of closing it is done. */
        public static final net.minecraft.world.level.block.state.properties.IntegerProperty SEALED = net.minecraft.world.level.block.state.properties.IntegerProperty.create("sealed", 0, STEPS);
        public static final net.minecraft.world.level.block.state.properties.BooleanProperty SMALL = net.minecraft.world.level.block.state.properties.BooleanProperty.create("small");

        public Rift(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(SEALED, 0).setValue(SMALL, false));
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
            b.add(SEALED, SMALL);
        }

        /** Shows the players how far they are. */
        public static void seal(Level level, BlockPos pos, int done, int all) {
            BlockState s = level.getBlockState(pos);
            if (!(s.getBlock() instanceof Rift)) return;
            int step = Math.max(0, Math.min(STEPS, done * STEPS / Math.max(1, all)));
            if (s.getValue(SEALED) != step) level.setBlock(pos, s.setValue(SEALED, step), 3);
        }

        @Override
        public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
            return net.minecraft.world.level.block.RenderShape.INVISIBLE;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new RiftBlockEntity(pos, state);
        }

        @Override
        public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
            return !level.isClientSide ? null : (l, p, s, be) -> {
                if (!(be instanceof RiftBlockEntity r)) return;
                r.clientTick();
                com.snowikss.fadedworld.client.fx.Soundscape.rift(r);
            };
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            for (int i = 0; i < 4; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = 1.2 + r.nextDouble() * 2.4;
                // dust runs in from all sides
                level.addParticle(ModParticles.DARK_WISP.get(), pos.getX() + 0.5 + Math.cos(a) * d, pos.getY() + 0.2 + r.nextDouble() * 2.5, pos.getZ() + 0.5 + Math.sin(a) * d,
                        -Math.cos(a) * 0.05, 0.01, -Math.sin(a) * 0.05);
            }
        }
    }

    /** The heart of a Citadel. Right-click with a Siege Beacon to start the siege. */
    public static class CitadelHeart extends Block {
        public CitadelHeart(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(BlockState bs, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (player instanceof ServerPlayer sp) {
                ItemStack in = player.getItemInHand(hand);
                if (in.is(ModItems.SIEGE_BEACON.get())) {
                    if (Citadels.startSiege(sp, pos)) in.shrink(1);
                } else {
                    sp.displayClientMessage(Component.literal("Сердце Цитадели. Чтобы отбить её, нужен Осадный маяк.").withStyle(ChatFormatting.DARK_PURPLE), true);
                }
            }
            return InteractionResult.CONSUME;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.6, pos.getY() + 1.1, pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.6, 0, 0.04, 0);
        }
    }

    /** Sphere of Oblivion: full refund of the Rays tree and a new path. */
    public static class Sphere extends net.minecraft.world.item.Item {
        public Sphere(Properties p) {
            super(p);
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                WorldState st = WorldState.get(sp.server);
                Rays.reset(st.player(sp.getUUID()));
                Callings.forget(sp);
                st.setDirty();
                s.shrink(1);
                sp.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX(), sp.getY() + 1, sp.getZ(), 60, 0.4, 0.8, 0.4, 0.1);
                sp.playNotifySound(ModSounds.EVENT_RIFT_CLOSE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.8F);
                sp.sendSystemMessage(Component.literal("Ты забываешь свой путь. Все Лучи вернулись, выбери путь заново.").withStyle(ChatFormatting.LIGHT_PURPLE));
                Rays.sync(sp, true);
            }
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return true;
        }
    }

    private EventBlocks() {}
}
