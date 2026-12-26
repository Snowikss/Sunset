package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.PackPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The scout's pack in its own place on the back: 27 cells, opened with a key. The worn pack lies in the player's
 * persistent data, so it stays through death like everything else. The Darkness does not reach what is inside.
 */
public final class Packs {
    public static final int SLOTS = 27;
    private static final String KEY = "fadedworld_pack", ITEMS = "fw_items";

    private static CompoundTag root(Player p) {
        CompoundTag pd = p.getPersistentData();
        if (!pd.contains(Player.PERSISTED_NBT_TAG)) pd.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return pd.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** A copy of the pack on the back, or nothing. */
    public static ItemStack worn(Player p) {
        CompoundTag r = root(p);
        return r.contains(KEY) ? ItemStack.of(r.getCompound(KEY)) : ItemStack.EMPTY;
    }

    private static void store(Player p, ItemStack pack) {
        if (pack.isEmpty()) root(p).remove(KEY);
        else root(p).put(KEY, pack.save(new CompoundTag()));
    }

    static void wear(ServerPlayer p, ItemStack pack) {
        store(p, pack);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1, 0.9F);
        tell(p);
    }

    /** What the socket of the inventory screen does: the pack goes on from the cursor, comes off into the bag, or both change places. */
    static void click(ServerPlayer p) {
        ItemStack hand = p.containerMenu.getCarried(), on = worn(p);
        if (hand.getItem() instanceof PackItem) {
            p.containerMenu.setCarried(on);
            wear(p, hand.copyWithCount(1));
        } else if (hand.isEmpty() && !on.isEmpty()) {
            if (p.getInventory().getFreeSlot() < 0) {
                p.displayClientMessage(Component.literal("В сумке нет места для ранца.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            store(p, ItemStack.EMPTY);
            p.getInventory().add(on);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1, 0.8F);
            tell(p);
        }
        p.containerMenu.broadcastChanges();
    }

    // ------------------------------------------------------------------ what lies inside

    private static ListTag items(ItemStack pack) {
        return pack.hasTag() ? pack.getTag().getList(ITEMS, Tag.TAG_COMPOUND) : new ListTag();
    }

    public static int filled(ItemStack pack) {
        return items(pack).size();
    }

    private static void read(ItemStack pack, SimpleContainer to) {
        for (Tag t : items(pack)) {
            CompoundTag s = (CompoundTag) t;
            to.setItem(s.getByte("slot"), ItemStack.of(s));
        }
    }

    private static void write(ItemStack pack, SimpleContainer from) {
        ListTag all = new ListTag();
        for (int i = 0; i < SLOTS; i++) if (!from.getItem(i).isEmpty()) {
            CompoundTag s = from.getItem(i).save(new CompoundTag());
            s.putByte("slot", (byte) i);
            all.add(s);
        }
        if (all.isEmpty()) pack.removeTagKey(ITEMS);
        else pack.getOrCreateTag().put(ITEMS, all);
    }

    /** The cells of the pack on this back; every change is written down at once. */
    private static final class Cells extends SimpleContainer {
        private final ServerPlayer owner;
        private final ItemStack pack;
        private boolean ready;

        Cells(ServerPlayer owner) {
            super(SLOTS);
            this.owner = owner;
            pack = worn(owner);
            read(pack, this);
            ready = true;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!ready) return;
            write(pack, this);
            store(owner, pack);
        }

        @Override
        public boolean stillValid(Player p) {
            return p == owner && p.isAlive() && root(p).contains(KEY);
        }
    }

    /** The menu knows its cells, so that whoever cleans the pack while it is open cleans what is on the screen. */
    private static final class Menu extends ShulkerBoxMenu {
        private final Cells cells;

        Menu(int id, net.minecraft.world.entity.player.Inventory inv, Cells cells) {
            super(id, inv, cells);
            this.cells = cells;
        }
    }

    static void open(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive() || Rescue.isFallen(p.getUUID()) || Cinema.watching(p)) return;
        ItemStack on = worn(p);
        if (on.isEmpty()) {
            p.displayClientMessage(Component.literal("На спине нет ранца.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        // Whatever hangs on the cursor or lies in the crafting cells goes back into the bag, as when any window is closed.
        p.doCloseContainer();
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.7F, 1.2F);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new Menu(id, inv, new Cells(p)), on.getHoverName()));
    }

    // ------------------------------------------------------------------ distortion

