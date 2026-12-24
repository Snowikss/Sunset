package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.entity.GuideEntity;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** A bowl of old oil on the floor of a hall. Any fire lights it for a while; put out, it has to cool down before it burns again. */
public class LureBowlBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty SPENT = BooleanProperty.create("spent");
    private static final int BURNS = 500, COOLS = 240;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 10, 15);

    public LureBowlBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(SPENT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT, SPENT);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        ItemStack s = p.getItemInHand(hand);
        if (!GuideEntity.isFire(s) && !LightItems.isHandLight(s)) {
            if (hand == InteractionHand.OFF_HAND && !level.isClientSide && !state.getValue(LIT)) p.displayClientMessage(LightFolk.quiet("Масло. Нужен огонь."), true);
            return InteractionResult.PASS;
        }
        if (state.getValue(LIT)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (state.getValue(SPENT)) {
            p.displayClientMessage(LightFolk.quiet("Чаша ещё чадит. Пусть остынет."), true);
            return InteractionResult.CONSUME;
        }
        if (s.is(Items.FLINT_AND_STEEL)) s.hurtAndBreak(1, p, q -> q.broadcastBreakEvent(hand));
        light((ServerLevel) level, pos);
        return InteractionResult.CONSUME;
    }

    public static void light(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.LURE_BOWL.get().defaultBlockState().setValue(LIT, true), 3);
        level.playSound(null, pos, ModSounds.GUIDE_LAMP.get(), SoundSource.BLOCKS, 1.2F, 0.7F);
        level.scheduleTick(pos, ModBlocks.LURE_BOWL.get(), BURNS);
    }

    /** Blown out or burnt down by wings. */
    public static void spend(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.LURE_BOWL.get().defaultBlockState().setValue(SPENT, true), 3);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.7F);
        level.scheduleTick(pos, ModBlocks.LURE_BOWL.get(), COOLS);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        if (state.getValue(LIT)) spend(level, pos);
        else if (state.getValue(SPENT)) level.setBlock(pos, defaultBlockState(), 3);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        double x = pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.5, z = pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.5;
        if (state.getValue(LIT)) {
            level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 0.7, z, 0, 0.03, 0);
            level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 1.1, z, 0, 0.04, 0);
            if (r.nextInt(6) == 0) level.playLocalSound(x, pos.getY() + 0.5, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.7F, 0.8F, false);
        } else if (state.getValue(SPENT)) level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 0.7, z, 0, 0.03, 0);
    }

    static boolean selfTest() {
        BlockState s = ModBlocks.LURE_BOWL.get().defaultBlockState();
        return !s.getValue(LIT) && s.setValue(LIT, true).getLightEmission() > 10;
    }
}
