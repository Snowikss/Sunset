package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Server -> all: who lies fallen right now, ticks left and rescue progress (0-100). */
public record FallenPacket(List<Entry> fallen) {
    public record Entry(UUID id, int ticksLeft, int progress) {}

    public static void encode(FallenPacket p, FriendlyByteBuf buf) {
        buf.writeCollection(p.fallen, (b, e) -> {
            b.writeUUID(e.id);
            b.writeVarInt(e.ticksLeft);
            b.writeVarInt(e.progress);
        });
    }

    public static FallenPacket decode(FriendlyByteBuf buf) {
        return new FallenPacket(buf.readList(b -> new Entry(b.readUUID(), b.readVarInt(), b.readVarInt())));
    }

    public static void handle(FallenPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.FallenFx.onPacket(p));
    }
}
