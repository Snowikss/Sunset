package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.Rays;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: open the tree, choose a class, open another path, unlock a node or change the look. */
public record RaysActionPacket(String action, String arg) {
    public static void encode(RaysActionPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.action, 16);
        buf.writeUtf(p.arg, 32);
    }

    public static RaysActionPacket decode(FriendlyByteBuf buf) {
        return new RaysActionPacket(buf.readUtf(16), buf.readUtf(32));
    }

    public static void handle(RaysActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp == null) return;
        switch (p.action) {
            case "open" -> Rays.sync(sp, true);
            case "class" -> Rays.chooseClass(sp, p.arg);
            case "unlock" -> Rays.unlock(sp, p.arg);
            case "path" -> Rays.openPath(sp, p.arg);
            case "garb" -> Rays.nextGarb(sp);
            default -> { }
        }
    }
}
