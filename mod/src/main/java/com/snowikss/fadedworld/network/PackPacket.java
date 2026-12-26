package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Server -> client: who has a pack on the back, with the number of cells taken, or -1. fresh = forget what was known before. */
public record PackPacket(boolean fresh, Map<UUID, Integer> worn) {
    public static void encode(PackPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.fresh);
        buf.writeMap(p.worn, FriendlyByteBuf::writeUUID, FriendlyByteBuf::writeInt);
    }

    public static PackPacket decode(FriendlyByteBuf buf) {
        return new PackPacket(buf.readBoolean(), buf.readMap(FriendlyByteBuf::readUUID, FriendlyByteBuf::readInt));
    }

    public static void handle(PackPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.model.PackRenderer.onPacket(p));
    }
}
