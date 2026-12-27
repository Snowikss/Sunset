package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.game.Quests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client when something changes: everything asked of this player, which one is pinned, and a word about one that has ended. */
public record QuestsPacket(String pin, String note, List<Quests.Quest> quests) {
    public static final QuestsPacket NONE = new QuestsPacket("", "", List.of());

    public static void encode(QuestsPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.pin);
        buf.writeUtf(p.note);
        buf.writeCollection(p.quests, (b, q) -> {
            b.writeUtf(q.id());
            b.writeByte(q.look());
            b.writeByte(q.face());
            b.writeId(BuiltInRegistries.ITEM, q.icon());
            b.writeUtf(q.title());
            b.writeUtf(q.text());
            b.writeCollection(q.needs(), (c, n) -> {
                c.writeId(BuiltInRegistries.ITEM, n.item());
                c.writeUtf(n.name());
                c.writeVarInt(n.have());
                c.writeVarInt(n.need());
            });
            b.writeUtf(q.where());
            b.writeBoolean(q.at() != null);
            if (q.at() != null) {
                b.writeDouble(q.at().x);
                b.writeDouble(q.at().y);
                b.writeDouble(q.at().z);
            }
            b.writeVarInt(q.seconds());
        });
    }

    public static QuestsPacket decode(FriendlyByteBuf buf) {
        return new QuestsPacket(buf.readUtf(), buf.readUtf(), buf.readList(b -> new Quests.Quest(b.readUtf(), b.readByte(), b.readByte(), b.readById(BuiltInRegistries.ITEM),
                b.readUtf(), b.readUtf(), b.readList(c -> new Quests.Need(c.readById(BuiltInRegistries.ITEM), c.readUtf(), c.readVarInt(), c.readVarInt())),
                b.readUtf(), b.readBoolean() ? new Vec3(b.readDouble(), b.readDouble(), b.readDouble()) : null, b.readVarInt())));
    }

    public static void handle(QuestsPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.QuestHud.onPacket(p));
    }

    /** Client -> server: put a mark of one's own, wipe it, give it another name or colour (Marks). */
    public record Mark(int what, String id, String title, net.minecraft.core.BlockPos at) {
        public static void encode(Mark p, FriendlyByteBuf buf) {
            buf.writeByte(p.what);
            buf.writeUtf(p.id, 32);
            buf.writeUtf(p.title, 64);
            buf.writeBlockPos(p.at);
        }

        public static Mark decode(FriendlyByteBuf buf) {
            return new Mark(buf.readByte(), buf.readUtf(32), buf.readUtf(64), buf.readBlockPos());
        }

        public static void handle(Mark p, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getSender() != null) com.snowikss.fadedworld.game.Marks.asked(ctx.get().getSender(), p.what, p.id, p.title, p.at);
        }
    }

    /** Client -> server: pin this one, or take the pin off. */
    public record Pin(String id) {
        public static void encode(Pin p, FriendlyByteBuf buf) {
            buf.writeUtf(p.id, 32);
        }

        public static Pin decode(FriendlyByteBuf buf) {
            return new Pin(buf.readUtf(32));
        }

        public static void handle(Pin p, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getSender() != null) Quests.pin(ctx.get().getSender(), p.id, true);
        }
    }
}
