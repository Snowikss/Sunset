package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.function.Supplier;

/** Server -> client on login and after a kill: the whole journal of enemies, and the one that has just been written into it for the first time. */
public record FoesPacket(Map<String, Integer> killed, String fresh) {
    public static void encode(FoesPacket p, FriendlyByteBuf buf) {
        buf.writeMap(p.killed, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeVarInt);
        buf.writeUtf(p.fresh);
    }

    public static FoesPacket decode(FriendlyByteBuf buf) {
        return new FoesPacket(buf.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readVarInt), buf.readUtf());
    }

    public static void handle(FoesPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.FoeBook.onPacket(p));
    }
}
