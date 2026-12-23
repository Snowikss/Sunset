package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the player's «Лучи» tree. open = show the screen now. */
public record RaysStatePacket(int rays, String rayClass, List<String> nodes, boolean open) {
    public static void encode(RaysStatePacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.rays);
        buf.writeUtf(p.rayClass);
        buf.writeVarInt(p.nodes.size());
        for (String n : p.nodes) buf.writeUtf(n);
        buf.writeBoolean(p.open);
    }

    public static RaysStatePacket decode(FriendlyByteBuf buf) {
        int rays = buf.readVarInt();
        String cls = buf.readUtf();
        int n = buf.readVarInt();
        List<String> nodes = new ArrayList<>();
        for (int i = 0; i < n; i++) nodes.add(buf.readUtf());
        return new RaysStatePacket(rays, cls, nodes, buf.readBoolean());
    }

    public static void handle(RaysStatePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.RaysScreen.onState(p));
    }
}
