package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.Trades;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: exchange one of the Core's offers up to this many times. */
public record TradeActionPacket(String offer, int times) {
    public static void encode(TradeActionPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.offer, 256);
        buf.writeVarInt(p.times);
    }

    public static TradeActionPacket decode(FriendlyByteBuf buf) {
        return new TradeActionPacket(buf.readUtf(256), buf.readVarInt());
    }

    public static void handle(TradeActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp != null) Trades.request(sp, p.offer, p.times);
    }
}
