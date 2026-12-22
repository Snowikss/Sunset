package com.snowikss.fadedworld.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Swaps vanilla container screens for ours. Only exact vanilla classes, so other mods' screens stay as they are. */
@OnlyIn(Dist.CLIENT)
public final class FadedScreens {

    public static Screen replace(Screen s) {
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.player == null || !SlotMover.works()) return null;
        var inv = mc.player.getInventory();
        Class<?> c = s.getClass();
        if (c == InventoryScreen.class) return new KeeperInventoryScreen(mc.player);
        if (c == ContainerScreen.class) {
            var cs = (ContainerScreen) s;
            return new FadedChestScreen<>(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == ShulkerBoxScreen.class) {
            var cs = (ShulkerBoxScreen) s;
            return new FadedChestScreen<>(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == CraftingScreen.class) {
            var cs = (CraftingScreen) s;
            return new FadedCraftingScreen(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == FurnaceScreen.class || c == BlastFurnaceScreen.class || c == SmokerScreen.class) {
            return furnace((AbstractFurnaceScreen<?>) s, inv);
        }
        return null;
    }

    private static <M extends net.minecraft.world.inventory.AbstractFurnaceMenu> Screen furnace(AbstractFurnaceScreen<M> s, net.minecraft.world.entity.player.Inventory inv) {
        return new FadedFurnaceScreen<>(s.getMenu(), inv, s.getTitle());
    }

    private FadedScreens() {}
}
