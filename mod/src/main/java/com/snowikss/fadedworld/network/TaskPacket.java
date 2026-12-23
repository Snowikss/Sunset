package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client, once a second: the Core's own task for this player. Empty key = nothing to show now. */
public record TaskPacket(String key, String name, int amount, int delivered, boolean canReroll) {
    public static final TaskPacket NONE = new TaskPacket("", "", 0, 0, false);

    public static void encode(TaskPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.key);
        buf.writeUtf(p.name);
        buf.writeVarInt(p.amount);
        buf.writeVarInt(p.delivered);
        buf.writeBoolean(p.canReroll);
    }

    public static TaskPacket decode(FriendlyByteBuf buf) {
        return new TaskPacket(buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(TaskPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.TaskHud.onPacket(p));
    }
}
