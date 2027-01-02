package com.snowikss.fadedworld.client.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.QuietView;
import com.snowikss.fadedworld.client.WorldRenderer;
import com.snowikss.fadedworld.entity.BeastEntity;
import com.snowikss.fadedworld.entity.EmberBolt;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.LightDweller;
import com.snowikss.fadedworld.entity.Stillkin;
import com.snowikss.fadedworld.game.DarkSight;
import com.snowikss.fadedworld.game.LightLanternItem;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * There is no sun beyond the Wall. Two things make it so. While the player is out there the client draws the world as at midnight,
 * whatever the hour is, so no shader pack has sunshine and shadows to paint. Then the finished picture is darkened by our own shader:
 * only what a real light reaches stays, and that is known from the light of the blocks around and from a list of carried lights.
 * Nothing changes on the server.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class DeepDark {
    /** The box of block light around the camera, in sections; the shader knows these numbers too. */
    private static final int WIDE = 5, TALL = 4, ROW = 8, PICTURE = WIDE * 16 * ROW;
    private static final int LAMPS = 24;
    private static final int MIDNIGHT = 18000;

    private record Lamp(Entity of, double up, float reach, float r, float g, float b, float strength) {}

    private static ShaderInstance shader;
    private static RenderTarget copy;
    private static DynamicTexture lights;
    private static boolean broken;
    private static Matrix4f view;

    /** What a player carries does not go out at once: the bubble opens fast and the dark closes it slowly. */
    private static final Map<Integer, Lamp> held = new HashMap<>();
    private static final List<Lamp> lamps = new ArrayList<>();
    private static float power, powerO, sight, sightO, blink, blinkO;
    private static int boxX, boxY, boxZ, blinking;
    private static boolean midnight, boxReady;
    private static long realTime = Long.MIN_VALUE;
    private static long shownTime;
    /** Tests: 1 shows how far everything is instead of the picture. */
    private static int look;

    // ------------------------------------------------------------------ what is going on, once a tick

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        powerO = power;
        sightO = sight;
        blinkO = blink;
        if (mc.level == null || mc.player == null) {
            power = powerO = sight = sightO = blink = blinkO = 0;
            midnight = boxReady = false;
            blinking = 0;
            lamps.clear();
            held.clear();
            return;
        }
        if (mc.isPaused()) return;
        double past = applies(mc) ? -WorldRenderer.edgeDistance() : -999;
        float want = (float) Mth.clamp((past - 1) / 4, 0, 1);
        power += Mth.clamp(want - power, -0.12F, 0.12F);
        // The hour changes in the thick of the Wall, behind a short blink, and with a gap between the way out and the way back.
        boolean night = past > (midnight ? 4 : 6.5);
        if (night != midnight && blinking == 0) blinking = Math.abs(untilMidnight(mc.level.getDayTime())) < 3500 ? 1 : 8;
        if (blinking > 0 && --blinking == 0) midnight = night;
        blink = Mth.clamp(blink + (blinking > 0 ? 0.2F : -0.1F), 0, 1);
        if (power <= 0) {
            lamps.clear();
            held.clear();
            boxReady = false;
            sight = sightO = 0;
            return;
        }
        findLamps(mc);
        adapt(mc);
        if (!boxReady || mc.level.getGameTime() % 4 == 0) readLight(mc);
    }

    /** Whose eyes the picture is seen with: a Keeper who looks through the Core sees what the other one sees. */
    private static Player eyes(Minecraft mc) {
        return mc.getCameraEntity() instanceof Player p ? p : mc.player;
    }

    /** Tests: how much of the darkness is on the picture now. */
    public static float shown() {
        return power;
    }

    private static boolean applies(Minecraft mc) {
        return ClientState.hasCore && ClientConfig.DARK_OUTSIDE.get() > 0 && mc.level.dimension() == Level.OVERWORLD && !Cinema.far();
    }

    private static long untilMidnight(long time) {
        return Math.floorMod(time - MIDNIGHT + 12000, 24000L) - 12000;
    }

    /** Eyes get used to the dark in some eight seconds without a light and forget it in one: nobody is ever left blind. */
    private static void adapt(Minecraft mc) {
        BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
        float light = mc.level.getBrightness(LightLayer.BLOCK, eye) / 15F;
        for (Lamp l : lamps) {
            if (l.of == mc.player || l.of == eyes(mc)) light = Math.max(light, l.strength * l.reach / 12);
        }
        float want = Mth.clamp(1.15F - light * 1.6F, 0, 1);
        if (mc.player.hasEffect(MobEffects.NIGHT_VISION) || mc.player.isSpectator() && mc.getCameraEntity() == mc.player) want = 1;
        sight += Mth.clamp(want - sight, -0.05F, 0.006F);
    }

    private static void findLamps(Minecraft mc) {
        lamps.clear();
        Vec3 eye = mc.player.getEyePosition();
        for (Entity en : mc.level.entitiesForRendering()) {
            if (en.distanceToSqr(eye) > 56 * 56 || en.isRemoved()) continue;
            Lamp l = en instanceof Player p ? ease(p, lamp(mc, en)) : lamp(mc, en);
            if (l != null) lamps.add(l);
        }
        // The nearest matter most, but a large light is seen from farther away than a pair of eyes.
        lamps.sort(Comparator.comparingDouble(l -> Math.sqrt(l.of.distanceToSqr(eye)) - l.reach * 2));
        if (lamps.size() > LAMPS) lamps.subList(LAMPS, lamps.size()).clear();
    }

    private static Lamp ease(Player p, Lamp now) {
        Lamp was = held.get(p.getId());
        float bubble = DarkSight.bubble(p);
        if (now != null && bubble != 1) now = new Lamp(p, now.up, now.reach * bubble, now.r, now.g, now.b, now.strength);
        float want = now == null ? 0 : now.reach, from = was == null ? 0 : was.reach;
        float reach = want > from ? Math.min(want, from + 1.6F) : Math.max(want, from - 0.3F);
        if (reach < 0.5F) {
            held.remove(p.getId());
            return null;
        }
        Lamp look = now == null ? was : now;
        Lamp l = new Lamp(p, look.up, reach, look.r, look.g, look.b, look.strength);
        held.put(p.getId(), l);
        return l;
    }

    /** Light of the small light by its colour, see WispHue. Paler than its fire, so that things keep their own colours. */
    private static final float[][] LIGHTS = {{1, 0.84F, 0.58F}, {1, 0.90F, 0.66F}, {0.86F, 0.74F, 1}, {0.68F, 0.88F, 1}, {0.80F, 1, 0.70F}};

    private static Lamp lamp(Minecraft mc, Entity en) {
        double mid = en.getBbHeight() * 0.6;
        if (en instanceof Player p) {
            if (p.isSpectator()) return null;
            Lamp best = null;
            for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) best = brighter(best, carried(p, s, 1));
            // The Dark lantern works from the belt as well, only weaker.
            if (best == null && p == mc.player) {
                for (int i = 0; i < 9 && best == null; i++) {
                    if (p.getInventory().items.get(i).is(ModItems.DARK_LANTERN.get())) best = carried(p, p.getInventory().items.get(i), 0.7F);
                }
            }
            // The Light bearer glows a little by themselves; a Keeper hanging in the dark is a cold torch.
            if (com.snowikss.fadedworld.game.Callings.shows(p, com.snowikss.fadedworld.game.Callings.TORCH)) best = brighter(best, new Lamp(p, mid, 18, 0.45F, 0.72F, 1, 1));
            if (com.snowikss.fadedworld.game.Callings.is(p, com.snowikss.fadedworld.game.Rays.Branch.LIGHT)) best = brighter(best, new Lamp(p, mid, 5, 1, 0.86F, 0.6F, 0.75F));
            if (com.snowikss.fadedworld.game.Callings.shows(p, com.snowikss.fadedworld.game.Callings.VEILED) && p != mc.player) return null;
            if (p.isOnFire()) best = brighter(best, new Lamp(p, mid, 9, 1, 0.72F, 0.42F, 0.9F));
            // A partner is never lost from sight.
            return best != null || p == mc.player ? best : new Lamp(p, mid, 3.5F, 1, 0.9F, 0.72F, 0.6F);
        }
        if (en instanceof ItemEntity item) {
            Lamp l = carried(en, item.getItem(), 0.8F);
            return l != null ? l : new Lamp(en, 0.3, 1.6F, 1, 0.95F, 0.85F, 0.5F);
        }
        if (en.isOnFire()) return new Lamp(en, mid, 8, 1, 0.72F, 0.42F, 0.9F);
        // She gives no warmth: a cold paleness that goes with her.
        if (en instanceof com.snowikss.fadedworld.entity.UmbraEntity u) return new Lamp(en, mid, 5 * (1 - u.gone(1)) + 0.5F, 0.70F, 0.78F, 1, 0.7F);
        // The small light: every class has its own colour, and the violet one pushes the dark far away.
        if (en instanceof EmberWisp w) {
            if (w.isGrey()) return new Lamp(en, mid, 2.5F, 0.7F, 0.7F, 0.75F, 0.5F);
            float[] c = LIGHTS[Math.max(0, Math.min(LIGHTS.length - 1, w.hue()))];
            return new Lamp(en, mid, 10 + w.glow(), c[0], c[1], c[2], 1);
        }
        if (en instanceof LightDweller || en instanceof EmberBolt) return new Lamp(en, mid, 10, 1, 0.84F, 0.58F, 1);
        if (en instanceof BeastEntity) return new Lamp(en, en.getEyeHeight(), 6, 0.80F, 0.82F, 1, 0.55F);
        // A shadow shows from afar: a breath of cold light around the head, nothing more.
        if (en instanceof Monster) return new Lamp(en, en.getEyeHeight(), 2.2F, 0.78F, 0.84F, 1, 0.55F);
        if (en instanceof Stillkin) return new Lamp(en, mid, 5, 0.66F, 0.78F, 1, 0.6F);
        if (BuiltInRegistries.ENTITY_TYPE.getKey(en.getType()).getNamespace().equals(FadedWorld.MODID)) return new Lamp(en, mid, 4.5F, 1, 0.92F, 0.8F, 0.6F);
        return null;
    }

    private static Lamp brighter(Lamp a, Lamp b) {
        return a == null || b != null && b.reach * b.strength > a.reach * a.strength ? b : a;
    }

    /** What a thing in the hand gives: the Light lantern a wide warm circle, the Dark one a narrow cold one, the rest as the block it is. */
    private static Lamp carried(Entity by, ItemStack s, float part) {
        if (s.isEmpty()) return null;
        double up = by.getBbHeight() * 0.65;
        if (s.getItem() instanceof LightLanternItem) {
            if (LightLanternItem.charge(s) <= 0) return null;
            return new Lamp(by, up, 14 + 2 * LightLanternItem.tier(s), 1, 0.86F, 0.62F, part);
        }
        if (s.is(ModItems.DARK_LANTERN.get())) {
            return s.getDamageValue() >= s.getMaxDamage() - 1 ? null : new Lamp(by, up, 11 * part, 0.74F, 0.74F, 1, 0.8F * part);
        }
        if (s.is(ModItems.SMOLDERING_EMBER.get()) || s.is(ModItems.LIGHT_SHARD.get()) || s.is(ModItems.LUMEN_RESIN.get()) || s.is(ModItems.STAR_GLASS.get())) {
            return new Lamp(by, up, 6, 1, 0.82F, 0.56F, 0.75F * part);
        }
        int level = s.getItem() instanceof BlockItem b ? b.getBlock().defaultBlockState().getLightEmission() : 0;
        return level < 3 ? null : new Lamp(by, up, level * 0.85F, 1, 0.84F, 0.60F, part * Math.min(1, 0.4F + level / 20F));
    }

    /** Copies the light of blocks around the camera into a picture. Read by whole sections, it takes a fraction of a millisecond. */
    private static void readLight(Minecraft mc) {
        if (lights == null) lights = new DynamicTexture(new NativeImage(NativeImage.Format.LUMINANCE, PICTURE, PICTURE, true));
        NativeImage img = lights.getPixels();
        if (img == null) return;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        int sx = SectionPos.blockToSectionCoord(Mth.floor(eye.x)) - WIDE / 2, sz = SectionPos.blockToSectionCoord(Mth.floor(eye.z)) - WIDE / 2;
        int sy = SectionPos.blockToSectionCoord(Mth.floor(eye.y) + 8) - TALL / 2;
        var source = mc.level.getLightEngine().getLayerListener(LightLayer.BLOCK);
        for (int x = 0; x < WIDE; x++) for (int y = 0; y < TALL; y++) for (int z = 0; z < WIDE; z++) {
            DataLayer data = source.getDataLayerData(SectionPos.of(sx + x, sy + y, sz + z));
            boolean empty = data == null || data.isEmpty();
            for (int by = 0; by < 16; by++) {
                int level = y * 16 + by, left = level % ROW * WIDE * 16 + x * 16, top = level / ROW * WIDE * 16 + z * 16;
                for (int bz = 0; bz < 16; bz++) for (int bx = 0; bx < 16; bx++) {
                    img.setPixelLuminance(left + bx, top + bz, (byte) (empty ? 0 : data.get(bx, by, bz) * 17));
                }
            }
        }
        boxX = sx << 4;
        boxY = sy << 4;
        boxZ = sz << 4;
        boxReady = true;
        RenderSystem.activeTexture(GL20.GL_TEXTURE0);
        lights.bind();
        img.upload(0, 0, 0, 0, 0, PICTURE, PICTURE, true, true, false, false);
    }

    // ------------------------------------------------------------------ midnight for the time of one frame

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void frame(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            realTime = Long.MIN_VALUE;
            return;
        }
        var data = mc.level.getLevelData();
        if (e.phase == TickEvent.Phase.START) {
            // In act 1 it is always night, but a shader pack asks the clock of the world, not the sky.
            if (!midnight && !com.snowikss.fadedworld.act1.Act1.isHere(mc.level)) return;
            realTime = data.getDayTime();
            // The day stays the same, and with it the moon.
            shownTime = realTime - untilMidnight(realTime);
            data.setDayTime(shownTime);
        } else if (realTime != Long.MIN_VALUE) {
            if (data.getDayTime() == shownTime) data.setDayTime(realTime);
            realTime = Long.MIN_VALUE;
        }
    }

    // ------------------------------------------------------------------ the picture

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent e) {
        // At the last stage the pose no longer holds the turn of the camera; maps of shadows of a shader pack have another one.
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY && e.getProjectionMatrix().m23() != 0) view = new Matrix4f(e.getPoseStack().last().pose());
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shader == null || broken) return;
        Minecraft mc = Minecraft.getInstance();
        float pt = e.getPartialTick(), k = Mth.lerp(pt, powerO, power) * (float) (double) ClientConfig.DARK_OUTSIDE.get();
        if (mc.level == null || k <= 0.001F || view == null || !boxReady || !applies(mc)) return;
        RenderTarget main = mc.getMainRenderTarget();
        if (!copyPicture(main)) return;
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f back = new Matrix4f(e.getProjectionMatrix()).mul(view).invert();
        shader.setSampler("Scene", copy.getColorTextureId());
        shader.setSampler("Depth", copy.getDepthTextureId());
        shader.setSampler("Lights", lights.getId());
        shader.safeGetUniform("Back").set(back);
        shader.safeGetUniform("Eye").set((float) (cam.x - boxX), (float) (cam.y - boxY), (float) (cam.z - boxZ));
        shader.safeGetUniform("Wall").set((float) (ClientState.core.getX() + 0.5 - cam.x), (float) (ClientState.core.getZ() + 0.5 - cam.z), (float) WorldRenderer.curtain());
        shader.safeGetUniform("Power").set(look == 1 ? -1 : k);
        shader.safeGetUniform("Sight").set(Mth.lerp(pt, sightO, sight));
        shader.safeGetUniform("Reach").set(DarkSight.reach(eyes(mc)) * Mth.lerp(Mth.lerp(pt, sightO, sight), 0.8F, 1.1F));
        shader.safeGetUniform("Quiet").set(Math.max(QuietView.inside, WallTear.way * 0.8F));
        shader.safeGetUniform("Blink").set(Mth.lerp(pt, blinkO, blink));
        shader.safeGetUniform("Far").set(mc.options.getEffectiveRenderDistance() * 16F);
        shader.safeGetUniform("Time").set(mc.level.getGameTime() % 24000 + pt);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        shader.apply();
        sendLamps(cam, pt);
        RenderSystem.setShader(() -> shader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.vertex(-1, -1, 0).endVertex();
        b.vertex(1, -1, 0).endVertex();
        b.vertex(1, 1, 0).endVertex();
        b.vertex(-1, 1, 0).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /** The shader files of the game know no arrays, so the lamps go in by hand. */
    private static void sendLamps(Vec3 cam, float pt) {
        float[] at = new float[LAMPS * 4], color = new float[LAMPS * 4];
        int n = 0;
        for (Lamp l : lamps) {
            Vec3 p = l.of.getPosition(pt);
            at[n * 4] = (float) (p.x - cam.x);
            at[n * 4 + 1] = (float) (p.y + l.up - cam.y);
            at[n * 4 + 2] = (float) (p.z - cam.z);
            at[n * 4 + 3] = l.reach;
            color[n * 4] = l.r;
            color[n * 4 + 1] = l.g;
            color[n * 4 + 2] = l.b;
            color[n * 4 + 3] = l.strength;
            n++;
        }
        int id = shader.getId();
        GL20.glUniform1i(GL20.glGetUniformLocation(id, "LampCount"), n);
        GL20.glUniform4fv(GL20.glGetUniformLocation(id, "LampAt"), at);
        GL20.glUniform4fv(GL20.glGetUniformLocation(id, "LampColor"), color);
    }

    private static boolean copyPicture(RenderTarget main) {
        if (copy == null || copy.width != main.width || copy.height != main.height || copy.isStencilEnabled() != main.isStencilEnabled()) {
            if (copy != null) copy.destroyBuffers();
            copy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            if (main.isStencilEnabled()) copy.enableStencil();
        }
        while (GL11.glGetError() != 0) { /* errors of others */ }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        int error = GL11.glGetError();
        main.bindWrite(true);
        if (error != 0) {
            broken = true;
            FadedWorld.LOGGER.warn("This graphics card or shader pack does not let the picture be copied ({}), the land beyond the Wall is only dark as at night", error);
        }
        return !broken;
    }

    /** /darkness 0..100: how dark it is out there, for the player's own screen; -1 is for tests. */
    @SubscribeEvent
    public static void command(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("darkness").then(Commands.argument("percent", IntegerArgumentType.integer(-1, 100)).executes(c -> {
            int percent = IntegerArgumentType.getInteger(c, "percent");
            look = percent < 0 ? 1 : 0;
            if (percent >= 0) ClientConfig.DARK_OUTSIDE.set(percent / 100.0);
            return 1;
        })));
    }

    @Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void shaders(RegisterShadersEvent e) throws IOException {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), FadedWorld.id("deep_dark"), DefaultVertexFormat.POSITION), s -> shader = s);
        }

        private Setup() {}
    }

    private DeepDark() {}
}
