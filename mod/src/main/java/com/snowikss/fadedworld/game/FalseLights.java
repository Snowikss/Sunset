package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * False lights: at night a warm light flickers out in the Darkness, like a lantern of a friend.
 * It is a lure. The tell: now and then it flickers cold, and it never lights the ground.
 */
public final class FalseLights {
    private static final Random RANDOM = new Random();

    private static final class Lure {
        final Vec3 pos;
        int life = 90;

        Lure(Vec3 pos) {
            this.pos = pos;
        }
    }

    private static final List<Lure> LURES = new ArrayList<>();
    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

    public static void clear() {
        LURES.clear();
        COOLDOWN.clear();
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        if (state.corePos == null || !com.snowikss.fadedworld.Config.FALSE_LIGHTS.get()) return;
        boolean night = NightEvents.isNight(level);
        if (night) {
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || Quiet.calm(state, p) || COOLDOWN.merge(p.getUUID(), -1, Integer::sum) > 0) continue;
                double d = Border.distToCenter(state, p.position());
                if (d < state.radius - 20) continue;
                if (RANDOM.nextInt(180) != 0) continue;
                // Somewhere out in the Darkness, roughly where the player looks.
                Vec3 out = p.position().subtract(Vec3.atCenterOf(state.corePos)).multiply(1, 0, 1).normalize();
                double a = Math.atan2(out.z, out.x) + (RANDOM.nextDouble() - 0.5) * 1.2;
                double dist = Math.max(state.radius + 10, d + 16 + RANDOM.nextInt(12));
                double x = state.corePos.getX() + 0.5 + Math.cos(a) * dist, z = state.corePos.getZ() + 0.5 + Math.sin(a) * dist;
                if (!level.hasChunkAt(BlockPos.containing(x, 64, z))) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
                LURES.add(new Lure(new Vec3(x, y + 1.2, z)));
                COOLDOWN.put(p.getUUID(), 600 + RANDOM.nextInt(600));
            }
        }
        for (var it = LURES.iterator(); it.hasNext(); ) {
            Lure l = it.next();
            if (--l.life <= 0 || !night) {
                it.remove();
                continue;
            }
            boolean cold = RANDOM.nextInt(6) == 0;
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(l.pos) > 96 * 96) continue;
                level.sendParticles(p, cold ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, true, l.pos.x, l.pos.y, l.pos.z, 4, 0.08, 0.12, 0.08, 0.005);
                level.sendParticles(p, ParticleTypes.END_ROD, true, l.pos.x, l.pos.y + 0.1, l.pos.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
            ServerPlayer near = null;
            for (ServerPlayer p : level.players()) if (p.distanceToSqr(l.pos) < 5 * 5) near = p;
            if (near != null) {
                level.playSound(null, BlockPos.containing(l.pos), ModSounds.WHISPER.get(), SoundSource.HOSTILE, 1.0F, 0.7F);
                level.sendParticles(ModParticles.DARK_WISP.get(), l.pos.x, l.pos.y, l.pos.z, 20, 0.2, 0.3, 0.2, 0.02);
                Vec3 behind = near.position().subtract(near.getLookAngle().multiply(1, 0, 1).normalize().scale(3));
                NightEvents.spawnAtPos(level, state, ModEntities.WHISPERER.get(), (int) Math.floor(behind.x), (int) Math.floor(behind.z));
                it.remove();
            }
        }
    }

    private FalseLights() {}
}
