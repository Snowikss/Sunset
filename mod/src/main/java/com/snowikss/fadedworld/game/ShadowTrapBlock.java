package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Shadow trap: put it near the edge of the light. A shadow that comes within 4 blocks is pulled in and turned into
 * a resource (Whisperer: Smoldering Ember, Weeper: Darkness shard). Holds up to 3 of each; right-click to empty.
 * A full trap stops catching. A small "generator" that runs on fear.
 */
public class ShadowTrapBlock extends Block {
    public static final IntegerProperty EMBERS = IntegerProperty.create("embers", 0, 3);
    public static final IntegerProperty SHARDS = IntegerProperty.create("shards", 0, 3);

    public ShadowTrapBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(EMBERS, 0).setValue(SHARDS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(EMBERS, SHARDS);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        level.scheduleTick(pos, this, 20);
        int e = state.getValue(EMBERS), s = state.getValue(SHARDS);
        if (e >= 3 && s >= 3) return;
        for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, new AABB(pos).inflate(DarknessMind.knows(com.snowikss.fadedworld.data.WorldState.get(level.getServer()), "trap") ? 2 : 4))) {
            if (m instanceof com.snowikss.fadedworld.entity.GluttonEntity) continue;      // does not fit
            boolean weeper = m instanceof WeeperEntity;
            if (weeper ? s >= 3 : e >= 3) continue;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.getX(), m.getY() + 1, m.getZ(), 40, 0.3, 0.8, 0.3, 0.1);
            level.sendParticles(ModParticles.DARK_WISP.get(), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 15, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, pos, ModSounds.BUILD_TRAP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            m.discard();
            state = weeper ? state.setValue(SHARDS, s + 1) : state.setValue(EMBERS, e + 1);
            DarknessMind.add(com.snowikss.fadedworld.data.WorldState.get(level.getServer()), "trap", 25);
            level.setBlock(pos, state, 3);
            return;
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int e = state.getValue(EMBERS), s = state.getValue(SHARDS);
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (e + s == 0) {
            player.displayClientMessage(Component.literal("Ловушка пуста. Поставь её ближе к краю света.").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        if (e > 0) Block.popResource(level, pos.above(), new ItemStack(ModItems.SMOLDERING_EMBER.get(), e * 2));
        if (s > 0) Block.popResource(level, pos.above(), new ItemStack(ModItems.DARK_SHARD.get(), s));
        level.setBlock(pos, state.setValue(EMBERS, 0).setValue(SHARDS, 0), 3);
        level.playSound(null, pos, ModSounds.BUILD_TRAP_TAKE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        int n = state.getValue(EMBERS) + state.getValue(SHARDS);
        for (int i = 0; i < n; i++) {
            level.addParticle(ModParticles.DARK_WISP.get(), pos.getX() + r.nextDouble(), pos.getY() + 1.0, pos.getZ() + r.nextDouble(), 0, 0.02, 0);
        }
    }
}
