package com.snowikss.fadedworld.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server -> client: show this scene around the block for so many ticks; no ticks = give the camera back now.
 * Client -> server: the player has skipped the scene.
 */
public record CinemaPacket(String scene, BlockPos center, int ticks) {
    public static void encode(CinemaPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.scene, 32);
        buf.writeBlockPos(p.center);
        buf.writeVarInt(p.ticks);
    }

    public static CinemaPacket decode(FriendlyByteBuf buf) {
        return new CinemaPacket(buf.readUtf(32), buf.readBlockPos(), buf.readVarInt());
    }

    public static void handle(CinemaPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.fx.Cinema.onPacket(p));
    }

    /** The same message the other way. */
    public record Skip(String scene) {
        public static void encode(Skip p, FriendlyByteBuf buf) {
            buf.writeUtf(p.scene, 32);
        }

        public static Skip decode(FriendlyByteBuf buf) {
            return new Skip(buf.readUtf(32));
        }

        public static void handle(Skip p, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getSender() != null) com.snowikss.fadedworld.game.Cinema.skipped(ctx.get().getSender(), p.scene);
        }
    }
}
