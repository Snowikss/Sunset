package com.snowikss.fadedworld.client.ui;

import com.snowikss.fadedworld.client.HudOverlay;
import com.snowikss.fadedworld.client.KeeperBookScreen;
import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.game.Distortion;
import com.snowikss.fadedworld.game.RelicItem;
import com.snowikss.fadedworld.game.Relics;
import com.snowikss.fadedworld.client.ClientEvents;
import com.snowikss.fadedworld.client.model.PackRenderer;
import com.snowikss.fadedworld.game.PackItem;
import com.snowikss.fadedworld.game.Packs;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.RaysActionPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * The Keeper's gear: the Keeper with armour, off hand and relics; the Bag with search and sorting;
 * the Fusion circle (2x2 crafting around the result); the Belt (hotbar). Tabs lead to the Book and the Rays.
 */
@OnlyIn(Dist.CLIENT)
public class KeeperInventoryScreen extends FadedContainerScreen<InventoryMenu> {
    /** Worn relics as "KIND:level", sent by the server when the screen opens or a relic changes. */
    public static List<String> relics = List.of();

    private final Player player;
    private int packX, packY, kw, bx, bagW, fx, fw, cx, cy, total;

    public KeeperInventoryScreen(Player player) {
        super(player.inventoryMenu, player.getInventory(), Component.literal("Снаряжение"));
        this.player = player;
    }

    @Override
    protected void layout() {
        boolean compact = width < 446;
        pitch = compact ? 18 : 20;
        kw = compact ? 106 : 118;
        bx = kw + 8;
        int grid = 8 * pitch + 16;
        bagW = grid + 18;
        fx = bx + bagW + 8;
        fw = compact ? 90 : 100;
        total = fx + fw;
        cx = fx + fw / 2;
        cy = 78;
        imageWidth = total;
        imageHeight = 216;
        panels.add(new Panel(0, 24, kw, 192, "Хранитель"));
        panels.add(new Panel(bx, 24, bagW, 108, "Сумка"));
        panels.add(new Panel(fx, 24, fw, 108, "Сплавка"));
        panels.add(new Panel(bx, 142, total - bx, 74, "Пояс"));
        int gx = bx + 9;
        placeBag(gx, 40, bx + (total - bx - grid) / 2, 160);
        // Armour (head..feet) down the left side, off hand on the right of the figure.
        for (int k = 0; k < 4; k++) {
            place(InventoryMenu.ARMOR_SLOT_START + k, 9, 40 + k * 22);
            round.add(InventoryMenu.ARMOR_SLOT_START + k);
        }
        place(InventoryMenu.SHIELD_SLOT, kw - 24, 106);
        round.add(InventoryMenu.SHIELD_SLOT);
        packX = kw - 24;
        packY = 82;
        // Fusion: four sockets around a gold result socket.
        int d = compact ? 18 : 20;
        int[][] at = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
        for (int k = 0; k < 4; k++) {
            place(InventoryMenu.CRAFT_SLOT_START + k, cx + at[k][0] * d - 8, cy + at[k][1] * d - 8);
            round.add(InventoryMenu.CRAFT_SLOT_START + k);
        }
        place(InventoryMenu.RESULT_SLOT, cx - 8, cy - 8);
        round.add(InventoryMenu.RESULT_SLOT);
        gold.add(InventoryMenu.RESULT_SLOT);
        searchX = gx - 1;
        searchY = 40 + 3 * pitch + 2;
        searchW = grid + 2;
    }

    @Override
    protected void init() {
        super.init();
        button(searchX, searchY + 16, searchW, "Сортировать", () -> send("sortbag", 0));
        int tx = leftPos + bx;
        var book = new UiTheme.FadedButton(tx + 90, topPos, 70, 14, Component.literal("Книга (J)"), b -> minecraft.setScreen(new KeeperBookScreen()));
        var rays = new UiTheme.FadedButton(tx + 166, topPos, 70, 14, Component.literal("Лучи (K)"), b -> {
            onClose();
            Net.CHANNEL.sendToServer(new RaysActionPacket("open", ""));
        });
        addRenderableWidget(book);
        addRenderableWidget(rays);
        send("relics", 0);
    }

    @Override
    protected void drawDecor(GuiGraphics g, int mx, int my) {
        int x = leftPos, y = topPos, mid = kw / 2 + 2;
        // Current tab.
        roundRect(g, x + bx, y, 84, 14, UiTheme.GOLD, 0xFF3C2818);
        g.drawCenteredString(font, "Снаряжение", x + bx + 42, y + 3, TITLE);

        // The Keeper: an oval frame, the figure follows the mouse.
        UiTheme.disc(g, x + mid, y + 82, 26, 0x14FFC070);
        for (int k = 0; k < 2; k++) ellipse(g, x + mid, y + 84, 26 - k * 4, 46 - k * 4, k == 0 ? UiTheme.GOLD_DIM : 0xFF33251A);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + mid, y + 122, 32, (float) (x + mid - mx), (float) (y + 70 - my), player);

        // Relics.
        g.drawCenteredString(font, "Реликвии", x + kw / 2, y + 132, 0xFFD9A85B);
        for (int k = 0; k < Relics.SLOTS; k++) {
            int sx = relicX(k), sy = relicY();
            socket(g, sx - 1, sy - 1, true, k < relics.size());
            ItemStack st = relicStack(k);
            if (!st.isEmpty()) g.renderItem(st, sx, sy);
        }

        // The pack on the back.
        socket(g, x + packX - 1, y + packY - 1, true, pack() >= 0);
        if (pack() >= 0) g.renderItem(new ItemStack(ModItems.PACK.get()), x + packX, y + packY);

