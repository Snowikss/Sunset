package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.game.Settlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the player pressed one of the two plates over somebody's head. */
public record ChoicePacket(int entity, boolean first) {
    public static void encode(ChoicePacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.entity);
        buf.writeBoolean(p.first);
    }

    public static ChoicePacket decode(FriendlyByteBuf buf) {
        return new ChoicePacket(buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(ChoicePacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp != null && !sp.isSpectator() && sp.level().getEntity(p.entity) instanceof Warmling w && w.distanceToSqr(sp) < 18 * 18) Settlers.onChoice(sp, w, p.first);
    }
}
