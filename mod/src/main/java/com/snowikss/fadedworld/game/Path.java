package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The goal of the Epoch and the steps to it, as cards of the quest screen. It only shows what other systems already
 * hold: ignitions, the Core Key, the Citadels. The step to do now comes first, then those ahead, then those behind.
 */
public final class Path {
    /** From this ignition on the Core knows where the Citadels stand. */
    static final int CITADELS_FROM = 3;
    private static final String FAR = "Ещё впереди", DONE = "Сделано";
    private static final String TOLD = "goalTold", TOLD_CITADELS = "goalCitadelsTold";
    private static int calm;

    static int ignitions() {
        return CoreManager.radii().size() - 1;
    }

    private static boolean citadelsKnown(WorldState s) {
        int needed = Config.CITADEL_STAGE.get();
        return s.stage >= Math.min(needed < 0 ? CITADELS_FROM : Math.min(CITADELS_FROM, needed), ignitions());
    }

    /** The next ignition is paid for with a deed in the Darkness, so it takes fewer sparks. */
    static boolean deedStage(WorldState s) {
        return Config.KEY_STAGES.get().contains(s.stage) || Config.CITADELS.get() && s.stage == Config.CITADEL_STAGE.get();
    }

    /** The Core waits for the first retaken Citadel. */
    static boolean citadelNeeded(WorldState s) {
        int from = Config.CITADEL_STAGE.get();
        return Config.CITADELS.get() && from >= 0 && s.phase == Phase.GATHERING && s.stage >= from && Citadels.everTaken(s) == 0;
    }

    /** Everything this Epoch asks for is done, the very end included. */
    static boolean complete(WorldState s) {
        return ready(s) && (!Config.FINALE.get() || Finale.done(s));
    }

    /** All ignitions and all Citadels are behind. */
    static boolean ready(WorldState s) {
        return s.phase == Phase.CHAPTER_DONE && (!Config.CITADELS.get() || Citadels.everTaken(s) >= Citadels.count());
    }

    // ------------------------------------------------------------------ the cards

    static void quests(List<Quests.Quest> out, ServerPlayer p, WorldState s, ServerLevel level) {
        List<Quests.Quest> now = new ArrayList<>(), ahead = new ArrayList<>(), behind = new ArrayList<>();
        boolean citadels = Config.CITADELS.get();
        int all = ignitions(), stage = Math.min(s.stage, all);
        String count = stage + "/" + all + (citadels ? " и " + Citadels.everTaken(s) + "/" + Citadels.count() : "");
        boolean complete = complete(s);
        out.add(card("goal", complete ? Quests.GOAL_DONE : Quests.GOAL, ModItems.CORE.get(), "Первая Эпоха: вернуть свет",
                complete ? "Ядро горит, Цитадели пали. Первая Эпоха пройдена."
                        : "Разжечь Ядро " + all + " раза" + (citadels ? " и отбить у Тьмы " + Citadels.count() + " Цитадели" : "") + ". Уже есть: " + count + ".",
                complete ? DONE : "", null, 0));

        boolean needsKey = CoreKeys.keyNeeded(s);
        key(needsKey ? now : s.keysInserted > 0 ? behind : ahead, p, s);
        ignition(now, behind, p, s, all);
        lantern(now, ahead, behind, p, s, needsKey);
        if (citadels) citadels(now, ahead, behind, p, s, level);
        if (Config.FINALE.get()) last(now, ahead, behind, p, s);

        out.addAll(now);
        out.addAll(ahead);
        out.addAll(behind);
    }

    private static void ignition(List<Quests.Quest> now, List<Quests.Quest> behind, ServerPlayer p, WorldState s, int all) {
        if (s.phase == Phase.CHAPTER_DONE) {
            behind.add(card("goal_fire", Quests.GOAL_DONE, ModItems.SMOLDERING_EMBER.get(), "Разжечь Ядро", "Ядро горит в полную силу.", DONE, null, 0));
            return;
        }
        String title = "Разжечь Ядро (" + (s.stage + 1) + " из " + all + ")";
        String gives = "Свет дойдёт до " + CoreManager.radii().get(Math.min(s.stage + 1, all)) + " блоков от Ядра, и оно научит новому. Смотри Книгу Хранителя.";
        if (s.phase == Phase.IGNITING) {
            now.add(card("goal_fire", Quests.GOAL, ModItems.SMOLDERING_EMBER.get(), title, "Ядро разгорается. Не пускай теней в круг. Уголь и убитые тени ускорят его.",
                    gives, s.corePos, Math.max(0, s.ignitionTotalTicks - s.ignitionTicks) / 20));
            return;
        }
        MinecraftServer server = p.server;
        PlayerRecord r = s.player(p.getUUID());
        double cost = CoreManager.stageCost(server, s);
        boolean ready = CoreManager.ignitionReady(server, s);
        String text;
        if (ready) text = r.sealed ? "Твоя печать уже стоит. Ядро ждёт остальных." : "Всё готово. Коснись Ядра пустой рукой.";
        else if (s.stagePoints < cost - 0.001) text = "Искры: " + CoreManager.fmt(s.stagePoints) + " из " + CoreManager.fmt(cost) + ". Их дают задание Ядра и уголь, железо, камень, дерево.";
        else if (r.hasTask() && !r.taskComplete()) text = "Искр хватает. Осталось твоё задание Ядра.";
        else if (CoreKeys.keyNeeded(s)) text = "Искр хватает. Не хватает Ключа Ядра.";
        else if (citadelNeeded(s)) text = "Искр хватает. Теперь дело: отбейте у Тьмы одну Цитадель.";
        else text = "Искр хватает. Осталось задание напарника, его можно покрыть.";
        now.add(card("goal_fire", Quests.GOAL, ModItems.SMOLDERING_EMBER.get(), title, text, gives, ready ? s.corePos : null, 0));
    }

