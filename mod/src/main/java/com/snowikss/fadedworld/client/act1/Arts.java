package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.network.ArtPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * The shadow arts of act 1 as they are seen, by whoever uses them and by the others: into the dark (the body runs down into a pool that creeps
 * over the ground), the slip (torn shapes stay behind), the cool (frost of the night). All of it is drawn by shaders/core/shade;
 * tools/act1/shade/look.js shows it without the game.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Arts {
    private static final int HIDE = 0, DASH = 1, COOL = 2, SINK = 9, RISE = 8, TRAIL = 16;
    private static final int POOL = 0, SMOKE = 1, GHOST = 2, RUSH = 3, FROST = 4, COLD = 5;

    private record Art(long since, int ticks, Vec3 from, Vec3 to) {}

    /** What each one does now, by the number of the entity. */
    private static final Map<Integer, Art[]> NOW = new HashMap<>();
    private static ShaderInstance shader;

    private static int drawn;

    /** It is asked for once more when the game has started without it. */
    private static boolean ready() {
        if (shader != null || tried) return shader != null;
        tried = true;
        try {
            shader = new ShaderInstance(Minecraft.getInstance().getResourceManager(), FadedWorld.id("shade"), DefaultVertexFormat.POSITION_TEX_COLOR);
        } catch (Exception e) {
            FadedWorld.LOGGER.error("Acts test: the shade cannot be drawn, fadedworld", e);
        }
        return shader != null;
    }

    private static boolean tried;

    /** For the tests. */
    public static String state() {
        return "shader " + (shader != null) + ", now " + NOW.size() + ", drawn " + drawn;
    }

    /** For filming: the time in ticks, in place of that of the world. */
    public static float film = -1;

    private static long clock() {
        return film >= 0 ? (long) film : Minecraft.getInstance().level.getGameTime();
    }

    public static void begin(ArtPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || p.art() < 0 || p.art() > COOL) return;
        Entity e = mc.level.getEntity(p.who());
        Vec3 from = new Vec3(p.x(), p.y(), p.z());
        NOW.computeIfAbsent(p.who(), k -> new Art[3])[p.art()] = new Art(clock(), p.ticks(), from, e == null ? from : e.position());
        if (e != null) e.refreshDimensions();
    }

    /** Ticks since it began, or -1 when it is not there. */
    private static float age(int who, int art, float pt) {
        Art[] all = NOW.get(who);
        Minecraft mc = Minecraft.getInstance();
        if (all == null || all[art] == null || mc.level == null) return -1;
        float t = clock() - all[art].since + (film >= 0 ? film - (int) film : pt);
        return t < 0 || t > all[art].ticks + (art == DASH ? TRAIL : RISE) ? -1 : t;
    }

    /** 0..1: how far somebody has run down into the pool. */
    static float sunk(int who, float pt) {
        float t = age(who, HIDE, pt);
        if (t < 0) return 0;
        float end = NOW.get(who)[HIDE].ticks, k = Math.min(t / SINK, (end + RISE - t) / RISE);
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static float cold(int who, float pt) {
        float t = age(who, COOL, pt);
        if (t < 0) return 0;
        return Mth.clamp(t / 7, 0, 1) * Mth.clamp(1 - t / (NOW.get(who)[COOL].ticks + RISE), 0, 1);
    }

    private static boolean here() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && Act1.isHere(mc.level);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || NOW.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!here()) {
            NOW.clear();
            return;
        }
        for (var it = NOW.entrySet().iterator(); it.hasNext(); ) {
            var a = it.next();
            Entity who = mc.level.getEntity(a.getKey());
            Art hide = a.getValue()[HIDE];
            if (who != null && hide != null && clock() == hide.since + hide.ticks) who.refreshDimensions();
            boolean any = false;
            for (int i = 0; i < 3; i++) any |= age(a.getKey(), i, 0) >= 0;
            if (any) continue;
            it.remove();
            if (who != null) who.refreshDimensions();
        }
    }

    // ------------------------------------------------------------------ the one who does it

    /** From inside the pool one looks along the ground. */
    @SubscribeEvent
    public static void size(EntityEvent.Size e) {
        if (!e.getEntity().level().isClientSide || NOW.isEmpty()) return;
        Art[] all = NOW.get(e.getEntity().getId());
        Minecraft mc = Minecraft.getInstance();
        if (all != null && all[HIDE] != null && mc.level != null && clock() < all[HIDE].since + all[HIDE].ticks) e.setNewEyeHeight(0.42F);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (here() && sunk(mc.player.getId(), e.getPartialTick()) > 0.1F) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void fov(ComputeFovModifierEvent e) {
        if (!here() || NOW.isEmpty()) return;
        float t = age(e.getPlayer().getId(), DASH, 0);
        if (t >= 0 && t < 9) e.setNewFovModifier(e.getNewFovModifier() * (1 + 0.30F * (1 - t / 9)));
    }

    /** Runs down like wax: lower and wider, until only the pool is left. */
    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre e) {
        if (NOW.isEmpty() || !here()) return;
        float k = sunk(e.getEntity().getId(), e.getPartialTick());
        if (k <= 0) return;
        if (k > 0.94F) {
            e.setCanceled(true);
            return;
        }
        e.getPoseStack().pushPose();
        e.getPoseStack().scale(1 + 0.55F * k, 1 - k, 1 + 0.55F * k);
    }

    @SubscribeEvent
    public static void playerDone(RenderPlayerEvent.Post e) {
        if (NOW.isEmpty() || !here()) return;
        float k = sunk(e.getEntity().getId(), e.getPartialTick());
        if (k > 0 && k <= 0.94F) e.getPoseStack().popPose();
    }

    // ------------------------------------------------------------------ in the world

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || NOW.isEmpty() || !ready() || Veil.view() == null || !here()) return;
        Minecraft mc = Minecraft.getInstance();
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        Vector3f left = new Vector3f(e.getCamera().getLeftVector());
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        begin(b, pt);
        boolean own = e.getCamera().isDetached();
        for (var a : NOW.entrySet()) {
            Entity who = mc.level.getEntity(a.getKey());
            if (who == null) continue;
            float seed = (who.getId() * 37 & 255) / 255F, sunk = sunk(a.getKey(), pt), cold = cold(a.getKey(), pt);
            boolean me = who == mc.player && !own;
            Vec3 at = who.getPosition(pt);
            if (sunk > 0 && !me) {
                // it lies on whatever is under it and turns its eyes where its owner looks
                HitResult down = mc.level.clip(new ClipContext(at.add(0, 0.6, 0), at.add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
                Vec3 v = (down.getType() == HitResult.Type.MISS ? at : down.getLocation()).add(0, 0.03, 0).subtract(cam);
                double yaw = Math.toRadians(who.getViewYRot(pt)), r = 1.5, sx = Math.cos(yaw) * r, sz = Math.sin(yaw) * r;
                Vec3 side = new Vec3(-sx, 0, -sz), ahead = new Vec3(-Math.sin(yaw) * r, 0, Math.cos(yaw) * r);
                quad(b, v.subtract(side).subtract(ahead), v.add(side).subtract(ahead), v.add(side).add(ahead), v.subtract(side).add(ahead), 1, POOL, sunk, seed, 1);
            }
            if (cold > 0 && !me) stand(b, at.add(0, 1.0, 0).subtract(cam), new Vec3(-left.x, 0, -left.z).normalize(), 1.05, 1.25, COLD, cold, seed);
            float t = age(a.getKey(), DASH, pt);
            if (t >= 0) {
                Art d = a.getValue()[DASH];
                Vec3 way = d.to.subtract(d.from);
                if (way.lengthSqr() < 0.5) continue;
                Vec3 ahead = new Vec3(way.x, 0, way.z).normalize();
                // those who look along the way see it turned towards them a little
                Vec3 flat = new Vec3(-left.x, 0, -left.z).normalize();
                double s = ahead.dot(flat) < 0 ? -1 : 1;
                Vec3 side = ahead.scale(0.6).add(flat.scale(s * 0.6)).normalize();
                int n = 5;
                for (int i = 0; i < n; i++) {
                    float k = Mth.clamp(1 - (t + (n - 1 - i) * 1.6F) / TRAIL, 0, 1);
                    Vec3 v = d.from.add(way.scale(i / (double) n)).add(0, 0.98, 0).subtract(cam);
                    if (k > 0 && v.lengthSqr() > 0.7) stand(b, v, side, 1.0, 1.0, GHOST, k * (0.55F + 0.45F * i / n), seed * 0.5F + i * 0.1F);
                }
            }
        }
        draw(b, Veil.view(), e.getProjectionMatrix(), true);
    }

    private static void stand(BufferBuilder b, Vec3 v, Vec3 side, double wide, double high, int kind, float k, float seed) {
        Vec3 s = side.scale(wide), u = new Vec3(0, high, 0);
        quad(b, v.subtract(s).subtract(u), v.add(s).subtract(u), v.add(s).add(u), v.subtract(s).add(u), 1, kind, k, seed, 1);
    }

    private static void begin(BufferBuilder b, float pt) {
        Minecraft mc = Minecraft.getInstance();
        shader.safeGetUniform("Time").set((film >= 0 ? film : mc.level.getGameTime() % 100000 + pt) / 20F);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private static void quad(BufferBuilder b, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float wide, int kind, float k, float seed, float a) {
        float own = seed - Mth.floor(seed);
        Vec3[] p = {p0, p1, p2, p3};
        for (int i = 0; i < 4; i++) b.vertex(p[i].x, p[i].y, p[i].z).uv(i == 1 || i == 2 ? wide : -wide, i > 1 ? 1 : -1).color(kind, (int) (Mth.clamp(k, 0, 1) * 255), (int) (own * 255), (int) (Mth.clamp(a, 0, 1) * 255)).endVertex();
    }

    private static void draw(BufferBuilder b, Matrix4f view, Matrix4f proj, boolean world) {
        BufferBuilder.RenderedBuffer done = b.endOrDiscardIfEmpty();
        if (done == null) return;
        if (world) Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        if (world) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        } else RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(() -> shader);
        var stack = RenderSystem.getModelViewStack();
        if (world) {
            stack.pushPose();
            stack.setIdentity();
            stack.mulPoseMatrix(view);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(proj, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);
        }
        drawn++;
        BufferUploader.drawWithShader(done);
        if (world) {
            stack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        if (world) RenderSystem.disableBlend();
        else RenderSystem.enableDepthTest();
    }

    // ------------------------------------------------------------------ before the eyes

    /** Under the panel of act 1, from its own overlay. */
    static void screen(GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (shader == null || NOW.isEmpty() || mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        int me = mc.player.getId();
        float sunk = sunk(me, pt), cold = cold(me, pt), t = age(me, DASH, pt), rush = t >= 0 && t < 11 ? (1 - t / 11) * (1 - t / 11) : 0;
        if (sunk <= 0 && cold <= 0 && rush <= 0) return;
        g.flush();
        float wide = w / (float) h;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        begin(b, pt);
        for (int kind : new int[]{FROST, SMOKE, RUSH}) {
            float k = kind == FROST ? cold : kind == SMOKE ? sunk : rush;
            // y runs upwards in the picture and downwards on the screen
            if (k > 0) quad(b, new Vec3(0, h, 0), new Vec3(w, h, 0), new Vec3(w, 0, 0), new Vec3(0, 0, 0), wide, kind, k, 0.37F, wide / 4);
        }
        draw(b, null, null, false);
    }

    @Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ShadeSetup {     // not Setup: the event bus tells listeners apart by package, simple name and method, and Veil has one
        @SubscribeEvent
        public static void shade(RegisterShadersEvent e) throws IOException {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), FadedWorld.id("shade"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> shader = s);
        }

        private ShadeSetup() {}
    }

    private Arts() {}
}
