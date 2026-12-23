package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.registry.ModSounds;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The «Лучи» tree screen: the Core in the middle, four paths spreading out in rings. Drag to move, wheel to zoom.
 * Hover a node for details, click to open it. Before a class is chosen, the branch buttons pick the path.
 */
public class RaysScreen extends Screen {
    public static int rays;
    public static String rayClass = "";
    public static final Set<String> NODES = new HashSet<>();

    private static final int NODE = 18;
    private int cx, cy;
    private float ring, ringX, ringY;
    private int age;
    private String flash = "";
    private int flashAge;
    private String lastHover = "";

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
        if (p.open() && !(mc.screen instanceof RaysScreen)) {
            mc.setScreen(new RaysScreen());
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_OPEN.get(), 1.0F, 0.7F));
        }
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
            case BINDER -> 0xFF72D46A;
        };
    }

    private static double angle(Rays.Branch b) {
        return Math.toRadians(b.angle);
    }

    private static double nodeAngle(Rays.Node n) {
        return Math.toRadians(n.angle());
    }

    private int nodeX(Rays.Node n) {
        return cx + (int) Math.round(Math.cos(nodeAngle(n)) * ringX * n.ring());
    }

    private int nodeY(Rays.Node n) {
        return cy + (int) Math.round(Math.sin(nodeAngle(n)) * ringY * n.ring());
    }

    /** Half the node size: nodes grow and shrink with the zoom, within limits. */
    private int half() {
        return Math.max(5, Math.round(NODE / 2F * Mth.clamp(zoom, 0.6F, 1.5F)));
    }

    private float zoom = -1, panX, panY;
    private static final float RING_Y = 30, RING_X = 46;

    private void layout() {
        cx = width / 2 + (int) panX;
        cy = height / 2 + 8 + (int) panY;
        ringX = RING_X * zoom;
        ringY = RING_Y * zoom;
        ring = ringY;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        panX += dx;
        panY += dy;
        layout();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        float old = zoom;
        zoom = Mth.clamp(zoom * (delta > 0 ? 1.15F : 1 / 1.15F), 0.35F, 3.0F);
        // Keep the point under the cursor in place.
        float k = zoom / old;
        double ox = mx - (width / 2.0 + panX), oy = my - (height / 2.0 + 8 + panY);
        panX -= (float) (ox * (k - 1));
        panY -= (float) (oy * (k - 1));
        layout();
        return true;
    }

    private static int nodeColor(Rays.Node n) {
        return n.hybrid() ? blend(color(n.branch()), color(n.second()), 0.5F) : color(n.branch());
    }

    /** Burst animations: node id -> age in ticks. */
    private final java.util.Map<String, Integer> bursts = new java.util.HashMap<>();

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        if (zoom < 0) {
            // Fit the whole tree on first open; then the player zooms and drags as they like.
            float fitY = ((height - 70) / 2F) / (RING_Y * Rays.RINGS + 14);
            float fitX = ((width - 40) / 2F) / (RING_X * Rays.RINGS + 30);
            zoom = Math.max(0.35F, Math.min(fitY, fitX));
        }
        layout();
        if (rayClass.isEmpty()) {
            int bw = Math.min(110, (width - 40) / 4 - 6), gap = 6, total = bw * 4 + gap * 3;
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
        bursts.replaceAll((k, v) -> v + 1);
    }

    private Rays.Node nodeAt(int mx, int my) {
        for (Rays.Node n : Rays.NODES) {
            int x = nodeX(n), y = nodeY(n);
            int h = half();
            if (Math.abs(mx - x) + (n.hybrid() ? Math.abs(my - y) : 0) <= h + (n.hybrid() ? 2 : 0) && Math.abs(my - y) <= h) return n;
        }
        return null;
    }

    /** The node and everything it hangs on, to light the way back to the Core on hover. */
    private static void collectPath(Rays.Node n, Set<String> out) {
        if (!out.add(n.id())) return;
        for (Rays.Node p : Rays.parents(n)) collectPath(p, out);
    }

    private static int dim(int c) {
        return blend(c, 0xFF1C1A24, 0.65F);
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

        // Thousands of small fills: drawn as one batch (unbatched, each fill was its own draw call and the screen lagged).
        Rays.Node hovered = nodeAt(mouseX, mouseY);
        List<Runnable> labels = new ArrayList<>();
        g.drawManaged(() -> drawTree(g, t, pt, hovered, labels));
        labels.forEach(Runnable::run);
        Rays.Node hover = hovered;

        super.render(g, mouseX, mouseY, pt);

        if (rayClass.isEmpty()) {
            g.drawCenteredString(font, "Выбери путь: его ветка откроется целиком, остальные только первые три круга.", width / 2, height - 42, 0xCCCCCC);
        } else {
            g.drawCenteredString(font, "Лучи: 2 за своё задание, 3 за разжигание · колесо — масштаб, перетаскивание — сдвиг", width / 2, height - 14, 0x777777);
        }
        if (flashAge < 30 && !flash.isEmpty()) g.drawCenteredString(font, flash, width / 2, 22, 0xFFE0A0);

        if (hover != null) g.renderTooltip(font, tooltip(hover), mouseX, mouseY);
    }

    private void drawTree(GuiGraphics g, float t, float pt, Rays.Node hovered, List<Runnable> labels) {
        // Dust of light drifting behind the tree.
        for (int i = 0; i < 70; i++) {
            float sp = 0.05F + (i % 7) * 0.025F;
            int sx = Math.floorMod((int) (i * 97.3F + Mth.sin(t * 0.01F + i) * 14 + panX * sp * 2), Math.max(1, width));
            int sy = Math.floorMod((int) (i * 61.7F - t * sp + panY * sp * 2), Math.max(1, height));
            int al = (int) (26 + 30 * Mth.sin(t * 0.05F + i * 1.7F));
            int size = i % 9 == 0 ? 2 : 1;
            if (al > 4) g.fill(sx, sy, sx + size, sy + size, al << 24 | (i % 3 == 0 ? 0xFFD28A : 0xB8A8E8));
        }

        // Rings.
        for (int r = 1; r <= Rays.RINGS; r++) ringCircle(g, cx, cy, ringX * r, ringY * r, 0x22FFFFFF);

        // Links: Core -> ring 1, ring -> next ring, both neighbours -> hybrid. Lit links carry flowing sparks.
        Set<String> pathIds = new HashSet<>();
        if (hovered != null) collectPath(hovered, pathIds);
        String hoverId = hovered == null ? "" : hovered.id();
        if (!hoverId.equals(lastHover)) {
            lastHover = hoverId;
            if (hovered != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_HOVER.get(), 0.75F + hovered.ring() * 0.07F, 0.35F));
        }
        for (Rays.Node n : Rays.NODES) {
            List<int[]> from = new ArrayList<>();
            if (n.ring() == 1) from.add(new int[]{cx, cy});
            for (Rays.Node par : Rays.parents(n)) from.add(new int[]{nodeX(par), nodeY(par), par.id().hashCode()});
            int nx = nodeX(n), ny = nodeY(n);
            boolean lit = NODES.contains(n.id());
            boolean onPath = pathIds.contains(n.id());
            for (int[] f : from) {
                int c = lit ? (nodeColor(n) & 0x00FFFFFF) | 0xDD000000 : onPath ? 0xAAFFFFFF : 0x38FFFFFF;
                line(g, f[0], f[1], nx, ny, c, lit || onPath ? 2 : 1);
                if (lit) {
                    float k = ((t * 0.03F) + (n.id().hashCode() & 7) * 0.13F) % 1F;
                    int sx = Math.round(Mth.lerp(k, f[0], nx)), sy = Math.round(Mth.lerp(k, f[1], ny));
                    g.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFFFFF6D8);
                }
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
            int lx = cx + (int) (Math.cos(a) * (ringX * Rays.RINGS + 14));
            int ly = cy + (int) (Math.sin(a) * (ringY * Rays.RINGS + 14)) + (Math.sin(a) < 0 ? -12 : 4);
            labels.add(() -> g.drawCenteredString(font, Component.literal(b.title).withStyle(ChatFormatting.BOLD), lx, ly, color(b)));
        }

        // Nodes: squares for paths, diamonds split in two colours for hybrids.
        for (Rays.Node n : Rays.NODES) {
            int x = nodeX(n), y = nodeY(n);
            boolean got = NODES.contains(n.id());
            boolean avail = Rays.available(rayClass, NODES, n);
            boolean afford = avail && rays >= n.cost();
            boolean locked = Rays.lockedFor(rayClass, n);
            boolean hov = n == hovered;
            int c = nodeColor(n);
            int half = half() + (hov ? 2 : 0);
            if (n.keystone()) half += 3;
            if (afford) disc(g, x, y, half + 4, ((int) (80 * pulse) << 24) | (c & 0xFFFFFF));
            if (got) disc(g, x, y, half + 3, 0x30000000 | (c & 0xFFFFFF));
            int border = got ? 0xFFFFFFFF : afford ? blend(c, 0xFFFFFFFF, 0.3F + 0.4F * pulse) : avail ? (c & 0x00FFFFFF) | 0xAA000000 : hov ? 0xFF8888AA : 0xFF3A3A44;
            if (n.hybrid()) {
                int ca = got ? color(n.branch()) : locked ? 0xFF121216 : dim(color(n.branch()));
                int cb = got ? color(n.second()) : locked ? 0xFF121216 : dim(color(n.second()));
                diamond(g, x, y, half + 1, border, border);
                diamond(g, x, y, half - 1, ca, cb);
            } else {
                g.fill(x - half - 1, y - half - 1, x + half + 1, y + half + 1, border);
                g.fill(x - half + 1, y - half + 1, x + half - 1, y + half - 1, got ? (c & 0x00FFFFFF) | 0xDD000000 : locked ? 0xFF121216 : 0xFF1C1A24);
            }
            String label = got ? "✔" : locked ? "✖" : String.valueOf(n.cost());
            int lc = got ? 0xFFFFFFFF : locked ? 0xFF555560 : afford ? 0xFFFFF0B0 : 0xFFAAAAAA;
            labels.add(() -> g.drawCenteredString(font, label, x, y - 4, lc));
        }
        // Unlock bursts: an expanding ring and sparks in the node colour.
        var it = bursts.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            Rays.Node n = Rays.node(en.getKey());
            float a = en.getValue() + pt;
            if (n == null || a > 24) {
                it.remove();
                continue;
            }
            int x = nodeX(n), y = nodeY(n);
            int alpha = (int) (255 * (1 - a / 24F));
            ringCircleSolid(g, x, y, half() + a * 2.2F, alpha << 24 | (nodeColor(n) & 0xFFFFFF));
            for (int i = 0; i < 10; i++) {
                double ang = i * Math.PI / 5 + n.id().hashCode();
                int sx = x + (int) (Math.cos(ang) * a * 3), sy = y + (int) (Math.sin(ang) * a * 3);
                g.fill(sx, sy, sx + 2, sy + 2, alpha << 24 | 0xFFF0C0);
            }
        }
    }

    private List<FormattedCharSequence> tooltip(Rays.Node n) {
        List<FormattedCharSequence> out = new ArrayList<>();
        out.add(Component.literal(n.title()).withStyle(n.branch().color).getVisualOrderText());
        if (n.hybrid()) {
            out.add(Component.literal("◆ стык путей: ").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(n.branch().title).withStyle(n.branch().color))
                    .append(Component.literal(" + ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(n.second().title).withStyle(n.second().color)).getVisualOrderText());
        }
        out.addAll(font.split(Component.literal(n.desc()).withStyle(ChatFormatting.GRAY), 200));
        if (n.keystone()) out.add(Component.literal("★ Ключевой узел пути").withStyle(ChatFormatting.GOLD).getVisualOrderText());
        out.add(Component.literal((n.hybrid() ? "гибрид" : n.branch().title) + " · круг " + n.ring() + " · цена " + n.cost() + " " + Rays.word(n.cost()))
                .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        boolean got = NODES.contains(n.id());
        boolean avail = Rays.available(rayClass, NODES, n);
        String state;
        ChatFormatting col;
        if (got) { state = "Открыто"; col = ChatFormatting.GREEN; }
        else if (rayClass.isEmpty()) { state = "Сначала выбери путь"; col = ChatFormatting.YELLOW; }
        else if (Rays.lockedFor(rayClass, n)) { state = "Только для этого пути"; col = ChatFormatting.DARK_RED; }
        else if (!avail) { state = n.hybrid() ? "Нужны оба соседних узла прошлого круга" : "Сначала открой предыдущий круг"; col = ChatFormatting.GRAY; }
        else if (rays < n.cost()) { state = "Не хватает Лучей"; col = ChatFormatting.RED; }
        else { state = "Нажми, чтобы открыть"; col = ChatFormatting.AQUA; }
        out.add(Component.literal(state).withStyle(col).getVisualOrderText());
        return out;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            Rays.Node n = nodeAt((int) mx, (int) my);
            if (n != null) {
                {
                    if (Rays.available(rayClass, NODES, n) && rays >= n.cost()) {
                        Net.CHANNEL.sendToServer(new RaysActionPacket("unlock", n.id()));
                        bursts.put(n.id(), 0);
                        flash("Открыто: " + n.title());
                    } else {
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_DENIED.get(), 1.0F));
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

    private static void ringCircle(GuiGraphics g, int x, int y, float rx, float ry, int color) {
        int steps = Math.max(24, (int) (rx * 0.8F));
        for (int i = 0; i < steps; i++) {
            if (i % 2 == 1) continue;
            double a = i * Math.PI * 2 / steps;
            int px = x + (int) Math.round(Math.cos(a) * rx), py = y + (int) Math.round(Math.sin(a) * ry);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    /** Diamond, left half in colour a, right half in colour b. */
    private static void diamond(GuiGraphics g, int x, int y, int r, int a, int b) {
        for (int dy = -r; dy <= r; dy++) {
            int w = r - Math.abs(dy);
            g.fill(x - w, y + dy, x, y + dy + 1, a);
            g.fill(x, y + dy, x + w + 1, y + dy + 1, b);
        }
    }

    private static void ringCircleSolid(GuiGraphics g, int x, int y, float r, int color) {
        int steps = Math.max(24, (int) (r * 2));
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = x + (int) Math.round(Math.cos(a) * r), py = y + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 2, py + 2, color);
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
