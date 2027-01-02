package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.Callings;
import com.snowikss.fadedworld.game.KeeperWatch;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the key skill, a shot from the Core's bow, the next one to look at, or "not now" on the screen of the choice. */
public record CallingActionPacket(int what) {
    public static final int KEY = 0, SHOT = 1, NEXT = 2, LATER = 3, ACT1 = 10;

    public static void encode(CallingActionPacket p, FriendlyByteBuf buf) {
        buf.writeByte(p.what);
    }

    public static CallingActionPacket decode(FriendlyByteBuf buf) {
        return new CallingActionPacket(buf.readByte());
    }

    public static void handle(CallingActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp == null) return;
        if (com.snowikss.fadedworld.act1.Act1.isHere(sp.level())) {
            if (p.what >= ACT1) com.snowikss.fadedworld.act1.Act1.skill(sp, p.what - ACT1);
            return;
        }
        switch (p.what) {
            case KEY -> Callings.key(sp);
            case SHOT -> Callings.shoot(sp);
            case NEXT -> KeeperWatch.next(sp);
            case LATER -> Callings.later(sp);
            default -> { }
        }
    }
}
