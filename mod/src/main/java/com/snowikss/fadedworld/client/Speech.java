package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.Speaker;
import com.snowikss.fadedworld.client.model.CoreShape;
import com.snowikss.fadedworld.game.CoreBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * What the small ones say and ask. The place over the head is found in the world, but the words are drawn on the screen:
 * so they have the same size from any distance, always fit, and no shader can bleach them.
 */
public final class Speech implements IGuiOverlay {
    private static final ResourceLocation SIGNS = FadedWorld.id("textures/gui/choices.png");
    private static final double HEARD = 18;
    /** Kept free for the boss bars and the plate with the name of what is looked at (Jade). */
    private static final int TOP = 50, TOP_HALF_WIDTH = 100;
    private static final int LINE = 10, SIGN = 26, MARGIN = 6;

    /** Somebody who speaks (nobody: the Core): x and y are shares of the screen, counted from the top left corner. */
    private record Voice(Entity who, String text, float x, float y, double distance) {}

    private static final List<Voice> VOICES = new ArrayList<>();

    private static String coreText = "";
    private static long coreUntil;

    /** The Core answers its neighbours in their language. */
    static void fromCore(String text, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        coreText = text;
        coreUntil = mc.level.getGameTime() + ticks;
    }

    /** Called while the world is drawn: remembers where on the screen the speakers are. */
    static void locate(RenderLevelStageEvent e) {
        VOICES.clear();
        Choices.forget();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 eye = e.getCamera().getPosition();
        Matrix4f view = new Matrix4f(e.getProjectionMatrix()).mul(e.getPoseStack().last().pose());
        for (Entity q : mc.level.entitiesForRendering()) {
            if (!(q instanceof Speaker w)) continue;
            boolean asks = w.choice() != 0 && !mc.player.isSpectator();
            if (w.speech().isEmpty() && !asks) continue;
            Vec3 head = q.getPosition(e.getPartialTick()).add(0, q.getBbHeight() + (w.icon().isEmpty() ? 0.3 : 1), 0);
            double distance = head.distanceTo(eye);
            // A question is heard through a closed door too.
            if (distance > (asks ? Choices.REACH : HEARD) || !asks && hidden(mc, eye, q, head)) continue;
            add(view, eye, q, w.speech(), head, distance, distance < 5);
        }
        long left = coreUntil - mc.level.getGameTime();
        if (left > 0 && left < 400 && ClientState.hasCore) {
            var core = mc.level.getBlockState(ClientState.core);
            int glow = core.hasProperty(CoreBlock.GLOW) ? core.getValue(CoreBlock.GLOW) : 0;
            Vec3 top = Vec3.atBottomCenterOf(ClientState.core).add(0, CoreShape.center(glow, 0) + CoreShape.radius(glow) + 0.3, 0);
            if (top.distanceTo(eye) < 32) add(view, eye, null, coreText, top, top.distanceTo(eye), true);
        }
        VOICES.sort((a, b) -> Double.compare(a.distance, b.distance));
    }

    private static void add(Matrix4f view, Vec3 eye, Entity who, String text, Vec3 place, double distance, boolean lenient) {
        Vector4f at = view.transform(new Vector4f((float) (place.x - eye.x), (float) (place.y - eye.y), (float) (place.z - eye.z), 1));
        if (at.w <= 0.05F) return;
        float x = at.x / at.w, y = at.y / at.w;
        // From close by the head leaves the picture first, so the words stay a little longer than their place.
        if (Math.abs(x) > 1.15F || Math.abs(y) > (lenient ? 2.5F : 1.15F)) return;
        VOICES.add(new Voice(who, text, (x + 1) / 2, (1 - y) / 2, distance));
    }

    private static boolean hidden(Minecraft mc, Vec3 eye, Entity w, Vec3 head) {
        return blocked(mc, eye, w.getEyePosition()) && blocked(mc, eye, head);
    }

    private static boolean blocked(Minecraft mc, Vec3 from, Vec3 to) {
        return mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (VOICES.isEmpty() || mc.options.hideGui) return;
        // The nearest one takes its place first, the others make room for it.
        List<float[]> taken = new ArrayList<>();
        for (Voice v : VOICES) say(g, mc, v, w, h, taken);
    }

