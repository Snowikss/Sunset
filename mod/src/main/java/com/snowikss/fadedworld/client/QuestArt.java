package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/** Pictures for the quests: whoever asks, alive in a round frame, or a thing; the mark of the pinned one; a pointer. */
@OnlyIn(Dist.CLIENT)
final class QuestArt {
    static final int MARK = 0xFFFFC04C;
    private static final Map<Integer, LivingEntity> FACES = new HashMap<>();
    private static Level of;
    private static final Map<String, LivingEntity> FOES = new HashMap<>();
    private static Level foesOf;

    static void reset() {
        FACES.clear();
        FOES.clear();
        of = null;
    }

    private static LivingEntity foe(Quests.Quest q) {
        Level level = Minecraft.getInstance().level;
        if (level != foesOf) {
            FOES.clear();
            foesOf = level;
        }
        return level == null ? null : FOES.computeIfAbsent(FoeBook.kind(q), k -> net.minecraft.world.entity.EntityType.byString(k).map(t -> t.create(level)).orElse(null) instanceof LivingEntity e ? e : null);
    }

    private static LivingEntity face(int face) {
        Level level = Minecraft.getInstance().level;
        if (level != of) {
            FACES.clear();
            of = level;
        }
        return level == null ? null : FACES.computeIfAbsent(face, f -> {
            if (f == Quests.CANDLER) return ModEntities.CANDLER.get().create(level);
            if (f == Quests.GUIDE) return ModEntities.GUIDE.get().create(level);
            if (f == Quests.MENDER) return ModEntities.MENDER.get().create(level);
            if (f == Quests.HILLOCK) return ModEntities.HILLOCK.get().create(level);
            Warmling w = ModEntities.WARMLING.get().create(level);
            if (w != null) w.setKind(Mth.clamp(f, 0, 7));
            return w;
        });
    }

    /** A round picture d wide with its middle at x, y. */
    static void portrait(GuiGraphics g, Quests.Quest q, int x, int y, int d, boolean pinned, float time) {
        int c = pinned ? MARK : q.look() == Quests.MARK ? 0xFF000000 | com.snowikss.fadedworld.game.Marks.color(q.icon()) : q.look() == Quests.FOE ? 0xFFA84A3A : q.look() == Quests.UNASKED || q.look() == Quests.GOAL_AHEAD ? 0xFF5A5060 : q.look() == Quests.GOAL_DONE ? 0xFF7C9A5C : q.look() == Quests.RIDDLE ? 0xFFB48CE0 : q.look() == Quests.EVENT ? 0xFFE8742C : q.look() == Quests.PLACE ? 0xFF7FB4C8 : 0xFFD9A85B;
        if (pinned) RaysScreen.sprite(g, RaysScreen.GLOW, x, y, d * 2, RaysScreen.alpha(MARK, 0.35F + 0.1F * Mth.sin(time * 0.1F)), true);
        RaysScreen.sprite(g, RaysScreen.DISC, x, y, d, RaysScreen.blend(0xFF1C1622, c, 0.18F), false);
        RaysScreen.sprite(g, RaysScreen.RING, x, y, d, c, false);
        if (q.look() == Quests.FOE) {
            figure(g, foe(q), x, y + d * 0.4F, d * 0.8F, 18 * Mth.sin(time * 0.03F));
        } else if (q.face() == Quests.PICTURE) {
            item(g, new ItemStack(q.icon()), x, y, d * 0.62F / 16);
        } else if (q.face() == Quests.VILLAGE) {
            // several of them together
            figure(g, face(1), x - d * 0.2F, y + d * 0.26F, d * 0.46F, 22);
            figure(g, face(5), x + d * 0.2F, y + d * 0.26F, d * 0.46F, -22);
            figure(g, face(2), x, y + d * 0.36F, d * 0.55F, 0);
        } else {
            figure(g, face(q.face()), x, y + d * 0.38F, d * 0.76F, 14 * Mth.sin(time * 0.03F + q.face()));
        }
    }

    /** Stands with its feet at x, y and is that many pixels tall. */
    private static void figure(GuiGraphics g, LivingEntity e, float x, float y, float tall, float turn) {
        if (e == null) return;
        var me = Minecraft.getInstance().player;
        e.tickCount = me == null ? 0 : me.tickCount;
        e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = 180 + turn;
        e.setYRot(180 + turn);
        e.yRotO = 180 + turn;
        e.setXRot(0);
        e.xRotO = 0;
        g.pose().pushPose();
        g.pose().translate(x - Mth.floor(x), y - Mth.floor(y), 0);
        InventoryScreen.renderEntityInInventory(g, Mth.floor(x), Mth.floor(y), Math.max(1, Math.round(tall / Math.max(e.getBbHeight(), e.getBbWidth() * 1.6F))), new Quaternionf().rotateZ(Mth.PI), null, e);
        g.pose().popPose();
    }

    static void item(GuiGraphics g, ItemStack s, float x, float y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x - 8 * scale, y - 8 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    /** The sign of the pinned quest: the same on the list, on the compass and over the place itself. */
    static void mark(GuiGraphics g, int x, int y, int size, float alpha) {
        mark(g, x, y, size, alpha, 0xFFE2A0, 0xFFB03C);
    }

    static void mark(GuiGraphics g, int x, int y, int size, float alpha, int upper, int lower) {
        for (int i = -size; i <= size; i++) {
            int w = size - Math.abs(i);
            g.fill(x - w - 1, y + i, x + w + 2, y + i + 1, (int) (200 * alpha) << 24 | 0x2A1206);
        }
        for (int i = 1 - size; i < size; i++) {
            int w = size - 1 - Math.abs(i);
            g.fill(x - w, y + i, x + w + 1, y + i + 1, (int) (255 * alpha) << 24 | (i < 0 ? upper : lower));
        }
    }

    /** @param angle clockwise from "straight ahead", in degrees */
    static void arrow(GuiGraphics g, float x, float y, float angle, int argb) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(angle));
        for (int i = 0; i < 5; i++) {
            g.fill(-i, i - 5, 0, i - 4, argb);
            g.fill(0, i - 5, i + 1, i - 4, argb);
        }
        g.fill(-1, 0, 2, 4, argb);
        g.pose().popPose();
    }

    private QuestArt() {}
}
