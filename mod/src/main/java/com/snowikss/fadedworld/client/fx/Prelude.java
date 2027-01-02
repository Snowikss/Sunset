package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.BooleanSupplier;

/**
 * Before the first touch the world is only the nine blocks around the Core: a black fog a few blocks out hides
 * everything else. When the circle opens, the fog lifts together with the Wall.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Prelude {
    /** Fog distance while only the nine blocks exist. */
    private static final float NEAR_FOG = 3.5F;

    /** While this says true (a camera flight far from the player), the fog is not drawn. Set by the scene system. */
    public static BooleanSupplier hideWhile = () -> false;

    private static boolean active;

    private Prelude() {
    }

    /** 1 = only the nine blocks, 0 = circle fully open. */
    private static float closed() {
        if (!active || !ClientState.hasCore) return 0;
        // The nine blocks are a matter of act 0: whoever goes to act 1 from a fresh world is not blind there.
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return 0;
        return Mth.clamp((14F - (ClientState.shownRadius - 2F)) / 14F, 0F, 1F);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (!ClientState.hasCore) {
            active = false;
        } else if (ClientState.radius < 3F) {
            active = true;
        } else if (active && ClientState.shownRadius > ClientState.radius - 0.3F && ClientState.radius > 8F) {
            active = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void fog(ViewportEvent.RenderFog e) {
        float k = closed();
        if (k <= 0 || hideWhile.getAsBoolean()) return;
        float far = Mth.lerp(k * k, e.getFarPlaneDistance(), NEAR_FOG);
        if (far >= e.getFarPlaneDistance()) return;
        e.setFarPlaneDistance(far);
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far * 0.15F));
        e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogColor(ViewportEvent.ComputeFogColor e) {
        float k = closed();
        if (k <= 0 || hideWhile.getAsBoolean()) return;
        float keep = 1F - k;
        e.setRed(e.getRed() * keep);
        e.setGreen(e.getGreen() * keep);
        e.setBlue(e.getBlue() * keep + 0.015F * k);
    }
}
