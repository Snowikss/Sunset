package com.snowikss.fadedworld.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> the owner only: the small light points at this ore for so many ticks (0 = no longer). */
public record OrePointPacket(BlockPos pos, int ticks) {
    public static void encode(OrePointPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeVarInt(p.ticks);
    }

    public static OrePointPacket decode(FriendlyByteBuf buf) {
        return new OrePointPacket(buf.readBlockPos(), buf.readVarInt());
    }

    public static void handle(OrePointPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.OreGuide.show(p.pos(), p.ticks()));
    }
}
