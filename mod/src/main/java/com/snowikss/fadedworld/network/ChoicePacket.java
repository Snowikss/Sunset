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
        if (sp == null || sp.isSpectator()) return;
        var who = sp.level().getEntity(p.entity);
        if (who == null || who.distanceToSqr(sp) > 18 * 18) return;
        if (who instanceof Warmling w) Settlers.onChoice(sp, w, p.first);
        else if (who instanceof com.snowikss.fadedworld.entity.SurveyorEntity s) s.answer(sp, p.first);
    }
}
