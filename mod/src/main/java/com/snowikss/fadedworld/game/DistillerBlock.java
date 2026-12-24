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

    static boolean takes(ItemStack in) {
        return in.is(ModItems.DARK_SHARD.get()) || in.is(ModItems.LIGHT_SHARD.get()) || in.is(ModItems.SMOLDERING_EMBER.get());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack in = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!takes(in)) {
            player.displayClientMessage(Component.literal("Куб берёт осколки Тьмы, осколки Света или тлеющие угольки.").withStyle(ChatFormatting.GRAY), true);
        } else if (MiniGames.wants(player, hand) && in.getCount() >= (in.is(ModItems.SMOLDERING_EMBER.get()) ? 4 : 3)) {
            MiniGames.start((ServerPlayer) player, MiniGames.Kind.STILL, pos, !in.is(ModItems.LIGHT_SHARD.get()));
        } else if (distil(player, (ServerLevel) level, pos, in, 0)) {
            MiniGames.hint(player, "still", "Присядь и нажми ещё раз, чтобы перегнать своими руками: потерь будет меньше.");
        }
        return InteractionResult.CONSUME;
    }

    /** A careful hand (score 60 and 90 of 100) saves one or two of the lost things, never more than were lost. */
    static boolean distil(Player player, ServerLevel level, BlockPos pos, ItemStack in, int score) {
        boolean ember = in.is(ModItems.SMOLDERING_EMBER.get());
        Item out = in.is(ModItems.LIGHT_SHARD.get()) ? ModItems.DARK_SHARD.get() : ModItems.LIGHT_SHARD.get();
        int need = ember ? 4 : 3, give = ember ? 1 : Rays.has(player, "ls2") ? 3 : 2;
        int batches = in.getCount() / need;
        if (batches == 0) {
            player.displayClientMessage(Component.literal("Нужно хотя бы " + need + " шт.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        in.shrink(batches * need);
        int saved = Math.min(score >= 90 ? 2 : score >= 60 ? 1 : 0, ember ? 2 : batches * (need - give));
        Block.popResource(level, pos.above(), new ItemStack(out, batches * give + (ember ? 0 : saved)));
        if (ember && saved > 0) Block.popResource(level, pos.above(), new ItemStack(ModItems.SMOLDERING_EMBER.get(), saved));
        boolean toLight = out == ModItems.LIGHT_SHARD.get();
        level.sendParticles(toLight ? ModParticles.LIGHT_MOTE.get() : ModParticles.DARK_WISP.get(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20 + saved * 10, 0.2, 0.3, 0.2, 0.03);
        level.playSound(null, pos, ModSounds.MACHINE_DUSK.get(), SoundSource.BLOCKS, 1.2F, toLight ? 1.2F : 0.75F);
        if (saved > 0) player.displayClientMessage(Component.literal("Чистая перегонка: спасено " + saved + ".").withStyle(ChatFormatting.GOLD), true);
        return true;
    }
}
