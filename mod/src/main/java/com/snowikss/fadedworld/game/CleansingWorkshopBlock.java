package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** Cleansing Workshop: removes distortion at once for Light shards (1 per 25%), and slowly cleans gear of everyone within 5 blocks. */
public class CleansingWorkshopBlock extends Block {
    public CleansingWorkshopBlock(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult use(BlockState bs, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack in = player.getItemInHand(hand);
        float d = Distortion.get(in);
        if (d <= 0) {
            player.displayClientMessage(Component.literal("Положи сюда искажённый инструмент или броню (ПКМ с ним в руке).").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        int cost = (int) Math.ceil(d / 25F);
        int have = 0;
        for (ItemStack s : player.getInventory().items) if (s.is(ModItems.LIGHT_SHARD.get())) have += s.getCount();
        if (have < cost) {
            player.displayClientMessage(Component.literal("Нужно осколков Света: " + cost + " (искажение " + Math.round(d) + "%).").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        int left = cost;
        for (ItemStack s : player.getInventory().items) {
            if (left <= 0) break;
            if (!s.is(ModItems.LIGHT_SHARD.get())) continue;
            int t = Math.min(left, s.getCount());
            s.shrink(t);
            left -= t;
        }
        Distortion.set(in, 0);
        level.playSound(null, pos, ModSounds.BUILD_CLEANSE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        ((ServerLevel) level).sendParticles(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 25, 0.25, 0.3, 0.25, 0.03);
        player.displayClientMessage(Component.literal("Очищено.").withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
        level.scheduleTick(pos, this, 20);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(5))) Distortion.cleanAll(p, 2F);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(2) == 0) level.addParticle(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 1.05, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.02, 0);
    }
}
