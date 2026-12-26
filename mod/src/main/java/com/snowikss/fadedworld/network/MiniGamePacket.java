package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.MiniGames;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: a game at a block begins. The id is also its seed. */
public record MiniGamePacket(MiniGames.Kind kind, long id, boolean light) {
    public static void encode(MiniGamePacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.kind);
        buf.writeLong(p.id);
        buf.writeBoolean(p.light);
    }

    public static MiniGamePacket decode(FriendlyByteBuf buf) {
        return new MiniGamePacket(buf.readEnum(MiniGames.Kind.class), buf.readLong(), buf.readBoolean());
    }

    public static void handle(MiniGamePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.MiniGameScreen.open(p));
    }

    /** Client -> server: how it went, 0-100, or -1 when the player left. */
    public record Result(long id, int score) {
        public static void encode(Result p, FriendlyByteBuf buf) {
            buf.writeLong(p.id);
            buf.writeVarInt(p.score);
        }

        public static Result decode(FriendlyByteBuf buf) {
            return new Result(buf.readLong(), buf.readVarInt());
        }

        public static void handle(Result p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null) MiniGames.finish(sp, p.id, p.score);
        }
    }
}
