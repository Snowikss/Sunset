package com.snowikss.fadedworld.game;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The blade of Darkness: use steps through the shadow behind an enemy; the one with the bell's tongue tolls instead. */
public class DarkBladeItem extends SwordItem {
    public final boolean bell;

    public DarkBladeItem(Tier tier, boolean bell, Properties p) {
        super(tier, 3, -2.4F, p);
        this.bell = bell;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
        // with nobody to step to, the lantern or the shield in the other hand must still work
        if (!bell && ShardArts.aimed(p) == null) return InteractionResultHolder.pass(s);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        ServerPlayer sp = (ServerPlayer) p;
        if (!(bell ? ShardArts.toll(sp) : ShardArts.step(sp))) return InteractionResultHolder.fail(s);
        boolean quick = ShardArmorItem.worn(p, ShardArmorItem.Side.DUSK) == 4;
        p.getCooldowns().addCooldown(this, bell ? (quick ? 160 : 220) : (quick ? 100 : 160));
        s.hurtAndBreak(2, p, x -> x.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        return InteractionResultHolder.success(s);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Силён против теней, но копит озабоченность").withStyle(ChatFormatting.DARK_PURPLE));
        if (bell) {
            tip.add(Component.literal("ПКМ: ударить в язык. Враги вокруг глохнут").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("  и теряют тебя, а удары по ним сильнее").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tip.add(Component.literal("ПКМ по врагу: шагнуть ему за спину").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("  Первый удар после шага сильнее").withStyle(ChatFormatting.DARK_GRAY));
        }
        tip.add(Component.literal("За Стеной не искажается").withStyle(ChatFormatting.DARK_GRAY));
    }
}
