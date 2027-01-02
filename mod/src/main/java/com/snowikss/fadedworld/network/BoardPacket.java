package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the notes on the board of the neighbours, each "day|words", the newest first, and how many there have been in all. */
public record BoardPacket(List<String> notes, int total) {
    public static void encode(BoardPacket p, FriendlyByteBuf buf) {
        buf.writeCollection(p.notes, FriendlyByteBuf::writeUtf);
        buf.writeVarInt(p.total);
    }

    public static BoardPacket decode(FriendlyByteBuf buf) {
        return new BoardPacket(buf.readList(FriendlyByteBuf::readUtf), buf.readVarInt());
    }

    public static void handle(BoardPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.BoardScreen.open(p));
    }
}
