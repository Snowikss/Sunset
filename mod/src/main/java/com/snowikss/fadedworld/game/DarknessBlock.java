package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Supplier;

/** A block taken by Darkness. A torch or a lantern in hand cleanses it back to its normal self. */
public class DarknessBlock extends Block {
    private final Supplier<Block> clean;

    public DarknessBlock(Properties props, Supplier<Block> clean) {
        super(props);
        this.clean = clean;
    }

    public BlockState cleanState() {
        return clean.get().defaultBlockState();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!LightItems.isHandLight(held)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            cleanse((ServerLevel) level, pos, state, true);
            if (held.getItem() instanceof LightLanternItem) LightLanternItem.useCharge(held, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Permanent cleanse; may drop a Smoldering Ember. */
    public void cleanse(ServerLevel level, BlockPos pos, BlockState state, boolean dropEmber) {
        level.setBlock(pos, cleanState(), 3);
        DarknessGrowth.forgetRevert(pos);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 8, 0.3, 0.05, 0.3, 0.01);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0.01);
        level.playSound(null, pos, ModSounds.DARK_BURN.get(), SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.2F);
        if (dropEmber && level.random.nextDouble() < Config.CLEANSE_EMBER_CHANCE.get()) {
            Block.popResource(level, pos.above(), new ItemStack(ModItems.SMOLDERING_EMBER.get()));
        }
        // Now and then a shard of Darkness is left behind: enough for a first lantern without luck with shadows.
        if (dropEmber && level.random.nextFloat() < 0.12F) {
            Block.popResource(level, pos.above(), new ItemStack(ModItems.DARK_SHARD.get()));
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(12) == 0 && level.getBlockState(pos.above()).isAir()) {
            level.addParticle(ModParticles.DARK_WISP.get(), pos.getX() + r.nextDouble(), pos.getY() + 1.05, pos.getZ() + r.nextDouble(), 0, 0.01, 0);
        }
    }
}
