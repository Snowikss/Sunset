package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Distiller: turns Darkness into Light and back, with losses. Right-click holding the input.
 * 3 Darkness shards -> 2 Light shards; 3 Light shards -> 2 Darkness shards; 4 Smoldering Embers -> 1 Light shard.
 */
public class DistillerBlock extends Block {
    public DistillerBlock(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack in = player.getItemInHand(hand);
        Item out;
        int need, give;
        if (in.is(ModItems.DARK_SHARD.get())) {
            out = ModItems.LIGHT_SHARD.get(); need = 3; give = 2;
        } else if (in.is(ModItems.LIGHT_SHARD.get())) {
            out = ModItems.DARK_SHARD.get(); need = 3; give = 2;
        } else if (in.is(ModItems.SMOLDERING_EMBER.get())) {
            out = ModItems.LIGHT_SHARD.get(); need = 4; give = 1;
        } else {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.literal("Куб берёт осколки Тьмы, осколки Света или тлеющие угольки.").withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int batches = in.getCount() / need;
        if (batches == 0) {
            player.displayClientMessage(Component.literal("Нужно хотя бы " + need + " шт.").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        in.shrink(batches * need);
        if (give == 2 && Rays.has(player, "ls2")) give = 3;
        Block.popResource(level, pos.above(), new ItemStack(out, batches * give));
        ServerLevel sl = (ServerLevel) level;
        boolean toLight = out == ModItems.LIGHT_SHARD.get();
        sl.sendParticles(toLight ? ModParticles.LIGHT_MOTE.get() : ModParticles.DARK_WISP.get(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.2, 0.3, 0.2, 0.03);
        level.playSound(null, pos, ModSounds.MACHINE_DUSK.get(), SoundSource.BLOCKS, 1.2F, toLight ? 1.2F : 0.75F);
        return InteractionResult.CONSUME;
    }
}
