package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * "Fear director": every player has a hidden Tension value. It grows near the edge of the light, alone and at night,
 * and when full an encounter happens, followed by a calm period. Shadows never appear inside the light by themselves.
 */
public final class FearDirector {
    private static final Random RANDOM = new Random();
    private static final Map<UUID, Double> TENSION = new HashMap<>();
    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

    public static void everySecond(MinecraftServer server, WorldState state) {
        double fear = Config.FEAR_LEVEL.get();
        if (fear <= 0 || state.corePos == null) return;
        ServerLevel level = server.overworld();
        boolean night = level.isNight();
        int darkStage = DarknessGrowth.stage(state);
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            UUID id = p.getUUID();
            PlayerRecord rec = state.player(id);
            if (CoreManager.nearCore(p, state, 6)) {
                rec.concern = Math.max(0, rec.concern - 0.5);
            }
            int cd = COOLDOWN.getOrDefault(id, 0);
            if (cd > 0) {
                COOLDOWN.put(id, cd - 1);
                continue;
            }
            if (Horde.busy(state, p)) continue;
            double edge = state.radius - Border.distToCenter(state, p.position());
            double t = TENSION.getOrDefault(id, 0.0);
            if (edge < 10) {
                double gain = 1.0;
                if (night) gain *= 2.0;
                if (alone(p, level)) gain *= 1.5;
                else gain *= 0.6; // the thread of light between partners
                gain *= 1.0 + rec.concern / 100.0;
                gain *= 1.0 + 0.15 * darkStage;
                if (LightItems.holdingDarkLantern(p)) gain *= 0.5;
                if (LightItems.holdingDarkBlade(p)) gain *= 1.4;
                if (edge < 0) gain *= 2.0; // outside the wall on an expedition
                if (DarknessMind.knows(state, "fall")) gain *= 1.2;
                gain *= Math.max(0.2, 1.0 - Rays.stat(state.players.get(id), "tension") / 100.0);
                t += gain * fear;
            } else {
                t = Math.max(0, t - 0.3);
            }
            if (t >= Config.TENSION_THRESHOLD.get()) {
                encounter(server, state, p, night);
                t = 0;
                int base = Config.FEAR_COOLDOWN_SECONDS.get();
                COOLDOWN.put(id, (int) (base * (0.75 + RANDOM.nextDouble() * 0.5) / Math.max(0.2, fear)));
            }
            TENSION.put(id, t);
        }
    }

    private static boolean alone(ServerPlayer p, ServerLevel level) {
        for (ServerPlayer o : level.players()) {
            if (o != p && !o.isSpectator() && o.distanceToSqr(p) < 24 * 24) return false;
        }
        return true;
    }

    private static void encounter(MinecraftServer server, WorldState state, ServerPlayer p, boolean night) {
        ServerLevel level = server.overworld();
        level.playSound(null, p.blockPosition(), ModSounds.WHISPER.get(), SoundSource.HOSTILE, 0.5F, 0.5F + RANDOM.nextFloat() * 0.3F);
        if (night && RANDOM.nextDouble() < 0.4) {
            meet(level, state, p, Horde.one(state), 1.2);
        } else {
            EntityType<? extends DarkMonster> type = RANDOM.nextInt(3) == 0 ? ModEntities.FOLDED.get() : ModEntities.WHISPERER.get();
            meet(level, state, p, type, 0.6);
        }
        if (RANDOM.nextDouble() < 0.35) {
            Voices.say(server, Lines.INSTANCE.pick("whisper.edge"), List.of(p), Map.of("name", p.getGameProfile().getName()));
        }
    }

    /** At the edge of the light it steps out of the Wall; to those who are far beyond it, it comes from the dark around them. */
    private static void meet(ServerLevel level, WorldState state, ServerPlayer p, EntityType<? extends DarkMonster> type, double spread) {
        if (Border.distToCenter(state, p.position()) > state.radius + 8) Horde.stalk(level, state, p, type);
        else wary(spawnNear(level, state, p, type, 3, spread));
    }

    /** An ordinary meeting stays out of the safe zone. */
    private static void wary(DarkMonster m) {
        if (m != null) m.setWary(true);
    }

    public static void ignitionWave(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        int stage = DarknessGrowth.stage(state);
        // Never more than 5 living shadows per player in a wave (3 when alone), counting those still around.
        int keepers = Crowd.online(server), cap = Crowd.mobs(keepers, 3, 5, 5, 5);
        boolean heavy = keepers > 1 && state.stage >= 1 && RANDOM.nextInt(3) == 0;       // one for all of them
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            int room = cap - Horde.around(level, p, 48);
            int n = Math.min(room, 1 + (state.stage >= 1 ? 1 : 0) + (stage >= 2 && RANDOM.nextBoolean() ? 1 : 0) + (DarknessMind.knows(state, "pair") && RANDOM.nextBoolean() ? 1 : 0));
            int i = 0;
            for (EntityType<? extends DarkMonster> type : Horde.band(state, n, heavy)) {
                heavy = false;
                DarkMonster m = spawnNear(level, state, p, type, 4 + RANDOM.nextInt(6), 1.0);
                if (m != null && i++ % 2 == 1) m.march(state.corePos);       // every second one comes for the Core, not for the Keepers
            }
            if (room - Math.max(0, n) > 0 && RANDOM.nextBoolean()) spawnNear(level, state, p, ModEntities.WHISPERER.get(), 3, 1.2);
        }
        if (RANDOM.nextDouble() < 0.5) CoreManager.sayAll(server, "ignite.wave", Map.of());
    }

    /** Spawns a mob behind the Wall, roughly on the side of the player (angle spread in radians); it steps out of the Wall. */
    public static <T extends DarkMonster> T spawnNear(ServerLevel level, WorldState state, ServerPlayer p, EntityType<T> type, int beyond, double spread) {
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double base = Math.atan2(p.getZ() - cz, p.getX() - cx);
        for (int attempt = 0; attempt < 8; attempt++) {
            double a = base + (RANDOM.nextDouble() * 2 - 1) * spread;
            double dist = state.radius + Math.max(Shades.BEHIND, beyond) + RANDOM.nextDouble() * 2;
            int x = (int) Math.floor(cx + Math.cos(a) * dist);
            int z = (int) Math.floor(cz + Math.sin(a) * dist);
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getBlockState(pos.below()).isSolid() && !level.getFluidState(pos.below()).isEmpty()) continue;
            T mob = type.create(level);
            if (mob == null) return null;
            mob.moveTo(x + 0.5, y, z + 0.5, (float) Math.toDegrees(a + Math.PI) - 90F, 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
            mob.applyDarknessStage(DarknessGrowth.stage(state));
            level.addFreshEntity(mob);
            Shades.fromWall(level, state, mob);
            return mob;
        }
        return null;
    }

    /** All the fear at once, and a short rest from it. */
    public static void quiet(UUID id) {
        TENSION.put(id, 0.0);
        COOLDOWN.merge(id, 60, Math::max);
    }

    /** Near a Hearth: fear goes away. */
    public static void calm(UUID id) {
        TENSION.put(id, Math.max(0, TENSION.getOrDefault(id, 0.0) - 10));
    }

    public static double tension(UUID id) {
        return TENSION.getOrDefault(id, 0.0);
    }

    public static void setTension(UUID id, double v) {
        TENSION.put(id, v);
        COOLDOWN.remove(id);
    }

    public static void forget(UUID id) {
        TENSION.remove(id);
        COOLDOWN.remove(id);
    }

    private FearDirector() {}
}
