package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Fades the screen to a black level (0..1) over some ticks. */
public record FadePacket(float target, int ticks) {
    public static void encode(FadePacket p, FriendlyByteBuf buf) {
        buf.writeFloat(p.target);
        buf.writeVarInt(p.ticks);
    }

    public static FadePacket decode(FriendlyByteBuf buf) {
        return new FadePacket(buf.readFloat(), buf.readVarInt());
    }

    public static void handle(FadePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.ClientState.onFade(p));
    }
}
