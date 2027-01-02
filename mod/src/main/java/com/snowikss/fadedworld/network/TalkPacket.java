package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Act 1, one moment of a conversation as one of the two players sees it. id -1: it is over. partner: this player stands by and may put in a word.
 * with: the name of the other player, empty if alone; said: what the partner has proposed; close: -100..100, how near the two are.
 */
public record TalkPacket(long id, long revision, int entity, String line, boolean partner, List<Answer> answers, String with, String said, int close) {
    public static final int CHOOSE = 0, ACCEPT = 1, CLOSE = 2, PROPOSE = 3;

    public record Answer(String id, String text) {}

    public static TalkPacket closed() {
        return new TalkPacket(-1, 0, 0, "", false, List.of(), "", "", 0);
    }

    public static void encode(TalkPacket p, FriendlyByteBuf buf) {
        buf.writeLong(p.id);
        buf.writeLong(p.revision);
        buf.writeVarInt(p.entity);
        buf.writeUtf(p.line);
        buf.writeBoolean(p.partner);
        buf.writeCollection(p.answers, (b, a) -> {
            b.writeUtf(a.id);
            b.writeUtf(a.text);
        });
        buf.writeUtf(p.with);
        buf.writeUtf(p.said);
        buf.writeVarInt(p.close);
    }

    public static TalkPacket decode(FriendlyByteBuf buf) {
        return new TalkPacket(buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readUtf(), buf.readBoolean(), buf.readList(b -> new Answer(b.readUtf(), b.readUtf())), buf.readUtf(), buf.readUtf(), buf.readVarInt());
    }

    public static void handle(TalkPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.act1.TalkScreen.onPacket(p));
    }
}
