package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: a line of act 1 that flies in on a card instead of standing in the chat. */
public record NotePacket(String text, int colour) {
    public static void encode(NotePacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.text, 512);
        buf.writeInt(p.colour);
    }

    public static NotePacket decode(FriendlyByteBuf buf) {
        return new NotePacket(buf.readUtf(512), buf.readInt());
    }

    public static void handle(NotePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.act1.Notes.onPacket(p));
    }
}
