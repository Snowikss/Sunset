package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.TaskPool;
import com.snowikss.fadedworld.network.TaskPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.List;

/**
 * The Core's task, a small strip under the Core panel: icon, what to bring, how much is given (gold) and how much is
 * already in the bag (pale). Lights up when it is new, moves on or is done. Key Y hides it, H hides the whole HUD.
 */
@OnlyIn(Dist.CLIENT)
public final class TaskHud implements IGuiOverlay {
    private static final int W = 168, H = 27;

    public static TaskPacket task = TaskPacket.NONE;
    public static boolean hidden;
    /** Lower edge of the strip in the last frame, 0 = not shown. */
    public static int bottom;
    private static TaskPool.Entry entry;
    private static List<Item> items = List.of();
    private static long flashAt;
    private static int flashMs;
    private static float shown;

    public static void onPacket(TaskPacket p) {
        if (!p.key().equals(task.key()) || p.amount() != task.amount()) {
            entry = p.key().isEmpty() ? null : new TaskPool.Entry(p.key(), 0, "", p.name());
            items = entry == null ? List.of() : entry.items();
            shown = 0;
            flash(6000);
        } else if (p.delivered() > task.delivered()) {
            flash(p.delivered() >= p.amount() ? 6000 : 1500);
        }
        task = p;
    }

    private static void flash(int ms) {
        flashAt = System.currentTimeMillis();
        flashMs = ms;
    }

    public static void reset() {
        task = TaskPacket.NONE;
        entry = null;
        items = List.of();
        bottom = 0;
    }

    public static boolean active() {
        return entry != null;
    }

    public static boolean done() {
        return active() && task.delivered() >= task.amount();
    }

    /** What the task asks for; for "any log" and the like, the kind the player carries. */
    public static ItemStack icon() {
        var p = Minecraft.getInstance().player;
        if (p != null && entry != null) for (ItemStack s : p.getInventory().items) if (entry.matches(s)) return new ItemStack(s.getItem());
        return new ItemStack(items.isEmpty() ? ModItems.CORE.get() : items.get(0));
    }

    public static int carried() {
        var p = Minecraft.getInstance().player;
        int n = 0;
        if (p != null && entry != null) for (ItemStack s : p.getInventory().items) if (entry.matches(s)) n += s.getCount();
        return n;
    }

    /** Gold: given to the Core. Pale: in the bag, can be brought right now. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float given) {
        UiTheme.bar(g, x, y, w, h, Math.min(1, given + carried() / (float) Math.max(1, task.amount())), 0xFF6E5638);
        int fill = (int) ((w - 2) * Mth.clamp(given, 0, 1));
        if (fill > 0) g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, done() ? 0xFF9CC060 : 0xFFE0A040);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        bottom = 0;
        Minecraft mc = Minecraft.getInstance();
        if (!active() || hidden || HudOverlay.hidden || mc.player == null || mc.options.hideGui || QuietHud.crowded(w)) return;
        Font font = mc.font;
        int x = 6, y = Math.max(HudOverlay.bottom + 3, 6);
        // On a small screen the fight panel reaches the corner: step under it.
        if (FightOverlay.bottom > y && w / 2 - 130 < x + W) y = FightOverlay.bottom + 2;
        bottom = y + H;

        long since = System.currentTimeMillis() - flashAt;
        float k = since < flashMs ? (1 - since / (float) flashMs) * (0.65F + 0.35F * Mth.cos(since / 160F)) : 0;
        if (k > 0.02F) {
            for (int i = 3; i > 0; i--) g.fill(x - i, y - i, x + W + i, y + H + i, (int) (60 * k) << 24 | 0xFFB050);
        }
        UiTheme.panel(g, x, y, W, H);
        if (k > 0.02F) g.fill(x + 1, y + 1, x + W - 1, y + H - 1, (int) (70 * k) << 24 | 0xFFC870);
        g.renderItem(icon(), x + 8, y + 5);

        boolean done = done(), ready = !done && carried() >= task.amount() - task.delivered();
        int tx = x + 30, tw = W - 36;
        String text = done ? "Задание выполнено" : ready ? "Отнеси Ядру" : "Принеси " + task.name();
        if (font.width(text) > tw) text = task.name();
        if (font.width(text) > tw) text = font.plainSubstrByWidth(text, tw - font.width("…")) + "…";
        g.drawString(font, text, tx, y + 5, done ? 0xFFB8D888 : ready ? 0xFFFFD27A : UiTheme.ASH, false);
        String count = task.delivered() + "/" + task.amount();
        int bw = tw - font.width(count) - 5;
        shown += (task.delivered() / (float) Math.max(1, task.amount()) - shown) * 0.08F;
        bar(g, tx, y + 16, bw, 6, shown);
        g.drawString(font, count, x + W - 6 - font.width(count), y + 15, UiTheme.ASH_DIM, false);
    }
}
