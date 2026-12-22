package com.snowikss.fadedworld.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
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
        if (c == HopperScreen.class) {
            var cs = (HopperScreen) s;
            return new FadedChestScreen<>(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == DispenserScreen.class) {
            var cs = (DispenserScreen) s;
            return new FadedChestScreen<>(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == BrewingStandScreen.class) {
            var cs = (BrewingStandScreen) s;
            return new FadedSimpleStations.Brewing(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == GrindstoneScreen.class) {
            var cs = (GrindstoneScreen) s;
            return new FadedSimpleStations.Grindstone(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == SmithingScreen.class) {
            var cs = (SmithingScreen) s;
            return new FadedSimpleStations.Smithing(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == CartographyTableScreen.class) {
            var cs = (CartographyTableScreen) s;
            return new FadedSimpleStations.Cartography(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == AnvilScreen.class) {
            var cs = (AnvilScreen) s;
            return new FadedMagicStations.Anvil(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == EnchantmentScreen.class) {
            var cs = (EnchantmentScreen) s;
            return new FadedMagicStations.Enchanting(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == StonecutterScreen.class) {
            var cs = (StonecutterScreen) s;
            return new FadedMagicStations.Stonecutter(cs.getMenu(), inv, cs.getTitle());
        }
        if (c == BeaconScreen.class) {
            var cs = (BeaconScreen) s;
            return new FadedMagicStations.Beacon(cs.getMenu(), inv, cs.getTitle());
        }
        return null;
    }

    private static <M extends net.minecraft.world.inventory.AbstractFurnaceMenu> Screen furnace(AbstractFurnaceScreen<M> s, net.minecraft.world.entity.player.Inventory inv) {
        return new FadedFurnaceScreen<>(s.getMenu(), inv, s.getTitle());
    }

    private FadedScreens() {}
}
