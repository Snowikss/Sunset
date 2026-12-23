package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Darkness lantern: shadows notice you only up close (about 4 blocks), you can step beyond the Wall
 * while it burns, but Darkness grows faster while anyone holds it. Refill: right-click with Darkness shards in the other hand.
 */
public class DarkLanternItem extends Item {
    public DarkLanternItem(Properties p) {
        super(p.durability(120));
    }

    /** 0 burns, 0.5 runs low, 1 is out: with the last point left it no longer opens the Wall. */
    public static float drained(ItemStack s) {
        int left = s.getMaxDamage() - 1 - s.getDamageValue();
        return left <= 0 ? 1 : left <= s.getMaxDamage() * 0.3F ? 0.5F : 0;
    }

    /** It burns down every second: the hand must not dip each time. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
        return slotChanged || !old.is(now.getItem());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (other.is(ModItems.DARK_SHARD.get()) && s.getDamageValue() > 0) {
            if (!level.isClientSide) {
                other.shrink(1);
                s.setDamageValue(Math.max(0, s.getDamageValue() - 60));
                level.playSound(null, player.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.0F, 0.6F);
            }
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
        return InteractionResultHolder.pass(s);
    }

    @Override
    public boolean isValidRepairItem(ItemStack s, ItemStack repair) {
        return repair.is(ModItems.DARK_SHARD.get());
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Тени замечают тебя только вблизи").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Пускает за Стену Тьмы, пока горит: " + (s.getMaxDamage() - s.getDamageValue()) + " с").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Пока он в руке, Тьма растёт быстрее").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Пополнить: ПКМ с осколком Тьмы во второй руке").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Burning down changes its data every second: that must not restart digging or replay the raise animation. */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return !newStack.is(oldStack.getItem());
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }
}
