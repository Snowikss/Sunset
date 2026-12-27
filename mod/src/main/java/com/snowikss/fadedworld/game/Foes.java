package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.FoesPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SPOILERS. The journal of enemies: a page for each kind opens at the first kill and tells what is known about it. */
public final class Foes {
    /** @param tip how to deal with it, already in the words of one who has done it */
    public record Page(String text, String tip) {}

    /** Kinds that count for "written down: n of all", in the order of the journal. */
    private static final Map<String, Page> OURS = new LinkedHashMap<>();
    private static final Map<String, Page> OTHERS = new HashMap<>();
    private static final Page PLAIN = new Page("Тварь старого мира. Тьма её не создавала, но и прогонять не стала.", "Обычный клинок с ней справляется.");
    /** Those who fought beside the killer get the page too. */
    private static final double NEAR = 24;

    static {
        OURS.put("fadedworld:whisperer", new Page("Стоит на границе света и смотрит. Сам не нападает, но гасит факелы.", "Исчезает, стоит посмотреть на него или посветить. Бей сразу."));
        OURS.put("fadedworld:weeper", new Page("Идёт следом и плачет. Потом срывается с места.", "Замирает, пока на неё смотришь и светишь ей в лицо."));
        OURS.put("fadedworld:glutton", new Page("Медленная гора с толстой шкурой.", "Свет заставляет её раскрыть брюхо. Там она мягкая."));
        OURS.put("fadedworld:folded", new Page("Двигается, только когда на него не смотрят. Вреда от него самого нет.", "Не своди с него глаз, и он не сдвинется."));
        OURS.put("fadedworld:dustling", new Page("Расправляет крылья и прыгает. Крылья и есть предупреждение.", "Шагни в сторону: после промаха она беззащитна. Огня и вспышек боится."));
        OURS.put("fadedworld:skulker", new Page("Ходит стаей и кусает со спины.", "Терпеть не может, когда на него смотрят. Прижмись спиной к стене."));
        OURS.put("fadedworld:sooter", new Page("Держится поодаль и плюётся сажей.", "Ком летит медленно, его можно отбить обратно. Вспышка его душит."));
        OURS.put("fadedworld:mother_moth", new Page("Хозяйка большого зала. Летит на свет.", "Горящая чаша манит её сильнее фонаря. Пока она у чаши, бей."));
        OURS.put("fadedworld:deaf_ringer", new Page("Ничего не слышит, но чувствует шаги.", "Удар в колокол уводит его в сторону. Стой тихо."));
        OURS.put("fadedworld:extinct", new Page("Когда-то он тоже горел.", "Встаёт на колено, когда вокруг горит достаточно старых чаш."));
        OTHERS.put("fadedworld:knocker", new Page("Стучит за камнем. Кто обернулся вовремя, тот его увидел.", "Обернись, когда услышишь."));
        OTHERS.put("minecraft:zombie", new Page("Мертвец из старого мира. Медленный, но упрямый.", "Днём горит. Толпой опаснее, чем кажется."));
        OTHERS.put("minecraft:skeleton", new Page("Стреляет издалека и отступает.", "Щит и угол стены. Днём горит."));
        OTHERS.put("minecraft:creeper", new Page("Подходит молча. Потом шипит.", "Ударь и отойди на пару шагов."));
        OTHERS.put("minecraft:spider", new Page("Лазает по стенам. Днём не трогает первым.", "Держи крышу над головой."));
        OTHERS.put("minecraft:enderman", new Page("Не любит чужих взглядов.", "Под низким потолком ему тебя не достать."));
    }

    public static Page page(String id) {
        return OURS.getOrDefault(id, OTHERS.getOrDefault(id, PLAIN));
    }

    /** The place in the journal: ours in their order, the rest after them. */
    public static int order(String id) {
        int i = List.copyOf(OURS.keySet()).indexOf(id);
        return i < 0 ? OURS.size() : i;
    }

    public static boolean ours(String id) {
        return OURS.containsKey(id);
    }

    public static int all() {
        return OURS.size();
    }

    // ------------------------------------------------------------------ the server

    /** Somebody died of a player's hand. The beasts of the halls never die in the usual way: they call written() themselves. */
    static void killed(ServerPlayer killer, LivingEntity e) {
        if (!(e instanceof Enemy)) return;
        for (ServerPlayer p : killer.serverLevel().players()) {
            if (p == killer || !p.isSpectator() && p.distanceToSqr(e) < NEAR * NEAR) written(p, e);
        }
    }

    public static void written(ServerPlayer p, LivingEntity e) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        String id = EntityType.getKey(e.getType()).toString();
        boolean first = r.foes.merge(id, 1, Integer::sum) == 1;
        s.setDirty();
        Net.to(p, new FoesPacket(new HashMap<>(r.foes), first ? id : ""));
    }

    static void onLogin(ServerPlayer p) {
        Net.to(p, new FoesPacket(new HashMap<>(WorldState.get(p.server).player(p.getUUID()).foes), ""));
    }

    /** Every page belongs to a living kind. */
    public static String selfTest(ServerLevel level) {
        int real = 0;
        for (String id : OURS.keySet()) if (EntityType.byString(id).filter(t -> t.create(level) instanceof Enemy).isPresent()) real++;
        return "Foes: " + real + " of " + OURS.size() + ", first " + EntityType.getKey(ModEntities.WHISPERER.get());
    }

    private Foes() {}
}