    private static void lantern(List<Quests.Quest> now, List<Quests.Quest> ahead, List<Quests.Quest> behind, ServerPlayer p, WorldState s, boolean needsKey) {
        Item it = ModItems.DARK_LANTERN.get();
        boolean have = p.getInventory().countItem(it) > 0 || p.getStats().getValue(Stats.ITEM_CRAFTED.get(it)) > 0;
        String title = "Выйти за Стену";
        if (have) behind.add(card("goal_wall", Quests.GOAL_DONE, it, title, "Пока горит Фонарь Тьмы, Стена пропускает.", DONE, null, 0));
        else if (s.stage < 1) ahead.add(card("goal_wall", Quests.GOAL_AHEAD, it, title, "Сначала Ядро должно разгореться хотя бы раз.", FAR, null, 0));
        else {
            Quests.Quest q = new Quests.Quest("goal_wall", Quests.GOAL, Quests.PICTURE, it, title, "Собери Фонарь Тьмы. Осколки лежат в руде Тьмы у края света.",
                    List.of(need(p, ModItems.DARK_SHARD.get(), "осколки Тьмы", 3), need(p, net.minecraft.world.item.Items.LANTERN, "фонарь", 1),
                            need(p, net.minecraft.world.item.Items.IRON_NUGGET, "самородок", 1)), "", null, 0);
            // without the lantern there is no way to the Key
            if (needsKey) now.add(0, q);
            else now.add(q);
        }
    }

    private static Quests.Need need(ServerPlayer p, Item it, String name, int n) {
        return new Quests.Need(it, name, p.getInventory().countItem(it), n);
    }

    private static void key(List<Quests.Quest> to, ServerPlayer p, WorldState s) {
        Item it = ModItems.CORE_KEY.get();
        if (CoreKeys.keyNeeded(s)) {
            boolean has = p.getInventory().countItem(it) > 0;
            to.add(card("key", Quests.GOAL, it, "Ключ Ядра", has ? "Ключ у тебя. Отнеси его Ядру."
                    : "Лежит под столбом света за Стеной, его стерегут. Или выкуй Ключ в Кузне.", "", has || s.keySite == null ? s.corePos : s.keySite, 0));
            return;
        }
        int next = nextKey(s);
        if (s.keysInserted > 0) to.add(card("goal_key", Quests.GOAL_DONE, it, "Ключ Ядра", "Ключ вставлен. Безопасная зона стала шире.", DONE, null, 0));
        else if (next >= 0) to.add(card("goal_key", Quests.GOAL_AHEAD, it, "Ключ Ядра", "Понадобится перед разжиганием номер " + (next + 1) + ". За ним придётся идти во Тьму.", FAR, null, 0));
    }

    /** The ignition (from 0) before which the next Key will be asked for, or -1 when this Epoch needs no more. */
    private static int nextKey(WorldState s) {
        int best = -1;
        for (Integer k : Config.KEY_STAGES.get()) if (k > s.stage && k < ignitions() && (best < 0 || k < best)) best = k;
        return best;
    }

    private static void citadels(List<Quests.Quest> now, List<Quests.Quest> ahead, List<Quests.Quest> behind, ServerPlayer p, WorldState s, ServerLevel level) {
        Item it = ModItems.SIEGE_BEACON.get();
        List<Quests.Quest> left = new ArrayList<>();
        for (int i = 0; i < Citadels.count(); i++) {
            String id = "goal_citadel" + i, title = "Цитадель Тьмы (" + (i + 1) + " из " + Citadels.count() + ")";
            if (Citadels.everTaken(s, i)) {
                behind.add(card(id, Quests.GOAL_DONE, it, title, "Отбита.", DONE, null, 0));
            } else if (citadelsKnown(s)) {
                boolean has = p.getInventory().countItem(it) > 0;
                left.add(card(id, Quests.GOAL, it, title, has ? "Маяк у тебя. Поставь его на сердце Цитадели и держись: пойдут волны, потом Страж."
                        : "Сделай Осадный маяк (рецепт в Книге Хранителя) и поставь на её сердце. Нужен Фонарь Тьмы.", "", Citadels.whereIs(level, s, i), 0));
            }
        }
        left.sort(java.util.Comparator.comparingDouble(q -> q.at().distanceToSqr(s.corePos.getX(), q.at().y, s.corePos.getZ())));
        if (citadelNeeded(s)) now.addAll(0, left);     // the ignition waits for one of them
        else now.addAll(left);
        if (!citadelsKnown(s) && Citadels.everTaken(s) < Citadels.count()) {
            ahead.add(card("goal_citadels", Quests.GOAL_AHEAD, it, "Цитадели Тьмы",
                    "Их три, далеко за Стеной. Ядро укажет дорогу после разжигания номер " + Math.min(CITADELS_FROM, ignitions()) + ".", FAR, null, 0));
        }
    }

