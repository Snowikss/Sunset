package com.snowikss.fadedworld.game;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Exists only beyond the Wall. In the light it slips out of the pockets and lies in its owner's Niche again; nothing is lost. */
public class NightBoundItem extends Item {
    private final String use;

    public NightBoundItem(Properties p, String use) {
        super(p);
        this.use = use;
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity who, int slot, boolean held) {
        if (who instanceof ServerPlayer p && p.tickCount % 5 == 0 && !p.isCreative() && !p.isSpectator() && Umbra.lit(p)) Umbra.slip(p, s);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack s, ItemEntity e) {
        if (e.level().isClientSide || e.tickCount % 10 != 0 || e.level() != e.getServer().overworld() || !Umbra.lit(e.getServer(), e.position())) return false;
        if (e.getOwner() instanceof ServerPlayer p) {
            Umbra.slip(p, s);
            e.discard();
            return true;
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(use).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Живёт только за Стеной. На свету вернётся в Нишу.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
