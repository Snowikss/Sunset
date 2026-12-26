package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.network.CinemaPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Darkness has carried the player back: they come to themselves on the ground at the Wall, through their own eyes and only for themselves.
 * The first time they lie facing the Wall, get up and turn to the light; later it is a short blink. Started by game/Cinema.wake,
 * which also keeps the player from harm meanwhile. The hands, the keys and the HUD are held back by {@link Cinema}.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Waking {
    /** Scenes that begin so; what follows says why the way ended. */
    static final String SCENE = "waking";

    /**
     * @param t part of the scene, 0..1
     * @param lids how far the eyes are open
     * @param low 1 = the head is on the ground, 0 = standing
     * @param roll tilt of the head, degrees
     * @param pitch degrees, down is positive
     * @param away 1 = looking at the Wall, 0 = at the Core
     */
    private record Key(float t, float lids, float low, float roll, float pitch, float away) {}

    // tools/preview/waking.py draws a sketch from the same rows
    private static final Key[] FULL = {
            new Key(0, 0, 1, 58, -14, 1),
            new Key(0.14F, 0, 1, 58, -14, 1),
            new Key(0.23F, 0.30F, 1, 57, -13, 1),
            new Key(0.29F, 0.04F, 1, 56, -12, 1),
            new Key(0.40F, 0.62F, 1, 52, -10, 1),
            new Key(0.44F, 0.35F, 0.98F, 50, -8, 1),
            new Key(0.54F, 1, 0.92F, 40, -4, 1),
            new Key(0.66F, 1, 0.50F, 12, 14, 0.92F),
            new Key(0.72F, 1, 0.46F, 8, 16, 0.80F),
            new Key(0.88F, 1, 0.04F, -2, 3, 0.10F),
            new Key(1, 1, 0, 0, 0, 0)};
    private static final Key[] SHORT = {
            new Key(0, 0, 0.8F, 24, 18, 0),
            new Key(0.18F, 0, 0.8F, 24, 18, 0),
            new Key(0.42F, 0.8F, 0.7F, 18, 14, 0),
            new Key(0.50F, 0.6F, 0.6F, 14, 12, 0),
            new Key(0.68F, 1, 0.25F, 4, 5, 0),
            new Key(1, 1, 0, 0, 0, 0)};

    /** From the eyes of one who stands to the ground, less a hand's breadth. */
    private static final float DOWN = 1.25F;
    private static java.lang.reflect.Method move;

    static {
        // Found by its shape, as in Cinema: the names differ between the development game and the real one.
        for (var m : Camera.class.getDeclaredMethods()) {
            if (m.getReturnType() == void.class && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class) move = m;
        }
        if (move != null) move.setAccessible(true);
    }

    private static Key[] keys;
    private static String scene = "";
    private static BlockPos core = BlockPos.ZERO;
    private static Level level;
    private static int age, total, held;
    private static boolean released;
    private static float home;
    private static CameraType view = CameraType.FIRST_PERSON;

    static boolean on() {
        return keys != null;
    }

    /** The bars and the hearts come back a moment before the end. */
    static boolean hidesHud() {
        return on() && age < total - 10;
    }

    static void start(String name, BlockPos at, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
        keys = ticks >= 100 ? FULL : SHORT;
        scene = name;
        core = at;
        level = mc.level;
        total = ticks;
        age = held = 0;
        released = !mc.options.keyJump.isDown();
        view = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        face(mc.player);
        sound(ModSounds.WALL_PULSE.get(), 0.5F, 0.5F);
    }

    static void stop() {
        if (keys == null) return;
        keys = null;
        level = null;
        Minecraft.getInstance().options.setCameraType(view);
    }

    /** The body already stands towards the Core, so nothing jumps when the scene lets go of the head. */
    private static void face(LocalPlayer p) {
        home = (float) Math.toDegrees(Mth.atan2(core.getZ() + 0.5 - p.getZ(), core.getX() + 0.5 - p.getX())) - 90;
        p.setYRot(home);
        p.setXRot(0);
        p.yRotO = home;
        p.xRotO = 0;
    }

    private static void sound(net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || keys == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level != level || !p.isAlive() || mc.getCameraEntity() != p) {
            stop();
            return;
        }
        if (mc.isPaused()) return;
        if (++age >= total) {
            stop();
            return;
        }
        face(p);
        float t = age / (float) total;
        if (t < 0.6F && age % 22 == 6) sound(ModSounds.PLAYER_HEARTBEAT.get(), 0.8F * (1 - t), 0.85F);
        boolean down = mc.screen == null && mc.options.keyJump.isDown();
        if (!down) released = true;
        held = down && released ? held + 1 : 0;
        if (held >= Cinema.SKIP) {
            Net.CHANNEL.sendToServer(new CinemaPacket.Skip(scene));
            stop();
        }
    }

    private static float at(float pt, java.util.function.ToDoubleFunction<Key> of) {
        float t = Mth.clamp((age + pt) / total, 0, 1);
        int i = 0;
        while (i < keys.length - 2 && t > keys[i + 1].t) i++;
        float u = Mth.clamp((t - keys[i].t) / (keys[i + 1].t - keys[i].t), 0, 1);
        return (float) Mth.lerp(u * u * (3 - 2 * u), of.applyAsDouble(keys[i]), of.applyAsDouble(keys[i + 1]));
    }

    /** Before the trembling and everything else that is added to the camera. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (keys == null || p == null || e.getCamera().getEntity() != p) return;
        float pt = (float) e.getPartialTick();
        e.setYaw(home + 180 * at(pt, k -> k.away));
        e.setPitch(at(pt, k -> k.pitch));
        e.setRoll(at(pt, k -> k.roll));
        float low = at(pt, k -> k.low);
        if (move == null || low < 0.001F) return;
        try {
            move.invoke(e.getCamera(), e.getCamera().getPosition().subtract(0, DOWN * low, 0));
        } catch (ReflectiveOperationException ex) {
            FadedWorld.LOGGER.warn("The head cannot be laid down", ex);
            move = null;
        }
    }

    /** The eyelids, then the words over them. */
    static void draw(GuiGraphics g, float pt, int w, int h) {
        if (keys == null) return;
        float open = at(pt, k -> k.lids);
        if (open < 0.999F) lids(g, w, h, open);
        Font font = Minecraft.getInstance().font;
        float t = age + pt, in = total * 0.14F;
        float a = Mth.clamp(Math.min((t - in) / 14, (total - 4 - t) / 14), 0, 1);
        int alpha = (int) (a * 255);
        if (alpha > 8) {
            String why = switch (scene) {
                case "waking_breath" -> "Тебе не хватило дыхания.";
                case "waking_lantern" -> "Твой Фонарь Тьмы погас.";
                default -> "За Стену пускает только Фонарь Тьмы (рецепт: J)";
            };
            int y = (int) (h * 0.68F);
            float big = w >= 400 ? 1.5F : 1;
            g.pose().pushPose();
            g.pose().translate(w / 2F, y, 0);
            g.pose().scale(big, big, 1);
            g.drawCenteredString(font, "Тьма вернула тебя на свет", 0, 0, alpha << 24 | 0xF3E3C0);
            g.pose().popPose();
            g.drawCenteredString(font, why, w / 2, y + 18, alpha << 24 | 0xA79CB8);
        }
        if (total >= 100 || held > 0) Cinema.skipHint(g, w, h - 16, age, held);
    }

    /** Two dark lids that bend away from the middle, with a soft edge. */
    private static void lids(GuiGraphics g, int w, int h, float open) {
        if (open < 0.005F) {
            g.fill(0, 0, w, h, 0xFF020103);
            return;
        }
        int soft = Math.max(4, h / 9), strips = 48;
        for (int i = 0; i < strips; i++) {
            int x0 = w * i / strips, x1 = w * (i + 1) / strips;
            float side = (i + 0.5F) / strips * 2 - 1;
            // at the corners the lids meet sooner; fully open they are off the screen
            int gap = Math.round((h / 2F + soft) * open * (1 - side * side * (1 - open) * 0.7F) * (1 + open * 0.05F));
            int up = h / 2 - gap, down = h / 2 + gap;
            if (up > 0) g.fill(x0, 0, x1, up, 0xFF020103);
            if (up + soft > 0) g.fillGradient(x0, up, x1, Math.min(up + soft, h / 2), 0xFF020103, 0x00020103);
            if (down < h) g.fill(x0, down, x1, h, 0xFF020103);
            if (down - soft < h) g.fillGradient(x0, Math.max(down - soft, h / 2), x1, down, 0x00020103, 0xFF020103);
        }
    }

    private Waking() {}
}
