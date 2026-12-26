package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server -> client, twice a second: the class of everybody and what they are doing (see Callings), and about the receiver:
 * ticks until the key skill is ready, out of how many, ticks it still works, seconds of breath beyond the Wall (most and left),
 * noise in the view through the Core, ticks until the next beam. screen: open or close the screen of the choice, waiting = how many still choose.
 */
public record CallingPacket(Map<UUID, Integer> looks, int ready, int pause, int active, int breath, int breathLeft, int noise, int beam, int screen, int waiting) {
    public static final int KEEP = 0, OPEN = 1, CLOSE = 2;

    public static void encode(CallingPacket p, FriendlyByteBuf buf) {
        buf.writeMap(p.looks, FriendlyByteBuf::writeUUID, FriendlyByteBuf::writeVarInt);
        for (int v : new int[]{p.ready, p.pause, p.active, p.breath, p.breathLeft, p.noise, p.beam, p.screen, p.waiting}) buf.writeVarInt(v);
    }

    public static CallingPacket decode(FriendlyByteBuf buf) {
        return new CallingPacket(buf.readMap(FriendlyByteBuf::readUUID, FriendlyByteBuf::readVarInt), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(CallingPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.CallingClient.onPacket(p));
    }
}
