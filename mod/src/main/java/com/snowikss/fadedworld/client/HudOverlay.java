package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.Distortion;
import com.snowikss.fadedworld.network.HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Our HUD: the Core (level and progress), own concern, gear distortion. Replaces the Core boss bar. Key H hides it. */
@OnlyIn(Dist.CLIENT)
public class HudOverlay implements IGuiOverlay {
    public static HudPacket last;
    public static boolean hidden;
    /** Lower edge of the panels in the left corner, 0 = none. */
    public static int bottom;
    private static float shownProgress, shownConcern;

    public static void onPacket(HudPacket p) {
        last = p;
    }

    public static boolean replacesBossBar() {
        return !hidden && last != null;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        bottom = 0;
        Minecraft mc = Minecraft.getInstance();
        if (hidden || last == null || mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;
        shownProgress += (last.progress() - shownProgress) * 0.08F;
        shownConcern += (last.concern() - shownConcern) * 0.08F;
        long t = System.currentTimeMillis();
        // Core panel, top left.
        if (last.visible()) {
            int x = 6, y = 6, pw = 168;
            bottom = 36;
            UiTheme.panel(g, x, y, pw, 30);
            float pulse = 0.6F + 0.4F * (float) Math.sin(t / 400.0);
            int core = last.igniting() ? 0xFF5A2A : 0xFFB050;
            UiTheme.glow(g, x + 15, y + 15, 11, core, pulse);
            UiTheme.disc(g, x + 15, y + 15, 5, 0xFF000000 | core);
            UiTheme.disc(g, x + 14, y + 14, 2, 0xFFFFF0C8);
            g.drawString(font, font.plainSubstrByWidth(last.coreLine(), pw - 36), x + 30, y + 5, UiTheme.ASH, false);
            UiTheme.bar(g, x + 30, y + 17, pw - 36, 7, shownProgress, last.igniting() ? 0xFFE0602A : 0xFFE0A040);
            String lvl = "" + last.stage();
            g.drawString(font, lvl, x + 15 - font.width(lvl) / 2, y + 25 - 3, 0xFF2A1A0A, false);
        }
        // Concern, under the Core panel.
        if (shownConcern > 0.5F) {
            int x = 6, y = last.visible() ? 40 : 6;
            bottom = y + 16;
            UiTheme.panel(g, x, y, 168, 16);
            g.drawString(font, "Озабоченность", x + 5, y + 4, 0xFFB89CD8, false);
            int bx = x + 6 + font.width("Озабоченность") + 4;
            UiTheme.bar(g, bx, y + 5, 168 - (bx - x) - 6, 6, shownConcern / 100F, 0xFF8E5BC8);
        }
        // Distortion of held tool and worst armour piece, above the hotbar.
        ItemStack hand = mc.player.getMainHandItem();
        float dHand = Distortion.get(hand);
        float dArmor = 0;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            dArmor = Math.max(dArmor, Distortion.get(mc.player.getItemBySlot(s)));
        }
        if (dHand >= 1 || dArmor >= 1) {
            String s = (dHand >= 1 ? "Искажение " + Math.round(dHand) + "%" : "") + (dHand >= 1 && dArmor >= 1 ? " · " : "")
                    + (dArmor >= 1 ? "броня " + Math.round(dArmor) + "%" : "");
            int sw = font.width(s);
            int x = w / 2 + 96, y = h - 20;
            g.fill(x - 3, y - 3, x + sw + 3, y + 11, 0xA0100C14);
            g.drawString(font, s, x, y, 0xFFC090F0, false);
        }
        // Darkness stage, tiny, top right of the Core panel.
        if (last.visible() && last.darkStage() > 0) {
            bottom = Math.max(bottom, 6 + 30 + (shownConcern > 0.5F ? 22 : 2) + 9);
            String ds = "Тьма " + "▮".repeat(last.darkStage()) + "▯".repeat(Math.max(0, 5 - last.darkStage()));
            g.drawString(font, ds, 6 + 168 - font.width(ds) - 4, 6 + 30 + (shownConcern > 0.5F ? 22 : 2), 0xFF7A6A8A, false);
        }
    }
}
