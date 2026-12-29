package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.WispHue;
import com.snowikss.fadedworld.game.WispTree;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispActionPacket;
import com.snowikss.fadedworld.network.WispPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The small light's tree, in the look of the «Созвездие» screen: the light itself at the bottom, four paths
 * rising from it, others for every class. Its key skill, the one it is born with, lies beside it. Around an open skill runs a ring that fills as the skill grows by itself; dots under it are its ranks.
 */
public class WispTreeScreen extends Screen {
    private static final ResourceLocation SKY = new ResourceLocation(FadedWorld.MODID, "textures/gui/wisp_sky.png");
    /** Half the size of a picture; set by the room there is. */
    private int half = 13;

    private UiTheme.FadedButton undress;
    private int ox, oy, age;
    private float reach;
    private WispTree.Skill selected;
    private final Map<String, Integer> bursts = new HashMap<>();
    private int btnX0, btnY0, btnX1, btnY1;
    private String btnAction = "";

    public WispTreeScreen() {
        super(Component.literal("Древо Огонька"));
    }

    public static void onState(WispPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof WispTreeScreen s) {
            for (String id : p.nodes()) if (!ClientState.wispNodes.contains(id)) s.bursts.put(id, 0);
        }
        ClientState.wispLevel = p.level();
        ClientState.wispProgress = p.progress();
        ClientState.wispSparks = p.sparks();
        ClientState.wispNodes = p.nodes();
        ClientState.wispFree = p.free();
        ClientState.wispUses = p.uses();
        ClientState.wispWear = p.wear();
        ClientState.wispOres = p.ores();
        ClientState.wispStrength = p.strength();
        ClientState.wispKind = p.kind();
        ClientState.echo = p.echo();
        if (p.open() == 1 && !(mc.screen instanceof WispTreeScreen)) mc.setScreen(new WispTreeScreen());
        if (p.open() == 2) mc.setScreen(new WispMenuScreen());
    }

    /** Show this skill on the card. */
    public WispTreeScreen select(String id) {
        selected = id.startsWith("k_") ? tree().key() : tree().skill(id);
        return this;
    }

    private int cardW() {
        return Mth.clamp((int) (width * 0.34F), 124, 170);
    }

    private int treeW() {
        return width - cardW() - 10;
    }

    @Override
    protected void init() {
        ox = treeW() / 2;
        oy = height - 48;
        // The outer paths stand at about ±51 degrees from the vertical.
        reach = Math.min(Math.min(oy - 40, 250), (treeW() / 2F - 24) / 0.79F);
        half = Mth.clamp((int) (reach * 0.105F) - 2, 7, 21);
        addRenderableWidget(new UiTheme.FadedButton(8, 20, 62, 14, Component.literal("Лучи (K)"),
                b -> Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.RaysActionPacket("open", ""))));
        undress = addRenderableWidget(new UiTheme.FadedButton(ox + 48, height - 20, 40, 14, Component.literal("Снять"),
                b -> Net.CHANNEL.sendToServer(new WispActionPacket("undress", ""))));
        undress.visible = ClientState.wispWear != 0;
    }

    @Override
    public void tick() {
        age++;
        undress.visible = ClientState.wispWear != 0;
        bursts.replaceAll((k, v) -> v + 1);
        bursts.values().removeIf(v -> v > 24);
    }

    private static WispTree.Tree tree() {
        return WispTree.tree(ClientState.wispKind);
    }

    /** Everything in the tree of a class has the colour of its small light; without a class each path has its own. */
    private static int color(WispTree.Skill s) {
        return ClientState.wispKind.isEmpty() ? s.path().color : 0xFF000000 | WispHue.main(WispTree.hue(ClientState.wispKind));
    }

    /** A picture with its frame in the colour of the small light: dim while the skill sleeps, brighter when lit up. Without a class it stays brass. */
    private static void picture(GuiGraphics g, WispTree.Skill s, int x, int y, int size, boolean awake, float light) {
        WispArt.picture(g, s.id(), x, y, size, awake);
        if (ClientState.wispKind.isEmpty()) {
            if (light > 0) WispArt.frame(g, x, y, size, light);
            return;
        }
        int c = color(s);
        WispArt.paint(g, x, y, size, awake ? c : RaysScreen.blend(c, 0xFF1A1820, 0.45F), awake ? 1 : 0.8F);
        if (light > 0) WispArt.paint(g, x, y, size, RaysScreen.blend(c, 0xFFFFFFFF, 0.45F), light);
    }

    private static boolean isKey(WispTree.Skill s) {
        return s == tree().key();
    }

    /** A side skill stands halfway to the next path, on the inner side. */
    private static double angle(WispTree.Skill s) {
        return Math.toRadians(s.path().angle + (!s.side() ? 0 : s.path() == WispTree.Path.WARD ? -17 : 17));
    }

    private float dist(WispTree.Skill s) {
        return reach * (s.side() ? 0.68F : 0.34F + 0.22F * (s.tier() - 1));
    }

    /** Tests: how many pairs of skills touch in a window of this size. */
    public int touching() {
        int n = 0;
        java.util.List<WispTree.Skill> all = new java.util.ArrayList<>(tree().skills());
        if (tree().key() != null) all.add(tree().key());
        for (int i = 0; i < all.size(); i++) for (int j = 0; j < i; j++)
            if (Math.hypot(nodeX(all.get(i)) - nodeX(all.get(j)), nodeY(all.get(i)) - nodeY(all.get(j))) < half * 2) n++;
        return n;
    }

    private int nodeX(WispTree.Skill s) {
        return isKey(s) ? ox - 62 : ox + (int) Math.round(Math.cos(angle(s)) * dist(s));
    }

    private int nodeY(WispTree.Skill s) {
        return isKey(s) ? height - 25 : oy + (int) Math.round(Math.sin(angle(s)) * dist(s));
    }

    private WispTree.Skill skillAt(double mx, double my) {
        WispTree.Skill key = tree().key();
        if (key != null && Math.hypot(mx - nodeX(key), my - nodeY(key)) <= half + 1) return key;
        for (WispTree.Skill s : tree().skills()) if (Math.hypot(mx - nodeX(s), my - nodeY(s)) <= half + 1) return s;
        return null;
    }

    private static boolean open(WispTree.Skill s) {
        return ClientState.wispNodes.contains(s.id());
    }

    private static float uses(WispTree.Skill s) {
        return ClientState.wispUses.getOrDefault(s.id(), 0F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        g.fill(0, 0, width, height, 0xFF07050C);
        float t = age + pt;
        WispTree.Skill hovered = mouseX < treeW() ? skillAt(mouseX, mouseY) : null;

        // In the picture the light is at (256, 420) and the glow reaches 340 up.
        int size = (int) (reach * 512 / 320F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(SKY, ox - size / 2, oy - size * 420 / 512, size, size, 0, 0, 512, 512, 512, 512);

        g.drawManaged(() -> {
            drawEmbers(g, t);
            drawLinks(g, t, hovered);
        });
        drawLight(g, t);
        drawSkills(g, t, hovered);
        g.drawManaged(() -> {
            drawRings(g);
            drawBursts(g, pt);
        });

        for (WispTree.Skill tip : tree().skills()) {
            if (tip.side() || tip.tier() != 4) continue;
            g.drawCenteredString(font, Component.literal(tree().title(tip.path())).withStyle(ChatFormatting.BOLD), nodeX(tip), nodeY(tip) - half - 13, color(tip));
        }

        g.drawString(font, Component.literal("Древо Огонька").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 8, 7, 0xFFFFFF);
        String sparks = "Искры: " + ClientState.wispSparks;
        g.drawString(font, sparks, treeW() - 6 - font.width(sparks), 7, ClientState.wispSparks > 0 ? 0xFFF0C060 : 0x888888);
        String step = "ступень " + ClientState.wispLevel;
        g.drawCenteredString(font, step, ox, height - 22, 0xFFE8C890);
        if (ClientState.wispProgress < 100) {
            g.fill(ox - 41, height - 11, ox + 41, height - 6, 0xFF2A2430);
            g.fill(ox - 40, height - 10, ox - 40 + 80 * ClientState.wispProgress / 100, height - 7, 0xFFE8A040);
        }

        drawCard(g, t, hovered);
        super.render(g, mouseX, mouseY, pt);
    }

    private void drawEmbers(GuiGraphics g, float t) {
        for (int i = 0; i < 34; i++) {
            float life = (t * (0.004F + (i % 5) * 0.0012F) + i * 0.137F) % 1F;
            double a = Math.toRadians(-90 + (i * 37 % 90 - 45) * (0.4F + 0.6F * life)) + Math.sin(t * 0.03F + i) * 0.05;
            float r = 16 + life * reach * 1.1F;
            int x = ox + (int) (Math.cos(a) * r), y = oy + (int) (Math.sin(a) * r);
            int s = i % 6 == 0 ? 2 : 1;
            g.fill(x, y, x + s, y + s, RaysScreen.alpha(0xFFB860, 0.75F * (1 - life)));
        }
    }

    private void drawLinks(GuiGraphics g, float t, WispTree.Skill hovered) {
        Set<String> way = new HashSet<>();
        for (WispTree.Skill s = selected != null ? selected : hovered; s != null; s = s.from() == null ? null : tree().skill(s.from())) way.add(s.id());
        for (WispTree.Skill s : tree().skills()) {
            WispTree.Skill from = s.from() == null ? null : tree().skill(s.from());
            int x0 = from == null ? ox : nodeX(from), y0 = from == null ? oy : nodeY(from), x1 = nodeX(s), y1 = nodeY(s);
            boolean lit = open(s), on = way.contains(s.id());
            int c = color(s);
            RaysScreen.line(g, x0, y0, x1, y1, lit ? RaysScreen.alpha(c, 0.85F) : on ? RaysScreen.alpha(RaysScreen.blend(c, 0xFFFFFFFF, 0.4F), 0.7F)
                    : RaysScreen.alpha(c, 0.28F), lit || on ? 2 : 1);
            if (lit) {
                float k = (t * 0.025F + s.tier() * 0.23F + s.path().ordinal() * 0.4F) % 1F;
                int sx = Math.round(Mth.lerp(k, x0, x1)), sy = Math.round(Mth.lerp(k, y0, y1));
                g.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFFFFF6D8);
            }
        }
    }

    /** The light itself, the same as in the world: bigger with every step, and what it has learned shows on it. */
    private void drawLight(GuiGraphics g, float t) {
        int lvl = Math.max(1, ClientState.wispLevel), hue = WispTree.hue(ClientState.wispKind);
        RaysScreen.sprite(g, RaysScreen.GLOW, ox, oy, (int) (56 + lvl * 8 + 8 * Mth.sin(t * 0.12F)), 0xFF000000 | WispHue.main(hue), true);
        com.snowikss.fadedworld.client.model.WispPortrait.draw(g, ox, oy - 1 - lvl * 1.3F + Mth.sin(t * 0.09F) * 1.5F, 5.5F + lvl * 0.5F, hue, lvl,
                com.snowikss.fadedworld.entity.EmberWisp.learned(ClientState.wispKind, ClientState.wispNodes), ClientState.wispWear, t);
    }

    private void drawSkills(GuiGraphics g, float t, WispTree.Skill hovered) {
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);
        WispTree.Skill key = tree().key();
        if (key != null) {
            int d = (half + (key == hovered ? 1 : 0)) * 2;
            RaysScreen.sprite(g, RaysScreen.GLOW, nodeX(key), nodeY(key), d * 2, RaysScreen.alpha(color(key), 0.6F), true);
            picture(g, key, nodeX(key), nodeY(key), d, true, key == hovered || key == selected ? 0.7F : 0);
        }
        for (WispTree.Skill s : tree().skills()) {
            int x = nodeX(s), y = nodeY(s), c = color(s);
            boolean got = open(s), can = WispTree.available(ClientState.wispNodes, s), ready = can && ClientState.wispSparks > 0;
            int d = (half + (s == hovered ? 1 : 0)) * 2;
            if (got) RaysScreen.sprite(g, RaysScreen.GLOW, x, y, d * 2, RaysScreen.alpha(c, 0.55F), true);
            else if (ready) RaysScreen.sprite(g, RaysScreen.GLOW, x, y, d * 2, RaysScreen.alpha(c, 0.25F + 0.3F * pulse), true);
            picture(g, s, x, y, d, got, ready ? 0.35F + 0.65F * pulse : s == hovered || s == selected ? 0.7F : 0);
        }
    }

    /** How far each open skill has grown: a ring that fills towards the next rank, and a dot for every rank. */
    private void drawRings(GuiGraphics g) {
        for (WispTree.Skill s : tree().skills()) {
            if (!open(s)) continue;
            int x = nodeX(s), y = nodeY(s), rank = WispTree.rank(s, uses(s));
            int bright = RaysScreen.blend(color(s), 0xFFFFFFFF, 0.6F);
            int steps = 60, full = Math.round(steps * WispTree.rankProgress(s, uses(s)));
            for (int i = 0; i < full; i++) {
                double a = -Math.PI / 2 + i * Math.PI * 2 / steps;
                int px = x + (int) Math.round(Math.cos(a) * (half - 0.5)), py = y + (int) Math.round(Math.sin(a) * (half - 0.5));
                g.fill(px - 1, py - 1, px + 1, py + 1, bright);
            }
            for (int i = 0; i < WispTree.MAX_RANK; i++) {
                int px = x - 12 + i * 3;     // no wider than the picture, or it lies on the neighbour
                g.fill(px - 1, y + half, px + 3, y + half + 4, 0xFF0C0910);
                g.fill(px, y + half + 1, px + 2, y + half + 3, i < rank ? 0xFFFFE6A8 : 0xFF4A4250);
            }
        }
    }

    private void drawBursts(GuiGraphics g, float pt) {
        bursts.forEach((id, v) -> {
            WispTree.Skill s = WispTree.skill(id);
            if (s == null) return;
            float a = v + pt, fade = 1 - a / 25F;
            RaysScreen.ringCircleSolid(g, nodeX(s), nodeY(s), half + a * 2, RaysScreen.alpha(color(s), fade));
            for (int i = 0; i < 10; i++) {
                double ang = i * Math.PI / 5;
                int sx = nodeX(s) + (int) (Math.cos(ang) * a * 3), sy = nodeY(s) + (int) (Math.sin(ang) * a * 3);
                g.fill(sx, sy, sx + 2, sy + 2, RaysScreen.alpha(0xFFF0C0, fade));
            }
        });
    }

    // ---------------------------------------------------------------- the card

    private void drawCard(GuiGraphics g, float t, WispTree.Skill hovered) {
        int w = cardW(), x0 = width - w - 6, x1 = x0 + w, y0 = 8, y1 = height - 8, pad = 11, x = x0 + pad, tw = w - pad * 2;
        WispArt.panel(g, x0, y0, w, y1 - y0);
        btnAction = "";
        WispTree.Skill s = selected != null ? selected : hovered;
        int y = y0 + 12;
        if (s == null) {
            y = text(g, "Огонёк", x, y, tw, 0xFFF0C060, true) + 4;
            y = text(g, "Он растёт и копит искры. Искра открывает умение, а дальше оно крепнет само, от дела.", x, y, tw, 0xFFE6DECC, false) + 5;
            y = text(g, "Чему-то он научится и без искр, глядя на тебя.", x, y, tw, 0xFFBDB2A0, false) + 5;
            text(g, "Ошибиться нельзя: искру можно забрать, а навык он запомнит.", x, y, tw, 0xFFBDB2A0, false);
            return;
        }
        if (isKey(s)) {
            keyCard(g, s, t, x, y, tw, y1);
            return;
        }
        boolean got = open(s);
        int rank = WispTree.rank(s, uses(s));
        // The picture takes what the words leave, so the last line never hides under the button.
        int rows = lines(s.title(), tw, true) + 1 + lines(s.desc(), tw, false) + lines(WispTree.effect(s.id(), rank), tw, false);
        if (rank < WispTree.MAX_RANK) rows += lines(WispTree.roman(rank + 1) + ": " + WispTree.effect(s.id(), rank + 1), tw, false) + lines("Крепнет, когда " + s.grows() + ".", tw, false) + 1;
        int c = color(s), big = Mth.clamp(y1 - 11 - 16 - 4 - y - rows * 10 - 13, 28, tw / 2);
        scene(g, s, t, x, y - 1, tw, big, c, got);
        int ty = text(g, s.title(), x, y + big + 2, tw, RaysScreen.blend(c, 0xFFFFFFFF, 0.35F), true);
        ty = text(g, got ? "Ступень " + WispTree.roman(rank) : isKey(s) ? "Ключевой навык" : tree().title(s.path()), x, ty, tw, 0xFF9C8A6E, false);
        y = ty + 3;
        y = text(g, s.desc(), x, y, tw, 0xFFE6DECC, false) + 4;
        y = text(g, WispTree.effect(s.id(), rank), x, y, tw, 0xFFF0C060, false);
        if (rank < WispTree.MAX_RANK) {
            y = text(g, WispTree.roman(rank + 1) + ": " + WispTree.effect(s.id(), rank + 1), x, y, tw, 0xFF9C8A6E, false) + 4;
            if (got) {
                g.fill(x, y, x + tw, y + 5, 0xFF2A2430);
                g.fill(x + 1, y + 1, x + 1 + (int) ((tw - 2) * WispTree.rankProgress(s, uses(s))), y + 4, c);
                y += 8;
            }
            text(g, "Крепнет, когда " + s.grows() + ".", x, y, tw, 0xFFBDB2A0, false);
        }

        boolean can = WispTree.available(ClientState.wispNodes, s), ready = can && ClientState.wispSparks > 0;
        int by1 = y1 - 11, by0 = by1 - 16;
        if (ready || WispTree.forgettable(tree(), ClientState.wispNodes, ClientState.wispFree, s)) {
            btnAction = ready ? "unlock" : "forget";
            btnX0 = x; btnX1 = x1 - pad; btnY0 = by0; btnY1 = by1;
            float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);
            g.fill(btnX0, btnY0, btnX1, btnY1, ready ? RaysScreen.blend(0xFFB08040, 0xFFFFE0A0, pulse * 0.6F) : 0xFF4A4250);
            g.fill(btnX0 + 1, btnY0 + 1, btnX1 - 1, btnY1 - 1, ready ? 0xFF46301A : 0xFF1A161E);
            g.drawCenteredString(font, ready ? "Научить · 1 искра" : "Забрать искру", (btnX0 + btnX1) / 2, btnY0 + 4, ready ? 0xFFFFE6B4 : 0xFFA89C90);
            return;
        }
        String state = got ? ClientState.wispFree.contains(s.id()) ? "Научился сам" : "Открыто" : can ? "Нужна искра: корми его" : "Сначала предыдущее умение";
        List<FormattedCharSequence> lines = font.split(Component.literal(state), tw);
        text(g, state, x, by1 - lines.size() * 10 + 1, tw, got ? 0xFF7AD46A : 0xFFB09880, false);
    }

    /** What the skill does, played over and over, with its picture in the corner. */
    private void scene(GuiGraphics g, WispTree.Skill s, float t, int x, int y, int tw, int h, int c, boolean got) {
        int wide = Math.min(tw, h * 3), left = x + (tw - wide) / 2;
        film.draw(g, "wisp:" + s.id(), t, left, y, wide, h, got ? c : RaysScreen.blend(c, 0xFF000000, 0.35F));
        picture(g, s, left + 9, y + 9, 22, got, 0);
    }

    private final SkillFilm film = new SkillFilm();

    private void keyCard(GuiGraphics g, WispTree.Skill s, float t, int x, int y, int tw, int y1) {
        int rows = lines(s.title(), tw, true) + lines(s.desc(), tw, false) + lines(WispTree.effect(s.id(), 1), tw, false) + 1;
        int big = Mth.clamp(y1 - 11 - 14 - y - rows * 10 - 13, 28, tw / 2), c = color(s);
        scene(g, s, t, x, y - 1, tw, big, c, true);
        y = text(g, s.title(), x, y + big + 2, tw, RaysScreen.blend(c, 0xFFFFFFFF, 0.35F), true);
        y = text(g, "Ключевой навык", x, y, tw, 0xFF9C8A6E, false) + 3;
        y = text(g, s.desc(), x, y, tw, 0xFFE6DECC, false) + 4;
        y = text(g, WispTree.effect(s.id(), 1), x, y, tw, 0xFFF0C060, false);
        if (y <= y1 - 11 - 9) text(g, "Есть с рождения", x, y1 - 11 - 9, tw, 0xFF7AD46A, false); // a long card has no room for it
    }

    private int lines(String s, int w, boolean bold) {
        return font.split(bold ? Component.literal(s).withStyle(ChatFormatting.BOLD) : Component.literal(s), w).size();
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

    private void act(WispTree.Skill s, String action) {
        Net.CHANNEL.sendToServer(new WispActionPacket(action, s.id()));
        click(1.2F);
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.35F));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            if (selected != null && !btnAction.isEmpty() && mx >= btnX0 && mx < btnX1 && my >= btnY0 && my < btnY1) {
                act(selected, btnAction);
                return true;
            }
            WispTree.Skill s = mx < treeW() ? skillAt(mx, my) : null;
            if (s != null) {
                // A second click on the chosen skill opens it; taking back is only on the button.
                if (s == selected && !isKey(s) && WispTree.available(ClientState.wispNodes, s) && ClientState.wispSparks > 0) act(s, "unlock");
                else {
                    selected = s;
                    click(1.3F);
                }
                return true;
            }
            if (super.mouseClicked(mx, my, button)) return true;
            if (mx < treeW()) selected = null;
            return false;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
