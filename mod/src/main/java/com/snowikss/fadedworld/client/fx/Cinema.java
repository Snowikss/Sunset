package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.client.model.CoreShape;
import com.snowikss.fadedworld.network.CinemaPacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/**
 * Scenes with a flying camera. A flight is a row of keys around a point: when, at what angle, how far, how high, where to look.
 * It starts and ends in the player's eyes, keeps out of the ground and of the Wall, and can be skipped by holding the jump key.
 * The scenes are started by the server, see game/Cinema.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Cinema {
    /**
     * @param t tick of the scene
     * @param angle degrees around the centre, counted from the side where the player stands
     * @param dist blocks from the centre
     * @param height blocks above the middle of the Core
     * @param look height of the point the camera looks at, also from the middle of the Core
     * @param fov zoom, 1 = as in the player's settings
     */
    private record Key(float t, float angle, float dist, float height, float look, float fov) {}

    /** How the camera leaves the eyes and comes back, in ticks; {@code far} = over the land and through the Wall. */
    private record Cut(int in, int out, boolean far, Key... keys) {}

    /** Not in the world, only something the game can look out of. */
    private static final class Eye extends Marker {
        Eye(ClientLevel level) {
            super(EntityType.MARKER, level);
        }

        @Override
        protected float getEyeHeight(Pose pose, EntityDimensions size) {
            return EYES;
        }
    }

    private static final float EYES = 1.62F;
    /**
     * The camera entity waits high above the world, so that whatever "looks" out of it (the outline of a block, the names of blocks
     * in Jade) finds nothing; the picture itself is moved back down in {@link #lower}. 0 if that is impossible.
     */
    private static final double LIFT;
    private static java.lang.reflect.Method move;

    static {
        // Found by its shape, because the names differ between the development game and the real one.
        for (var m : net.minecraft.client.Camera.class.getDeclaredMethods()) {
            if (m.getReturnType() == void.class && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class) move = m;
        }
        if (move != null) move.setAccessible(true);
        LIFT = move == null ? 0 : 4000;
    }

    static final int SKIP = 12;
    private static final Set<String> KEPT = Set.of("screen_fx", "subtitles");

    private static Cut cut;
    private static String scene = "";
    private static BlockPos center = BlockPos.ZERO;
    private static int age, total, held, waited;
    private static boolean released;
    /** Radius of the Core the camera has to keep away from; follows its growth softly. */
    private static float bulk;
    private static float base, turn, clear, floor, bars, barsO;
    private static float selfYaw, selfPitch;
    private static Vec3 from = Vec3.ZERO;
    private static Eye eye;
    private static CameraType view = CameraType.FIRST_PERSON;

    // ---------------------------------------------------------------- the flights

    private static Cut cutOf(String name, int ticks) {
        return switch (name) {
            // The charge takes all but the last 130 ticks; then the flash, and the light runs away over the land.
            case "ignition" -> {
                float z = Math.max(40, ticks - 130);
                yield new Cut(40, 28, false,
                        new Key(0, 0, 9, 2.2F, 0, 1),
                        new Key(z * 0.35F, 65, 7.5F, 0.6F, 0, 0.95F),
                        new Key(z * 0.75F, 140, 5.5F, 1.4F, 0, 0.85F),
                        new Key(z - 6, 168, 4.2F, 0.4F, 0, 0.72F),
                        new Key(z + 8, 176, 8, 3, 0, 1.12F),
                        new Key(z + 40, 196, 14, 15, 0, 1.15F),
                        new Key(z + 95, 228, 17, 22, -2, 1.15F),
                        new Key(ticks, 250, 16, 20, -3, 1));
            }
            // Out of the dark, over dead land, to the only spark there is.
            case "prologue" -> new Cut(0, 40, true,
                    new Key(0, 150, 66, 26, 2, 1),
                    new Key(ticks * 0.35F, 118, 46, 17, 1, 1),
                    new Key(ticks * 0.65F, 72, 25, 9, 0, 0.95F),
                    new Key(ticks * 0.85F, 28, 9, 3.4F, 0, 0.9F),
                    new Key(ticks, 6, 4, 1.6F, 0, 1));
            // The hands are on the Core: the dark lets go and the camera leaves with it.
            case "reveal" -> new Cut(26, 34, false,
                    new Key(0, 40, 2.6F, 1.4F, 0, 0.9F),
                    new Key(ticks * 0.14F, 70, 2.4F, 0.7F, 0, 0.8F),
                    new Key(ticks * 0.35F, 130, 5, 3, 0, 1),
                    new Key(ticks * 0.65F, 215, 11, 9, -1, 1.1F),
                    new Key(ticks, 300, 13, 11, -2, 1.05F));
            // Low around the Core, and behind it the Wall that begins to move.
            case "attack" -> new Cut(Math.min(22, ticks / 3), Math.min(24, ticks / 3), false,
                    new Key(0, 25, 7, 1, 1, 1),
                    new Key(ticks * 0.45F, 95, 9, 2.2F, 1.6F, 0.92F),
                    new Key(ticks * 0.75F, 160, 10, 4.5F, 1, 0.95F),
                    new Key(ticks, 190, 9, 4, 0, 1));
            // The first sight of a keep.
            case "citadel" -> new Cut(38, 30, true,
                    new Key(0, 0, 36, 9, 4, 1),
                    new Key(ticks * 0.45F, 50, 25, 12, 5, 0.95F),
                    new Key(ticks * 0.75F, 105, 18, 8, 4, 0.85F),
                    new Key(ticks, 130, 22, 10, 4, 1));
            // Act 1: around the lit village, out through the barrier and back to the dark hut.
            case "act1_open" -> new Cut(0, 40, true,
                    new Key(0, 150, 19, 11, 1, 0.9F),
                    new Key(ticks * 0.3F, 105, 24, 13, 0, 0.95F),
                    new Key(ticks * 0.55F, 60, 44, 17, 0, 1),
                    new Key(ticks * 0.8F, 20, 54, 12, 1, 0.9F),
                    new Key(ticks, 0, 50, 6, 2, 1));
            // Act 1: close around the old place in the village, slowly away from it.
            case "act1_memory" -> new Cut(30, 30, true,
                    new Key(0, 40, 4, 2, 1, 0.9F),
                    new Key(ticks * 0.5F, 120, 7, 4, 1, 0.95F),
                    new Key(ticks, 220, 16, 11, 0, 1));
            // Act 1: our land from above, from the table in the town hall.
            case "act1_land" -> new Cut(30, 30, true,
                    new Key(0, 0, 18, 20, 0, 1),
                    new Key(ticks * 0.4F, 60, 34, 36, 0, 1.1F),
                    new Key(ticks * 0.75F, 140, 34, 34, 0, 1.1F),
                    new Key(ticks, 190, 20, 20, 0, 1));
            default -> null;
        };
    }

    // ---------------------------------------------------------------- state

    public static boolean playing() {
        return cut != null || Waking.on();
    }

    public static boolean playing(String name) {
        return cut != null && scene.equals(name);
    }

    /** The camera is out over the land: nothing may hide it, neither the Wall nor the fog of the player's own place. */
    public static boolean far() {
        return cut != null && cut.far && age < total - 14;
    }

    public static void onPacket(CinemaPacket p) {
        Waking.stop();
        if (p.ticks() <= 0) stop();
        else if (p.scene().startsWith(Waking.SCENE)) {
            stop();
            Waking.start(p.scene(), p.center(), p.ticks());
        } else start(p.scene(), p.center(), p.ticks());
    }

    private static void start(String name, BlockPos at, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        Cut c = cutOf(name, ticks);
        if (c == null || mc.player == null || mc.level == null) return;
        stop();
        if (mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
        cut = c;
        scene = name;
        center = at;
        total = ticks;
        age = held = waited = 0;
        released = !mc.options.keyJump.isDown();
        from = mc.player.getEyePosition();
        selfYaw = mc.player.getYRot();
        selfPitch = mc.player.getXRot();
        base = (float) Math.toDegrees(Math.atan2(from.z - at.getZ() - 0.5, from.x - at.getX() - 0.5));
        eye = new Eye(mc.level);
        bulk = radius(mc.level);
        side(mc);
        clear = -1;
        floor = c.far ? Float.NaN : 0;
        view = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        place(mc);
        remember();
        mc.setCameraEntity(eye);
    }

    /** The camera goes back to the player at once. */
    public static void stop() {
        if (cut == null) return;
        cut = null;
        scene = "";
        eye = null;
        Minecraft mc = Minecraft.getInstance();
        mc.options.setCameraType(view);
        if (mc.player == null) return;
        mc.player.setYRot(selfYaw);
        mc.player.setXRot(selfPitch);
        mc.setCameraEntity(mc.player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        barsO = bars;
        bars += Mth.clamp((cut != null && age < total - 20 ? 1 : 0) - bars, -0.07F, 0.05F);
        if (cut == null) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.level != eye.level() || !p.isAlive() || mc.getCameraEntity() != eye) {
            boolean taken = mc.getCameraEntity() != eye && mc.getCameraEntity() != null;
            var other = mc.getCameraEntity();
            stop();
            if (taken && p != null && other != p) mc.setCameraEntity(other);
            return;
        }
        // The flash may come a moment later than planned: wait for it in front of the Core.
        if (scene.equals("ignition") && age >= total - 132 && IgnitionFx.charging() && waited++ < 100) {
            hold(mc);
            return;
        }
        if (++age >= total) {
            stop();
            return;
        }
        p.setYRot(selfYaw);
        p.setXRot(selfPitch);
        hold(mc);
        boolean down = mc.screen == null && mc.options.keyJump.isDown();
        if (!down) released = true;
        held = down && released ? held + 1 : 0;
        if (held >= SKIP) {
            Net.CHANNEL.sendToServer(new CinemaPacket.Skip(scene));
            stop();
        }
    }

    private static void hold(Minecraft mc) {
        remember();
        bulk += Mth.clamp(radius(mc.level) - bulk, -0.05F, 0.05F);
        place(mc);
    }

    private static void remember() {
        eye.xo = eye.xOld = eye.getX();
        eye.yo = eye.yOld = eye.getY();
        eye.zo = eye.zOld = eye.getZ();
        eye.yRotO = eye.getYRot();
        eye.xRotO = eye.getXRot();
    }

    // ---------------------------------------------------------------- the camera

    /** Smooth curve through the keys, whatever the time between them. */
    private static float curve(float t, java.util.function.ToDoubleFunction<Key> of) {
        Key[] k = cut.keys;
        int i = 0;
        while (i < k.length - 2 && t > k[i + 1].t) i++;
        float t0 = k[i].t, t1 = k[i + 1].t, d = Math.max(0.001F, t1 - t0), u = Mth.clamp((t - t0) / d, 0, 1);
        float a = (float) of.applyAsDouble(k[i]), b = (float) of.applyAsDouble(k[i + 1]);
        float ma = i == 0 ? 0 : slope(k[i - 1], k[i], k[i + 1], of) * d;
        float mb = i + 2 >= k.length ? 0 : slope(k[i], k[i + 1], k[i + 2], of) * d;
        float u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * a + (u3 - 2 * u2 + u) * ma + (-2 * u3 + 3 * u2) * b + (u3 - u2) * mb;
    }

    /** No swing past a key where the value turns back. */
    private static float slope(Key a, Key b, Key c, java.util.function.ToDoubleFunction<Key> of) {
        double l = (of.applyAsDouble(b) - of.applyAsDouble(a)) / Math.max(0.001, b.t - a.t);
        double r = (of.applyAsDouble(c) - of.applyAsDouble(b)) / Math.max(0.001, c.t - b.t);
        return l * r <= 0 ? 0 : (float) (2 * l * r / (l + r));
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float radius(ClientLevel level) {
        var s = level.getBlockState(center);
        return s.hasProperty(CoreBlock.GLOW) ? CoreShape.radius(s.getValue(CoreBlock.GLOW)) : 0.8F;
    }

    /** The flights are written for a small Core; a big one is seen from farther away. */
    private static double away() {
        return Math.max(0, bulk - 0.8) * 1.6;
    }

    private static Vec3 heart(ClientLevel level) {
        var s = level.getBlockState(center);
        int glow = s.hasProperty(CoreBlock.GLOW) ? s.getValue(CoreBlock.GLOW) : 0;
        return new Vec3(center.getX() + 0.5, center.getY() + CoreShape.center(glow, 0), center.getZ() + 0.5);
    }

    /** The same flight can go left or right, a little earlier or later around the circle: takes the one with the fewest trees and hills in the way. */
    private static void side(Minecraft mc) {
        Vec3 heart = heart(mc.level);
        float first = base;
        double best = -1;
        for (int way : new int[]{1, -1}) {
            for (int off : new int[]{0, 25, -25, 50}) {
                double open = off == 0 ? 0.15 : 0;
                for (int i = 0; i <= 10; i++) {
                    float t = total * i / 10F;
                    double a = Math.toRadians(first + off + way * curve(t, k -> k.angle));
                    double dist = curve(t, k -> k.dist) + away();
                    if (!cut.far) dist = Math.min(dist, ClientState.shownRadius * 0.85 + 1.2);
                    Vec3 look = heart.add(0, Math.max(0.5, curve(t, k -> k.look)), 0);
                    Vec3 way3 = heart.add(Math.cos(a) * dist, curve(t, k -> k.height), Math.sin(a) * dist).subtract(look);
                    open += free(mc, look, way3.normalize(), way3.length()) / Math.max(1, way3.length());
                }
                if (open > best) {
                    best = open;
                    base = first + off;
                    turn = way;
                }
            }
        }
    }

    private static void place(Minecraft mc) {
        Vec3 heart = heart(mc.level);
        float t = age;
        double a = Math.toRadians(base + turn * curve(t, k -> k.angle));
        double dist = curve(t, k -> k.dist) + away(), h = curve(t, k -> k.height);
        // The Wall hides everything from those who stand behind it.
        if (!cut.far) dist = Math.min(dist, ClientState.shownRadius * 0.85 + 1.2);
        Vec3 pos = heart.add(Math.cos(a) * dist, h, Math.sin(a) * dist);
        Vec3 look = heart.add(0, curve(t, k -> k.look), 0);
        pos = dist > 13 || cut.far ? overGround(mc, pos) : aroundCorners(mc, look, pos);

        Vec3 dir = look.subtract(pos);
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG);

        Vec3 self = mc.player.getEyePosition();
        float in = cut.in == 0 ? 1 : smooth(t / cut.in), out = smooth((total - 1 - t) / cut.out), k = Math.min(in, out);
        pos = (t < total / 2F ? from : self).lerp(pos, k);
        yaw = selfYaw + Mth.wrapDegrees(yaw - selfYaw) * k;
        pitch = Mth.lerp(k, selfPitch, pitch);
        // Without this a turn past the back of the head would spin the camera the long way round in one tick.
        float last = eye.getYRot();
        yaw = last + Mth.wrapDegrees(yaw - last);
        eye.setPosRaw(pos.x, pos.y - EYES + LIFT, pos.z);
        eye.setYRot(yaw);
        eye.setXRot(pitch);
    }

    /** Near the Core the camera comes closer when something stands in the way. */
    private static Vec3 aroundCorners(Minecraft mc, Vec3 look, Vec3 pos) {
        Vec3 way = pos.subtract(look);
        double len = way.length();
        if (len < bulk + 0.8) return pos;
        Vec3 dir = way.scale(1 / len);
        float free = free(mc, look, dir, len);
        if (clear < 0) clear = free;
        clear = free < clear ? Math.max(free, clear - 0.6F) : Math.min(free, clear + 0.12F);
        return look.add(dir.scale(Math.min(len, clear)));
    }

    /** How far the camera can go from the Core this way, with some air on both sides of it. */
    private static float free(Minecraft mc, Vec3 look, Vec3 dir, double len) {
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        double free = len, least = bulk + (bulk > 1.2 ? 1.8 : 0.6);
        for (int i = -1; i <= 1; i++) {
            Vec3 off = side.scale(i * 0.9);
            Vec3 start = look.add(dir.scale(Math.min(len, bulk + 0.7))), end = look.add(dir.scale(len + 0.6)).add(off);
            HitResult hit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, eye));
            if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, Math.max(i == 0 ? least : least + 1, hit.getLocation().distanceTo(look) - 0.6));
        }
        return (float) Math.min(len, free);
    }

    /** Far from it the camera climbs over hills and trees, and begins to do so before it meets them. */
    private static Vec3 overGround(Minecraft mc, Vec3 pos) {
        double need = -1000;
        Vec3 toCore = new Vec3(center.getX() + 0.5 - pos.x, 0, center.getZ() + 0.5 - pos.z);
        double left = toCore.length();
        Vec3 dir = left < 0.1 ? Vec3.ZERO : toCore.scale(1 / left);
        for (int i = 0; i <= 5; i++) {
            Vec3 q = pos.add(dir.scale(Math.min(i * 2.5, Math.max(0, left - 6))));
            double top = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(q.x), Mth.floor(q.z)) + 2.5;
            if (top < pos.y + 24) need = Math.max(need, top);       // higher is not a hill but something that hangs in the air
        }
        float lift = (float) Math.max(0, need - pos.y);
        floor = Float.isNaN(floor) ? lift : floor + Mth.clamp(lift - floor, -0.14F, 0.4F);
        return pos.add(0, floor, 0);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (cut == null || !e.usedConfiguredFov()) return;
        float t = age + (float) e.getPartialTick();
        float k = Math.min(cut.in == 0 ? 1 : smooth(t / cut.in), smooth((total - 1 - t) / cut.out));
        e.setFOV(e.getFOV() * Mth.lerp(k, 1, curve(t, q -> q.fov)));
    }

    /** Before the trembling and everything else that is added to the camera. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void lower(ViewportEvent.ComputeCameraAngles e) {
        if (cut == null || LIFT == 0 || e.getCamera().getEntity() != eye) return;
        double pt = e.getPartialTick();
        try {
            move.invoke(e.getCamera(), new Vec3(Mth.lerp(pt, eye.xo, eye.getX()), Mth.lerp(pt, eye.yo, eye.getY()) + EYES - LIFT, Mth.lerp(pt, eye.zo, eye.getZ())));
        } catch (ReflectiveOperationException ex) {
            FadedWorld.LOGGER.warn("The camera cannot be moved", ex);
            stop();
        }
    }

    // ---------------------------------------------------------------- the player sits still

    /** No names over the heads in a film. */
    @SubscribeEvent
    public static void name(net.minecraftforge.client.event.RenderNameTagEvent e) {
        if (playing()) e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    /** The warning about unsigned chat comes up on every join to a friend's server, right over the first scene. */
    @SubscribeEvent
    public static void toast(net.minecraftforge.client.event.ToastAddEvent e) {
        if (playing() && e.getToast() instanceof net.minecraft.client.gui.components.toasts.RecipeToast) e.setCanceled(true);
        if (e.getToast().getToken() == net.minecraft.client.gui.components.toasts.SystemToast.SystemToastIds.UNSECURE_SERVER_WARNING) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void move(MovementInputUpdateEvent e) {
        if (!playing()) return;
        var in = e.getInput();
        in.forwardImpulse = in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
        e.getEntity().xxa = e.getEntity().zza = 0;
        e.getEntity().setJumping(false);
    }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (!playing()) return;
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (playing()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Pre e) {
        if (cut == null && !Waking.hidesHud()) return;
        var id = e.getOverlay().id();
        if (!id.getNamespace().equals(FadedWorld.MODID) || !KEPT.contains(id.getPath())) e.setCanceled(true);
    }

    /** The dead land of the prologue lies in the dark, whatever the hour. */
    static float dim(float pt) {
        if (cut == null || !cut.far) return 0;
        float t = age + pt;
        return (scene.equals("prologue") ? 0.75F : 0.3F) * smooth((total - t) / cut.out) * (cut.in == 0 ? 1 : smooth(t / cut.in));
    }

    /** Black bars above and below, and how to leave. Drawn under the subtitles. */
    public static void draw(GuiGraphics g, float pt, int w, int h) {
        float k = smooth(Mth.lerp(pt, barsO, bars));
        if (k < 0.005F) return;
        int band = Math.round(h * 0.105F * k);
        g.fill(0, 0, w, band, 0xFF000000);
        g.fill(0, h - band, w, h, 0xFF000000);
        if (cut != null) skipHint(g, w, h - band / 2 - 4, age, held);
    }

    /** How to leave the scene, shown for its first seconds and while the key is held. */
    static void skipHint(GuiGraphics g, int w, int y, int age, int held) {
        Minecraft mc = Minecraft.getInstance();
        float show = held > 0 ? 1 : Mth.clamp(Math.min((age - 25) / 15F, (130 - age) / 25F), 0, 1);
        int alpha = (int) (show * 190);
        if (alpha < 8) return;
        String key = mc.options.keyJump.getTranslatedKeyMessage().getString();
        String text = "Пропустить: держи «" + key + "»";
        int tw = mc.font.width(text), x = w - tw - 10;
        g.drawString(mc.font, text, x, y, alpha << 24 | 0xD9C8A8, false);
        if (held > 0) g.fill(x, y + 11, x + tw * Math.min(held, SKIP) / SKIP, y + 12, 0xFFD9A85B);
    }

    private Cinema() {}
}
