package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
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
 * The small light's tree, in the look of the «Созвездие» screen: the light itself at the bottom, three tongues of flame
 * rising from it. Around an open skill runs a ring that fills as the skill grows by itself; dots under it are its ranks.
 */
public class WispTreeScreen extends Screen {
    private static final ResourceLocation SKY = new ResourceLocation(FadedWorld.MODID, "textures/gui/wisp_sky.png");
    private static final int HALF = 12;
    private static final Map<String, Integer> ICONS = Map.ofEntries(
            Map.entry("ore", RaysScreen.PICK), Map.entry("pull", RaysScreen.MAGNET), Map.entry("zeal", RaysScreen.HASTE), Map.entry("vein", RaysScreen.CRYSTAL),
            Map.entry("fetch", RaysScreen.HAND),
            Map.entry("dash", RaysScreen.COMET), Map.entry("mark", RaysScreen.LOOK), Map.entry("sheaf", RaysScreen.BURST), Map.entry("shield", RaysScreen.SHIELD),
            Map.entry("ward", RaysScreen.AMULET), Map.entry("home", RaysScreen.HOME), Map.entry("wick", RaysScreen.LANTERN), Map.entry("warmth", RaysScreen.HEART));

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
        if (p.open() == 1 && !(mc.screen instanceof WispTreeScreen)) mc.setScreen(new WispTreeScreen());
        if (p.open() == 2) mc.setScreen(new WispMenuScreen());
    }

    /** Show this skill on the card. */
    public WispTreeScreen select(String id) {
        selected = WispTree.skill(id);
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
        // The outer skills stand at about ±47 degrees from the vertical.
        reach = Math.min(Math.min(oy - 44, 230), (treeW() / 2F - HALF - 8) / 0.74F);
        addRenderableWidget(new UiTheme.FadedButton(8, 20, 62, 14, Component.literal("Лучи (K)"),
                b -> Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.RaysActionPacket("open", ""))));
    }

    @Override
    public void tick() {
        age++;
        bursts.replaceAll((k, v) -> v + 1);
        bursts.values().removeIf(v -> v > 24);
    }

    private double angle(WispTree.Skill s) {
        if (s.id().equals("fetch")) return Math.toRadians(-110);
        int side = Integer.signum((int) (s.path().angle + 90));
        return Math.toRadians(s.path().angle + side * 3 * (s.tier() - 1));
    }

    private float dist(int tier) {
        return reach * (0.34F + 0.22F * (tier - 1));
    }

    /** «Гостинец» hangs between two paths, a little further out than the second ring, so that nothing touches. */
    private float dist(WispTree.Skill s) {
        return s.id().equals("fetch") ? reach * 0.70F : dist(s.tier());
    }

    private int nodeX(WispTree.Skill s) {
        return ox + (int) Math.round(Math.cos(angle(s)) * dist(s));
    }

    private int nodeY(WispTree.Skill s) {
        return oy + (int) Math.round(Math.sin(angle(s)) * dist(s));
    }

    private WispTree.Skill skillAt(double mx, double my) {
        for (WispTree.Skill s : WispTree.SKILLS) if (Math.hypot(mx - nodeX(s), my - nodeY(s)) <= HALF + 1) return s;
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

        for (WispTree.Path p : WispTree.Path.values()) {
            WispTree.Skill tip = WispTree.SKILLS.get(p.ordinal() * 4 + 3);
            g.drawCenteredString(font, Component.literal(p.title).withStyle(ChatFormatting.BOLD), nodeX(tip), nodeY(tip) - HALF - 13, p.color);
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
        for (WispTree.Skill s = selected != null ? selected : hovered; s != null; s = s.parent()) way.add(s.id());
        for (WispTree.Skill s : WispTree.SKILLS) {
            WispTree.Skill from = s.parent();
            int x0 = from == null ? ox : nodeX(from), y0 = from == null ? oy : nodeY(from), x1 = nodeX(s), y1 = nodeY(s);
            boolean lit = open(s), on = way.contains(s.id());
            int c = s.path().color;
            RaysScreen.line(g, x0, y0, x1, y1, lit ? RaysScreen.alpha(c, 0.85F) : on ? RaysScreen.alpha(RaysScreen.blend(c, 0xFFFFFFFF, 0.4F), 0.7F)
                    : RaysScreen.alpha(c, 0.28F), lit || on ? 2 : 1);
            if (lit) {
                float k = (t * 0.025F + s.tier() * 0.23F + s.path().ordinal() * 0.4F) % 1F;
                int sx = Math.round(Mth.lerp(k, x0, x1)), sy = Math.round(Mth.lerp(k, y0, y1));
                g.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFFFFF6D8);
            }
        }
    }

    /** The light itself: bigger with every step, with its eyes and the crust it has gathered. */
    private void drawLight(GuiGraphics g, float t) {
        int lvl = Math.max(1, ClientState.wispLevel);
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);
        int r = 7 + lvl, y = oy + Math.round(Mth.sin(t * 0.09F) * 1.5F);
        RaysScreen.sprite(g, RaysScreen.GLOW, ox, y, (int) (r * 8 + 8 * pulse), 0xFFFF9438, true);
        RaysScreen.sprite(g, RaysScreen.FLAME, ox, y - r, (int) (r * 2.9F + pulse * 2), 0xFFFF9A3C, true);
        // The crust circles behind the body, so that nothing ever covers the face.
        for (int i = 0; i < lvl - 1; i++) {
            double a = t * 0.05F + i * Math.PI * 2 / (lvl - 1);
            int px = ox + (int) (Math.cos(a) * r * 1.75F), py = y + (int) (Math.sin(a) * r * 0.7F);
            g.fill(px - 1, py - 1, px + 2, py + 2, 0xFF5A382C);
            g.fill(px - 1, py - 1, px + 2, py, 0xFFC8582A);
        }
        RaysScreen.sprite(g, RaysScreen.DISC, ox, y, r * 2, 0xFFFFA642, false);
        RaysScreen.sprite(g, RaysScreen.DISC, ox, y + 1, (int) (r * 1.5F), 0xFFFFDD94, false);
        boolean blink = age % 97 < 4;
        for (int e = -1; e <= 1; e += 2) {
            int ex = ox + e * Math.round(r * 0.4F);
            g.fill(ex - 1, blink ? y : y - 2, ex + 1, blink ? y + 1 : y + 2, 0xFF2A0E08);
        }
    }

    private void drawSkills(GuiGraphics g, float t, WispTree.Skill hovered) {
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.12F);
        for (WispTree.Skill s : WispTree.SKILLS) {
            int x = nodeX(s), y = nodeY(s), c = s.path().color;
            boolean got = open(s), can = WispTree.available(ClientState.wispNodes, s), ready = can && ClientState.wispSparks > 0;
            int d = (HALF + (s == hovered ? 1 : 0)) * 2;
            if (got) RaysScreen.sprite(g, RaysScreen.GLOW, x, y, d * 2, RaysScreen.alpha(c, 0.55F), true);
            else if (ready) RaysScreen.sprite(g, RaysScreen.GLOW, x, y, d * 2, RaysScreen.alpha(c, 0.25F + 0.3F * pulse), true);
            if (s == selected) RaysScreen.sprite(g, RaysScreen.RING, x, y, d + 8, RaysScreen.alpha(0xFFFFFF, 0.6F + 0.3F * pulse), false);
            int edge = got ? RaysScreen.blend(c, 0xFF262230, 0.45F) : ready ? RaysScreen.blend(c, 0xFFFFFFFF, 0.2F + 0.35F * pulse)
                    : can ? c : RaysScreen.blend(c, 0xFF262230, s == hovered ? 0.4F : 0.62F);
            int icon = got ? 0xFFFFF6E6 : can ? c : RaysScreen.blend(c, 0xFF262230, s == hovered ? 0.3F : 0.5F);
            RaysScreen.sprite(g, RaysScreen.DISC, x, y, d, got ? RaysScreen.blend(0xFF1C1622, c, 0.38F) : 0xFF1C1622, false);
            RaysScreen.sprite(g, RaysScreen.RING, x, y, d, edge, false);
            RaysScreen.sprite(g, ICONS.get(s.id()), x, y, (int) (d * 0.72F), icon, false);
        }
    }

    /** How far each open skill has grown: a ring that fills towards the next rank, and a dot for every rank. */
    private void drawRings(GuiGraphics g) {
        for (WispTree.Skill s : WispTree.SKILLS) {
            if (!open(s)) continue;
            int x = nodeX(s), y = nodeY(s), rank = WispTree.rank(s, uses(s));
            int bright = RaysScreen.blend(s.path().color, 0xFFFFFFFF, 0.35F);
            int steps = 60, full = Math.round(steps * WispTree.rankProgress(s, uses(s)));
            for (int i = 0; i < full; i++) {
                double a = -Math.PI / 2 + i * Math.PI * 2 / steps;
                int px = x + (int) Math.round(Math.cos(a) * (HALF - 0.5)), py = y + (int) Math.round(Math.sin(a) * (HALF - 0.5));
                g.fill(px - 1, py - 1, px + 1, py + 1, bright);
            }
            for (int i = 0; i < WispTree.MAX_RANK; i++) {
                int px = x - 9 + i * 4;
                g.fill(px - 1, y + HALF, px + 3, y + HALF + 4, 0xFF0C0910);
                g.fill(px, y + HALF + 1, px + 2, y + HALF + 3, i < rank ? 0xFFFFE6A8 : 0xFF4A4250);
            }
        }
    }

    private void drawBursts(GuiGraphics g, float pt) {
        bursts.forEach((id, v) -> {
            WispTree.Skill s = WispTree.skill(id);
            if (s == null) return;
            float a = v + pt, fade = 1 - a / 25F;
            RaysScreen.ringCircleSolid(g, nodeX(s), nodeY(s), HALF + a * 2, RaysScreen.alpha(s.path().color, fade));
            for (int i = 0; i < 10; i++) {
                double ang = i * Math.PI / 5;
                int sx = nodeX(s) + (int) (Math.cos(ang) * a * 3), sy = nodeY(s) + (int) (Math.sin(ang) * a * 3);
                g.fill(sx, sy, sx + 2, sy + 2, RaysScreen.alpha(0xFFF0C0, fade));
            }
        });
    }

    // ---------------------------------------------------------------- the card

    private void drawCard(GuiGraphics g, float t, WispTree.Skill hovered) {
        int w = cardW(), x0 = width - w - 6, x1 = x0 + w, y0 = 8, y1 = height - 8, pad = 7, x = x0 + pad, tw = w - pad * 2;
        g.fill(x0, y0, x1, y1, 0xFF7A5A30);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFF110C16);
        btnAction = "";
        WispTree.Skill s = selected != null ? selected : hovered;
        int y = y0 + 8;
        if (s == null) {
            y = text(g, "Огонёк", x, y, tw, 0xFFF0C060, true) + 4;
            y = text(g, "Он растёт и копит искры. Искра открывает умение, а дальше оно крепнет само, от дела.", x, y, tw, 0xFFE6DECC, false) + 5;
            y = text(g, "Чему-то он научится и без искр, глядя на тебя.", x, y, tw, 0xFFBDB2A0, false) + 5;
            text(g, "Ошибиться нельзя: искру можно забрать, а навык он запомнит.", x, y, tw, 0xFFBDB2A0, false);
            return;
        }
        int c = s.path().color, my = y + 13;
        boolean got = open(s);
        int rank = WispTree.rank(s, uses(s));
        RaysScreen.sprite(g, RaysScreen.GLOW, x + 13, my, 46, RaysScreen.alpha(c, got ? 0.5F : 0.3F), true);
        RaysScreen.sprite(g, RaysScreen.DISC, x + 13, my, 28, got ? RaysScreen.blend(0xFF1C1622, c, 0.4F) : 0xFF1C1622, false);
        RaysScreen.sprite(g, RaysScreen.RING, x + 13, my, 28, c, false);
        RaysScreen.sprite(g, ICONS.get(s.id()), x + 13, my, 20, got ? 0xFFFFF6E6 : c, false);
        int ty = text(g, s.title(), x + 32, y + 1, tw - 32, RaysScreen.blend(c, 0xFFFFFFFF, 0.35F), true);
        ty = text(g, got ? "Ступень " + WispTree.roman(rank) : s.path().title, x + 32, ty, tw - 32, 0xFF9C8A6E, false);
        y = Math.max(y + 32, ty + 3);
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
        int by1 = y1 - 7, by0 = by1 - 16;
        if (ready || WispTree.forgettable(ClientState.wispNodes, ClientState.wispFree, s)) {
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
                if (s == selected && WispTree.available(ClientState.wispNodes, s) && ClientState.wispSparks > 0) act(s, "unlock");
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
