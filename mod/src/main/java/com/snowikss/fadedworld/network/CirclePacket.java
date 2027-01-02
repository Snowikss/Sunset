package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: what is written on the six pages of the circle menu of act 1. action: -1 = only words, else a button that sends this number back. */
public record CirclePacket(List<List<Line>> pages) {
    public record Line(String text, int action) {}

    public static void encode(CirclePacket p, FriendlyByteBuf buf) {
        buf.writeCollection(p.pages, (b, page) -> b.writeCollection(page, (c, l) -> {
            c.writeUtf(l.text, 256);
            c.writeByte(l.action);
        }));
    }

    public static CirclePacket decode(FriendlyByteBuf buf) {
        return new CirclePacket(buf.readList(b -> b.readList(c -> new Line(c.readUtf(256), c.readByte()))));
    }

    public static void handle(CirclePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.act1.CircleScreen.onPacket(p));
    }
}
