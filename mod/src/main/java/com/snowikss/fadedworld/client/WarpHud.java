package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.Distortion;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Distortion of the held thing and of the worst armour piece: round signs right of the hotbar. The Darkness fills a sign
 * from below as the thing warps. Pictures: tools/gui/warp_icons.py.
 */
@OnlyIn(Dist.CLIENT)
final class WarpHud {
    private static final ResourceLocation SIGNS = new ResourceLocation(FadedWorld.MODID, "textures/gui/warp_icons.png");
    private static final int TOOL = 0, BLADE = 1, ARMOR = 2, SIZE = 22, STEP = 48;
    /** The word stands over the signs for a while after they come up. */
    private static final long WORD = 5000;
    private static long since, seen;
    /** Where the signs and the word over them end in this frame, 0 = not shown. */
    static int top, right;

    static void render(GuiGraphics g, Minecraft mc, int w, int h) {
        top = right = 0;
        Player p = mc.player;
        ItemStack hand = p.getMainHandItem();
        float held = Distortion.get(hand), armor = 0;
        for (ItemStack s : p.getInventory().armor) armor = Math.max(armor, Distortion.get(s));
        if (held < 1 && armor < 1) return;
        long now = System.currentTimeMillis();
        if (now - seen > 60000) since = now;
        seen = now;

        int x = w / 2 + 95, y = h - SIZE - 1;
        // The hotbar has neighbours on this side: the off hand of a left-handed player, the attack indicator.
        if (p.getMainArm() == HumanoidArm.LEFT && !p.getOffhandItem().isEmpty()) x += 29;
        else if (p.getMainArm() == HumanoidArm.RIGHT && mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) x += 21;
        boolean two = held >= 1 && armor >= 1, stacked = two && x + 2 * STEP > w;
        if (held >= 1) sign(g, mc, blade(hand) ? BLADE : TOOL, x, y, held, now);
        if (armor >= 1) sign(g, mc, ARMOR, two && !stacked ? x + STEP : x, stacked ? y - SIZE - 1 : y, armor, now);

        top = y - (stacked ? SIZE + 1 : 0) - 10;
        right = x + (two && !stacked ? 2 : 1) * STEP;

        float left = (WORD - (now - since)) / 1000F;
        int a = (int) (255 * Math.min(1, left));
        if (a > 8) g.drawString(mc.font, "Искажение", x + 1, y - (stacked ? SIZE + 1 : 0) - 10, a << 24 | 0xC9A8EE, true);
    }

    private static boolean blade(ItemStack s) {
        return s.getItem() instanceof SwordItem || s.getItem() instanceof ProjectileWeaponItem || s.getItem() instanceof TridentItem;
    }

    private static void sign(GuiGraphics g, Minecraft mc, int kind, int x, int y, float warp, long now) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (warp >= 90) {
            g.setColor(1, 1, 1, 0.65F + 0.35F * (float) Math.sin(now / 260.0));
            g.blit(SIGNS, x - 6, y - 6, SIZE + 12, SIZE + 12, 0, 256, 128, 128, 384, 384);
            g.setColor(1, 1, 1, 1);
        }
        g.blit(SIGNS, x, y, SIZE, SIZE, kind * 128, 0, 128, 128, 384, 384);
        // A small part shows even at one percent, all of it only at a hundred. Its edge laps like water.
        float part = warp >= 100 ? 128 : 16 + warp / 100 * 104;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(SIZE / 128F, SIZE / 128F, 1);
        for (int c = 0; c < 128; c += 4) {
            int from = Math.max(0, 128 - Math.round(part + (warp >= 100 ? 0 : 3.5F * (float) Math.sin(c / 11.0 + now / 420.0 + kind))));
            g.blit(SIGNS, c, from, 4, 128 - from, kind * 128 + c, 128 + from, 4, 128 - from, 384, 384);
        }
        g.pose().popPose();
        int color = warp >= 90 ? 0xFFFF9AD8 : warp >= 50 ? 0xFFE0A8FF : UiTheme.ASH;
        g.drawString(mc.font, Math.round(warp) + "%", x + SIZE + 2, y + 7, color, true);
    }

    private WarpHud() {}
}
