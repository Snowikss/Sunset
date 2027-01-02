package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.client.model.CoreShape;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The one Core of the server. Unbreakable; all its data lives in {@link WorldState}. */
public class CoreBlock extends Block implements EntityBlock {
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 4);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public CoreBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(GLOW, 0));
    }

    public static int lightFor(int glow) {
        return switch (glow) {
            case 0 -> 3;
            case 1 -> 8;
            case 2 -> 11;
            case 3 -> 13;
            default -> 15;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(GLOW);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoreBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            CoreManager.onUse(sp, hand);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer sp && !level.isClientSide) Capers.poke(sp);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || level.getServer() == null) return;
        WorldState ws = WorldState.get(level.getServer());
        if (level != level.getServer().overworld() || (ws.corePos != null && !ws.corePos.equals(pos)
                && level.getBlockState(ws.corePos).getBlock() instanceof CoreBlock)) {
            level.removeBlock(pos, false);
            if (placer instanceof Player p) p.displayClientMessage(Component.literal("Ядро может быть только одно.").withStyle(ChatFormatting.RED), true);
            return;
        }
        ws.corePos = pos.immutable();
        ws.setDirty();
        CoreManager.updateCache(ws);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        int glow = state.getValue(GLOW);
        double x = pos.getX() + 0.5, y = pos.getY() + CoreShape.center(glow, 0), z = pos.getZ() + 0.5;
        float size = CoreShape.radius(glow);
        if (glow == 0) {
            if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, x + r.nextGaussian() * 0.1, y + size, z + r.nextGaussian() * 0.1, 0, 0.02, 0);
            return;
        }
        for (int i = 0; i < glow * 2; i++) {
            // sparks leave the surface of the sphere
            double a = r.nextDouble() * Math.PI * 2, up = r.nextDouble() * 1.4 - 0.4, w = Math.sqrt(1 - up * up);
            level.addParticle(r.nextInt(4) == 0 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
                    x + Math.cos(a) * w * size, y + up * size, z + Math.sin(a) * w * size,
                    Math.cos(a) * w * 0.012, 0.01 + r.nextDouble() * 0.02, Math.sin(a) * w * 0.012);
        }
        if (glow >= 2 && r.nextInt(3) == 0) {
            level.addParticle(ModParticles.LIGHT_MOTE.get(), x + r.nextGaussian() * size, y + r.nextDouble() * size, z + r.nextGaussian() * 0.6, 0, 0.02, 0);
        }
    }
}