    /** Gear put away already distorted is cleaned together with the rest. */
    static void clean(Player p, float amount) {
        if (!(p instanceof ServerPlayer sp) || !root(p).contains(KEY)) return;
        if (sp.containerMenu instanceof Menu m) {
            boolean any = false;
            for (int i = 0; i < SLOTS; i++) {
                ItemStack s = m.cells.getItem(i);
                if (Distortion.get(s) <= 0) continue;
                Distortion.set(s, Distortion.get(s) - amount);
                any = true;
            }
            if (any) m.cells.setChanged();
            return;
        }
        for (Tag t : items(root(p))) {
            CompoundTag tag = ((CompoundTag) t).getCompound("tag");
            float d = tag.getFloat(Distortion.TAG) - amount;
            if (d > 0.01F) tag.putFloat(Distortion.TAG, d);
            else tag.remove(Distortion.TAG);
            if (tag.isEmpty()) ((CompoundTag) t).remove("tag");
        }
    }

    /** The list inside the stored pack itself, not a copy. */
    private static ListTag items(CompoundTag root) {
        return root.getCompound(KEY).getCompound("tag").getList(ITEMS, Tag.TAG_COMPOUND);
    }

    static float worst(Player p) {
        float v = 0;
        if (p.level().isClientSide || !root(p).contains(KEY)) return v;
        for (Tag t : items(root(p))) v = Math.max(v, ((CompoundTag) t).getCompound("tag").getFloat(Distortion.TAG));
        return v;
    }

    // ------------------------------------------------------------------ who wears one

    /** -1 without a pack, otherwise how many cells are taken. */
    private static int look(Player p) {
        ItemStack s = worn(p);
        return s.isEmpty() ? -1 : filled(s);
    }

    static void tell(ServerPlayer p) {
        Net.toAll(new PackPacket(false, Map.of(p.getUUID(), look(p))));
    }

    /** For the inventory screen of the owner. */
    static void tellOwner(ServerPlayer p) {
        Net.to(p, new PackPacket(false, Map.of(p.getUUID(), look(p))));
    }

    static void onLogin(ServerPlayer p) {
        Map<UUID, Integer> all = new HashMap<>();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) all.put(o.getUUID(), look(o));
        all.put(p.getUUID(), look(p));
        Net.to(p, new PackPacket(true, all));
        tell(p);
    }

    /** Server test: things go in and stay, the bag warps and the pack does not, cleaning reaches them, nothing nests, the gear of both sides does not distort. */
    public static String selfTest(MinecraftServer server) {
        ServerPlayer p = FakePlayerFactory.getMinecraft(server.overworld());
        ItemStack before = worn(p), pack = new ItemStack(ModItems.PACK.get());
        store(p, pack);
        Cells c = new Cells(p);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        Distortion.set(pick, 50);
        c.setItem(3, pick);
        c.setItem(26, new ItemStack(Items.IRON_INGOT, 64));
        float worst = worst(p);
        clean(p, 20);
        Cells again = new Cells(p);
        int left = Math.round(Distortion.get(again.getItem(3)));
        clean(p, 100);
        again = new Cells(p);
        boolean same = again.getItem(26).getCount() == 64 && ItemStack.matches(again.getItem(3), new ItemStack(Items.IRON_PICKAXE));
        Menu m = new Menu(1, p.getInventory(), again);
        boolean nests = m.getSlot(0).mayPlace(new ItemStack(ModItems.PACK.get())), takes = m.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND_SWORD));
        int filled = filled(worn(p));
        var bag = p.getInventory();
        bag.clearContent();
        bag.selected = 0;
        bag.setItem(0, new ItemStack(Items.IRON_SWORD));
        bag.setItem(20, new ItemStack(Items.IRON_PICKAXE));
        bag.setItem(21, new ItemStack(Items.RAW_IRON, 5));
        bag.setItem(22, new ItemStack(ModItems.DAWN_GLAIVE.get()));
        Distortion.warp(p, 10);
        String warps = Math.round(Distortion.get(bag.getItem(0))) + " " + Math.round(Distortion.get(bag.getItem(20))) + " " + bag.getItem(21).hasTag() + " "
                + Math.round(Distortion.get(bag.getItem(22))) + " " + Math.round(worst(p));
        bag.clearContent();
        store(p, before);
        ItemStack glaive = new ItemStack(ModItems.DAWN_GLAIVE.get()), mail = new ItemStack(ModItems.armor(ShardArmorItem.Side.DAWN, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE)),
                blade = new ItemStack(ModItems.DARK_BLADE.get()), iron = new ItemStack(Items.IRON_SWORD);
        for (ItemStack s : new ItemStack[]{glaive, mail, blade, iron}) Distortion.set(s, 80);
        boolean proof = Distortion.get(glaive) == 0 && Distortion.get(mail) == 0 && Distortion.get(blade) == 0 && Distortion.get(iron) == 80;
        return "Pack: worst " + Math.round(worst) + ", then " + left + ", same " + same + ", filled " + filled + ", nests " + nests + ", takes " + takes + ", shard gear clean " + proof + ", bag warps " + warps;
    }

    private Packs() {}
}
