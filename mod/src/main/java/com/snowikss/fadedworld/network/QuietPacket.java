package com.snowikss.fadedworld.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Where the air beyond the Wall is clearer, for players close enough to see it. */
public record QuietPacket(boolean near, BlockPos pos) {
    public static void encode(QuietPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.near);
        buf.writeBlockPos(p.pos);
    }

    public static QuietPacket decode(FriendlyByteBuf buf) {
        return new QuietPacket(buf.readBoolean(), buf.readBlockPos());
    }

    public static void handle(QuietPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.QuietView.set(p.near ? p.pos : null));
    }
}
