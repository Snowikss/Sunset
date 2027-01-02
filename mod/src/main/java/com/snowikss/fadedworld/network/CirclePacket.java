package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: what lies in the six sectors of the circle menu of act 1. */
public record CirclePacket(List<List<Token>> pages) {
    /**
     * A round token: its name, one sentence about it, the sign inside ("shade:0", "item:minecraft:spyglass" or plain letters), how full its rim is
     * (below 0 = no rim), and the number a click sends back (-1 = nothing to press).
     */
    public record Token(String title, String about, String sign, float part, int action) {}

    public static void encode(CirclePacket p, FriendlyByteBuf buf) {
        buf.writeCollection(p.pages, (b, page) -> b.writeCollection(page, (c, t) -> {
            c.writeUtf(t.title, 128);
            c.writeUtf(t.about, 256);
            c.writeUtf(t.sign, 64);
            c.writeFloat(t.part);
            c.writeByte(t.action);
        }));
    }

    public static CirclePacket decode(FriendlyByteBuf buf) {
        return new CirclePacket(buf.readList(b -> b.readList(c -> new Token(c.readUtf(128), c.readUtf(256), c.readUtf(64), c.readFloat(), c.readByte()))));
    }

    public static void handle(CirclePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.act1.CircleScreen.onPacket(p));
    }
}
