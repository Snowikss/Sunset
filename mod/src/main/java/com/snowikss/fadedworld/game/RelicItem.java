package com.snowikss.fadedworld.game;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class RelicItem extends Item {
    public final Relics.Kind kind;

    public RelicItem(Relics.Kind kind, Properties p) {
        super(p);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) Relics.attach(sp, s, kind);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return Relics.level(stack) >= 2;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int lvl = Relics.level(stack);
        tip.add(Component.literal("Уровень " + lvl + "/" + Relics.MAX_LEVEL).withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal(kind.at(lvl)).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Действует, только когда надета. ПКМ: надеть (3 слота) · улучшение в Кузне").withStyle(ChatFormatting.DARK_GRAY));
    }
}
