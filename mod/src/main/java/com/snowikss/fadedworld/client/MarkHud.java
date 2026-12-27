package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.client.fx.Cinema;
import com.snowikss.fadedworld.game.Marks;
import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.QuestsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The pin over the pinned place and over the marks of the players. The place is found in the world, the pin is drawn on the screen (as Speech does):
 * it has the same size from any distance, no shader bleaches it, and one that is behind the back becomes a pointer at the edge.
 */
@OnlyIn(Dist.CLIENT)
public final class MarkHud {
    /** @param x and y from the middle of the screen, -1..1, y upwards; ahead = false: only the direction is right */
    private record Pin(Quests.Quest quest, boolean pinned, float x, float y, boolean ahead, double distance) {}

    /** Milliseconds for which the others see a new mark over the land; later it is in their diary. */
    private static final long NEWS = 60_000;
    private static final Map<String, Long> SINCE = new HashMap<>();
    private static List<Pin> pins = List.of();
    private static boolean started;

    static void reset() {
        SINCE.clear();
        pins = List.of();
        started = false;
    }

    /** The player's own marks. */
    static List<Quests.Quest> own() {
        var me = Minecraft.getInstance().player;
        List<Quests.Quest> out = new ArrayList<>();
        if (me != null) for (Quests.Quest q : QuestHud.state.quests()) if (q.look() == Quests.MARK && Marks.owns(me.getUUID(), q.id())) out.add(q);
        return out;
    }

    private static boolean news(Quests.Quest q) {
        return System.currentTimeMillis() - SINCE.getOrDefault(q.id(), 0L) < NEWS;
    }

    // ------------------------------------------------------------------ the key