    /** What is behind the door is not told. */
    private static void last(List<Quests.Quest> now, List<Quests.Quest> ahead, List<Quests.Quest> behind, ServerPlayer p, WorldState s) {
        Item it = ModItems.CORE_LENS.get();
        if (Finale.done(s)) behind.add(card("goal_last", Quests.GOAL_DONE, it, "Дверь у Ядра", "За ней стало тихо.", DONE, null, 0));
        else if (Finale.open(s)) now.add(0, card("goal_last", Quests.GOAL, it, "Дверь у Ядра", "Соберись и войди: встань в дверь и присядь. Потерять там ничего нельзя, раны того, кто внутри, не заживут.", "", Finale.door(p.server, s), 0));
        else ahead.add(card("goal_last", Quests.GOAL_AHEAD, it, "?", "Когда всё остальное будет сделано, Ядро скажет само.", FAR, null, 0));
    }

    private static Quests.Quest card(String id, int look, Item icon, String title, String text, String where, BlockPos at, int seconds) {
        return new Quests.Quest(id, look, Quests.PICTURE, icon, title, text, List.of(), where, at == null ? null : Vec3.atCenterOf(at), seconds);
    }

    // ------------------------------------------------------------------ the Core says it aloud

    /** Once per world each: what all this is for, and later that the Citadels are on the map. */
    static void everySecond(MinecraftServer server, WorldState s) {
        String flag = !s.citadels.getBoolean(TOLD) ? TOLD : Config.CITADELS.get() && citadelsKnown(s) && !s.citadels.getBoolean(TOLD_CITADELS) ? TOLD_CITADELS : null;
        if (flag == null || s.phase == Phase.IGNITING || NightEvents.isActive() || server.getPlayerList().getPlayers().isEmpty()) {
            calm = 0;
            return;
        }
        // after the Core has finished what it was saying about the ignition and the new task
        if (++calm < 45) return;
        calm = 0;
        s.citadels.putBoolean(flag, true);
        s.setDirty();
        boolean first = flag.equals(TOLD);
        if (!first || Config.CITADELS.get()) CoreManager.sayAll(server, first ? "goal.first" : "goal.citadels", Map.of());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal(first ? "Цель Эпохи и путь к ней: " : "Ядро указало дорогу к Цитаделям: ").withStyle(ChatFormatting.GOLD)
                    .append(Component.keybind("key.fadedworld.quests").withStyle(ChatFormatting.YELLOW)));
        }
    }

    /** The last ignition or the last Citadel is behind: either the end, or a word about what still stands. */
    static void milestone(MinecraftServer server, WorldState s) {
        if (complete(s)) {
            CoreManager.sayAll(server, "chapter.done", Map.of());
            s.addJournal("Первая Эпоха пройдена.");
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.literal("Первая Эпоха пройдена.").withStyle(ChatFormatting.GOLD));
            }
        } else if (s.phase == Phase.CHAPTER_DONE && !ready(s)) {
            CoreManager.sayAll(server, "goal.left", Map.of());
        }
    }

    // ------------------------------------------------------------------ tests

    /** For the server test, which has no players: the places, the flags and the lines. */
    static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        int places = 0;
        for (int i = 0; i < Citadels.count(); i++) if (Citadels.whereIs(server.overworld(), s, i) != null) places++;
        boolean lines = Lines.INSTANCE.has("goal.first") && Lines.INSTANCE.has("goal.citadels") && Lines.INSTANCE.has("goal.left");
        int stage = s.stage;
        Phase phase = s.phase;
        s.phase = Phase.GATHERING;
        s.stage = 3;
        boolean needed = citadelNeeded(s) && deedStage(s);
        double cost = CoreManager.stageCost(server, s) / (Config.BASE_COST.get() * Math.pow(Config.COST_GROWTH.get(), 3) * 0.6);
        s.stage = 1;
        boolean free = !citadelNeeded(s) && !deedStage(s);
        s.stage = stage;
        s.phase = phase;
        return "Path: deed " + needed + " " + free + ", cost " + CoreManager.fmt(cost) + ", ignitions " + ignitions() + ", citadels " + places + ", lines " + lines + ", complete " + complete(s);
    }

    private Path() {}
}
