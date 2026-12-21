package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Fights near the player, once a second. An empty list hides the fight panel. */
public record FightPacket(List<Entry> fights) {
    public record Entry(String key, String title, int left, int total, boolean glow) {}

    public static void encode(FightPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.fights.size());
        for (Entry e : p.fights) {
            buf.writeUtf(e.key(), 64);
            buf.writeUtf(e.title(), 128);
            buf.writeVarInt(e.left());
            buf.writeVarInt(e.total());
            buf.writeBoolean(e.glow());
        }
    }

    public static FightPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(new Entry(buf.readUtf(64), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
        return new FightPacket(list);
    }

    public static void handle(FightPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.FightOverlay.onPacket(p));
    }
}
