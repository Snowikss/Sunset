package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** What to ask of the small light: signs in a row. Click one or press its number. Key R, or crouch + right click on the light. */
public class WispMenuScreen extends Screen {
    private record Order(String id, String title, int icon, int color, String needs, String hint) {}

    private static final Order[] ORDERS = {
            new Order("find", "Найди руду", RaysScreen.LOOK, 0xFFE8B04A, "ore", "Нужно умение «Нюх на руду»"),
            new Order("wood", "Принеси дерево", RaysScreen.LEAF, 0xFF72D46A, "fetch", "Нужно умение «Гостинец»"),
            new Order("mine", "Принеси руду", RaysScreen.PICK, 0xFFE8704A, "fetch", "Нужно умение «Гостинец»"),
            new Order("crop", "Собери урожай", RaysScreen.FOOD, 0xFFD8C44A, "fetch", "Нужно умение «Гостинец»"),
            new Order("follow", "За мной", RaysScreen.PAW, 0xFF5FC8D8, "", "")};
    private static final int R = 19;
    private int age;

    public WispMenuScreen() {
        super(Component.literal("Огонёк"));
    }

    @Override
    protected void init() {
        addRenderableWidget(new UiTheme.FadedButton(width / 2 - 40, height / 2 + 54, 80, 14, Component.literal("Древо (U)"),
                b -> Net.CHANNEL.sendToServer(new WispActionPacket("open", ""))));
    }

    @Override
    public void tick() {
        age++;
    }

    private int step() {
        return Math.min(92, (width - 20) / ORDERS.length);
    }

    private int x(int i) {
        return width / 2 + Math.round((i - (ORDERS.length - 1) / 2F) * step());
    }

    private static boolean open(Order o) {
        return o.needs.isEmpty() || ClientState.wispNodes.contains(o.needs);
    }

    private int at(double mx, double my) {
        for (int i = 0; i < ORDERS.length; i++) if (Math.hypot(mx - x(i), my - height / 2.0) <= R + 2) return i;
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, height / 2 - 80, width, height / 2, 0x00100C14, 0xC0100C14);
        g.fillGradient(0, height / 2, width, height / 2 + 80, 0xC0100C14, 0x00100C14);
        float pulse = 0.5F + 0.5F * Mth.sin((age + pt) * 0.12F);
        int cy = height / 2, hover = at(mx, my);
        g.drawCenteredString(font, "О чём попросить Огонька?", width / 2, cy - 46, 0xFFF0C060);
        for (int i = 0; i < ORDERS.length; i++) {
            Order o = ORDERS[i];
            boolean ok = open(o);
            int d = (R + (i == hover ? 2 : 0)) * 2, c = ok ? o.color : 0xFF4A4452;
            if (ok) RaysScreen.sprite(g, RaysScreen.GLOW, x(i), cy, d * 2, RaysScreen.alpha(c, i == hover ? 0.6F : 0.2F + 0.15F * pulse), true);
            RaysScreen.sprite(g, RaysScreen.DISC, x(i), cy, d, ok ? RaysScreen.blend(0xFF1C1622, c, i == hover ? 0.4F : 0.2F) : 0xFF16121C, false);
            RaysScreen.sprite(g, RaysScreen.RING, x(i), cy, d, c, false);
            RaysScreen.sprite(g, o.icon, x(i), cy, (int) (d * 0.7F), ok ? 0xFFFFF6E6 : c, false);
            // Two lines where five signs stand close.
            String[] lines = font.width(o.title) > step() - 6 ? o.title.split(" ", 2) : new String[]{o.title};
            for (int j = 0; j < lines.length; j++) g.drawCenteredString(font, lines[j], x(i), cy + R + 6 + j * 10, ok ? 0xFFE6DECC : 0xFF7A7280);
            g.drawCenteredString(font, "" + (i + 1), x(i), cy - R - 12, ok ? 0xFF9C8A6E : 0xFF4A4452);
        }
        if (hover >= 0 && !open(ORDERS[hover])) g.drawCenteredString(font, ORDERS[hover].hint, width / 2, cy - 60, 0xFFE0A060);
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
        return button == 0 && order(at(mx, my)) || super.mouseClicked(mx, my, button);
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
