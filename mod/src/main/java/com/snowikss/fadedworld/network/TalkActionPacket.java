package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: an answer in a conversation of act 1, see TalkPacket for the kinds. */
public record TalkActionPacket(long id, long revision, int kind, String reply) {
    public static void encode(TalkActionPacket p, FriendlyByteBuf buf) {
        buf.writeLong(p.id);
        buf.writeLong(p.revision);
        buf.writeByte(p.kind);
        buf.writeUtf(p.reply, 64);
    }

    public static TalkActionPacket decode(FriendlyByteBuf buf) {
        return new TalkActionPacket(buf.readLong(), buf.readLong(), buf.readByte(), buf.readUtf(64));
    }

    public static void handle(TalkActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp != null) com.snowikss.fadedworld.act1.Talk.answer(sp, p.id, p.revision, p.kind, p.reply);
    }
}
