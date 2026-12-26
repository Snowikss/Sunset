package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.CandlerEntity;
import com.snowikss.fadedworld.entity.GuideEntity;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.QuestsPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What others have asked of this player and which places the game has told about, gathered from the systems that own them.
 * Nothing is kept here but the pinned one (PlayerRecord.questPin): a quest is there exactly as long as its owner waits for it.
 * What was said as a riddle stays a riddle, word for word, and never names the thing.
 */
public final class Quests {
    /** Faces from 0 are the kinds of settlers. */
    public static final int PICTURE = -1, VILLAGE = 100, CANDLER = 101, GUIDE = 102;
    /** What the settlers are called, "to them". */
    public static final String TO_FOLK = "Светлячкам";
    /** How a card looks: an ordinary request, a riddle, somebody who has not been asked yet, a place. */
    public static final int REQUEST = 0, RIDDLE = 1, UNASKED = 2, PLACE = 3;

    public record Need(Item item, String name, int have, int need) {}

    /** @param where said instead of the way when there is no position; at = null when it is unknown now; seconds = 0 without a deadline */
    public record Quest(String id, int look, int face, Item icon, String title, String text, List<Need> needs, String where, Vec3 at, int seconds) {}

    private static final Map<UUID, QuestsPacket> LAST = new HashMap<>();
    private static final Map<UUID, String> NOTES = new HashMap<>();

    static void forget(UUID id) {
        LAST.remove(id);
        NOTES.remove(id);
    }

    // ------------------------------------------------------------------ every second

