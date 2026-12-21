package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Personal HUD data, once a second: the Core line and progress, the Core level, own concern, Darkness stage. */
public record HudPacket(boolean visible, String coreLine, float progress, boolean igniting, int stage, float concern, int darkStage) {
    public static void encode(HudPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.visible);
        buf.writeUtf(p.coreLine, 256);
        buf.writeFloat(p.progress);
        buf.writeBoolean(p.igniting);
        buf.writeVarInt(p.stage);
        buf.writeFloat(p.concern);
        buf.writeVarInt(p.darkStage);
    }

    public static HudPacket decode(FriendlyByteBuf buf) {
        return new HudPacket(buf.readBoolean(), buf.readUtf(256), buf.readFloat(), buf.readBoolean(), buf.readVarInt(), buf.readFloat(), buf.readVarInt());
    }

    public static void handle(HudPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.HudOverlay.onPacket(p));
    }
}