    private static void say(GuiGraphics g, Minecraft mc, Voice v, int w, int h, List<float[]> taken) {
        Font font = mc.font;
        boolean core = v.who == null, asks = !core && ((Speaker) v.who).choice() != 0 && !mc.player.isSpectator();
        List<FormattedCharSequence> lines = v.text.isEmpty() ? List.of()
                : font.split(Component.literal(v.text), Math.min(w - 4 * MARGIN, Mth.clamp((int) (w * 0.42F), 130, 220)));
        int text = lines.stream().mapToInt(font::width).max().orElse(0);
        int boxW = lines.isEmpty() ? 0 : text + 12, boxH = lines.isEmpty() ? 0 : lines.size() * LINE + 7;
        int signsW = asks ? SIGN * 2 + 8 : 0, signsH = asks ? SIGN + 5 : 0;
        int fullW = Math.max(boxW, signsW), fullH = boxH + signsH;
        float x = Mth.clamp(v.x * w, MARGIN + fullW / 2F, w - MARGIN - fullW / 2F);
        boolean middle = Math.abs(x - w / 2F) < TOP_HALF_WIDTH + fullW / 2F;
        float top = middle ? TOP : MARGIN, bottom = Math.max(top, h - 62 - fullH);
        float y = Mth.clamp(v.y * h - fullH - 4, top, bottom);
        y = makeRoom(taken, x - fullW / 2F, y, fullW, fullH, top, bottom);
        if (Float.isNaN(y)) return;
        taken.add(new float[]{x - fullW / 2F, y, fullW, fullH});

        // Whole pixels of the real screen: the letters stay sharp and the plate does not tremble.
        float scale = (float) mc.getWindow().getGuiScale();
        x = Math.round(x * scale) / scale;
        y = Math.round(y * scale) / scale;
        float seen = core || asks ? 1 : Mth.clamp((float) (HEARD - v.distance) / 3, 0.05F, 1);
        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        if (!lines.isEmpty()) {
            plate(g, -boxW / 2, 0, boxW, boxH, seen);
            // A small tail towards the one who speaks, while the plate stands over it.
            float to = v.x * w - x;
            if (!asks && Math.abs(to) < boxW / 2F - 5 && v.y * h > y + boxH) for (int k = 0; k < 3; k++)
                g.fill((int) to - 2 + k, boxH + k, (int) to + 3 - k, boxH + k + 1, fade(k == 2 ? UiTheme.GOLD : UiTheme.INK, seen));
            for (int k = 0; k < lines.size(); k++)
                g.drawString(font, lines.get(k), -font.width(lines.get(k)) / 2, 4 + k * LINE, fade(core ? 0xFFFFB347 : 0xFFFFE3B0, seen), false);
        }
        g.pose().popPose();
        if (asks) signs(g, font, v.who, x, y + boxH + 5, w, h);
    }

    /** Moves a plate off the ones that are already there: up if possible, otherwise down. NaN if there is no room at all. */
    private static float makeRoom(List<float[]> taken, float x, float y, float w, float h, float top, float bottom) {
        for (int side = -1; side <= 1; side += 2) {
            float at = y;
            boolean moved = true;
            for (int tries = 0; moved && tries < 12; tries++) {
                moved = false;
                for (float[] t : taken) {
                    if (x >= t[0] + t[2] + 3 || x + w + 3 <= t[0] || at >= t[1] + t[3] + 3 || at + h + 3 <= t[1]) continue;
                    at = side < 0 ? t[1] - h - 4 : t[1] + t[3] + 4;
                    moved = true;
                }
            }
            if (!moved && at >= top && at <= bottom) return at;
        }
        return Float.NaN;
    }

    private static void signs(GuiGraphics g, Font font, Entity who, float x, float y, int w, int h) {
        int question = ((Speaker) who).choice();
        for (int i = 0; i < 2; i++) {
            float cx = x + (i == 0 ? -1 : 1) * (SIGN / 2F + 3), cy = y + SIGN / 2F;
            boolean on = Choices.look(who, i == 0, cx - w / 2F, cy - h / 2F, SIGN / 2F + 2);
            float half = SIGN / 2F * (on ? 1.14F : 1);
            g.pose().pushPose();
            g.pose().translate(cx - half, cy - half, 0);
            g.pose().scale(half / 12, half / 12, 1);
            g.blit(SIGNS, 0, 0, Choices.SIGN[question][i] * 24, on ? 24 : 0, 24, 24, 192, 48);
            g.pose().popPose();
            if (!on) continue;
            String word = Choices.WORD[question][i];
            int ww = font.width(word);
            g.pose().pushPose();
            g.pose().translate(cx, cy + half + 3, 0);
            plate(g, -ww / 2 - 5, 0, ww + 10, 14, 1);
            g.drawString(font, word, -ww / 2, 3, 0xFFFFE3B0, false);
            g.pose().popPose();
        }
    }

    /** Dark and nearly solid, so that the letters are readable against snow, fire and the sky alike. */
    private static void plate(GuiGraphics g, int x, int y, int w, int h, float seen) {
        int line = fade(UiTheme.GOLD_DIM, seen);
        g.fill(x, y, x + w, y + h, fade(UiTheme.INK, seen));
        g.fill(x, y, x + w, y + 1, line);
        g.fill(x, y + h - 1, x + w, y + h, line);
        g.fill(x, y + 1, x + 1, y + h - 1, line);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, line);
        for (int k = 0; k < 4; k++) {
            int cx = k % 2 == 0 ? x : x + w - 2, cy = k < 2 ? y : y + h - 2;
            g.fill(cx, cy, cx + 2, cy + 2, fade(UiTheme.GOLD, seen));
        }
    }

    private static int fade(int color, float seen) {
        return (int) ((color >>> 24) * seen) << 24 | color & 0xFFFFFF;
    }
}
