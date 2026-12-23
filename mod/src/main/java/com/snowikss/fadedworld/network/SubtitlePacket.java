package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** One spoken line: which voice, the subtitle text, how long it stays, and the recording to play (empty if there is none). */
public record SubtitlePacket(String voice, String text, int ticks, String recording) {
    public static void encode(SubtitlePacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.voice, 32);
        buf.writeUtf(p.text, 2048);
        buf.writeVarInt(p.ticks);
        buf.writeUtf(p.recording, 32);
    }

    public static SubtitlePacket decode(FriendlyByteBuf buf) {
        return new SubtitlePacket(buf.readUtf(32), buf.readUtf(2048), buf.readVarInt(), buf.readUtf(32));
    }

    public static void handle(SubtitlePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.ClientState.onSubtitle(p));
    }
}
