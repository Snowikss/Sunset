package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Places where the Wall moves before somebody comes out of it: it swells inward, slowly and unevenly. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class WallStir {
    private static final class Place {
        final BlockPos at;
        final int life;
        int age;

        Place(BlockPos at, int life) {
            this.at = at;
            this.life = life;
        }

        float strength() {
            float k = Mth.clamp(Math.min(age / 25F, (life - age) / 35F), 0, 1);
            return k * k * (3 - 2 * k);
        }
    }

    private static final List<Place> PLACES = new ArrayList<>();

    static void add(BlockPos at, float seconds) {
        if (PLACES.size() < 12) PLACES.add(new Place(at, (int) (seconds * 20)));
    }

    /** How many blocks the Wall bends inward at this angle from the Core. */
    public static double at(double angle, float time) {
        if (PLACES.isEmpty()) return 0;
        double sum = 0;
        for (Place p : PLACES) {
            double a = Math.atan2(p.at.getZ() + 0.5 - ClientState.core.getZ() - 0.5, p.at.getX() + 0.5 - ClientState.core.getX() - 0.5);
            double off = Math.abs(Math.IEEEremainder(angle - a, Math.PI * 2)) * ClientState.shownRadius / 5.5;
            if (off < 1) sum += p.strength() * (1 - off * off) * (1 - off * off) * (1.7 + 0.5 * Math.sin(time * 0.35 + p.at.getX()));
        }
        return Math.min(2.4, sum);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || PLACES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !ClientState.hasCore) {
            PLACES.clear();
            return;
        }
        if (mc.isPaused()) return;
        PLACES.removeIf(p -> ++p.age > p.life);
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        var r = mc.level.random;
        for (Place p : PLACES) {
            if (r.nextFloat() > p.strength()) continue;
            double a = Math.atan2(p.at.getZ() + 0.5 - cz, p.at.getX() + 0.5 - cx) + (r.nextDouble() - 0.5) * 5 / ClientState.shownRadius;
            double d = ClientState.shownRadius - r.nextDouble() * 1.5;
            mc.level.addParticle(ModParticles.DARK_WISP.get(), cx + Math.cos(a) * d, p.at.getY() + r.nextDouble() * 3.2, cz + Math.sin(a) * d,
                    -Math.cos(a) * 0.03, 0.005, -Math.sin(a) * 0.03);
        }
    }

    private WallStir() {}
}
