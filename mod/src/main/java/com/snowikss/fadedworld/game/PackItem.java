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
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/** The scout's pack, see {@link Packs}. What lies in it stays in the item's own tag. */
public class PackItem extends Item {
    public PackItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.success(s);
        if (!Packs.worn(p).isEmpty()) {
            p.displayClientMessage(Component.literal("На спине уже есть ранец.").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(s);
        }
        ItemStack one = s.split(1);
        Packs.wear(p, one);
        p.displayClientMessage(Component.literal("Ранец на спине. Открыть: ").append(Component.keybind("key.fadedworld.pack")).withStyle(ChatFormatting.GOLD), true);
        return InteractionResultHolder.consume(p.getItemInHand(hand));
    }

    /** Neither into itself nor into a shulker box. */
    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("ПКМ: надеть на спину. Открыть: ").append(Component.keybind("key.fadedworld.pack")).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Вещи внутри не искажаются").withStyle(ChatFormatting.GRAY));
        int n = Packs.filled(s);
        if (n > 0) tip.add(Component.literal("Занято: " + n + " из " + Packs.SLOTS).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> out) {
        out.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.snowikss.fadedworld.client.model.PackRenderer.Held.get();
            }
        });
    }
}
