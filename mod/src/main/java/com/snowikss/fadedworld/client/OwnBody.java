package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.fx.Cinema;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Proxy;

/**
 * The mod "First-person Model" shows players their own body and second hand. It is optional, so it is spoken to by name only.
 * It has to step aside where our mod already draws the player in its own way: in a scene, when fallen, and during a gesture.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class OwnBody {
    private static boolean asked;
    private static java.lang.reflect.Method enabled;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        straighten();
        if (asked) return;
        asked = true;
        if (!ModList.get().isLoaded("firstperson")) return;
        try {
            Class<?> handler = Class.forName("dev.tr7zw.firstperson.api.ActivationHandler");
            Object ours = Proxy.newProxyInstance(handler.getClassLoader(), new Class<?>[]{handler}, (self, method, args) -> switch (method.getName()) {
                case "preventFirstperson" -> hidden();
                case "equals" -> self == args[0];
                case "hashCode" -> System.identityHashCode(self);
                default -> "fadedworld own body";
            });
            Class<?> api = Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI");
            api.getMethod("registerPlayerHandler", Object.class).invoke(null, ours);
            enabled = api.getMethod("isEnabled");
            FadedWorld.LOGGER.info("Own body: joined First-person Model");
        } catch (ReflectiveOperationException | RuntimeException ex) {
            FadedWorld.LOGGER.warn("Own body: First-person Model does not listen: {}", ex.toString());
        }
    }

    /**
     * The game lets the head turn far from a body that stands still; looking down, one's own shoulder then fills the side of the screen.
     * Here the body follows the look more closely. Only this player's own picture of themselves changes.
     */
    private static void straighten() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.getXRot() < 15 || p.isPassenger() || p.isSleeping() || mc.options.getCameraType() != CameraType.FIRST_PERSON || !on()) return;
        float apart = Mth.wrapDegrees(p.getYRot() - p.yBodyRot);
        if (Math.abs(apart) > 12) p.yBodyRot = p.getYRot() - Math.signum(apart) * 12;
    }

    /** Looking down or swimming, that mod puts the hands of the game away and shows those of the body; ours have to go with them. */
    static boolean hidesHands(LocalPlayer p, float pitch) {
        return (pitch > 35 || p.isSwimming()) && on();
    }

    /** That mod is here and not switched off by its key (F6). */
    static boolean on() {
        if (enabled == null) return false;
        try {
            return (boolean) enabled.invoke(null);
        } catch (ReflectiveOperationException ex) {
            enabled = null;
            return false;
        }
    }

    private static boolean hidden() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null || p.isSpectator() || Cinema.playing() || FallenFx.isFallen(p.getUUID()) || Gestures.busy(p.getId());
    }

    private OwnBody() {}
}
