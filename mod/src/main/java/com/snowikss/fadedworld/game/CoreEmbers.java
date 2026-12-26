package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * «Уголёк Ядра»: a piece of home its Keeper sets down beyond the Wall. While it burns, anybody may stand around it,
 * and the Keeper's own strength works there. Burnt out, it takes half of another Keeper's life to light it again.
 */
public final class CoreEmbers {
    /** One step of the fire. */
    private static final int STEP = 30;

    private static final class Ember {
        final int reach;
        long seen;
        int spent;

        Ember(int reach) {
            this.reach = reach;
        }
    }

    private static final Map<BlockPos, Ember> LIVE = new HashMap<>();
    private static final Map<UUID, BlockPos> LAST = new HashMap<>();
    private static long now;

    static boolean near(Vec3 at, double most) {
        for (Map.Entry<BlockPos, Ember> e : LIVE.entrySet()) {
            double d = Math.min(most, e.getValue().reach);
            if (Math.abs(at.y - e.getKey().getY()) < 12 && e.getKey().distToCenterSqr(at.x, e.getKey().getY() + 0.5, at.z) < d * d) return true;
        }
        return false;
    }

    /** Whether this point is in the warmth of a burning ember. */
    static boolean warms(Vec3 at) {
        return !LIVE.isEmpty() && near(at, 100);
    }

    /** An ember whose place is not loaded any longer does not count. */
    static void everySecond(ServerLevel level, WorldState s) {
        now++;
        LIVE.values().removeIf(e -> now - e.seen > 3);
    }

    public static void clear() {
        LIVE.clear();
        LAST.clear();
        now = 0;
    }

    static String selfTest(ServerLevel level) {
        BlockPos at = new BlockPos(0, 300, 0);
        Ember e = new Ember(8);
        e.seen = now;
        LIVE.put(at, e);
        String out = warms(new Vec3(6, 301, 0)) + " " + warms(new Vec3(10, 301, 0));
        LIVE.remove(at);
        return out;
    }

    public static class EmberBlock extends Block {
        /** Steps of fire left, 0 = out. */
        public static final IntegerProperty FIRE = IntegerProperty.create("fire", 0, 12);
        public static final BooleanProperty WIDE = BooleanProperty.create("wide");
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 11, 13);

