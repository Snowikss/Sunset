package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.WispTree;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: open the small light's tree or menu, give it an order, use its key skill, open a skill or take it back, send away or call the one behind. */
public record WispActionPacket(String action, String arg) {
    public static void encode(WispActionPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.action, 16);
        buf.writeUtf(p.arg, 32);
    }

    public static WispActionPacket decode(FriendlyByteBuf buf) {
        return new WispActionPacket(buf.readUtf(16), buf.readUtf(32));
    }

    public static void handle(WispActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp == null || com.snowikss.fadedworld.act1.Act1.isHere(sp.level())) return;
        switch (p.action) {
            case "open" -> WispTree.open(sp);
            case "menu" -> WispTree.openMenu(sp);
            case "order" -> com.snowikss.fadedworld.game.Companions.order(sp, p.arg);
            case "key" -> com.snowikss.fadedworld.game.WispGifts.key(sp);
            case "unlock" -> WispTree.unlock(sp, p.arg);
            case "forget" -> WispTree.forget(sp, p.arg);
            case "ores" -> WispTree.toggleOre(sp, p.arg);
            case "echo" -> com.snowikss.fadedworld.game.Companions.toggleEcho(sp);
            case "undress" -> com.snowikss.fadedworld.game.Companions.undressWisp(sp);
            default -> { }
        }
    }
}
