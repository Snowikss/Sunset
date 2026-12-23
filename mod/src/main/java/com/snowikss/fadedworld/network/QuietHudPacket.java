package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * What the quiet place tells a player on the screen. LOOK: a card about what is in front of the eyes, sent again while it is looked at;
 * NEWS: a card that stays for a while; ENTER: the title at the entrance; STATE: how loud it is here (below 0: outside) and the mask.
 */
public record QuietHudPacket(int kind, String title, List<Row> rows, float bar, String hint, int time) {
    public static final int LOOK = 0, NEWS = 1, ENTER = 2, STATE = 3;

    /** One line of a card: a drawn icon, a short label above, the text. */
    public record Row(int icon, String label, String text) {}

    public static void encode(QuietHudPacket p, FriendlyByteBuf buf) {
        buf.writeByte(p.kind);
        buf.writeUtf(p.title, 128);
        buf.writeVarInt(p.rows.size());
        for (Row r : p.rows) {
            buf.writeByte(r.icon);
            buf.writeUtf(r.label, 64);
            buf.writeUtf(r.text, 256);
        }
        buf.writeFloat(p.bar);
        buf.writeUtf(p.hint, 256);
        buf.writeVarInt(p.time);
    }

    public static QuietHudPacket decode(FriendlyByteBuf buf) {
        int kind = buf.readByte();
        String title = buf.readUtf(128);
        int n = Math.min(8, buf.readVarInt());
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < n; i++) rows.add(new Row(buf.readByte(), buf.readUtf(64), buf.readUtf(256)));
        return new QuietHudPacket(kind, title, rows, buf.readFloat(), buf.readUtf(256), buf.readVarInt());
    }

    public static void handle(QuietHudPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.QuietHud.onPacket(p));
    }
}
