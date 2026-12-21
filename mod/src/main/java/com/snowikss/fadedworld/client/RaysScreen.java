package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.Rays;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.RaysActionPacket;
import com.snowikss.fadedworld.network.RaysStatePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The «Лучи» tree screen: the Core in the middle, three branches spreading out in rings.
 * Hover a node for details, click to open it. Before a class is chosen, the branch buttons pick the path.
 */
public class RaysScreen extends Screen {
    public static int rays;
    public static String rayClass = "";
    public static final Set<String> NODES = new HashSet<>();

    private static final int NODE = 22;
    private int cx, cy;
    private float ring;
    private int age;
    private String flash = "";
    private int flashAge;

    public RaysScreen() {
        super(Component.literal("Древо Лучей"));
    }

    public static void onState(RaysStatePacket p) {
        boolean gained = !p.nodes().containsAll(NODES) || p.nodes().size() != NODES.size();
        rays = p.rays();
        rayClass = p.rayClass();
        NODES.clear();
        NODES.addAll(p.nodes());
        Minecraft mc = Minecraft.getInstance();
        if (p.open() && !(mc.screen instanceof RaysScreen)) mc.setScreen(new RaysScreen());
        else if (mc.screen instanceof RaysScreen s) {
            if (gained) s.flash("");
            s.rebuild();
        }
    }

    private void flash(String text) {
        flash = text;
        flashAge = 0;
    }

    private static int color(Rays.Branch b) {
        return switch (b) {
            case LIGHT -> 0xFFE8B04A;
            case SHADOW -> 0xFF9A6BD8;
            case KEEPER -> 0xFF5FC8D8;
        };
    }

    /** Branch direction in radians: Light up-left, Shadow up-right, Keeper down. */
    private static double angle(Rays.Branch b) {
        return switch (b) {
            case LIGHT -> Math.toRadians(-150);
            case SHADOW -> Math.toRadians(-30);
            case KEEPER -> Math.toRadians(90);
        };
    }

    private int nodeX(Rays.Node n) {
        return cx + (int) Math.round(Math.cos(angle(n.branch())) * ring * n.ring());
    }

