package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.Rays;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.RaysActionPacket;
import com.snowikss.fadedworld.network.RaysStatePacket;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The «Лучи» tree screen, «Созвездие»: the Core in the middle, four paths spreading out to the corners ({@link RaysMap}), each path under its
 * own sky, each node a round medallion with its own drawn sign (seam hybrids are two-coloured diamonds). Drag to move,
 * wheel to zoom. Hover or click a node to see it on the card at the right; the card's button (or a second click) opens it. Before a class is chosen, the branch buttons pick the path.
 */
public class RaysScreen extends Screen {
    public static int rays;
    public static String rayClass = "";
    public static final Set<String> NODES = new HashSet<>();
    /** Other paths opened by a Star of crossroads, Stars waiting for a path, the first path ever chosen and what is shown of its look. */
    public static final Set<String> OPENED = new HashSet<>();
    public static int spare, garb;
    public static String first = "";

    private int cx, cy;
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
        OPENED.clear();
        OPENED.addAll(p.opened());
        spare = p.spare();
        first = p.first();
        garb = p.garb();
        Minecraft mc = Minecraft.getInstance();
        if (p.open() && !(mc.screen instanceof RaysScreen)) {
            mc.setScreen(new RaysScreen());
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_OPEN.get(), 1.0F, 0.7F));
        } else if (mc.screen instanceof RaysScreen s) {
            if (gained) s.flash("");
            s.rebuild();
        }
    }

    private void flash(String text) {
        flash = text;
        flashAge = 0;
    }

    static int color(Rays.Branch b) {
        return switch (b) {
            case LIGHT -> 0xFFE8B04A;
            case SHADOW -> 0xFF9A6BD8;
            case KEEPER -> 0xFF5FC8D8;
            case BINDER -> 0xFF72D46A;
        };
    }

    private int nodeX(Rays.Node n) {
        return cx + Math.round(RaysMap.at(n)[0] * zoom);
    }

    private int nodeY(Rays.Node n) {
        return cy + Math.round(RaysMap.at(n)[1] * zoom);
    }

    /** How wide a skill is drawn. Everything grows with the zoom alike, so what does not touch at one zoom touches at none. */
    private int size(Rays.Node n) {
        float k = n.keystone() ? 1.5F : Rays.key(n) ? 1.4F : n.hybrid() ? 1.3F : n.notable() ? 1.12F : 1;
        return Math.max(5, (int) (RaysMap.R * 2 * k * zoom));
    }

    /** Half the size of a plain skill. */
    private int half() {
        return Math.max(3, Math.round(RaysMap.R * zoom));
    }

    /** Pixels in a unit of the map. */
    private float zoom = 1, fit = 1, panX, panY;
    /** The player has moved or scaled the tree: a new size of the window no longer fits it anew. */
    private boolean touched;

    /** Room at the bottom for the row of path buttons and the words over it, 0 when there is nothing to pick. */
    private int bar() {
        String words = choice();
        return words.isEmpty() ? 0 : 24 + 10 * font.split(Component.literal(words), treeW() - 12).size();
    }

    /** What the row of path buttons is for, empty when there is no row. */
    private static String choice() {
        if (rayClass.isEmpty()) return "Выбери путь: его ветка откроется целиком, остальные до третьего круга." + (first.isEmpty() ? " Самый первый выбор останется виден на тебе." : "");
        return spare > 0 ? "Звезда распутья: выбери, какой ещё путь откроется целиком." : "";
    }

    private int treeW() {
        int cw = cardW();
        return width - cw - (cw > 0 ? 10 : 0);
    }

    /** The space of the tree itself, without the buttons, the words and the names of the paths. */
    private int top() {
        return 32 + (ClientState.wispLevel > 0 || !first.isEmpty() ? 16 : 0);
    }

    private int bottom() {
        return height - 26 - bar();
    }

    private float midX() {
        return treeW() / 2F;
    }

    private float midY() {
        return (top() + bottom()) / 2F;
    }

    private void layout() {
        cx = Math.round(midX() + panX);
        cy = Math.round(midY() + panY);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        touched = true;
        panX += dx;
        panY += dy;
        layout();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        touched = true;
        float old = zoom;
        zoom = Mth.clamp(zoom * (delta > 0 ? 1.15F : 1 / 1.15F), fit * 0.7F, fit * 5);
        // Keep the point under the cursor in place.
        float k = zoom / old;
        double ox = mx - midX() - panX, oy = my - midY() - panY;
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
        // The whole tree fits the window until the player zooms and drags it as they like.
        fit = Math.max(0.3F, Math.min((bottom() - top()) / 2F / RaysMap.H, (treeW() / 2F - 5) / RaysMap.W));
        if (!touched) zoom = fit;
        layout();
        if (ClientState.wispLevel > 0) {
            addRenderableWidget(new UiTheme.FadedButton(8, 20, 72, 14, Component.literal("Огонёк (U)"),
                    b -> Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.WispActionPacket("open", ""))));
        }
        if (!first.isEmpty()) {
            String[] look = {"нет", "одежда", "аура", "всё"};
            addRenderableWidget(new UiTheme.FadedButton(ClientState.wispLevel > 0 ? 84 : 8, 20, 88, 14, Component.literal("Облик: " + look[garb & 3]),
                    b -> Net.CHANNEL.sendToServer(new RaysActionPacket("garb", ""))));
        }
        if (rayClass.isEmpty() || spare > 0) {
            boolean choose = rayClass.isEmpty();
            int treeW = treeW();
            int bw = Math.min(110, (treeW - 20) / 4 - 4), gap = 4, total = bw * 4 + gap * 3;
            int x = (treeW - total) / 2;
            for (Rays.Branch b : Rays.Branch.values()) {
                boolean taken = !choose && (b.id.equals(rayClass) || OPENED.contains(b.id));
                String name = font.width(b.title) > bw - 6 ? b.title.split(" ")[0] : b.title;
                Button btn = new UiTheme.FadedButton(x, height - 28, bw, 20,
                        Component.literal(name).withStyle(st -> st.withColor(taken ? 0x6A6460 : color(b) & 0xFFFFFF)),
                        x2 -> {
                            // A class is not taken from a row of words: first the pictures and what each of them means.
                            if (choose) Minecraft.getInstance().setScreen(new ClassChoiceScreen(b.ordinal()));
                            else Net.CHANNEL.sendToServer(new RaysActionPacket("path", b.id));
                        });
                btn.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Rays.branchHint(b))));
                btn.active = !taken;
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
            int h = size(n) / 2 + 1, dx = Math.abs(mx - x), dy = Math.abs(my - y);
            if (n.hybrid() ? dx + dy <= h : dx * dx + dy * dy <= h * h) return n;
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

    // ---------------------------------------------------------------- «Созвездие»: textures and icons

    static final ResourceLocation ATLAS = new ResourceLocation(FadedWorld.MODID, "textures/gui/rays_atlas.png");
    private static final ResourceLocation SKY = new ResourceLocation(FadedWorld.MODID, "textures/gui/rays_sky.png");
    /** Icon cells in rays_atlas.png, same order as tools/gui/rays_gui.py ICONS. */
    static final int SPARK = 0, FLAME = 1, SUN = 2, PICK = 3, LANTERN = 4, HAND = 5, HEART = 6, EYE = 7, SWORD = 8,
            FEATHER = 9, SHIELD = 10, MOON = 11, FOOD = 12, HOME = 13, CRYSTAL = 14, BOND = 15, PAW = 16, LEAF = 17,
            MAGNET = 18, HASTE = 19, COMET = 20, LOOK = 21, BURST = 22, AMULET = 23;
    /** Shape cells (row 2). */
    static final int DISC = 32, RING = 33, RING2 = 34, DIAMOND = 35, EDGE_L = 36, EDGE_R = 37, GLOW = 38, STAR = 39;

    /** From here on the pictures of the classes, class_icons.png. */
    static final int OURS = 100;

    private static final java.util.Map<String, Integer> NODE_ICONS = java.util.Map.ofEntries(
            java.util.Map.entry("lkey", OURS + CallingClient.FLARE), java.util.Map.entry("skey", OURS + CallingClient.VEIL), java.util.Map.entry("kkey", OURS + CallingClient.BOW),
            java.util.Map.entry("bkey", OURS + CallingClient.BLOOM), java.util.Map.entry("sd", OURS + CallingClient.HOUR), java.util.Map.entry("kb", OURS + CallingClient.BEAM),
            java.util.Map.entry("k4", OURS + CallingClient.EMBER), java.util.Map.entry("bg", OURS + CallingClient.SPROUT),
            java.util.Map.entry("b2", EYE), java.util.Map.entry("b3", SHIELD), java.util.Map.entry("b5", SPARK), java.util.Map.entry("b4", FEATHER),
            java.util.Map.entry("ls2", CRYSTAL), java.util.Map.entry("ls3", SWORD), java.util.Map.entry("sk2", SHIELD),
            java.util.Map.entry("sk3", EYE), java.util.Map.entry("kb2", HEART), java.util.Map.entry("kb3", HOME),
            java.util.Map.entry("bl2", PICK), java.util.Map.entry("bl3", LEAF));

    private static int iconOf(Rays.Node n) {
        Integer i = NODE_ICONS.get(n.id());
        if (i != null) return i;
        int own = CallingClient.SKILLS.indexOf(n.id());
        if (own >= 0) return OURS + CallingClient.HOUR + 1 + own;
        String stat = n.stats().isEmpty() ? "" : n.stats().keySet().iterator().next();
        return switch (stat) {
            case "sparks" -> SPARK;
            case "dmg" -> SWORD;
            case "distort" -> FLAME;
            case "mining" -> PICK;
            case "tension" -> EYE;
            case "lantern" -> LANTERN;
            case "armor" -> SHIELD;
            case "hp" -> HEART;
            case "hunger" -> FOOD;
            case "rescue" -> HAND;
            case "bond" -> PAW;
            case "dark" -> OURS + CallingClient.HOUR;
            case "beam" -> OURS + CallingClient.BEAM;
            case "harvest" -> OURS + CallingClient.SPROUT;
            default -> switch (n.branch()) {
                case LIGHT -> SUN;
                case SHADOW -> MOON;
                case KEEPER -> CRYSTAL;
                case BINDER -> OURS + CallingClient.SPROUT;
            };
        };
    }

    /** One atlas cell, centred on (x, y), tinted with argb. add = additive glow. */
    static void sprite(GuiGraphics g, int cell, int x, int y, int size, int argb, boolean add) {
        if (size <= 0 || (argb >>> 24) == 0) return;
        RenderSystem.enableBlend();
        if (add) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        g.setColor(((argb >> 16) & 255) / 255F, ((argb >> 8) & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        g.blit(ATLAS, x - size / 2, y - size / 2, size, size, (cell % 16) * 32, (cell / 16) * 32, 32, 32, 512, 128);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
    }

    /** The painted pictures, tools/gui/rays_icons.py: 18 round awake, 18 asleep, the same in diamonds, then the frames. */
    private static final ResourceLocation ART = new ResourceLocation(FadedWorld.MODID, "textures/gui/rays_art.png");
    private static final ResourceLocation ART_SMALL = new ResourceLocation(FadedWorld.MODID, "textures/gui/rays_art_small.png");
    private static final int PICTURES = 18, FRAME = 72, CROWN = 73, HALF_L = 74, HALF_R = 75;

    /** One picture or frame centred on (x, y); small sizes on the player's display take the small copy, so it stays clean. */
    private static void art(GuiGraphics g, int cell, int x, int y, int size, int argb) {
        boolean small = size * Minecraft.getInstance().getWindow().getGuiScale() <= 64;
        int c = small ? 48 : 128;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(((argb >> 16) & 255) / 255F, ((argb >> 8) & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        g.blit(small ? ART_SMALL : ART, x - size / 2, y - size / 2, size, size, cell % 16 * c, cell / 16 * c, c, c, c * 16, c * 5);
        g.setColor(1, 1, 1, 1);
    }

    /**
     * A node as a framed picture. wake: 0 = asleep, 1 = awake, between = stirring. shade darkens the sleeping picture.
     * The frame takes the colour of its path; a node between two paths takes both.
     */
    private static void medal(GuiGraphics g, Rays.Node n, int x, int y, int size, float wake, float shade, int left, int right) {
        int pic = iconOf(n);
        if (n.hybrid() && pic < OURS) pic += PICTURES * 2;
        int in = n.keystone() ? Math.round(size * 0.84F) : size;
        int tone = blend(0xFFFFFFFF, 0xFF000000, shade);
        if (pic >= OURS) {
            float d = (tone >> 16 & 255) / 255F;
            g.setColor(d, d, d, 1);
            if (wake < 1) CallingClient.icon(g, pic - OURS, x - in / 2, y - in / 2, in, false);
            g.setColor(d, d, d, wake);
            if (wake > 0) CallingClient.icon(g, pic - OURS, x - in / 2, y - in / 2, in, true);
            g.setColor(1, 1, 1, 1);
        } else {
            if (wake < 1) art(g, pic + PICTURES, x, y, in, tone);
            if (wake > 0) art(g, pic, x, y, in, alpha(tone, wake));
        }
        if (n.hybrid()) {
            art(g, HALF_L, x, y, size, left);
            art(g, HALF_R, x, y, size, right);
        } else {
            art(g, n.keystone() ? CROWN : FRAME, x, y, size, left);
        }
    }

    static int alpha(int c, float a) {
        return ((int) (Mth.clamp(a, 0, 1) * 255) << 24) | (c & 0xFFFFFF);
    }

    private Rays.Node selected;

    /** For screenshots and the Keeper's Book: show this node on the card. */
    public RaysScreen select(String id) {
        selected = Rays.node(id);
        return this;
    }

    /** Tests: how many pairs of skills touch, or stand on a word or a button, in a window of this size. */
    public int touching() {
        int n = 0;
        for (int i = 0; i < Rays.NODES.size(); i++) {
            Rays.Node a = Rays.NODES.get(i);
            int r = size(a) / 2;
            if (nodeX(a) - r < 0 || nodeX(a) + r > treeW() || nodeY(a) - r < top() - 1 || nodeY(a) + r > bottom() + 1) n++;
            for (int j = 0; j < i; j++) {
                Rays.Node b = Rays.NODES.get(j);
                if (Math.hypot(nodeX(a) - nodeX(b), nodeY(a) - nodeY(b)) < (size(a) + size(b)) / 2.0) n++;
            }
        }
        return n;
    }

    /** The info card on the right; 0 on very narrow screens (then a tooltip is used instead). */
    private int cardW() {
        return width >= 340 ? Mth.clamp((int) (width * 0.3F), 112, 160) : 0;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        g.fill(0, 0, width, height, 0xFF07050C);
        float t = age + pt;
        int cw = cardW();
        int treeR = width - cw - (cw > 0 ? 10 : 0);
        Rays.Node hovered = mouseX < treeR ? nodeAt(mouseX, mouseY) : null;

        // Each path's own sky follows the tree when it is dragged and zoomed.
        int sw = (int) (RaysMap.W * zoom * 3.1F), sh = (int) (RaysMap.H * zoom * 3.1F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(SKY, cx - sw / 2, cy - sh / 2, sw, sh, 0, 0, 512, 512, 512, 512);

        // Thousands of small fills: drawn as one batch (unbatched, each fill was its own draw call and the screen lagged).
        List<Runnable> labels = new ArrayList<>();
        g.drawManaged(() -> drawLinks(g, t, hovered));
        drawNodes(g, t, hovered, labels);
        g.drawManaged(() -> drawBursts(g, pt));
        labels.forEach(Runnable::run);

        // Title and counters over the tree.
        int mid = treeR / 2;
        Rays.Branch mine = Rays.Branch.of(rayClass);
        String path = mine == null ? "Путь не выбран" : "Путь: " + mine.title;
        Component title = Component.literal("Древо Лучей").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        String pts = "Лучи: " + rays;
        // The title stands in the middle, or between the path and the counter when they are long; in a very narrow window the path gives way.
        int tw = font.width(title), from = 18 + font.width(path), to = treeR - 16 - font.width(pts);
        if (mine != null && to - from < tw) from = 18 + font.width(path = mine.title);
        if (to - from >= tw) g.drawCenteredString(font, title, Mth.clamp(mid, from + (tw + 1) / 2, to - (tw + 1) / 2), 8, 0xFFFFFF);
        g.drawString(font, path, 10, 8, mine == null ? 0xAAAAAA : color(mine));
        g.drawString(font, pts, treeR - 8 - font.width(pts), 8, rays > 0 ? 0xFFF0C060 : 0x888888);

        if (cw > 0) drawCard(g, t, hovered, width - cw - 6, cw);

        super.render(g, mouseX, mouseY, pt);

        if (!choice().isEmpty()) {
            hint(g, choice(), mid, treeR - 12);
        } else {
            g.drawCenteredString(font, "колесо: масштаб · перетаскивание: сдвиг", mid, height - 12, 0x6A6070);
        }
        if (flashAge < 30 && !flash.isEmpty()) g.drawCenteredString(font, flash, mid, 22, 0xFFE0A0);

        if (cw == 0 && hovered != null) g.renderTooltip(font, tooltip(hovered), mouseX, mouseY);
    }

    /** Words over the row of buttons, on as many lines as they need. */
    private void hint(GuiGraphics g, String text, int mid, int w) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), w);
        int y = height - 32 - lines.size() * 10;
        g.fill(mid - w / 2 - 2, y - 3, mid + w / 2 + 2, height - 31, 0xB007050C);
        for (FormattedCharSequence l : lines) {
            g.drawCenteredString(font, l, mid, y, 0xE0D4B8);
            y += 10;
        }
    }

    private String lastHover = "";

    private void drawLinks(GuiGraphics g, float t, Rays.Node hovered) {
        String hoverId = hovered == null ? "" : hovered.id();
        if (!hoverId.equals(lastHover)) {
            lastHover = hoverId;
            if (hovered != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_HOVER.get(), 0.75F + hovered.ring() * 0.07F, 0.35F));
        }
        Set<String> pathIds = new HashSet<>();
        if (hovered != null) collectPath(hovered, pathIds);
        if (selected != null) collectPath(selected, pathIds);
        for (Rays.Node n : Rays.NODES) {
            List<int[]> from = new ArrayList<>();
            if (n.ring() == 1) from.add(new int[]{cx, cy});
            for (Rays.Node par : Rays.parents(n)) from.add(new int[]{nodeX(par), nodeY(par)});
            int nx = nodeX(n), ny = nodeY(n);
            boolean lit = NODES.contains(n.id());
            boolean onPath = pathIds.contains(n.id());
            int c = nodeColor(n);
            for (int[] f : from) {
                int col = lit ? alpha(c, 0.85F) : onPath ? alpha(blend(c, 0xFFFFFFFF, 0.4F), 0.75F) : alpha(c, 0.42F);
                line(g, f[0], f[1], nx, ny, col, lit || onPath ? 2 : 1);
                if (lit) {
                    float k = ((t * 0.03F) + (n.id().hashCode() & 7) * 0.13F) % 1F;
                    int sx = Math.round(Mth.lerp(k, f[0], nx)), sy = Math.round(Mth.lerp(k, f[1], ny));
                    g.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFFFFF6D8);
                }
            }
        }
    }

    private void drawNodes(GuiGraphics g, float t, Rays.Node hovered, List<Runnable> labels) {
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);

        // The Core: a warm glow, a flare that slowly turns its brightness, a white heart.
        sprite(g, GLOW, cx, cy, (int) (half() * 7 + 6 * pulse), 0xFFFFA040, true);
        sprite(g, GLOW, cx, cy, half() * 4, 0xC0FFD080, true);
        sprite(g, STAR, cx, cy, (int) (half() * 3.4F), alpha(0xFFF4D6, 0.5F + 0.4F * pulse), true);
        sprite(g, DISC, cx, cy, Math.max(6, half()), 0xFFFFE6B0, false);

        // Path names over and under their corners.
        for (Rays.Branch b : Rays.Branch.values()) {
            boolean up = Math.sin(Math.toRadians(b.angle)) < 0;
            int lx = cx + Math.round((Math.cos(Math.toRadians(b.angle)) < 0 ? -0.6F : 0.6F) * RaysMap.W * zoom);
            int ly = cy + (up ? -1 : 1) * Math.round(RaysMap.H * zoom) + (up ? -11 : 3);
            labels.add(() -> g.drawCenteredString(font, Component.literal(b.title).withStyle(ChatFormatting.BOLD), lx, ly, color(b)));
        }

        for (Rays.Node n : Rays.NODES) {
            int x = nodeX(n), y = nodeY(n);
            boolean got = NODES.contains(n.id());
            boolean avail = Rays.available(rayClass, OPENED, NODES, n);
            boolean afford = avail && rays >= n.cost();
            boolean locked = Rays.lockedFor(rayClass, OPENED, n);
            boolean hov = n == hovered, sel = n == selected;
            int c = nodeColor(n);
            int d = size(n) + (hov ? 2 : 0);

            if (got) sprite(g, GLOW, x, y, d * 2, alpha(c, 0.6F), true);
            else if (afford) sprite(g, GLOW, x, y, d * 2, alpha(c, 0.25F + 0.35F * pulse), true);
            if (sel) sprite(g, RING, x, y, d + 7, alpha(0xFFFFFF, 0.6F + 0.3F * pulse), false);

            // Open: awake in a bright frame. Can be opened now: stirs in time with its glow. Closed: asleep in dull iron.
            int[] edge = {n.hybrid() ? color(n.branch()) : c, n.hybrid() ? color(n.second()) : c};
            for (int i = 0; i < 2; i++) {
                edge[i] = got ? blend(edge[i], 0xFFFFFFFF, 0.25F) : afford ? blend(edge[i], 0xFFFFFFFF, 0.3F * pulse) : avail ? blend(edge[i], 0xFF262230, 0.2F)
                        : locked ? blend(edge[i], 0xFF3E3A46, 0.85F) : blend(edge[i], 0xFF4A4654, hov ? 0.4F : 0.7F);
            }
            float wake = got ? 1 : afford ? 0.35F + 0.4F * pulse : hov || sel ? 0.3F : 0;
            medal(g, n, x, y, d, wake, got || afford || hov ? 0 : locked ? 0.32F : avail ? 0.05F : 0.2F, edge[0], edge[1]);
        }
    }

    private void drawBursts(GuiGraphics g, float pt) {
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
            int al = (int) (255 * (1 - a / 24F));
            ringCircleSolid(g, x, y, half() + a * 2.2F, al << 24 | (nodeColor(n) & 0xFFFFFF));
            for (int i = 0; i < 10; i++) {
                double ang = i * Math.PI / 5 + n.id().hashCode();
                int sx = x + (int) (Math.cos(ang) * a * 3), sy = y + (int) (Math.sin(ang) * a * 3);
                g.fill(sx, sy, sx + 2, sy + 2, al << 24 | 0xFFF0C0);
            }
        }
    }

    // ---------------------------------------------------------------- the info card

    private int btnX0, btnY0, btnX1, btnY1;
    private final SkillFilm film = new SkillFilm();

    private void drawCard(GuiGraphics g, float t, Rays.Node hovered, int x0, int w) {
        int y0 = 20, y1 = height - 8, x1 = x0 + w;
        WispArt.panel(g, x0, y0, w, y1 - y0);
        btnX0 = btnX1 = 0;
        Rays.Node n = selected != null ? selected : hovered;
        int pad = 11, tw = w - pad * 2, y = y0 + 11;
        int big = height >= 220 ? 56 : 40;
        if (n == null) {
            Rays.Branch mine = Rays.Branch.of(rayClass);
            int c = mine == null ? 0xFFE8B04A : color(mine);
            sprite(g, GLOW, x0 + w / 2, y + big / 2, big * 3 / 2, alpha(c, 0.4F), true);
            if (mine == null) sprite(g, STAR, x0 + w / 2, y + big / 2, big * 3 / 4, c, false);
            else medal(g, keystoneOf(mine), x0 + w / 2, y + big / 2, big, 1, 0, blend(c, 0xFFFFFFFF, 0.25F), 0);
            y += big + 5;
            y = text(g, mine == null ? "Путь не выбран" : mine.title, x0 + pad, y, tw, c | 0xFF000000, true);
            for (Rays.Branch b : Rays.Branch.values()) if (mine != null && OPENED.contains(b.id)) y = text(g, "+ " + b.title, x0 + pad, y, tw, color(b), false);
            y += 4;
            String hint = mine == null ? "Выбери путь кнопками снизу. Наведи на узел, чтобы прочитать о нём."
                    : "Наведи на знак или нажми на него, чтобы рассмотреть. Открытых узлов: " + NODES.size() + ".";
            text(g, hint, x0 + pad, y, tw, 0xFFBDB2A0, false);
            return;
        }
        int c = nodeColor(n);
        boolean got = NODES.contains(n.id());
        boolean avail = Rays.available(rayClass, OPENED, NODES, n);
        boolean afford = avail && rays >= n.cost();
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);
        int ca = n.hybrid() ? color(n.branch()) : c, cb = n.hybrid() ? color(n.second()) : c;
        String state;
        int sc;
        if (got) { state = "Открыто"; sc = 0xFF7AD46A; }
        else if (rayClass.isEmpty()) { state = "Сначала выбери путь"; sc = 0xFFE0C060; }
        else if (Rays.foreign(rayClass, n)) { state = "Эта сила слушается только своего пути"; sc = 0xFF8A8090; }
        else if (Rays.lockedFor(rayClass, OPENED, n)) { state = "Дальше третьего круга чужой путь открывает Звезда распутья"; sc = 0xFFB04040; }
        else if (!avail) { state = n.hybrid() ? "Нужны оба соседних узла прошлого круга" : "Сначала открой узел ближе к Ядру"; sc = 0xFF8A8090; }
        else if (rays < n.cost()) { state = "Не хватает Лучей"; sc = 0xFFD06050; }
        else { state = ""; sc = 0; }
        String sub = n.hybrid() ? n.branch().title + " + " + n.second().title : n.branch().title + " · круг " + n.ring();
        String scene = SkillFilm.of(n);
        int mx = x0 + w / 2, wide = tw;
        if (scene != null) {
            // The words below come first: the window takes what they and the button leave.
            int rows = font.split(Component.literal(n.title()).withStyle(ChatFormatting.BOLD), tw).size() + font.split(Component.literal(n.desc()), tw).size()
                    + font.split(Component.literal(sub), tw).size() + (n.keystone() || Rays.key(n) ? 1 : 0) + (state.isEmpty() ? 0 : font.split(Component.literal(state), tw).size()) + 1;
            big = Mth.clamp(y1 - 11 - 16 - 14 - y - rows * 10, 24, tw / 2);
            wide = Math.min(tw, big * 3);
            film.draw(g, scene, t, mx - wide / 2, y, wide, big, blend(c, 0xFF000000, got ? 0 : 0.35F));
        }
        int size = scene == null ? big : 22, px = scene == null ? mx : mx - wide / 2 + 9, py = scene == null ? y + big / 2 : y + 9;
        if (scene == null) sprite(g, GLOW, px, py, size * 3 / 2, alpha(c, got ? 0.55F : 0.3F), true);
        medal(g, n, px, py, size, got ? 1 : 0.55F, 0, got ? blend(ca, 0xFFFFFFFF, 0.25F) : ca, got ? blend(cb, 0xFFFFFFFF, 0.25F) : cb);
        y += big + 5;
        y = text(g, n.title(), x0 + pad, y, tw, blend(c, 0xFFFFFFFF, 0.35F), true);
        y = text(g, sub, x0 + pad, y + 1, tw, 0xFF9C8A6E, false);
        y = text(g, n.desc(), x0 + pad, y + 5, tw, 0xFFE6DECC, false);
        if (Rays.key(n)) y = text(g, "★ Ключевой навык", x0 + pad, y + 4, tw, 0xFFE8B04A, false);
        else if (n.keystone()) y = text(g, "★ Венец пути", x0 + pad, y + 4, tw, 0xFFE8B04A, false);

        // The state and the open button at the bottom.
        int by1 = y1 - 11, by0 = by1 - 16;
        if (!state.isEmpty()) {
            List<FormattedCharSequence> ls = font.split(Component.literal(state), tw);
            int sy = (got ? by1 - 8 : by0 - 4) - ls.size() * 10 + 2;
            for (FormattedCharSequence l : ls) {
                g.drawString(font, l, x0 + pad, sy, sc, false);
                sy += 10;
            }
        }
        if (!got) {
            btnX0 = x0 + pad; btnX1 = x1 - pad; btnY0 = by0; btnY1 = by1;
            int edge = afford ? blend(0xFFB08040, 0xFFFFE0A0, pulse * 0.6F) : 0xFF3A3440;
            g.fill(btnX0, btnY0, btnX1, btnY1, edge);
            g.fill(btnX0 + 1, btnY0 + 1, btnX1 - 1, btnY1 - 1, afford ? 0xFF46301A : 0xFF1A161E);
            String label = "Открыть · " + n.cost() + " " + Rays.word(n.cost());
            g.drawCenteredString(font, label, (btnX0 + btnX1) / 2, btnY0 + 4, afford ? 0xFFFFE6B4 : 0xFF6A6270);
        }
    }

    private static Rays.Node keystoneOf(Rays.Branch b) {
        for (Rays.Node n : Rays.NODES) if (n.keystone() && n.branch() == b) return n;
        return Rays.NODES.get(0);
    }

    /** Wrapped text, returns the y under it. */
    private int text(GuiGraphics g, String s, int x, int y, int w, int color, boolean bold) {
        Component c = bold ? Component.literal(s).withStyle(ChatFormatting.BOLD) : Component.literal(s);
        for (FormattedCharSequence l : font.split(c, w)) {
            g.drawString(font, l, x, y, color, false);
            y += 10;
        }
        return y;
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
        boolean avail = Rays.available(rayClass, OPENED, NODES, n);
        String state;
        ChatFormatting col;
        if (got) { state = "Открыто"; col = ChatFormatting.GREEN; }
        else if (rayClass.isEmpty()) { state = "Сначала выбери путь"; col = ChatFormatting.YELLOW; }
        else if (Rays.lockedFor(rayClass, OPENED, n)) { state = "Нужна Звезда распутья"; col = ChatFormatting.DARK_RED; }
        else if (!avail) { state = n.hybrid() ? "Нужны оба соседних узла прошлого круга" : "Сначала открой предыдущий круг"; col = ChatFormatting.GRAY; }
        else if (rays < n.cost()) { state = "Не хватает Лучей"; col = ChatFormatting.RED; }
        else { state = "Нажми, чтобы открыть"; col = ChatFormatting.AQUA; }
        out.add(Component.literal(state).withStyle(col).getVisualOrderText());
        return out;
    }

    private void tryUnlock(Rays.Node n) {
        if (Rays.available(rayClass, OPENED, NODES, n) && rays >= n.cost()) {
            Net.CHANNEL.sendToServer(new RaysActionPacket("unlock", n.id()));
            bursts.put(n.id(), 0);
            flash("Открыто: " + n.title());
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F));
        } else {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_DENIED.get(), 1.0F));
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int cw = cardW();
            if (cw > 0 && btnX1 > 0 && selected != null && mx >= btnX0 && mx < btnX1 && my >= btnY0 && my < btnY1) {
                tryUnlock(selected);
                return true;
            }
            if (cw > 0 && mx >= width - cw - 6) return super.mouseClicked(mx, my, button);
            Rays.Node n = nodeAt((int) mx, (int) my);
            if (n != null) {
                if (cw == 0 || n == selected) tryUnlock(n); // narrow screen, or a second click on the chosen node
                else {
                    selected = n;
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.3F, 0.35F));
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- drawing helpers

    static int blend(int a, int b, float f) {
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

    static void ringCircleSolid(GuiGraphics g, int x, int y, float r, int color) {
        int steps = Math.max(24, (int) (r * 2));
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = x + (int) Math.round(Math.cos(a) * r), py = y + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 2, py + 2, color);
        }
    }

    static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color, int thick) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            float f = steps == 0 ? 0 : (float) i / steps;
            int x = Math.round(Mth.lerp(f, x0, x1)), y = Math.round(Mth.lerp(f, y0, y1));
            g.fill(x, y, x + thick, y + thick, color);
        }
    }
}
