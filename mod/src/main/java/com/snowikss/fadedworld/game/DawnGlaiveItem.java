package com.snowikss.fadedworld.game;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The glaive of Dawn: slow, reaches far, every blow heats the ember in it. Held use and release spends the heat:
 * a wide sweep of light, or, for the one with the moth's wing, a leap that comes down with it.
 */
public class DawnGlaiveItem extends SwordItem {
    public static final int MAX_HEAT = 5, LEAST = 2, WINDUP = 8;
    private static final int COOLS = 20 * 15;
    private static final UUID REACH = UUID.fromString("a2c8f3d4-0b7e-4c55-8a36-6f1e92d7b510");

    public final boolean winged;
    private Multimap<Attribute, AttributeModifier> longer;

    public DawnGlaiveItem(Tier tier, boolean winged, Properties p) {
        super(tier, 4, -2.8F, p);
        this.winged = winged;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        var base = super.getDefaultAttributeModifiers(slot);
        if (slot != EquipmentSlot.MAINHAND) return base;
        if (longer == null) {
            longer = ImmutableMultimap.<Attribute, AttributeModifier>builder().putAll(base)
                    .put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(REACH, "Glaive reach", 1.0, AttributeModifier.Operation.ADDITION)).build();
        }
        return longer;
    }

    /** The ember cools when nothing was struck for a while. */
    public static int heat(ItemStack s, Level level) {
        var tag = s.getTag();
        if (tag == null || !tag.contains("Heat")) return 0;
        long age = level.getGameTime() - tag.getLong("HeatAt");
        return age < 0 || age > COOLS ? 0 : Math.min(MAX_HEAT, tag.getInt("Heat"));
    }

    public static void setHeat(ItemStack s, Level level, int heat) {
        s.getOrCreateTag().putInt("Heat", Math.min(MAX_HEAT, heat));
        s.getOrCreateTag().putLong("HeatAt", level.getGameTime());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
        if (heat(s, level) < LEAST) {
            if (p instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal("Глефа остыла. Разогрей её ударами.").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.pass(s);      // the other hand may still act
        }
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public void releaseUsing(ItemStack s, Level level, LivingEntity who, int left) {
        if (!(who instanceof ServerPlayer p) || getUseDuration(s) - left < WINDUP) return;
        int heat = heat(s, level);
        if (heat < LEAST) return;
        setHeat(s, level, 0);
        if (winged) ShardArts.leap(p, heat);
        else ShardArts.sweep(p, heat);
        p.getCooldowns().addCooldown(this, 30);
        s.hurtAndBreak(2, p, x -> x.broadcastBreakEvent(InteractionHand.MAIN_HAND));
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (winged && holder instanceof ServerPlayer p) ShardArts.leapTick(p);
    }

    @Override
    public int getUseDuration(ItemStack s) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return UseAnim.BOW;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int heat = level == null ? 0 : heat(s, level);
        tip.add(Component.literal("Жар: " + "◆".repeat(heat) + "◇".repeat(MAX_HEAT - heat)).withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("Каждый удар разогревает глефу").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(winged ? "Зажми и отпусти ПКМ: взлететь и рухнуть светом" : "Зажми и отпусти ПКМ: широкий взмах светом").withStyle(ChatFormatting.YELLOW));
        tip.add(Component.literal("Чем больше жара, тем сильнее. Без ударов остывает").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** The heat is written into its data with every blow. */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack was, ItemStack now) {
        return !now.is(was.getItem());
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack was, ItemStack now, boolean slotChanged) {
        return slotChanged || !now.is(was.getItem());
    }

    @Override
    public boolean canContinueUsing(ItemStack was, ItemStack now) {
        return ItemStack.isSameItem(was, now);
    }
}
