package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Where the Wall is torn: the middle and the radius of each place behind it, and half of the width of the way. */
public record PassagePacket(List<Tear> tears) {
    public record Tear(float x, float z, float radius, float half) {}

    public static void encode(PassagePacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.tears.size());
        for (Tear t : p.tears) {
            buf.writeFloat(t.x);
            buf.writeFloat(t.z);
            buf.writeFloat(t.radius);
            buf.writeFloat(t.half);
        }
    }

    public static PassagePacket decode(FriendlyByteBuf buf) {
        int n = Math.min(16, buf.readVarInt());
        List<Tear> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new Tear(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
        return new PassagePacket(out);
    }

    public static void handle(PassagePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.fx.WallTear.set(p.tears));
    }
}
