package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Server -> client: the player's small light and its skill tree. level 0 = it has not appeared yet; kind: the class whose tree it stands in; open: 0 = only news, 1 = show the tree, 2 = show the menu of orders; echo: 0 = nobody walks behind, 1 = somebody does, 2 = sent away. */
public record WispPacket(int level, int progress, int sparks, List<String> nodes, List<String> free, Map<String, Float> uses, int wear, List<String> ores, int strength, String kind, int open, int echo) {
    public static void encode(WispPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.level);
        buf.writeVarInt(p.progress);
        buf.writeVarInt(p.sparks);
        buf.writeCollection(p.nodes, (b, s) -> b.writeUtf(s, 32));
        buf.writeCollection(p.free, (b, s) -> b.writeUtf(s, 32));
        buf.writeMap(p.uses, (b, s) -> b.writeUtf(s, 32), (b, f) -> b.writeFloat(f));
        buf.writeVarInt(p.wear);
        buf.writeCollection(p.ores, (b, s) -> b.writeUtf(s, 32));
        buf.writeVarInt(p.strength);
        buf.writeUtf(p.kind, 16);
        buf.writeVarInt(p.open);
        buf.writeVarInt(p.echo);
    }

    public static WispPacket decode(FriendlyByteBuf buf) {
        return new WispPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readList(b -> b.readUtf(32)), buf.readList(b -> b.readUtf(32)),
                buf.readMap(b -> b.readUtf(32), b -> b.readFloat()), buf.readVarInt(), buf.readList(b -> b.readUtf(32)), buf.readVarInt(), buf.readUtf(16), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(WispPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.WispTreeScreen.onState(p));
    }
}
