package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.AmbiencePacket;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Server side of sound and effects: tells each client what is going on, and plays things everyone should notice. */
public final class Ambience {

    public static void everySecond(MinecraftServer server, WorldState state) {
        int left = state.phase == Phase.IGNITING ? Math.max(0, (state.ignitionTotalTicks - state.ignitionTicks) / 20) : 0;
        int stage = DarknessGrowth.stage(state);
        ServerLevel level = server.overworld();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int event = p.level() == level ? eventFor(p) : AmbiencePacket.NONE;
            int tension = (int) Math.min(100, 100 * FearDirector.tension(p.getUUID()) / Math.max(1, Config.TENSION_THRESHOLD.get()));
            Net.to(p, new AmbiencePacket(state.phase.ordinal(), event, left, tension, stage));
        }
        BlockPos heart = NightEvents.rootHeart();
        if (heart != null && server.getTickCount() / 20 % 2 == 0) {
            level.playSound(null, heart, ModSounds.ROOT_HEART.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
        }
    }

    private static int eventFor(ServerPlayer p) {
        if (Citadels.siegeNear(p) || Holds.holding(p)) return AmbiencePacket.CITADEL;
        return switch (NightEvents.active) {
            case ROOT -> AmbiencePacket.ROOT;
            case SIEGE -> AmbiencePacket.SIEGE;
            case SPLIT -> AmbiencePacket.SPLIT;
            case COUNTER -> AmbiencePacket.COUNTER;
            default -> AmbiencePacket.NONE;
        };
    }

    /** Plays a sound for every player at full volume, wherever they are. */
    public static void all(MinecraftServer server, SoundEvent sound, SoundSource source, float volume, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.playNotifySound(sound, source, volume, pitch);
    }

    /** Sends an effect to everyone in the level within `range` blocks (0 = everyone). */
    public static void fx(ServerLevel level, FxPacket.Kind kind, BlockPos pos, float strength, double range) {
        FxPacket msg = new FxPacket(kind, pos, strength);
        for (ServerPlayer p : level.players()) {
            if (range <= 0 || p.distanceToSqr(Vec3.atCenterOf(pos)) < range * range) Net.to(p, msg);
        }
    }

    private Ambience() {}
}
