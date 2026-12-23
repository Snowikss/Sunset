package com.snowikss.fadedworld.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Core position, light radius and the label floating above the Core. */
public record StatePacket(boolean hasCore, BlockPos core, float radius, float safe, boolean igniting, int stage, List<String> label) {
    public static void encode(StatePacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.hasCore);
        buf.writeBlockPos(p.core);
        buf.writeFloat(p.radius);
        buf.writeFloat(p.safe);
        buf.writeBoolean(p.igniting);
        buf.writeVarInt(p.stage);
        buf.writeVarInt(p.label.size());
        for (String s : p.label) buf.writeUtf(s, 256);
    }

    public static StatePacket decode(FriendlyByteBuf buf) {
        boolean has = buf.readBoolean();
        BlockPos pos = buf.readBlockPos();
        float r = buf.readFloat();
        float safe = buf.readFloat();
        boolean ign = buf.readBoolean();
        int stage = buf.readVarInt();
        int n = buf.readVarInt();
        List<String> label = new ArrayList<>(n);
        for (int i = 0; i < n; i++) label.add(buf.readUtf(256));
        return new StatePacket(has, pos, r, safe, ign, stage, label);
    }

    public static void handle(StatePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.ClientState.onState(p));
    }
}
