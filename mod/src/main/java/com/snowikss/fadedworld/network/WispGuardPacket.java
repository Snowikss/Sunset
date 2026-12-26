package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> the player: the small light covers them for so many ticks, shown on their hearts. REST: how long its key skill rests. */
public record WispGuardPacket(int what, int hue, int ticks) {
    public static final int MAIL = 0, SHIELD = 1, DOME = 2, THORNS = 3, BLOW = 4, REST = 5;

    public static void encode(WispGuardPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.what);
        buf.writeVarInt(p.hue);
        buf.writeVarInt(p.ticks);
    }

    public static WispGuardPacket decode(FriendlyByteBuf buf) {
        return new WispGuardPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(WispGuardPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.WispGuard.show(p.what(), p.hue(), p.ticks()));
    }
}
