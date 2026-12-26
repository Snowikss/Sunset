package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispActionPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** What to ask of the small light: pictures in a row on a plate of their own. Click one or press its number. Key R, or crouch + right click on the light. */
public class WispMenuScreen extends Screen {
    private record Order(String id, String title, String hint, String needs, String locked) {}

    private static final String FETCH = "Нужно умение «Гостинец»";
    private static final Order[] ORDERS = {
            new Order("find", "Найди руду", "Покажет дорогу к ближайшей руде", "ore", "Нужно умение «Нюх на руду»"),
            new Order("wood", "Принеси дерево", "Срубит дикое дерево и посадит новое", "fetch", FETCH),
            new Order("mine", "Принеси руду", "Добудет руду рядом и принесёт тебе", "fetch", FETCH),
            new Order("crop", "Собери урожай", "Снимет только спелое и посеет снова", "fetch", FETCH),
            new Order("follow", "За мной", "Бросит все дела и вернётся к тебе", "", "")};
    private static final int H = 152;
    private int age;

    public WispMenuScreen() {
        super(Component.literal("Огонёк"));
    }

    private int plateW() {
        return Math.min(width - 8, 400);
    }

    private int top() {
        return (height - H) / 2;
    }

    private int step() {
        return (plateW() - 20) / ORDERS.length;
    }

    private int pic() {
        return Math.min(54, step() - 6);
    }

    private int x(int i) {
        return width / 2 + Math.round((i - (ORDERS.length - 1) / 2F) * step());
    }

    private int row() {
        return top() + 58;
    }

    @Override
    protected void init() {
        addRenderableWidget(new UiTheme.FadedButton(width / 2 - 50, top() + H - 24, 100, 14, Component.literal("Древо умений (U)"),
                b -> Net.CHANNEL.sendToServer(new WispActionPacket("open", ""))));
    }

    @Override
    public void tick() {
        age++;
    }

    private static boolean open(Order o) {
        return o.needs.isEmpty() || ClientState.wispNodes.contains(o.needs);
    }

    private int at(double mx, double my) {
        for (int i = 0; i < ORDERS.length; i++) if (Math.abs(mx - x(i)) <= step() / 2.0 && my > row() - pic() / 2.0 - 2 && my < row() + pic() / 2.0 + 24) return i;
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x70080610);
        WispArt.panel(g, (width - plateW()) / 2, top(), plateW(), H);
        float pulse = 0.5F + 0.5F * Mth.sin((age + pt) * 0.15F);
        int hover = at(mx, my), y = row();
        g.drawCenteredString(font, Component.literal("О чём попросить Огонька?").withStyle(ChatFormatting.BOLD), width / 2, top() + 13, 0xFFF0C060);
        for (int i = 0; i < ORDERS.length; i++) {
            Order o = ORDERS[i];
            boolean ok = open(o), on = i == hover;
            int d = pic() + (on ? 4 : 0);
            WispArt.picture(g, o.id, x(i), y, d, ok);
            if (on && ok) WispArt.frame(g, x(i), y, d, 0.6F + 0.4F * pulse);
            // Two lines where the names would touch.
            String[] lines = font.width(o.title) > step() - 6 ? o.title.split(" ", 2) : new String[]{o.title};
            for (int j = 0; j < lines.length; j++) g.drawCenteredString(font, lines[j], x(i), y + pic() / 2 + 4 + j * 10, on ? 0xFFFFE6B4 : ok ? 0xFFE6DECC : 0xFF8C8494);
            int bx = x(i) - pic() / 2 + 5, by = y - pic() / 2 + 5;
            g.fill(bx - 5, by - 5, bx + 6, by + 6, 0xFF7A5428);
            g.fill(bx - 4, by - 4, bx + 5, by + 5, 0xFF1A121E);
            g.drawString(font, "" + (i + 1), bx - 2, by - 3, ok ? 0xFFFFE0A0 : 0xFF8C8494, false);
        }
        if (hover >= 0) {
            Order o = ORDERS[hover];
            g.drawCenteredString(font, open(o) ? o.hint : o.locked, width / 2, top() + H - 40, open(o) ? 0xFFCFC4B0 : 0xFFF0A060);
        }
        super.render(g, mx, my, pt);
    }

    private boolean order(int i) {
        if (i < 0 || i >= ORDERS.length || !open(ORDERS[i])) return false;
        Net.CHANNEL.sendToServer(new WispActionPacket("order", ORDERS[i].id));
        onClose();
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return super.mouseClicked(mx, my, button) || button == 0 && order(at(mx, my));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key >= '1' && key < '1' + ORDERS.length && order(key - '1')) return true;
        if (ClientEvents.WISP_MENU_KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
