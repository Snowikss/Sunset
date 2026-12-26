package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player strokes (0) or scolds (1) somebody small, or draws a scarf over the face (2); everyone who sees the player gets this. */
public record GesturePacket(int player, int kind) {
    public static final int PET = 0, SCOLD = 1, SCARF = 2;
    public static final int[] TICKS = {46, 62, 18};

    public static void encode(GesturePacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.player);
        buf.writeByte(p.kind);
    }

    public static GesturePacket decode(FriendlyByteBuf buf) {
        return new GesturePacket(buf.readVarInt(), Math.floorMod(buf.readByte(), TICKS.length));
    }

    public static void handle(GesturePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.Gestures.start(p.player, p.kind));
    }
}