    /** Puts a mark where one looks, or wipes the own one that is there. */
    static void press() {
        Minecraft mc = Minecraft.getInstance();
        Pin aimed = null;
        for (Pin p : pins) if (aim(p) < 14 && p.quest.look() == Quests.MARK && Marks.owns(mc.player.getUUID(), p.quest.id()) && (aimed == null || aim(p) < aim(aimed))) aimed = p;
        HitResult hit = mc.player.pick(Marks.REACH, 1, false);
        BlockPos at = hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult b ? b.getBlockPos().relative(b.getDirection()) : mc.player.blockPosition();
        Quests.Quest old = aimed == null ? null : aimed.quest;
        // The place itself is as good as the pin over it.
        if (old == null) for (Quests.Quest q : own()) if (q.at().distanceToSqr(Vec3.atCenterOf(at)) < 1.6 * 1.6) old = q;
        if (old != null) {
            send(Marks.WIPE, old.id(), "", BlockPos.ZERO);
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CANDLE_EXTINGUISH, 1.0F, 0.6F));
            return;
        }
        send(Marks.PUT, "", "", at);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.1F, 0.6F));
    }

    static void send(int what, String id, String title, BlockPos at) {
        Net.CHANNEL.sendToServer(new QuestsPacket.Mark(what, id, title, at));
    }

    /** Pixels between the crosshair and the pin. */
    private static float aim(Pin p) {
        var win = Minecraft.getInstance().getWindow();
        if (!p.ahead) return Float.MAX_VALUE;
        float x = p.x * win.getGuiScaledWidth() / 2F, y = p.y * win.getGuiScaledHeight() / 2F + 10;
        return Mth.sqrt(x * x + y * y);
    }

    // ------------------------------------------------------------------ the world

    /** Called by WorldRenderer while the world is drawn. */
    static void locate(RenderLevelStageEvent e) {
        pins = List.of();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !QuestHud.here() || HudOverlay.hidden || mc.options.hideGui || Cinema.playing()) return;
        List<Pin> out = new ArrayList<>();
        Matrix4f view = new Matrix4f(e.getProjectionMatrix()).mul(e.getPoseStack().last().pose());
        Vec3 eye = e.getCamera().getPosition();
        Quests.Quest pinned = QuestHud.pinned();
        for (Quests.Quest q : QuestHud.state.quests()) {
            if (q.look() != Quests.MARK || q.at() == null) continue;
            if (!SINCE.containsKey(q.id())) SINCE.put(q.id(), started ? System.currentTimeMillis() : 0);
            if (pinned != null && q.id().equals(pinned.id())) continue;
            if (Marks.owns(mc.player.getUUID(), q.id()) || news(q)) out.add(pin(view, eye, q, false, q.at().add(0, 0.9, 0)));
        }
        started |= !QuestHud.state.quests().isEmpty();
        out.sort((a, b) -> Double.compare(b.distance, a.distance));
        if (pinned != null && QuestHud.shown != null) out.add(pin(view, eye, pinned, true, QuestHud.shown.add(0, pinned.face() == Quests.PICTURE ? 1.1 : 2.2, 0)));
        pins = out;
    }

    private static Pin pin(Matrix4f view, Vec3 eye, Quests.Quest q, boolean pinned, Vec3 at) {
        Vec3 d = at.subtract(eye);
        Vector4f v = view.transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
        boolean ahead = v.w > 0.05F;
        float w = ahead ? v.w : 1;
        return new Pin(q, pinned, v.x / w, v.y / w, ahead, d.length());
    }

    // ------------------------------------------------------------------ the screen

    static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || HudOverlay.hidden || Cinema.playing()) return;
        float time = mc.player.tickCount + pt;
        for (Pin p : pins) {
            // At the place itself it is in the way.
            if (p.distance < 3.5) continue;
            boolean in = p.ahead && Math.abs(p.x) < 0.94F && p.y < 0.9F && p.y > -0.86F;
            if (in) stand(g, mc.font, p, Math.round((p.x + 1) * w / 2), Math.round((1 - p.y) * h / 2), time);
            else if (p.pinned) edge(g, p, w, h, time);
        }
    }

    /** The tip of the pin is at x, y. */
    private static void stand(GuiGraphics g, Font font, Pin p, int x, int y, float time) {
        float aim = aim(p);
        int c = p.pinned ? QuestArt.MARK & 0xFFFFFF : Marks.color(p.quest.icon());
        g.pose().pushPose();
        g.pose().translate(0, 0, -90);           // the hotbar and the words stay in front
        int top;
        if (!p.pinned) {
            RaysScreen.sprite(g, RaysScreen.GLOW, x, y - 8, 26, 0x38000000 | c, true);
            QuestArt.mark(g, x, y - 7, 5, 0.95F, RaysScreen.blend(0xFF000000 | c, 0xFFFFFFFF, 0.45F) & 0xFFFFFF, c);
            top = y - 15;
        } else if (aim < 24) {
            // Whoever aims there needs to see the place and not the pin.
            QuestArt.mark(g, x, y - 8, 4, 0.8F);
            top = y - 15;
        } else {
            float in = 1 - Mth.clamp(QuestHud.pinnedFor() / 350F, 0, 1);
            int cy = y - 21 - Math.round(16 * in * in + 1.2F * Mth.sin(time * 0.1F));
            float wave = QuestHud.pinnedFor() / 900F;
            if (wave < 1) RaysScreen.sprite(g, RaysScreen.RING, x, cy, Math.round(24 + 34 * wave), (int) (170 * (1 - wave)) << 24 | c, true);
            tail(g, x, cy + 9, y - 2, 0xFF2A1206, 5);
            tail(g, x, cy + 9, y - 4, 0xFF000000 | c, 3);
            QuestArt.portrait(g, p.quest, x, cy, 24, true, time);
            top = cy - 15;
        }
        if (p.pinned || aim < 60) {
            String far = QuestHud.distance(p.quest.at());
            words(g, font, far, x, y + 2, aim < 60 ? 0xFFFFE9C0 : 0xFFCDBFA4);
        }
        if (aim < 60) words(g, font, font.plainSubstrByWidth(QuestBanner.plain(p.quest.title()), 150), x, top - 9, 0xFF000000 | (p.pinned ? 0xFFD27A : RaysScreen.blend(0xFF000000 | c, 0xFFFFFFFF, 0.4F) & 0xFFFFFF));
        g.pose().popPose();
    }

    private static void words(GuiGraphics g, Font font, String s, int x, int y, int argb) {
        int w = font.width(s);
        g.fill(x - w / 2 - 3, y - 1, x - w / 2 + w + 2, y + 9, 0x70100C14);
        g.drawString(font, s, x - w / 2, y, argb, true);
    }

    /** From the round picture down to a point. */
    private static void tail(GuiGraphics g, int x, int from, int to, int argb, int wide) {
        for (int y = from; y <= to; y++) {
            int k = Math.round(wide * (to - y) / (float) Math.max(1, to - from));
            g.fill(x - k, y, x + k + 1, y + 1, argb);
        }
    }

    /** Out of the picture: the round picture at the left or the right edge with a pointer outwards. */
    private static void edge(GuiGraphics g, Pin p, int w, int h, float time) {
        boolean over = p.ahead && Math.abs(p.x) < 0.94F;
        int side = p.x < 0 ? -1 : 1, x = over ? Math.round((p.x + 1) * w / 2) : side < 0 ? 20 : w - 20;
        int y = over ? p.y > 0 ? 44 : h - 78 : Math.round(Mth.clamp((1 - (p.ahead ? p.y : 0)) * h / 2, h * 0.24F, h * 0.4F));
        g.pose().pushPose();
        g.pose().translate(0, 0, -90);
        float turn = over ? p.y > 0 ? 0 : 180 : side * 90, push = 14 + 1.5F * Mth.sin(time * 0.16F);
        QuestArt.arrow(g, x + (over ? 0 : side * push), y + (over ? p.y > 0 ? -push : push : 0), turn, QuestArt.MARK);
        QuestArt.portrait(g, p.quest, x, y, 20, true, time);
        g.pose().popPose();
    }

    private MarkHud() {}
}
