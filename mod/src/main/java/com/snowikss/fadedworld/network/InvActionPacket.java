package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.InvTools;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: buttons of our container screens (sort, take all, quick stack) and relic sockets. */
public record InvActionPacket(String action, int containerId, int arg) {
    public static void encode(InvActionPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.action, 16);
        buf.writeVarInt(p.containerId);
        buf.writeVarInt(p.arg);
    }

    public static InvActionPacket decode(FriendlyByteBuf buf) {
        return new InvActionPacket(buf.readUtf(16), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(InvActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp != null) InvTools.handle(sp, p.action, p.containerId, p.arg);
    }
}
