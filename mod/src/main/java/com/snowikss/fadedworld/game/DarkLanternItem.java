package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Darkness lantern: shadows notice you only up close (about 4 blocks), you can step beyond the Wall
 * while it burns, but Darkness grows faster while anyone holds it. Refill: right-click with Darkness shards in the other hand.
 * What it does on a held click and on sneak + click: {@link DarkLanternArts}.
 */
public class DarkLanternItem extends Item {
    public DarkLanternItem(Properties p) {
        super(p.durability(300));
    }

    /** 0 burns, 0.5 runs low, 1 is out: with the last point left it no longer opens the Wall. */
    public static float drained(ItemStack s) {
        int left = s.getMaxDamage() - 1 - s.getDamageValue();
        return left <= 0 ? 1 : left <= s.getMaxDamage() * 0.3F ? 0.5F : 0;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!player.isShiftKeyDown() && other.is(ModItems.DARK_SHARD.get()) && s.getDamageValue() > 0) {
            if (!level.isClientSide) {
                other.shrink(1);
                s.setDamageValue(Math.max(0, s.getDamageValue() - 100));
                level.playSound(null, player.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.0F, 0.6F);
            }
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
        if (player.isShiftKeyDown()) {
            if (level.isClientSide) return InteractionResultHolder.success(s);
            return DarkLanternArts.stepBack((ServerPlayer) player, s) ? InteractionResultHolder.success(s) : InteractionResultHolder.fail(s);
        }
        if (!DarkLanternArts.canHide(player, s)) return InteractionResultHolder.fail(s);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(s);
    }

    /** Its fire feeds on shadows: whoever strikes one down with the lantern itself in hand gets ten seconds back. */
    static void feed(Player killer) {
        ItemStack s = killer.getMainHandItem();
        if (s.is(ModItems.DARK_LANTERN.get())) s.setDamageValue(Math.max(0, s.getDamageValue() - 10));
    }

    /** In the main hand it is a weapon too. */
    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot slot, ItemStack s) {
        if (slot != net.minecraft.world.entity.EquipmentSlot.MAINHAND) return super.getAttributeModifiers(slot, s);
        var add = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION;
        return com.google.common.collect.ImmutableMultimap.<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>builder()
                .put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Dark lantern", 5, add))
                .put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_UUID, "Dark lantern", -2.4, add))
                .build();
    }

    @Override
    public int getUseDuration(ItemStack s) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return UseAnim.BLOCK;
    }

    /** The fire goes down while the button is held; that is still the same lantern. */
    @Override
    public boolean canContinueUsing(ItemStack was, ItemStack now) {
        return ItemStack.isSameItem(was, now);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack s, int left) {
        if (user instanceof ServerPlayer p) DarkLanternArts.hideTick(p, s, getUseDuration(s) - left);
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (holder instanceof Player p) DarkLanternArts.trail(p);
    }

    @Override
    public boolean isValidRepairItem(ItemStack s, ItemStack repair) {
        return repair.is(ModItems.DARK_SHARD.get());
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Тени замечают тебя только вблизи").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Пускает за Стену Тьмы, пока горит: " + (s.getMaxDamage() - s.getDamageValue()) + " с").withStyle(ChatFormatting.GRAY));
        tip.addAll(DarkLanternArts.tooltip());
        tip.add(Component.literal("Им можно бить: тень, добитая фонарём, даёт +10 с огня").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Пока он в руке, Тьма растёт быстрее").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Пополнить: ПКМ с осколком Тьмы во второй руке (+100 с)").withStyle(ChatFormatting.DARK_GRAY));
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
