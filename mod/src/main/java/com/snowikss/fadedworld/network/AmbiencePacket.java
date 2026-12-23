package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** What is going on around this player, for music, ambience and screen effects. Sent once a second. */
public record AmbiencePacket(int phase, int event, int ignitionLeft, int tension, int darkStage) {
    public static final int NONE = 0, ROOT = 1, SIEGE = 2, SPLIT = 3, COUNTER = 4, CITADEL = 5;

    public static void encode(AmbiencePacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.phase);
        buf.writeVarInt(p.event);
        buf.writeVarInt(p.ignitionLeft);
        buf.writeVarInt(p.tension);
        buf.writeVarInt(p.darkStage);
    }

    public static AmbiencePacket decode(FriendlyByteBuf buf) {
        return new AmbiencePacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(AmbiencePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.fx.Soundscape.onAmbience(p));
    }
}
