package com.snowikss.fadedworld.dev;

import com.mojang.blaze3d.platform.NativeImage;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.Timer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Only in runClient, never in the jar: films the trailer in the real game. The clock of the game is replaced, so every drawn frame is
 * exactly 1/FPS of a second however slow the machine is; the server waits for the client. Each scene becomes a video through ffmpeg.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Film {
    /** One take. Coordinates are local to its place: x to the right, z towards the first camera, y = 0 on the ground. */
    abstract static class Scene {
        final String name;
        final double length;
        /** time, camera x y z, looked at x y z, field of view */
        final double[][] camera;
        FilmSet at;
        /** Steps a second and how far they throw the camera; 0 = the camera stands or flies. */
        double steps, jolt;

        Scene(String name, double length, double[]... camera) {
            this.name = name;
            this.length = length;
            this.camera = camera;
        }

        /** On the server thread, before the camera rolls. */
        void build(ServerLevel l) {}

        /** On the client, right before the first frame: actors and the state of the light. */
        void begin() {}

        /** Every client tick; t in seconds. */
        void tick(double t) {}

        /** Every frame. */
        void frame(double t) {}

        /** Every frame, when the camera has its place: for what is carried in front of it. */
        void carried(Vec3 eye, float yaw, float pitch, double t) {}
    }

    private static final String MODE = System.getProperty("fadedworld.film", "");
    private static final boolean ON = !MODE.isEmpty(), DRAFT = MODE.startsWith("draft"), TALL = MODE.endsWith("-tall");
    private static final int FPS = DRAFT ? 4 : 30, LONG = DRAFT ? 960 : 1920, SHORT = DRAFT ? 540 : 1080, W = TALL ? SHORT : LONG, H = TALL ? LONG : SHORT;
    private static final long SEED = 20261222L;

    private static final class FilmTimer extends Timer {
        private final Timer real;

        FilmTimer(Timer real) {
            super(20, 0);
            this.real = real;
        }

        @Override
        public int advanceTime(long now) {
            if (!rolling) {
                int n = real.advanceTime(now);
                partialTick = real.partialTick;
                tickDelta = real.tickDelta;
                return n;
            }
            if (first) {
                first = false;
                partialTick = tickDelta = 0;
                return 0;
            }
            tickDelta = 20F / FPS;
            partialTick += tickDelta;
            int n = (int) (partialTick + 1e-4F);
            partialTick = Math.max(0, partialTick - n);
            return n;
        }
    }

    private static List<Scene> scenes;
    private static final Semaphore SERVER = new Semaphore(0);
    static volatile boolean rolling;
    private static volatile boolean built;
    private static boolean opened, first, asked;
    private static int index = -1, waited, frame, ticks;
    private static int steady;
    private static long gameTime, dayTime;
    private static double camRoll, camFov = 60;
    private static Process ffmpeg;
    private static OutputStream pipe;
    private static byte[] row;

    static void day(double t) {
        dayTime = (long) t;
    }

    private static Scene now() {
        return index >= 0 && index < scenes.size() ? scenes.get(index) : null;
    }

    // ------------------------------------------------------------------ clock

    @SubscribeEvent
    public static void server(TickEvent.ServerTickEvent e) throws InterruptedException {
        if (ON && e.phase == TickEvent.Phase.START && rolling) SERVER.tryAcquire(20, TimeUnit.SECONDS);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opened) {
            if (e.phase == TickEvent.Phase.END && (mc.screen instanceof TitleScreen || mc.screen instanceof FadedTitleScreen)) open(mc);
            return;
        }
        var server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) return;
        if (rolling) {
            Scene s = now();
            if (e.phase == TickEvent.Phase.START) {
                s.tick((ticks + 1) / 20.0);
                FilmActors.send();
            } else {
                ticks++;
                SERVER.release();
                mc.level.setGameTime(gameTime + ticks);
                mc.level.setDayTime(dayTime);
            }
            return;
        }
        if (e.phase != TickEvent.Phase.END) return;
        waited++;
        if (index < 0) {
            if (waited < 60) return;
            prepare(mc);
            String only = System.getProperty("fadedworld.film.only", "");
            scenes = FilmScenes.all();
            List<Scene> all = scenes;       // in the order they were asked for
            if (!only.isEmpty()) scenes = Arrays.stream(only.split(",")).flatMap(o -> all.stream().filter(s -> s.name.startsWith(o))).toList();
            next(mc);
            return;
        }
        if (!built) return;
        if (waited == 100) server.execute(() -> {
            // animals and dropped things that came with the land
            List<net.minecraft.world.entity.Entity> out = new java.util.ArrayList<>();
            for (var x : server.overworld().getAllEntities()) if (!(x instanceof ServerPlayer)) out.add(x);
            out.forEach(net.minecraft.world.entity.Entity::discard);
        });
        if (!asked) {
            asked = true;
            waited = 0;
            now().begin();
            place(mc, 0);
        }
        now().frame(0);
        place(mc, 0);
        mc.level.setDayTime(dayTime);
        steady = mc.levelRenderer.hasRenderedAllChunks() ? steady + 1 : 0;         // the light comes later than the blocks
        boolean ready = waited > 400 && steady > 200;
        if (ready || waited > 3000) roll(mc);
    }

    private static void open(Minecraft mc) {
        opened = true;
        mc.getWindow().setWindowed(W, H);
        mc.createWorldOpenFlows().createFreshLevel("film", new LevelSettings("film", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(SEED, true, false), WorldPresets::createNormalWorldDimensions);
    }

    private static void prepare(Minecraft mc) {
        mc.options.hideGui = true;
        mc.options.gamma().set(0.7);
        mc.options.bobView().set(false);
        try {
            for (Field f : Minecraft.class.getDeclaredFields()) if (f.getType() == Timer.class) {
                f.setAccessible(true);
                f.set(mc, new FilmTimer((Timer) f.get(mc)));
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel l = server.overworld();
            GameRules r = l.getGameRules();
            r.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            r.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            r.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            r.getRule(GameRules.RULE_RANDOMTICKING).set(0, server);
            l.setWeatherParameters(1000000, 0, false, false);
            player(l).setGameMode(GameType.SPECTATOR);
        });
    }

    static ServerPlayer player(ServerLevel l) {
        return l.getServer().getPlayerList().getPlayers().get(0);
    }

    // ------------------------------------------------------------------ takes

    private static void next(Minecraft mc) {
        FilmActors.clear();
        if (++index >= scenes.size()) {
            FadedWorld.LOGGER.info("The film is finished");
            mc.stop();
            return;
        }
        built = asked = false;
        Scene s = now();
        FadedWorld.LOGGER.info("Scene {}", s.name);
        dayTime = 6000;
        ClientState.hasCore = false;
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                ServerLevel l = server.overworld();
                List<net.minecraft.world.entity.Entity> out = new java.util.ArrayList<>();
                player(l).setGameMode(GameType.SPECTATOR);
                s.at.ensure(l);
                s.build(l);
                for (var x : l.getAllEntities()) if (!(x instanceof ServerPlayer)) out.add(x);
                out.forEach(net.minecraft.world.entity.Entity::discard);
                Vec3 c = s.at.at(s.camera[0][1], s.camera[0][2], s.camera[0][3]);
                player(l).connection.teleport(c.x, c.y, c.z, 0, 0);
            } catch (RuntimeException ex) {
                FadedWorld.LOGGER.error("fadedworld film: scene {} is not built", s.name, ex);
            }
            built = true;
        });
    }

    /** What the Wall may do by itself is for the player to see, not for the film. */
    private static void quietWall() {
        try {
            for (String n : new String[]{"rest", "left"}) {
                Field f = com.snowikss.fadedworld.client.fx.WallLife.class.getDeclaredField(n);
                f.setAccessible(true);
                f.setInt(null, n.equals("rest") ? 1000000 : 0);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** How used the eyes are to the dark beyond the Wall, 0 to 1; the game would let them see more and more. */
    static void sight(float k) {
        try {
            for (String n : new String[]{"sight", "sightO"}) {
                Field f = com.snowikss.fadedworld.client.fx.DeepDark.class.getDeclaredField(n);
                f.setAccessible(true);
                f.setFloat(null, k);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void roll(Minecraft mc) {
        Scene s = now();
        // Start clean: whatever the actors did while the land was loading is forgotten.
        FilmActors.clear();
        quietWall();
        s.begin();
        frame = ticks = 0;
        gameTime = 24000L * 40 + index * 4000L;
        mc.level.setGameTime(gameTime);
        mc.particleEngine.setLevel(mc.level);
        long hour = dayTime % 24000;
        mc.options.gamma().set(hour > 12500 && hour < 23000 ? 1.0 : 0.5);
        first = true;
        SERVER.drainPermits();
        rolling = true;
        FadedWorld.LOGGER.info("Rolling {} after {} ticks", s.name, waited);
        try {
            File dir = new File(mc.gameDirectory, "film");
            dir.mkdirs();
            int w = mc.getMainRenderTarget().width, h = mc.getMainRenderTarget().height;
            ffmpeg = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", "" + FPS, "-i", "-",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "10", "-pix_fmt", "yuv420p", new File(dir, s.name + ".mp4").getPath())
                    .redirectErrorStream(true).redirectOutput(new File(dir, s.name + ".log")).start();
            pipe = ffmpeg.getOutputStream();
            row = new byte[w * h * 4];
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static Runnable shown = () -> { };

    /** What the scene says about the Core; the server's own word can come in the middle of a frame. */
    private static void remember() {
        boolean has = ClientState.hasCore, igniting = ClientState.igniting;
        var core = ClientState.core;
        int stage = ClientState.stage;
        float radius = ClientState.radius, drawn = ClientState.shownRadius, safe = ClientState.safe;
        var label = ClientState.label;
        shown = () -> {
            ClientState.hasCore = has;
            ClientState.igniting = igniting;
            ClientState.core = core;
            ClientState.stage = stage;
            ClientState.radius = radius;
            ClientState.shownRadius = drawn;
            ClientState.safe = safe;
            ClientState.label = label;
        };
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void level(RenderLevelStageEvent e) {
        if (ON && rolling) shown.run();
    }

    @SubscribeEvent
    public static void draw(TickEvent.RenderTickEvent e) {
        if (!ON || !rolling) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Scene s = now();
        double t = frame / (double) FPS;
        if (e.phase == TickEvent.Phase.START) {
            if (mc.screen != null) mc.setScreen(null);
            s.frame(t);
            remember();
            mc.level.setDayTime(dayTime);
            place(mc, t);
            return;
        }
        if (first) return;              // the clock has not started yet
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            ByteBuffer.wrap(row).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(image.getPixelsRGBA());
            pipe.write(row);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        if (++frame < s.length * FPS) return;
        rolling = false;
        SERVER.release(4);
        try {
            pipe.close();
            ffmpeg.waitFor();
        } catch (IOException | InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
        waited = 0;
        next(mc);
    }

    // ------------------------------------------------------------------ camera

    private static double[] key(double[][] k, double t) {
        int i = 0;
        while (i < k.length - 2 && t > k[i + 1][0]) i++;
        if (k.length == 1) return k[0];
        double[] a = k[Math.max(0, i - 1)], b = k[i], c = k[i + 1], d = k[Math.min(k.length - 1, i + 2)], out = new double[8];
        double u = Mth.clamp((t - b[0]) / (c[0] - b[0]), 0, 1);
        // One move eases in and out a little; several pass through their points without a stop.
        if (k.length == 2) u = u * 0.55 + u * u * (3 - 2 * u) * 0.45;
        for (int n = 1; n < 8; n++) {
            double m0 = (c[n] - a[n]) / 2, m1 = (d[n] - b[n]) / 2;
            if (k.length == 2) out[n] = b[n] + (c[n] - b[n]) * u;
            else out[n] = (2 * u * u * u - 3 * u * u + 1) * b[n] + (u * u * u - 2 * u * u + u) * m0 + (-2 * u * u * u + 3 * u * u) * c[n] + (u * u * u - u * u) * m1;
        }
        return out;
    }

    private static void place(Minecraft mc, double t) {
        Scene s = now();
        double[] k = key(s.camera, t);
        Vec3 p = s.at.at(k[1], k[2], k[3]), to = s.at.at(k[4], k[5], k[6]).subtract(p);
        // a living hand, barely
        double sway = 0.22;
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG - 90 + sway * Math.sin(t * 1.3 + 1) + sway * 0.5 * Math.sin(t * 2.9));
        float pitch = (float) (-Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * Mth.RAD_TO_DEG + sway * Math.sin(t * 1.7) * 0.8);
        camFov = k[7];
        camRoll = 0.25 * Math.sin(t * 0.9);
        if (s.steps > 0) {
            double a = t * s.steps * Math.PI;
            p = p.add(0, s.jolt * (Math.abs(Math.sin(a)) - 0.5), 0);
            yaw += (float) (s.jolt * 14 * Math.sin(a));
            pitch += (float) (s.jolt * 10 * Math.cos(2 * a));
            camRoll += s.jolt * 12 * Math.sin(a + 0.6);
        }
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.moveTo(p.x, p.y - mc.player.getEyeHeight(), p.z, yaw, pitch);
        mc.player.setYHeadRot(yaw);
        mc.player.yHeadRotO = yaw;
        if (rolling) s.carried(p, yaw, pitch, t);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (ON && index >= 0) e.setFOV(camFov);
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (ON && index >= 0) e.setRoll(e.getRoll() + (float) camRoll);
    }

    private Film() {}
}