        // Concern and distortion, the Core.
        float concern = HudOverlay.last == null ? 0 : HudOverlay.last.concern();
        float dist = Distortion.get(player.getMainHandItem());
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            dist = Math.max(dist, Distortion.get(player.getItemBySlot(s)));
        }
        statRow(g, x + 8, y + 170, kw - 16, "Озабоченность", concern, 0xFF8E5BC8);
        statRow(g, x + 8, y + 188, kw - 16, "Искажение", dist, 0xFFC090F0);
        if (HudOverlay.last != null && HudOverlay.last.visible()) {
            String core = font.plainSubstrByWidth("Ядро: ур. " + HudOverlay.last.stage() + " · " + Math.round(HudOverlay.last.progress() * 100) + "%", kw - 14);
            g.drawString(font, core, x + 8, y + 206, 0xFFFFC878, false);
        }

        // Fusion circle.
        UiTheme.glow(g, x + cx, y + cy, 22, 0xFFB050, 0.5F + 0.2F * (float) Math.sin(System.currentTimeMillis() / 500.0));
        ring(g, x + cx, y + cy, fw / 2 - 6, UiTheme.GOLD_DIM);
        ring(g, x + cx, y + cy, fw / 2 - 20, 0xFF4A3622);

        // Belt hints.
        int bc = x + (bx + total) / 2;
        g.drawCenteredString(font, "Shift+клик: между Сумкой и Поясом", bc, y + 186, 0xFF8A7E6E);
        g.drawCenteredString(font, "Реликвии: положи в гнездо, клик снимает", bc, y + 199, 0xFF6E6458);
    }

    private void statRow(GuiGraphics g, int x, int y, int w, String label, float pct, int color) {
        String v = Math.round(pct) + "%";
        g.drawString(font, label, x, y, 0xFFB8A8C8, false);
        if (font.width(label) + font.width(v) + 4 <= w) g.drawString(font, v, x + w - font.width(v), y, 0xFF8A7E8E, false);
        UiTheme.bar(g, x, y + 10, w, 5, pct / 100F, color);
    }

    private static void ellipse(GuiGraphics g, int cx, int cy, int rx, int ry, int c) {
        int steps = (rx + ry) * 4;
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = cx + (int) Math.round(Math.cos(a) * rx), py = cy + (int) Math.round(Math.sin(a) * ry);
            g.fill(px, py, px + 1, py + 1, c);
        }
    }

    private int pack() {
        return PackRenderer.worn(player.getUUID());
    }

    private boolean overPack(double mx, double my) {
        double x = mx - leftPos - packX, y = my - topPos - packY;
        return x >= -2 && x < 18 && y >= -2 && y < 18;
    }

    private int relicX(int k) {
        return leftPos + kw / 2 - 8 + (k - 1) * 24;
    }

    private int relicY() {
        return topPos + 146;
    }

    private int relicAt(double mx, double my) {
        for (int k = 0; k < Relics.SLOTS; k++) {
            if (mx >= relicX(k) - 2 && mx < relicX(k) + 18 && my >= relicY() - 2 && my < relicY() + 18) return k;
        }
        return -1;
    }

    private ItemStack relicStack(int k) {
        if (k >= relics.size()) return ItemStack.EMPTY;
        String[] parts = relics.get(k).split(":");
        Relics.Kind kind = Relics.kind(parts[0]);
        if (kind == null) return ItemStack.EMPTY;
        ItemStack st = new ItemStack(Relics.item(kind));
        Relics.setLevel(st, parts.length > 1 ? parseInt(parts[1]) : 1);
        return st;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (overPack(mx, my)) {
            boolean empty = menu.getCarried().isEmpty();
            if (empty && button == 1 && pack() >= 0) send("packopen", 0);
            else if (empty ? pack() >= 0 : menu.getCarried().getItem() instanceof PackItem) send("pack", 0);
            return true;
        }
        int k = relicAt(mx, my);
        if (k >= 0) {
            if (menu.getCarried().getItem() instanceof RelicItem) send("relicput", 0);
            else if (k < relics.size()) send("relictake", k);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderExtraTooltips(GuiGraphics g, int mx, int my) {
        if (overPack(mx, my) && menu.getCarried().isEmpty()) {
            boolean on = pack() >= 0;
            List<Component> tip = new ArrayList<>();
            tip.add(on ? new ItemStack(ModItems.PACK.get()).getHoverName() : Component.literal("Место для ранца"));
            if (on) tip.add(Component.literal("Занято: " + pack() + " из " + Packs.SLOTS).withStyle(net.minecraft.ChatFormatting.GRAY));
            tip.add(Component.literal(on ? "ПКМ или " : "Положи сюда ранец, чтобы надеть").append(on ? ClientEvents.PACK_KEY.getTranslatedKeyMessage() : Component.empty())
                    .append(on ? ": открыть. Клик: снять" : "").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, tip, mx, my);
            return;
        }
        int k = relicAt(mx, my);
        if (k < 0 || !menu.getCarried().isEmpty()) return;
        List<Component> tip = new ArrayList<>();
        ItemStack st = relicStack(k);
        if (st.isEmpty()) {
            tip.add(Component.literal("Пустое гнездо реликвии"));
            tip.add(Component.literal("Положи сюда реликвию, чтобы надеть").withStyle(net.minecraft.ChatFormatting.GRAY));
        } else {
            RelicItem r = (RelicItem) st.getItem();
            tip.add(Component.literal(r.kind.title + " " + "I".repeat(Relics.level(st))).withStyle(net.minecraft.ChatFormatting.GOLD));
            tip.add(Component.literal(r.kind.at(Relics.level(st))).withStyle(net.minecraft.ChatFormatting.GRAY));
            tip.add(Component.literal("Клик: снять в сумку").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
        g.renderComponentTooltip(font, tip, mx, my);
    }
}
