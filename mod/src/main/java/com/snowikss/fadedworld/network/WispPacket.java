package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the player's small light for the Keeper's Book. level 0 = it has not appeared yet. */
public record WispPacket(int level, int progress, List<String> traits) {
    public static void encode(WispPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.level);
        buf.writeVarInt(p.progress);
        buf.writeCollection(p.traits, (b, s) -> b.writeUtf(s, 32));
    }

    public static WispPacket decode(FriendlyByteBuf buf) {
        return new WispPacket(buf.readVarInt(), buf.readVarInt(), buf.readList(b -> b.readUtf(32)));
    }

    public static void handle(WispPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            com.snowikss.fadedworld.client.ClientState.wispLevel = p.level();
            com.snowikss.fadedworld.client.ClientState.wispProgress = p.progress();
            com.snowikss.fadedworld.client.ClientState.wispTraits = p.traits();
        });
    }
}
