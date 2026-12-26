package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Server -> client: who wears the clothes and the glow of which first path. fresh = forget what was known before. */
public record GarbPacket(boolean fresh, Map<UUID, Integer> looks) {
    public static void encode(GarbPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.fresh);
        buf.writeMap(p.looks, FriendlyByteBuf::writeUUID, FriendlyByteBuf::writeInt);
    }

    public static GarbPacket decode(FriendlyByteBuf buf) {
        return new GarbPacket(buf.readBoolean(), buf.readMap(FriendlyByteBuf::readUUID, FriendlyByteBuf::readInt));
    }

    public static void handle(GarbPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.model.PathGarbRenderer.onPacket(p));
    }
}