        public EmberBlock(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FIRE, 6).setValue(WIDE, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FIRE, WIDE);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        @Override
        public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
            return Block.canSupportCenter(l, p.below(), net.minecraft.core.Direction.UP);
        }

        private static int reach(BlockState s) {
            return s.getValue(WIDE) ? 12 : 8;
        }

        @Override
        public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(s, level, pos, old, moving);
            if (level instanceof ServerLevel sl && s.getValue(FIRE) > 0) {
                Ember e = LIVE.computeIfAbsent(pos.immutable(), k -> new Ember(reach(s)));
                e.seen = now;
                if (!old.is(this) || old.getValue(FIRE) == 0) {
                    sl.scheduleTick(pos, this, 20);
                    Callings.scorch(sl, pos, reach(s) / 2, 200, 200, true);
                    Ambience.fx(sl, FxPacket.Kind.LIGHT_RING, pos, reach(s), 48);
                    sl.playSound(null, pos, ModSounds.ITEM_BEACON.get(), SoundSource.BLOCKS, 1, 0.8F);
                }
            }
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moving) {
            super.onRemove(s, level, pos, next, moving);
            if (!next.is(this) || next.getValue(FIRE) == 0) LIVE.remove(pos);
        }

        /** Once a second while it burns. The game keeps this rhythm over a restart by itself. */
        @Override
        public void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
            int fire = s.getValue(FIRE);
            if (fire == 0) return;
            Ember e = LIVE.computeIfAbsent(pos.immutable(), k -> new Ember(reach(s)));
            e.seen = now;
            level.scheduleTick(pos, this, 20);
            double a = random.nextDouble() * Math.PI * 2, r = e.reach - 0.3;
            for (int i = 0; i < 10; i++, a += Math.PI / 5) {
                double x = pos.getX() + 0.5 + Math.cos(a) * r, z = pos.getZ() + 0.5 + Math.sin(a) * r;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, pos.getY() + 0.3 + random.nextDouble(), z, 1, 0.1, 0.2, 0.1, 0.004);
            }
            if (++e.spent < STEP) return;
            e.spent = 0;
            level.setBlock(pos, s.setValue(FIRE, fire - 1), 3);
            if (fire == 2) near(level, pos, e.reach, "Уголёк догорает. Осталось полминуты.");
            if (fire == 1) {
                level.playSound(null, pos, ModSounds.CANDLE_OUT.get(), SoundSource.BLOCKS, 1, 0.8F);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.02);
                near(level, pos, e.reach, "Уголёк погас. Другой игрок может зажечь его, отдав половину своей жизни.");
            }
        }

        private static void near(ServerLevel level, BlockPos pos, double r, String text) {
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(Vec3.atCenterOf(pos)) < r * r * 4) p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.AQUA), true);
            }
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || s.getValue(FIRE) > 0) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            String no = null;
            if (Callings.is(p, Rays.Branch.KEEPER)) no = "Себя он уже отдал. Зажечь Уголёк может только кто-то другой.";
            else if (p.getHealth() <= p.getMaxHealth() / 2 + 0.5F) no = "На это нужно больше половины жизни.";
            if (no != null) {
                p.displayClientMessage(Component.literal(no).withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.CONSUME;
            }
            p.setHealth(p.getHealth() - p.getMaxHealth() / 2);
            p.serverLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.8F, 0.8F);
            Callings.line(p.serverLevel(), p.position().add(0, 1.1, 0), Vec3.atCenterOf(pos), ModParticles.LIGHT_MOTE.get(), 0.3);
            level.setBlock(pos, s.setValue(FIRE, s.getValue(WIDE) ? 12 : 6), 3);
            return InteractionResult.CONSUME;
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (s.getValue(FIRE) == 0) {
                if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 0, 0.02, 0);
                return;
            }
            level.addParticle(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5 + r.nextGaussian() * 0.15, pos.getY() + 0.7, pos.getZ() + 0.5 + r.nextGaussian() * 0.15, 0, 0.03, 0);
            if (r.nextInt(2) == 0) level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5 + r.nextGaussian() * 0.12, pos.getY() + 0.65, pos.getZ() + 0.5 + r.nextGaussian() * 0.12, 0, 0.01, 0);
        }
    }

    public static class EmberItem extends BlockItem {
        public EmberItem(Block b, Properties p) {
            super(b, p);
        }

        @Override
        public InteractionResult place(BlockPlaceContext c) {
            if (!(c.getPlayer() instanceof ServerPlayer p)) return c.getLevel().isClientSide ? InteractionResult.CONSUME : InteractionResult.FAIL;
            WorldState s = WorldState.get(p.server);
            String no = null;
            if (!Callings.is(p, Rays.Branch.KEEPER)) no = "Он гаснет в твоих руках. Уголёк слушается только Хранителя Ядра.";
            else if (s.corePos == null || s.phase.ordinal() < Phase.GATHERING.ordinal() || p.level().dimension() != Level.OVERWORLD || Border.distToCenter(s, Vec3.atCenterOf(c.getClickedPos())) <= s.radius) {
                no = "Здесь и так светло. Уголёк нужен по ту сторону Стены.";
            }
            if (no != null) {
                p.displayClientMessage(Component.literal(no).withStyle(ChatFormatting.GRAY), true);
                p.inventoryMenu.sendAllDataToRemote();
                return InteractionResult.FAIL;
            }
            BlockPos at = c.getClickedPos();
            InteractionResult done = super.place(c);
            if (done.consumesAction()) {
                // One ember to a Keeper: the one before goes out.
                BlockPos before = LAST.put(p.getUUID(), at.immutable());
                if (before != null && !before.equals(at) && p.serverLevel().isLoaded(before)) {
                    BlockState old = p.serverLevel().getBlockState(before);
                    if (old.is(ModBlocks.CORE_EMBER.get())) p.serverLevel().setBlock(before, old.setValue(EmberBlock.FIRE, 0), 3);
                }
            }
            return done;
        }

        @Override
        @Nullable
        protected BlockState getPlacementState(BlockPlaceContext c) {
            BlockState s = super.getPlacementState(c);
            if (s == null) return null;
            boolean wide = c.getPlayer() instanceof ServerPlayer p && Rays.has(p, "k4");
            return s.setValue(EmberBlock.WIDE, wide).setValue(EmberBlock.FIRE, wide ? 12 : 6);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Кусочек дома. Ставится за Стеной, горит три минуты.").withStyle(ChatFormatting.AQUA));
            tip.add(Component.literal("Вокруг него можно стоять всем. Только для Хранителя Ядра.").withStyle(ChatFormatting.GRAY));
        }
    }

    private CoreEmbers() {}
}
