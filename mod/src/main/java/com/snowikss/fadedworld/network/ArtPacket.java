package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Somebody in act 1 uses a shadow art: which one, for how many ticks, and where they stood before. */
public record ArtPacket(int who, int art, int ticks, double x, double y, double z) {
    public static ArtPacket of(net.minecraft.world.entity.Entity e, int art, int ticks, Vec3 from) {
        return new ArtPacket(e.getId(), art, ticks, from.x, from.y, from.z);
    }

    public static void encode(ArtPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.who);
        buf.writeByte(p.art);
        buf.writeVarInt(p.ticks);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
    }

    public static ArtPacket decode(FriendlyByteBuf buf) {
        return new ArtPacket(buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void handle(ArtPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.act1.Arts.begin(p));
    }
}