    private int nodeY(Rays.Node n) {
        return cy + (int) Math.round(Math.sin(angle(n.branch())) * ring * n.ring());
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        cx = width / 2;
        cy = height / 2 + 8;
        ring = Math.max(24, (Math.min(width, height - 40) / 2F - 20) / 4.4F);
        if (rayClass.isEmpty()) {
            int bw = 120, gap = 8, total = bw * 3 + gap * 2;
            int x = (width - total) / 2;
            for (Rays.Branch b : Rays.Branch.values()) {
                Button btn = Button.builder(Component.literal(b.title).withStyle(b.color), x2 -> Net.CHANNEL.sendToServer(new RaysActionPacket("class", b.id)))
                        .bounds(x, height - 28, bw, 20)
                        .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Rays.branchHint(b))))
                        .build();
                addRenderableWidget(btn);
                x += bw + gap;
            }
        }
    }

    @Override
    public void tick() {
        age++;
        flashAge++;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        g.fill(0, 0, width, height, 0xC0080610);
        float t = age + pt;

        // Title and counters.
        g.drawCenteredString(font, Component.literal("Древо Лучей").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), width / 2, 8, 0xFFFFFF);
        Rays.Branch mine = Rays.Branch.of(rayClass);
        String path = mine == null ? "Путь не выбран" : "Путь: " + mine.title;
        g.drawString(font, path, 10, 8, mine == null ? 0xAAAAAA : color(mine));
        String pts = "Лучи: " + rays;
        g.drawString(font, pts, width - 10 - font.width(pts), 8, rays > 0 ? 0xFFF0C060 : 0x888888);

        // Rings.
        for (int r = 1; r <= 4; r++) ringCircle(g, cx, cy, ring * r, 0x22FFFFFF);

        // Links from the Core outward.
        for (Rays.Branch b : Rays.Branch.values()) {
            int px = cx, py = cy;
            for (Rays.Node n : Rays.NODES) {
                if (n.branch() != b) continue;
                int nx = nodeX(n), ny = nodeY(n);
                boolean lit = NODES.contains(n.id());
                line(g, px, py, nx, ny, lit ? (color(b) & 0x00FFFFFF) | 0xDD000000 : 0x40FFFFFF, lit ? 2 : 1);
                px = nx;
                py = ny;
            }
        }

        // The Core.
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);
        int glow = (int) (60 + 60 * pulse);
        for (int i = 3; i >= 1; i--) disc(g, cx, cy, 8 + i * 3, (glow / i) << 24 | 0xFFB040);
        disc(g, cx, cy, 9, 0xFFFFD27A);
        disc(g, cx, cy, 5, 0xFFFFF4D6);

        // Branch names.
        for (Rays.Branch b : Rays.Branch.values()) {
            double a = angle(b);
            int lx = cx + (int) (Math.cos(a) * ring * 4.75);
            int ly = cy + (int) (Math.sin(a) * ring * 4.75) - 4;
            lx = Mth.clamp(lx, 50, width - 50);
            ly = Mth.clamp(ly, 22, height - 40);
            g.drawCenteredString(font, Component.literal(b.title).withStyle(ChatFormatting.BOLD), lx, ly, color(b));
        }

        // Nodes.
        Rays.Node hover = null;
        for (Rays.Node n : Rays.NODES) {
            int x = nodeX(n) - NODE / 2, y = nodeY(n) - NODE / 2;
            boolean got = NODES.contains(n.id());
            boolean avail = Rays.available(rayClass, NODES, n);
            boolean afford = avail && rays >= n.cost();
            boolean locked = !rayClass.isEmpty() && !n.branch().id.equals(rayClass) && n.ring() > Rays.OFF_BRANCH_MAX_RING;
            int c = color(n.branch());
            int border = got ? c : afford ? blend(c, 0xFFFFFFFF, 0.3F + 0.3F * pulse) : avail ? (c & 0x00FFFFFF) | 0x99000000 : 0xFF3A3A44;
            int fill = got ? (c & 0x00FFFFFF) | 0xCC000000 : locked ? 0xFF121216 : 0xFF1C1A24;
            if (afford) disc(g, x + NODE / 2, y + NODE / 2, NODE / 2 + 4, ((int) (70 * pulse) << 24) | (c & 0xFFFFFF));
            g.fill(x - 1, y - 1, x + NODE + 1, y + NODE + 1, border);
            g.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, fill);
            String label = got ? "✔" : locked ? "✖" : String.valueOf(n.cost());
            g.drawCenteredString(font, label, x + NODE / 2, y + NODE / 2 - 4, got ? 0xFFFFFFFF : locked ? 0xFF555560 : afford ? 0xFFFFF0B0 : 0xFFAAAAAA);
            if (mouseX >= x && mouseX < x + NODE && mouseY >= y && mouseY < y + NODE) hover = n;
        }

        super.render(g, mouseX, mouseY, pt);

        if (rayClass.isEmpty()) {
            g.drawCenteredString(font, "Выбери путь: его ветка откроется целиком, остальные только первые два круга.", width / 2, height - 42, 0xCCCCCC);
        } else {
            g.drawCenteredString(font, "Лучи даются за свои задания (1) и за каждое разжигание (2).", width / 2, height - 14, 0x777777);
        }
        if (flashAge < 30 && !flash.isEmpty()) g.drawCenteredString(font, flash, width / 2, 22, 0xFFE0A0);

        if (hover != null) g.renderTooltip(font, tooltip(hover), mouseX, mouseY);
    }

    private List<FormattedCharSequence> tooltip(Rays.Node n) {
        List<FormattedCharSequence> out = new ArrayList<>();
        out.add(Component.literal(n.title()).withStyle(n.branch().color).getVisualOrderText());
        out.addAll(font.split(Component.literal(n.desc()).withStyle(ChatFormatting.GRAY), 200));
        out.add(Component.literal(n.branch().title + " · круг " + n.ring() + " · цена " + n.cost() + " " + Rays.word(n.cost()))
                .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        boolean got = NODES.contains(n.id());
        boolean avail = Rays.available(rayClass, NODES, n);
        String state;
        ChatFormatting col;
        if (got) { state = "Открыто"; col = ChatFormatting.GREEN; }
        else if (rayClass.isEmpty()) { state = "Сначала выбери путь"; col = ChatFormatting.YELLOW; }
        else if (!n.branch().id.equals(rayClass) && n.ring() > Rays.OFF_BRANCH_MAX_RING) { state = "Только для этого пути"; col = ChatFormatting.DARK_RED; }
        else if (!avail) { state = "Сначала открой предыдущий круг"; col = ChatFormatting.GRAY; }
        else if (rays < n.cost()) { state = "Не хватает Лучей"; col = ChatFormatting.RED; }
        else { state = "Нажми, чтобы открыть"; col = ChatFormatting.AQUA; }
        out.add(Component.literal(state).withStyle(col).getVisualOrderText());
        return out;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Rays.Node n : Rays.NODES) {
                int x = nodeX(n) - NODE / 2, y = nodeY(n) - NODE / 2;
                if (mx >= x && mx < x + NODE && my >= y && my < y + NODE) {
                    if (Rays.available(rayClass, NODES, n) && rays >= n.cost()) {
                        Net.CHANNEL.sendToServer(new RaysActionPacket("unlock", n.id()));
                        flash("Открыто: " + n.title());
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F));
                    } else {
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- drawing helpers

    private static int blend(int a, int b, float f) {
        f = Mth.clamp(f, 0, 1);
        int r = (int) Mth.lerp(f, (a >> 16) & 255, (b >> 16) & 255);
        int gg = (int) Mth.lerp(f, (a >> 8) & 255, (b >> 8) & 255);
        int bb = (int) Mth.lerp(f, a & 255, b & 255);
        return 0xFF000000 | r << 16 | gg << 8 | bb;
    }

    private static void disc(GuiGraphics g, int x, int y, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.sqrt(r * r - dy * dy);
            g.fill(x - w, y + dy, x + w + 1, y + dy + 1, color);
        }
    }

    private static void ringCircle(GuiGraphics g, int x, int y, float r, int color) {
        int steps = Math.max(24, (int) (r * 0.8F));
        for (int i = 0; i < steps; i++) {
            if (i % 2 == 1) continue;
            double a = i * Math.PI * 2 / steps;
            int px = x + (int) Math.round(Math.cos(a) * r), py = y + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color, int thick) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            float f = steps == 0 ? 0 : (float) i / steps;
            int x = Math.round(Mth.lerp(f, x0, x1)), y = Math.round(Mth.lerp(f, y0, y1));
            g.fill(x, y, x + thick, y + thick, color);
        }
    }
}
