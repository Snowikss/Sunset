package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.RelicsPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Server side of the buttons on our container screens: sort, take all, quick stack, relic sockets. */
public final class InvTools {

    public static void handle(ServerPlayer sp, String action, int containerId, int arg) {
        AbstractContainerMenu menu = sp.containerMenu;
        switch (action) {
            case "relics" -> {
                sendRelics(sp);
                Packs.tellOwner(sp);
            }
            case "packopen" -> Packs.open(sp);
            case "pack" -> {
                if (menu == sp.inventoryMenu) Packs.click(sp);
            }
            case "relictake" -> {
                Relics.take(sp, arg, false);
                sendRelics(sp);
            }
            case "relicput" -> {
                ItemStack carried = menu.getCarried();
                if (carried.getItem() instanceof RelicItem r) {
                    Relics.attach(sp, carried, r.kind);
                    menu.broadcastChanges();
                }
                sendRelics(sp);
            }
            case "sortbag" -> {
                if (menu.containerId != containerId) return;
                Inventory inv = sp.getInventory();
                List<Slot> bag = new ArrayList<>();
                for (Slot s : menu.slots) if (s.container == inv && s.getContainerSlot() >= 9 && s.getContainerSlot() < 36) bag.add(s);
                sort(bag);
                menu.broadcastChanges();
            }
            case "sortbox" -> {
                if (!isBox(menu, containerId)) return;
                sort(boxSlots(sp, menu));
                menu.broadcastChanges();
            }
            case "takeall" -> {
                if (!isBox(menu, containerId)) return;
                for (Slot s : boxSlots(sp, menu)) if (s.hasItem()) menu.quickMoveStack(sp, s.index);
                menu.broadcastChanges();
            }
            case "deposit" -> {
                // Quick stack: bag items (not the belt) that the box already holds go into it.
                if (!isBox(menu, containerId)) return;
                List<Slot> box = boxSlots(sp, menu);
                for (Slot s : menu.slots) {
                    if (s.container != sp.getInventory() || s.getContainerSlot() < 9 || s.getContainerSlot() >= 36 || !s.hasItem()) continue;
                    ItemStack st = s.getItem();
                    boolean known = box.stream().anyMatch(b -> ItemStack.isSameItem(b.getItem(), st));
                    if (known) menu.quickMoveStack(sp, s.index);
                }
                menu.broadcastChanges();
            }
            default -> { }
        }
    }

    private static boolean isBox(AbstractContainerMenu menu, int id) {
        return menu.containerId == id && (menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu
                || menu instanceof net.minecraft.world.inventory.HopperMenu || menu instanceof net.minecraft.world.inventory.DispenserMenu);
    }

    private static List<Slot> boxSlots(ServerPlayer sp, AbstractContainerMenu menu) {
        List<Slot> out = new ArrayList<>();
        for (Slot s : menu.slots) if (s.container != sp.getInventory()) out.add(s);
        return out;
    }

    /** Merges equal stacks and lays them out by item id, largest piles first. */
    private static void sort(List<Slot> slots) {
        List<ItemStack> merged = new ArrayList<>();
        for (Slot s : slots) {
            ItemStack st = s.getItem().copy();
            if (st.isEmpty()) continue;
            for (ItemStack m : merged) {
                if (st.isEmpty()) break;
                if (ItemStack.isSameItemSameTags(m, st) && m.getCount() < m.getMaxStackSize()) {
                    int move = Math.min(st.getCount(), m.getMaxStackSize() - m.getCount());
                    m.grow(move);
                    st.shrink(move);
                }
            }
            if (!st.isEmpty()) merged.add(st);
        }
        merged.sort(Comparator.<ItemStack, String>comparing(st -> BuiltInRegistries.ITEM.getKey(st.getItem()).toString())
                .thenComparing(st -> -st.getCount()));
        for (int i = 0; i < slots.size(); i++) slots.get(i).set(i < merged.size() ? merged.get(i) : ItemStack.EMPTY);
    }

    public static void sendRelics(ServerPlayer sp) {
        Net.to(sp, new RelicsPacket(Relics.worn(sp)));
    }

    private InvTools() {}
}
