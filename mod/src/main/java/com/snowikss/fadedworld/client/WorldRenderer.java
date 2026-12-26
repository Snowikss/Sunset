package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.client.model.GlowTypes;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.LightItems;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Draws the Wall of Darkness, the label above the Core and the thread of light between partners. */
@OnlyIn(Dist.CLIENT)
public final class WorldRenderer {

    public static void render(RenderLevelStageEvent e) {
        if (e.getProjectionMatrix().m23() == 0) return; // the map of shadows of a shader pack, not what the player sees
        // Before the land, so that nothing half-transparent can come earlier and keep the curtain out of its outline.
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            view = new Matrix4f(e.getPoseStack().last().pose());
            repainted = false;
            curtain(Minecraft.getInstance(), e.getCamera(), e.getPartialTick());
        }
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) curtain(Minecraft.getInstance(), e.getCamera(), e.getPartialTick());
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        drawWorld(e, mc);
        GlowTypes.drawLights(mc.renderBuffers().bufferSource());
        Speech.locate(e);
        Choices.render(e);
        QuestHud.renderMark(e);
        OreGuide.render(e); // after the Wall, or the Wall would paint over it
    }

    /** As far as the world is drawn: a Wall that ends earlier would show the land behind it. */
    private static float reach(Minecraft mc) {
        return mc.options.getEffectiveRenderDistance() * 16 + 24;
    }

    /** The turn of the camera in this frame, and whether the curtain already has its own colours. */
    private static Matrix4f view;
    private static boolean repainted;
    private static final MultiBufferSource.BufferSource CURTAIN = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.BufferBuilder(4096));

    /**
     * What is painted right after the sky gets the colours of the sky from a shader pack. The words over somebody's head are half-transparent
     * and drawn together with the mobs, so the curtain is painted over once more before the first of them.
     */
    public static void beforeMob(float partial) {
        if (repainted || view == null || com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m23() == 0) return; // screens and maps of shadows
        repainted = true;
        Minecraft mc = Minecraft.getInstance();
        curtain(mc, mc.gameRenderer.getMainCamera(), partial);
    }

    /**
     * The solid curtain is drawn before the land, mobs, water and particles. Whatever half-transparent comes before it
     * keeps it out of its own outline: a puff of smoke near the eyes or the back of a caption was a hole in the Wall.
     */
    private static void curtain(Minecraft mc, Camera cam, float partial) {
        if (view == null || mc.level == null || mc.player == null || !ClientState.hasCore) return;
        if (mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        Vec3 cp = cam.getPosition();
        float reach = reach(mc);
        if (Math.abs(edgeOf(cp)) >= reach || com.snowikss.fadedworld.client.fx.Cinema.far()) return;
        Matrix4f m = new Matrix4f(view).translate((float) -cp.x, (float) -cp.y, (float) -cp.z);
        drawWall(m, CURTAIN.getBuffer(RenderType.debugQuads()), cp, (mc.level.getGameTime() % 100000) + partial, reach, true);
        CURTAIN.endBatch(RenderType.debugQuads());
    }

    private static void drawWorld(RenderLevelStageEvent e, Minecraft mc) {
        if (mc.level == null || mc.player == null || !ClientState.hasCore) return;
        if (mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        Camera cam = e.getCamera();
        Vec3 cp = cam.getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        float time = (mc.level.getGameTime() % 100000) + e.getPartialTick();

        com.snowikss.fadedworld.client.fx.SkyFx.skyBehindWorld(ps, mc, time, e.getPartialTick());
        ps.pushPose();
        ps.translate(-cp.x, -cp.y, -cp.z);
        float reach = reach(mc);
        if (Math.abs(edgeOf(cp)) < reach && !com.snowikss.fadedworld.client.fx.Cinema.far()) {
            // Through our own buffer: Oculus may draw the game's one in another order, and marks of depth that come before the colours cut a net of holes in them.
            VertexConsumer gloom = CURTAIN.getBuffer(GlowTypes.GLOOM);
            drawWall(ps.last().pose(), gloom, cp, time, reach, false);
            drawTongues(ps.last().pose(), gloom, cp, time, reach, false);
            com.snowikss.fadedworld.client.fx.WallTear.draw(ps.last().pose(), gloom, cp, time);
            boolean light = com.snowikss.fadedworld.client.fx.WallLife.outside(cp) > 0;
            if (light) {
                CURTAIN.endBatch(GlowTypes.GLOOM);
                gloom = CURTAIN.getBuffer(GlowTypes.SHINE);
            }
            com.snowikss.fadedworld.client.fx.WallLife.draw(ps.last().pose(), gloom, mc, cam, time, e.getPartialTick());
            CURTAIN.endBatch(light ? GlowTypes.SHINE : GlowTypes.GLOOM);
            // The lower half of the tongues hides the clouds, which the game draws later. Too faint to see, it only marks the depth.
            drawTongues(ps.last().pose(), CURTAIN.getBuffer(RenderType.debugQuads()), cp, time, reach, true);
            CURTAIN.endBatch(RenderType.debugQuads());
        }
        com.snowikss.fadedworld.client.fx.PartnerThread.draw(ps, buf, mc, cp, e.getPartialTick());
        com.snowikss.fadedworld.client.fx.IgnitionFx.draw(ps, buf, mc, cp, e.getPartialTick());
        ps.popPose();

        if (!com.snowikss.fadedworld.client.fx.Cinema.playing()) drawLabel(ps, buf, mc, cp);
        drawCaption(ps, buf, mc, cp, e.getPartialTick());
        buf.endBatch();
    }

    /**
     * The Wall: a solid curtain that hides everything behind it, and thin moving layers of gloom on its inner side.
     * Only the curtain ({@code solid}) writes depth, and it is drawn first.
     */
    private static void drawWall(Matrix4f m, VertexConsumer vc, Vec3 cp, float time, float reach, boolean solid) {
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        double r = ClientState.shownRadius;
        int segs = Mth.clamp((int) (r * 2.2), 48, 720);
        float y0 = (float) Math.min(cp.y - 48, -64);
        float dark = com.snowikss.fadedworld.client.fx.Shaders.dark();
        double edge = edgeOf(cp);
        float out = com.snowikss.fadedworld.client.fx.WallLife.outside(cp);
        float[] lit = com.snowikss.fadedworld.client.fx.WallLife.lightTint();
        for (int layer = solid ? LAYERS.length : 0; layer <= (solid ? LAYERS.length : LAYERS.length - 1); layer++) {
            double rr = r + layer * 1.4;
            float limit = solid ? reach : Math.min(reach, 80);
            for (int i = 0; i < segs; i++) {
                double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs;
                double r0 = rr - com.snowikss.fadedworld.client.fx.WallStir.at(a0, time), r1 = rr - com.snowikss.fadedworld.client.fx.WallStir.at(a1, time);
                double x0 = cx + Math.cos(a0) * r0, z0 = cz + Math.sin(a0) * r0;
                double x1 = cx + Math.cos(a1) * r1, z1 = cz + Math.sin(a1) * r1;
                float d0 = (float) Math.hypot(x0 - cp.x, z0 - cp.z), d1 = (float) Math.hypot(x1 - cp.x, z1 - cp.z);
                if (Math.min(d0, d1) > limit) continue;
                // Every value depends on the angle of the corner itself, so neighbouring pieces join without stripes.
                float al0 = solid ? 1 : LAYERS[layer] * strength(i, segs, layer, time) * near(d0, limit);
                float al1 = solid ? 1 : LAYERS[layer] * strength(i + 1, segs, layer, time) * near(d1, limit);
                float b0 = blue(i, segs, time) * dark, b1 = blue(i + 1, segs, time) * dark;
                float f0 = solid ? haze(d0, edge) : 0, f1 = solid ? haze(d1, edge) : 0;
                // The farther the curtain, the higher it has to stand to hide the hills behind it.
                float h0 = (float) cp.y + Math.max(9, d0 * 0.5F), h1 = (float) cp.y + Math.max(9, d1 * 0.5F);
                float g0 = solid ? out * com.snowikss.fadedworld.client.fx.WallSkin.glow(d0) * com.snowikss.fadedworld.client.fx.WallSkin.facing(cx, cz, x0, z0, cp.x, cp.z) : 0, g1 = solid ? out * com.snowikss.fadedworld.client.fx.WallSkin.glow(d1) * com.snowikss.fadedworld.client.fx.WallSkin.facing(cx, cz, x1, z1, cp.x, cp.z) : 0;
                if (com.snowikss.fadedworld.client.fx.WallTear.near(a0, a1)) {
                    // Torn here: narrow strips that hang from the edge of the opening upward.
                    int parts = Math.max(4, (int) Math.ceil((a1 - a0) * rr / 0.25));
                    for (int k = 0; k < parts; k++) {
                        float p = (float) k / parts, q = (float) (k + 1) / parts;
                        double ap = Mth.lerp(p, a0, a1), aq = Mth.lerp(q, a0, a1), rp = Mth.lerp(p, r0, r1), rq = Mth.lerp(q, r0, r1);
                        double xp = cx + Math.cos(ap) * rp, zp = cz + Math.sin(ap) * rp, xq = cx + Math.cos(aq) * rq, zq = cz + Math.sin(aq) * rq;
                        double lp = com.snowikss.fadedworld.client.fx.WallTear.lowest(ap), lq = com.snowikss.fadedworld.client.fx.WallTear.lowest(aq);
                        float hp = Mth.lerp(p, h0, h1), hq = Mth.lerp(q, h0, h1);
                        // The strip at the side starts low at its whole edge, so no gap is left beside the opening.
                        float yp = Double.isNaN(lp) ? y0 : Math.min(hp, (float) lp), yq = Double.isNaN(lq) ? y0 : Math.min(hq, (float) lq);
                        if (Double.isNaN(lp) != Double.isNaN(lq)) yp = yq = y0;
                        corner(m, vc, xp, yp, zp, Mth.lerp(p, b0, b1), dark, Mth.lerp(p, f0, f1), Mth.lerp(p, al0, al1), Mth.lerp(p, g0, g1), lit);
                        corner(m, vc, xq, yq, zq, Mth.lerp(q, b0, b1), dark, Mth.lerp(q, f0, f1), Mth.lerp(q, al0, al1), Mth.lerp(q, g0, g1), lit);
                        corner(m, vc, xq, hq, zq, Mth.lerp(q, b0, b1), dark, Mth.lerp(q, f0, f1), Mth.lerp(q, al0, al1), Mth.lerp(q, g0, g1) * 0.7F, lit);
                        corner(m, vc, xp, hp, zp, Mth.lerp(p, b0, b1), dark, Mth.lerp(p, f0, f1), Mth.lerp(p, al0, al1), Mth.lerp(p, g0, g1) * 0.7F, lit);
                    }
                    continue;
                }
                corner(m, vc, x0, y0, z0, b0, dark, f0, al0, g0, lit);
                corner(m, vc, x1, y0, z1, b1, dark, f1, al1, g1, lit);
                corner(m, vc, x1, h1, z1, b1, dark, f1, al1, g1 * 0.7F, lit);
                corner(m, vc, x0, h0, z0, b0, dark, f0, al0, g0 * 0.7F, lit);
            }
        }
    }

    /** Above the curtain the gloom thins out into tongues of dark flame: the sky over the light stays open. */
    private static void drawTongues(Matrix4f m, VertexConsumer vc, Vec3 cp, float time, float reach, boolean depth) {
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        double r = ClientState.shownRadius;
        int segs = Mth.clamp((int) (r * 2.2), 48, 720);
        float dark = com.snowikss.fadedworld.client.fx.Shaders.dark();
        double edge = edgeOf(cp);
        float out = com.snowikss.fadedworld.client.fx.WallLife.outside(cp);
        float[] lit = com.snowikss.fadedworld.client.fx.WallLife.lightTint();
        // Colours write no depth, so from outside the far half of the circle goes first: later it would paint over the light of the near one.
        for (int half = out > 0 ? 0 : 1; half < 2; half++) for (int layer = depth ? LAYERS.length : 0; layer <= LAYERS.length; layer++) {
            boolean last = layer == LAYERS.length;
            // The marks of depth stand a little behind the colours, seen from either side: in the same place the two would fight for every pixel.
            double rr = r + layer * 1.4 + (depth ? edge > -LAYERS.length * 1.4 ? 0.3 : -0.3 : 0);
            float limit = last ? reach : Math.min(reach, 80);
            for (int i = 0; i < segs; i++) {
                double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs;
                double r0 = rr - com.snowikss.fadedworld.client.fx.WallStir.at(a0, time), r1 = rr - com.snowikss.fadedworld.client.fx.WallStir.at(a1, time);
                double x0 = cx + Math.cos(a0) * r0, z0 = cz + Math.sin(a0) * r0;
                double x1 = cx + Math.cos(a1) * r1, z1 = cz + Math.sin(a1) * r1;
                float d0 = (float) Math.hypot(x0 - cp.x, z0 - cp.z), d1 = (float) Math.hypot(x1 - cp.x, z1 - cp.z);
                if (Math.min(d0, d1) > limit) continue;
                if (out > 0 && (Math.cos(a0) * (cp.x - x0) + Math.sin(a0) * (cp.z - z0) > 0) != (half == 1)) continue;
                float al0 = depth ? 0.008F : last ? 1 : LAYERS[layer] * strength(i, segs, layer, time) * near(d0, limit);
                float al1 = depth ? 0.008F : last ? 1 : LAYERS[layer] * strength(i + 1, segs, layer, time) * near(d1, limit);
                float b0 = blue(i, segs, time) * dark, b1 = blue(i + 1, segs, time) * dark;
                float f0 = last ? haze(d0, edge) : 0, f1 = last ? haze(d1, edge) : 0;
                float h0 = (float) cp.y + Math.max(9, d0 * 0.5F), h1 = (float) cp.y + Math.max(9, d1 * 0.5F);
                float part = depth ? 0.5F : 1, end0 = depth ? al0 : 0, end1 = depth ? al1 : 0;
                float t0 = h0 + tongue(i, segs, layer, time) * part, t1 = h1 + tongue(i + 1, segs, layer, time) * part;
                float g0 = last ? out * com.snowikss.fadedworld.client.fx.WallSkin.glow(d0) * com.snowikss.fadedworld.client.fx.WallSkin.facing(cx, cz, x0, z0, cp.x, cp.z) * 0.7F : 0, g1 = last ? out * com.snowikss.fadedworld.client.fx.WallSkin.glow(d1) * com.snowikss.fadedworld.client.fx.WallSkin.facing(cx, cz, x1, z1, cp.x, cp.z) * 0.7F : 0;
                corner(m, vc, x0, h0, z0, b0, dark, f0, al0, g0, lit);
                corner(m, vc, x1, h1, z1, b1, dark, f1, al1, g1, lit);
                corner(m, vc, x1, t1, z1, b1, dark, f1, end1, g1 * 0.4F, lit);
                corner(m, vc, x0, t0, z0, b0, dark, f0, end0, g0 * 0.4F, lit);
            }
        }
    }

    /** How far from the Core the solid curtain of the Wall stands. */
    public static double curtain() {
        return ClientState.shownRadius + LAYERS.length * 1.4;
    }

    private static double edgeOf(Vec3 p) {
        return ClientState.shownRadius - Math.hypot(p.x - ClientState.core.getX() - 0.5, p.z - ClientState.core.getZ() - 0.5);
    }

    /** {@code glow} is how much of the light side of the Wall shows here, 0 from within the light. */
    private static void corner(Matrix4f m, VertexConsumer vc, double x, float y, double z, float blue, float dark, float haze, float alpha, float glow, float[] lit) {
        float pale = 1.5F - glow * 0.5F; // a weak orange turns red under shader packs
        vc.vertex(m, (float) x, y, (float) z)
                .color(Mth.lerp(glow, Mth.lerp(haze, 0.03F, 0.080F) * dark, 0.42F * lit[0]), Mth.lerp(glow, Mth.lerp(haze, 0.02F, 0.052F) * dark, 0.29F * lit[1] * pale),
                        Mth.lerp(glow, Mth.lerp(haze, blue, 0.145F * dark), 0.14F * lit[2] * (2 * pale - 1)), alpha).endVertex();
    }

    /** The curtain sinks into the same fog as the land around it, see ClientEvents.fog. */
    private static float haze(float d, double edge) {
        if (edge >= 8) return 0;
        float far = (float) Math.max(22, 40 + edge * 6);
        return Mth.clamp((d - far * 0.1F) / (far * 0.9F), 0, 1);
    }

    private static final float[] LAYERS = {0.18F, 0.35F, 0.55F, 0.75F};

    /** The thin layers melt away in the distance instead of ending with a sharp edge. */
    private static float near(float d, float limit) {
        return Mth.clamp((limit - d) / (limit * 0.45F), 0, 1);
    }

    private static float strength(int i, int segs, int layer, float time) {
        float a = (i % segs) * Mth.TWO_PI / segs;
        return (0.88F + 0.12F * Mth.sin(time * 0.03F + a * 11 + layer)) * (ClientState.igniting ? 0.8F : 1);
    }

    private static float blue(int i, int segs, float time) {
        float a = (i % segs) * Mth.TWO_PI / segs;
        return 0.055F + 0.018F * Mth.sin(time * 0.02F + a * 5);
    }

    private static float tongue(int i, int segs, int layer, float time) {
        float a = (i % segs) * Mth.TWO_PI / segs;
        return 20 + layer * 2 + 7 * Mth.sin(a * 9 + time * 0.021F + layer) + 5 * Mth.sin(a * 23 - time * 0.034F + layer * 2);
    }

    private static void drawLabel(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cp) {
        if (ClientState.label.isEmpty()) return;
        var core = mc.level.getBlockState(ClientState.core);
        // from the second stage on the Core floats above, and the label hangs over the bowl
        int glow = core.hasProperty(CoreBlock.GLOW) ? core.getValue(CoreBlock.GLOW) : 0;
        Vec3 pos = Vec3.atBottomCenterOf(ClientState.core).add(0, glow >= 2 ? 1.0 : 2.0, 0);
        if (pos.distanceToSqr(cp) > 32 * 32) return;
        Font font = mc.font;
        ps.pushPose();
        ps.translate(pos.x - cp.x, pos.y - cp.y, pos.z - cp.z);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f m = ps.last().pose();
        int y = -ClientState.label.size() * 10;
        for (String line : ClientState.label) {
            float x = -font.width(line) / 2F;
            font.drawInBatch(line, x, y, 0xFFFFFFFF, false, m, buf, Font.DisplayMode.SEE_THROUGH, 0x40000000, LightTexture.FULL_BRIGHT);
            y += 10;
        }
        ps.popPose();
    }

    /** True while the companion's words are drawn above it, so the overlay does not repeat them. */
    static boolean captionShown;

    private static void drawCaption(PoseStack ps, MultiBufferSource.BufferSource buf, Minecraft mc, Vec3 cp, float pt) {
        captionShown = false;
        ClientState.Sub sub = null;
        for (ClientState.Sub s : ClientState.SUBS) if (s.voice.equals("wisp")) sub = s;
        if (sub == null) return;
        com.snowikss.fadedworld.entity.EmberWisp wisp = null;
        double best = 16 * 16;
        for (var w : mc.level.getEntitiesOfClass(com.snowikss.fadedworld.entity.EmberWisp.class, mc.player.getBoundingBox().inflate(16))) {
            double d = w.distanceToSqr(mc.player);
            if (d < best) {
                best = d;
                wisp = w;
            }
        }
        if (wisp == null) return;
        captionShown = true;
        float age = sub.age + pt;
        int shown = Math.min(sub.text.length(), (int) (sub.text.length() * age / Math.max(10, sub.ticks * 0.6F)) + 1);
        float alpha = sub.age > sub.ticks ? Math.max(0, 1 - (age - sub.ticks) / 20F) : Math.min(1, age / 6F);
        if (alpha <= 0.05F) return;
        Vec3 pos = wisp.getPosition(pt).add(0, 0.55, 0);
        Font font = mc.font;
        var lines = font.split(net.minecraft.network.chat.Component.literal(sub.text.substring(0, shown)), 130);
        ps.pushPose();
        ps.translate(pos.x - cp.x, pos.y - cp.y, pos.z - cp.z);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.012F, -0.012F, 0.012F);
        int y = -lines.size() * 10;
        for (var line : lines) {
            font.drawInBatch(line, -font.width(line) / 2F, y, (int) (alpha * 255) << 24 | 0xFFD79A, false, ps.last().pose(), buf, Font.DisplayMode.SEE_THROUGH,
                    (int) (alpha * 90) << 24, LightTexture.FULL_BRIGHT);
            y += 10;
        }
        ps.popPose();
    }

    public static boolean holdingDarkLantern() {
        Player p = Minecraft.getInstance().player;
        return p != null && LightItems.holdingDarkLantern(p);
    }

    /** Distance from the player to the wall (positive = inside the light). */
    public static double edgeDistance() {
        Player p = Minecraft.getInstance().player;
        if (p == null || !ClientState.hasCore || p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return 999;
        double dx = p.getX() - ClientState.core.getX() - 0.5, dz = p.getZ() - ClientState.core.getZ() - 0.5;
        return ClientState.shownRadius - Math.sqrt(dx * dx + dz * dz);
    }

    private WorldRenderer() {}
}
