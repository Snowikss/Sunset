package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.Trades;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the Core's offers and how much of today's stock this player has used. open = show the window now. */
public record TradeStatePacket(List<Row> rows, int stage, boolean open) {
    public record Row(Trades.Offer offer, int used) {}

    public static void encode(TradeStatePacket p, FriendlyByteBuf buf) {
        buf.writeCollection(p.rows, (b, r) -> {
            Trades.Offer o = r.offer;
            b.writeUtf(o.category());
            b.writeCollection(o.give(), (bb, i) -> bb.writeId(BuiltInRegistries.ITEM, i));
            b.writeVarInt(o.giveCount());
            b.writeId(BuiltInRegistries.ITEM, o.get());
            b.writeVarInt(o.getCount());
            b.writeVarInt(o.perDay());
            b.writeVarInt(o.stage());
            b.writeVarInt(r.used);
        });
        buf.writeVarInt(p.stage);
        buf.writeBoolean(p.open);
    }

    public static TradeStatePacket decode(FriendlyByteBuf buf) {
        List<Row> rows = buf.readList(b -> {
            String category = b.readUtf();
            List<Item> give = b.readList(bb -> bb.readById(BuiltInRegistries.ITEM));
            int giveCount = b.readVarInt();
            Item get = b.readById(BuiltInRegistries.ITEM);
            int getCount = b.readVarInt(), perDay = b.readVarInt(), stage = b.readVarInt();
            return new Row(new Trades.Offer(category, give, giveCount, get, getCount, perDay, stage), b.readVarInt());
        });
        return new TradeStatePacket(rows, buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(TradeStatePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.TradeScreen.onState(p));
    }
}
