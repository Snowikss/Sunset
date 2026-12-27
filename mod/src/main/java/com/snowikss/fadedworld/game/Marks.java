package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** Marks that the players put on the land themselves. They go to the diary together with the quests: the own ones first, then those of the others. */
public final class Marks {
    public static final int MOST = 8, TITLE = 24;
    /** How far one can point at a place for it. */
    public static final double REACH = 96;
    /** What was asked, see QuestsPacket.Mark. */
    public static final int PUT = 0, WIPE = 1, RENAME = 2, RECOLOR = 3;

    /** A mark is a candle of its colour. */
    private static final Item[] CANDLES = {Items.ORANGE_CANDLE, Items.LIGHT_BLUE_CANDLE, Items.LIME_CANDLE, Items.PINK_CANDLE, Items.YELLOW_CANDLE, Items.PURPLE_CANDLE, Items.WHITE_CANDLE, Items.RED_CANDLE};
    private static final int[] COLORS = {0xE88A34, 0x62B4DC, 0x86BE4C, 0xDC86A8, 0xE4C44C, 0x9C6CC8, 0xD8D4CC, 0xC04838};

    /** The colour of a mark by its picture. */
    public static int color(Item candle) {
        for (int i = 0; i < CANDLES.length; i++) if (CANDLES[i] == candle) return COLORS[i];
        return COLORS[0];
    }

    private static String prefix(UUID owner) {
        return "mark:" + owner.toString().substring(0, 8) + ":";
    }

    public static boolean owns(UUID player, String id) {
        return id.startsWith(prefix(player));
    }

    static void quests(List<Quests.Quest> out, ServerPlayer p, WorldState s) {
        add(out, s.player(p.getUUID()), "Твоя метка. Нажми на название, чтобы переименовать её, или на свечу, чтобы сменить цвет.");
        for (PlayerRecord r : s.players.values()) if (!r.id.equals(p.getUUID())) add(out, r, "Метка Хранителя по имени " + r.name + ".");
    }

    private static void add(List<Quests.Quest> out, PlayerRecord r, String text) {
        for (PlayerRecord.Mark m : r.marks) {
            out.add(new Quests.Quest(prefix(r.id) + m.number(), Quests.MARK, Quests.PICTURE, CANDLES[Math.floorMod(m.color(), CANDLES.length)], m.title(), text, List.of(), "",
                    Vec3.atCenterOf(BlockPos.of(m.at())), 0));
        }
    }

    public static void asked(ServerPlayer p, int what, String id, String title, BlockPos at) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        if (what == PUT) {
            if (s.corePos == null || s.phase.ordinal() < Phase.GATHERING.ordinal()) no(p, "Метки появятся после первой ночи у Ядра.");
            else if (p.level().dimension() != Level.OVERWORLD) no(p, "Здесь метку не поставить.");
            else if (r.marks.size() >= MOST) no(p, "Меток уже " + MOST + ". Сотри лишнюю в дневнике.");
            else if (at.distToCenterSqr(p.position()) < (REACH + 8) * (REACH + 8)) put(p, s, r, at);
            else return;
        } else {
            if (!owns(p.getUUID(), id)) return;
            for (int i = 0; i < r.marks.size(); i++) {
                PlayerRecord.Mark m = r.marks.get(i);
                if (!id.equals(prefix(r.id) + m.number())) continue;
                String name = title.replaceAll("[\\p{Cntrl}§]", "").strip();
                if (what == WIPE) {
                    r.marks.remove(i);
                    if (r.questPin.equals(id)) r.questPin = "";
                    p.displayClientMessage(Component.literal("Метка «" + m.title() + "» стёрта").withStyle(ChatFormatting.GRAY), true);
                } else if (what == RECOLOR) r.marks.set(i, new PlayerRecord.Mark(m.number(), m.title(), m.at(), (m.color() + 1) % CANDLES.length));
                else if (what == RENAME && !name.isEmpty()) r.marks.set(i, new PlayerRecord.Mark(m.number(), name.substring(0, Math.min(TITLE, name.length())), m.at(), m.color()));
                break;
            }
        }
        s.setDirty();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) Quests.refresh(o, s);
    }

    private static void put(ServerPlayer p, WorldState s, PlayerRecord r, BlockPos at) {
        int n = 1;
        for (int i = 0; i < r.marks.size(); i++) if (r.marks.get(i).number() == n) {
            n++;
            i = -1;
        }
        r.marks.add(new PlayerRecord.Mark(n, "Метка " + n, at.asLong(), (n - 1) % CANDLES.length));
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            o.displayClientMessage(Component.literal(o == p ? "Метка поставлена. Имя и цвет меняются в дневнике, вкладка «Места»." : p.getGameProfile().getName() + " ставит метку").withStyle(ChatFormatting.GOLD), true);
        }
    }

    private static void no(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), true);
    }

    private Marks() {}
}