    public static void everySecond(MinecraftServer server, WorldState state) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, state, server.getTickCount() % 200 < 20);
    }

    private static void send(ServerPlayer p, WorldState state, boolean always) {
        PlayerRecord r = state.player(p.getUUID());
        List<Quest> all = list(p, state);
        String note = NOTES.remove(p.getUUID());
        if (!r.questPin.isEmpty() && all.stream().noneMatch(q -> q.id.equals(r.questPin))) {
            if (note == null) note = gone(p, r.questPin);
            r.questPin = "";
            state.setDirty();
        }
        QuestsPacket packet = new QuestsPacket(r.questPin, note == null ? "" : note, all);
        if (packet.equals(LAST.put(p.getUUID(), packet)) && !always) return;
        Net.to(p, packet);
    }

    private static String gone(ServerPlayer p, String id) {
        QuestsPacket last = LAST.get(p.getUUID());
        if (last != null) for (Quest q : last.quests()) if (q.id.equals(id)) return q.title + ": уже позади";
        return "";
    }

    /** It has been fulfilled: whoever had it pinned is told so. */
    static void done(MinecraftServer server, String id, String title) {
        WorldState state = WorldState.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRecord r = state.player(p.getUUID());
            if (!r.questPin.equals(id)) continue;
            r.questPin = "";
            NOTES.put(p.getUUID(), title + ": готово!");
            state.setDirty();
        }
    }

    /** Pins one; the pinned one or an empty id takes the pin off. */
    public static void pin(ServerPlayer p, String id, boolean toggle) {
        WorldState state = WorldState.get(p.server);
        PlayerRecord r = state.player(p.getUUID());
        if (!id.isEmpty() && list(p, state).stream().noneMatch(q -> q.id.equals(id))) {
            p.displayClientMessage(Component.literal("Это уже позади.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        r.questPin = toggle && r.questPin.equals(id) ? "" : id;
        state.setDirty();
        send(p, state, true);
    }

    /** For a line in the chat that names a place: a click shows the way there. */
    static MutableComponent way(String id) {
        return Component.literal(" [показать путь]").withStyle(s -> s.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core pin " + id)));
    }

    static void heard(ServerPlayer p) {
        p.displayClientMessage(Component.literal("Новая просьба. Все просьбы: ").append(Component.keybind("key.fadedworld.quests")).withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------ the list

    public static List<Quest> list(ServerPlayer p, WorldState s) {
        List<Quest> out = new ArrayList<>();
        if (s.corePos == null || s.phase.ordinal() < Phase.GATHERING.ordinal()) return out;
        ServerLevel level = p.server.overworld();
        candle(out, p);
        if (Config.CORE_LIFE.get()) {
            wish(out, p);
            folk(out, p, s);
            Village.quest(out, p, s);
        }
        guests(out, p);
        // those who have not said anything yet come last
        out.sort(java.util.Comparator.comparingInt(q -> q.look == UNASKED ? 1 : 0));
        places(out, p, s, level);
        return out;
    }

    private static void folk(List<Quest> out, ServerPlayer p, WorldState s) {
        for (int k = 0; k < Settlers.KINDS; k++) {
            if (!Settlers.awake(s, k)) continue;
            String riddle = Settlers.riddle(s, k);
            if (riddle == null) continue;
            boolean told = Settlers.told(s, k);
            Warmling w = alive(k);
            Vec3 at = Settlers.whereIs(s, k);
            out.add(new Quest("k" + k, told ? RIDDLE : UNASKED, k, Items.AIR, Settlers.NAME[k],
                    told ? "«" + Voices.fill(riddle, Map.of("name", p.getGameProfile().getName())) + "»" : "Кажется, чего-то хочет. Подойди и расспроси.",
                    List.of(), w == null ? "Сейчас дома" : "", round(at), 0));
        }
    }

    private static Warmling alive(int kind) {
        Warmling w = Settlers.ALIVE[kind];
        return w == null || w.isRemoved() ? null : w;
    }

    private static void wish(List<Quest> out, ServerPlayer p) {
        Warmling w = Friends.askerOf(p);
        if (w == null) return;
        ItemStack want = w.icon();
        if (want.isEmpty()) return;
        out.add(new Quest("wish", REQUEST, w.kind(), Items.AIR, Settlers.NAME[w.kind()], "Хочет одну вещь прямо сейчас. Отдай её в руки.",
                List.of(new Need(want.getItem(), want.getHoverName().getString(), p.getInventory().countItem(want.getItem()), 1)), "", round(w.position()), Friends.askSeconds()));
    }

    private static void candle(List<Quest> out, ServerPlayer p) {
        ItemStack c = StrangeCandleItem.find(p);
        CandlerEntity m = LightFolk.candler();
        String where = m == null ? "Сейчас его нет, но он вернётся за свечой на то же место." : "";
        Vec3 at = round(LightFolk.seat(p.server.overworld()));
        if (!c.isEmpty()) {
            int left = StrangeCandleItem.left(c);
            String text = left <= 0 ? "Свеча догорела. Отнеси ему, что осталось."
                    : StrangeCandleItem.flame(c) <= 0 ? "Огонёк погас. Он может зажечь его снова."
                    : "Держи свечу в руке, пока не догорит. Не беги. У Ядра она не тает. Осталось " + left / 60 + ":" + String.format("%02d", left % 60) + ".";
            out.add(new Quest("candle", REQUEST, CANDLER, Items.AIR, "Свечник", text, List.of(), where, at, 0));
        } else if (m != null && m.waitsFor(p)) {
            out.add(new Quest("candle", REQUEST, CANDLER, Items.AIR, "Свечник", "Сидит у края света и ждёт, кто подойдёт.", List.of(), "", at, 0));
        }
    }

    private static void guests(List<Quest> out, ServerPlayer p) {
        GuideEntity g = LightFolk.guide();
        if (g != null && g.isAlive() && g.step() == GuideEntity.Step.WAIT) {
            out.add(new Quest("guide", RIDDLE, GUIDE, Items.AIR, "Поводырь", "Фонари на его рогах погасли. Может, у тебя найдётся огонь?", List.of(), "", round(g.position()), 0));
        }
        Vec3 stray = Happenings.at(Happenings.Kind.STRAY);
        if (stray != null) {
            out.add(new Quest("stray", REQUEST, PICTURE, ModItems.SMOLDERING_EMBER.get(), "Заблудившийся огонёк",
                    "Подойди спокойно, и он пойдёт следом. Приведи его к Ядру. Бега он боится.", List.of(), "", round(stray), Happenings.secondsLeft()));
        }
    }

    private static void places(List<Quest> out, ServerPlayer p, WorldState s, ServerLevel level) {
        if (CoreKeys.keyNeeded(s)) {
            boolean has = p.getInventory().countItem(ModItems.CORE_KEY.get()) > 0;
            if (has) place(out, "key", ModItems.CORE_KEY.get(), "Ключ Ядра", "Ключ у тебя. Отнеси его Ядру.", s.corePos, 0);
            else if (s.keySite != null) place(out, "key", ModItems.CORE_KEY.get(), "Ключ Ядра", "Столб света во Тьме. Без Фонаря Тьмы туда не пройти. Или выкуй Ключ в Кузне.", s.keySite, 0);
        }
        Vec3 star = Happenings.at(Happenings.Kind.STAR), crack = Happenings.at(Happenings.Kind.CRACK), steps = Happenings.at(Happenings.Kind.STEPS);
        if (star != null) place(out, "star", ModItems.STAR_GLASS.get(), "Упавшая искра", "Над ней видно свет. Она остывает.", BlockPos.containing(star), Happenings.secondsLeft());
        if (crack != null) place(out, "crack", ModItems.DUSK_DUST.get(), "Трещина", "Постой рядом, пока не закроется. Вдвоём быстрее.", BlockPos.containing(crack), Happenings.secondsLeft());
        if (steps != null) place(out, "steps", Items.LEATHER_BOOTS, "Чужие следы", "Они ждут, пока за ними пойдут.", BlockPos.containing(steps), 0);
        BlockPos root = NightEvents.rootHeart();
        if (root != null) place(out, "root", ModItems.DARK_SHARD.get(), "Сердце Корня", "Уничтожь его, и Корень остановится. Вдоль корня Стена Тьмы пропускает.", root, 0);
        Tale.quest(out, s);
        Holds.quests(out, level);
    }

    static void place(List<Quest> out, String id, Item icon, String title, String text, BlockPos at, int seconds) {
        out.add(new Quest(id, PLACE, PICTURE, icon, title, text, List.of(), "", Vec3.atCenterOf(at), seconds));
    }

    /** Half a block is enough for a pointer, and one who stands still costs no packets. */
    private static Vec3 round(Vec3 v) {
        return v == null ? null : new Vec3(Mth.floor(v.x * 2) / 2.0, Mth.floor(v.y * 2) / 2.0, Mth.floor(v.z * 2) / 2.0);
    }

    // ------------------------------------------------------------------ tests

    /** For the server test, which has no players: every settler has a riddle until it gets the thing, then the next one. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        int riddles = 0, found = 0;
        for (int k = 0; k < Settlers.KINDS; k++) {
            if (!Settlers.awake(s, k)) continue;
            riddles += Settlers.riddleTest(s, k);
            if (Settlers.whereIs(s, k) != null) found++;
        }
        List<Quest> places = new ArrayList<>();
        Holds.quests(places, server.overworld());
        return "Quests: riddles " + riddles + ", found " + found + ", " + Village.questTest(s) + ", places " + places.size();
    }

    private Quests() {}
}
