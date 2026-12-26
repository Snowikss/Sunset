package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import net.minecraftforge.common.Tags;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The small light's own skill tree: three paths of four skills and two side skills, «Гостинец» and «Огненные шарики». Growing gives sparks, a spark opens a skill, and an open
 * skill then grows by itself (ranks I..V) from being used. The first skill of a path opens for free once the light has
 * seen its Keeper do that work. Any choice can be taken back without loss: the spark returns, the rank is remembered.
 * The definitions are shared with the screen.
 */
public final class WispTree {
    public enum Path {
        SENSE("Чутьё", 0xFFE8B04A, -128),
        FERVOR("Пыл", 0xFFE8704A, -90),
        WARD("Оберег", 0xFF5FC8D8, -52);

        public final String title;
        public final int color;
        /** Direction on the screen, degrees (y goes down). */
        public final double angle;

        Path(String title, int color, double angle) {
            this.title = title;
            this.color = color;
            this.angle = angle;
        }
    }

    /** base: uses needed for rank II; the next ranks take 3, 6 and 10 times that. */
    public record Skill(String id, Path path, int tier, String title, String desc, String grows, int base) {
        public Skill parent() {
            return id.equals("fetch") ? skill("ore") : id.equals("balls") ? skill("sheaf") : tier == 1 ? null : SKILLS.get(SKILLS.indexOf(this) - 1);
        }
    }

    public static final int MAX_RANK = 5;
    private static final int[] RANK_AT = {0, 1, 3, 6, 10};
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V"};
    /** Growth of the light at which each spark comes; the first one is there from the start. Enough for the whole tree. */
    private static final double[] SPARK_AT = {0, 3, 8, 15, 25, 35, 45, 55, 65, 75, 85, 95, 105, 115};

    public static final List<Skill> SKILLS = List.of(
            new Skill("ore", Path.SENSE, 1, "Нюх на руду", "Чует руду рядом и показывает к ней дорогу. Сам подаёт голос изредка, по просьбе ищет сразу. Какие руды искать, выбираешь ты в меню на R.", "находит руду", 4),
            new Skill("pull", Path.SENSE, 2, "Тёплая тяга", "Подтягивает к тебе вещи, что лежат рядом. Брошенное игроками не трогает. Присядь, чтобы не тянул.", "подтягивает вещи", 40),
            new Skill("zeal", Path.SENSE, 3, "Азарт", "Добыл руду, и огонёк ненадолго ускоряет твои руки.", "ты добываешь руду", 15),
            new Skill("vein", Path.SENSE, 4, "Щедрая жила", "Иногда руда отдаёт на одну добычу больше. С шёлковым касанием не работает.", "жила щедрится", 4),
            new Skill("dash", Path.FERVOR, 1, "Бросок", "Когда тень бьёт тебя, огонёк бросается на неё и обжигает.", "бросается на тень", 5),
            new Skill("mark", Path.FERVOR, 2, "Зоркость", "Замечает теней рядом и ненадолго подсвечивает их.", "замечает теней", 6),
            new Skill("sheaf", Path.FERVOR, 3, "Сноп искр", "Бросок задевает и соседних теней.", "искры задевают теней", 5),
            new Skill("shield", Path.FERVOR, 4, "Тёплый щит", "Когда тень ранит тебя до половины здоровья, огонёк прикрывает тебя щитом.", "прикрывает тебя", 2),
            new Skill("ward", Path.WARD, 1, "Оберег", "За Стеной твоё снаряжение искажается медленнее.", "ты бываешь за Стеной", 12),
            new Skill("home", Path.WARD, 2, "Дорога домой", "Вдали от Ядра попроси (клавиша B или меню на R), и огонёк покажет, в какой стороне дом.", "показывает дорогу", 3),
            new Skill("wick", Path.WARD, 3, "Бережный огонь", "За Стеной Фонарь Тьмы горит дольше.", "бережёт фонарь", 25),
            new Skill("warmth", Path.WARD, 4, "Тёплый бок", "В затишье понемногу лечит тебя.", "греет тебя", 12),
            // These two stand aside from the paths, so they come last.
            new Skill("fetch", Path.SENSE, 2, "Гостинец", "Сам носит мелкие подарки. А по просьбе (клавиша R) срубит дикое дерево, добудет руду или соберёт урожай. Постройки не трогает.", "приносит добычу", 3),
            new Skill("balls", Path.FERVOR, 4, "Огненные шарики", "В драке пуляет во врага шариками огня. Бьёт слабо, зато сам, и ничего не поджигает.", "попадает шариками", 12));

    // ------------------------------------------------------------------ shared with the screen

    /** Kinds of ore a Keeper can choose from. Whatever is none of these goes with the last one. */
    public static final List<String> ORES = List.of("coal", "copper", "iron", "gold", "redstone", "lapis", "diamond", "emerald", "shard");
    public static final List<String> ORES_FIRST = List.of("iron", "gold", "diamond", "emerald", "shard");
    /** Seconds between two finds it tells of by itself, and between two searches on request. */
    public static final int ORE_REST = 180, FIND_REST = 30, HOME_REST = 6;

    public static String oreKind(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(Tags.Blocks.ORES_COAL) ? "coal" : s.is(Tags.Blocks.ORES_COPPER) ? "copper" : s.is(Tags.Blocks.ORES_IRON) ? "iron" : s.is(Tags.Blocks.ORES_GOLD) ? "gold"
                : s.is(Tags.Blocks.ORES_REDSTONE) ? "redstone" : s.is(Tags.Blocks.ORES_LAPIS) ? "lapis" : s.is(Tags.Blocks.ORES_DIAMOND) ? "diamond"
                : s.is(Tags.Blocks.ORES_EMERALD) ? "emerald" : "shard";
    }

    public static void toggleOre(ServerPlayer p, String kind) {
        PlayerRecord r = WorldState.get(p.server).player(p.getUUID());
        if (!r.hasWisp || !ORES.contains(kind)) return;
        if (!r.wispOres.remove(kind)) r.wispOres.add(kind);
        WorldState.get(p.server).setDirty();
        sync(p, r, 0);
    }

    public static Skill skill(String id) {
        for (Skill s : SKILLS) if (s.id.equals(id)) return s;
        return null;
    }

    public static int rank(Skill s, double uses) {
        int rank = 1;
        for (int i = 1; i < MAX_RANK; i++) if (uses >= RANK_AT[i] * s.base) rank = i + 1;
        return rank;
    }

    /** 0..1 on the way to the next rank. */
    public static float rankProgress(Skill s, double uses) {
        int rank = rank(s, uses);
        if (rank >= MAX_RANK) return 1;
        double lo = RANK_AT[rank - 1] * s.base, hi = RANK_AT[rank] * s.base;
        return (float) Math.max(0, Math.min(1, (uses - lo) / (hi - lo)));
    }

    public static String roman(int rank) {
        return ROMAN[rank];
    }

    /** What the skill does at this rank, in numbers. */
    public static String effect(String id, int rank) {
        return switch (id) {
            case "ore" -> "Чует на " + oreRadius(rank) + " бл., светит " + oreSeconds(rank) + " с";
            case "pull" -> "Тянет с " + pullRadius(rank) + " бл.";
            case "fetch" -> "Брёвен " + woodLimit(rank) + ", руды " + mineLimit(rank) + ", грядок " + cropLimit(rank);
            case "zeal" -> "Ускорение на " + zealSeconds(rank) + " с";
            case "vein" -> "Шанс " + veinPercent(rank) + "%";
            case "dash" -> "Урон +" + (rank - 1) + ", отдых " + dashCooldown(rank) + " с";
            case "mark" -> "Видит на " + markRadius(rank) + " бл.";
            case "sheaf" -> "Задевает ещё до " + sheafTargets(rank);
            case "balls" -> "Урон " + String.format(java.util.Locale.ROOT, "%.1f", ballDamage(rank)).replace('.', ',') + ", раз в " + ballSeconds(rank) + " с";
            case "shield" -> "Отдых " + shieldCooldown(rank) + " с";
            case "ward" -> "Искажение −" + wardPercent(rank) + "%";
            case "home" -> "След на " + homeLength(rank) + " бл.";
            case "wick" -> "Экономит " + wickPercent(rank) + "%";
            case "warmth" -> "Полсердца раз в " + warmthSeconds(rank) + " с";
            default -> "";
        };
    }

    public static int oreRadius(int rank) { return 6 + rank; }
    public static int oreSeconds(int rank) { return 6 + rank * 2; }
    public static int pullRadius(int rank) { return 3 + rank; }
    public static int fetchMinutes(int rank) { return 9 - rank; }
    public static int woodLimit(int rank) { return 4 + rank * 2; }
    public static int mineLimit(int rank) { return 1 + (rank + 1) / 2; }
    /** What an errand takes out of it, of 100: the more grown and the more skilled, the less. */
    public static int errandCost(int level, int rank) { return Math.max(14, 50 - level * 5 - rank * 2); }
    /** How much of its strength comes back in a second. */
    public static double recovery(int level) { return 0.5 + 0.1 * level; }
    public static int zealSeconds(int rank) { return 3 + rank * 2; }
    public static int veinPercent(int rank) { return 4 + rank * 4; }
    public static int dashCooldown(int rank) { return 16 - rank; }
    public static int markRadius(int rank) { return 8 + rank * 2; }
    public static int sheafTargets(int rank) { return 1 + rank / 2; }
    public static float ballDamage(int rank) { return 1 + rank * 0.5F; }
    public static int ballSeconds(int rank) { return rank >= 4 ? 3 : rank >= 2 ? 4 : 5; }
    public static int cropLimit(int rank) { return 12 + rank * 4; }
    public static int shieldCooldown(int rank) { return 100 - rank * 10; }
    public static int wardPercent(int rank) { return 26 + rank * 4; }
    public static int homeLength(int rank) { return 4 + rank * 2; }
    public static int wickPercent(int rank) { return 10 + rank * 5; }
    public static int warmthSeconds(int rank) { return 11 - rank; }

    /** Whether the skill can be opened next (ignoring sparks). */
    public static boolean available(Collection<String> open, Skill s) {
        return !open.contains(s.id) && (s.tier == 1 || open.contains(s.parent().id));
    }

    /** Whether the skill can be taken back: it was bought, and nothing further on its path hangs on it. */
    public static boolean forgettable(Collection<String> open, Collection<String> free, Skill s) {
        if (!open.contains(s.id) || free.contains(s.id)) return false;
        for (Skill o : SKILLS) if (o.parent() == s && open.contains(o.id)) return false;
        return true;
    }

    // ------------------------------------------------------------------ server

    public static int sparks(PlayerRecord r) {
        if (!r.hasWisp) return 0;
        int n = 0;
        for (double at : SPARK_AT) if (r.wispXp >= at) n++;
        return Math.max(0, n - (r.wispNodes.size() - r.wispFree.size()));
    }

    /** Rank of an open skill, 0 when it is not open. */
    public static int rank(PlayerRecord r, String id) {
        if (r == null || !r.hasWisp || !r.wispNodes.contains(id)) return 0;
        return rank(skill(id), r.wispUse.getOrDefault(id, 0.0));
    }

    /** The skill did its work: it grows a little, and a new rank also feeds the light. */
    public static void used(ServerPlayer p, PlayerRecord r, String id, double amount) {
        int before = rank(r, id);
        if (before == 0 || before >= MAX_RANK) return;
        r.wispUse.merge(id, amount * (1 + Rays.stat(r, "bond") / 100.0), Double::sum);
        WorldState.get(p.server).setDirty();
        int after = rank(r, id);
        if (after > before) {
            p.sendSystemMessage(Component.literal("Огонёк набил руку: «" + skill(id).title + "» " + roman(after) + ".").withStyle(ChatFormatting.GOLD));
            Companions.wispCheer(p, r);
        }
    }

    /** The light picked up a path by watching: its first skill opens for free, already as practised as its Keeper is. */
    static boolean learn(PlayerRecord r, String id, double practice) {
        if (r.wispFree.contains(id)) return false;
        boolean fresh = r.wispNodes.add(id);
        r.wispFree.add(id); // a spark spent on it earlier comes back
        r.wispUse.merge(id, practice, Math::max);
        return fresh;
    }

    public static void unlock(ServerPlayer p, String id) {
        WorldState state = WorldState.get(p.server);
        PlayerRecord r = state.player(p.getUUID());
        Skill s = skill(id);
        if (s == null || !r.hasWisp || !available(r.wispNodes, s) || sparks(r) < 1) return;
        r.wispNodes.add(id);
        state.setDirty();
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.5F);
        p.displayClientMessage(Component.literal("Огонёк теперь умеет: " + s.title + ".").withStyle(ChatFormatting.GOLD), true);
        sync(p, r, 0);
    }

    public static void forget(ServerPlayer p, String id) {
        WorldState state = WorldState.get(p.server);
        PlayerRecord r = state.player(p.getUUID());
        Skill s = skill(id);
        if (s == null || !forgettable(r.wispNodes, r.wispFree, s)) return;
        r.wispNodes.remove(id);
        state.setDirty();
        Companions.sparksKnown(p, sparks(r));
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.7F);
        sync(p, r, 0);
    }

    public static void open(ServerPlayer p) {
        show(p, 1);
    }

    public static void openMenu(ServerPlayer p) {
        show(p, 2);
    }

    private static void show(ServerPlayer p, int what) {
        PlayerRecord r = WorldState.get(p.server).player(p.getUUID());
        if (!r.hasWisp) {
            p.displayClientMessage(Component.literal("Пока некого растить.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        sync(p, r, what);
    }

    static void announceSparks(ServerPlayer p, int n) {
        p.sendSystemMessage(Component.literal("Огонёк готов научиться новому (" + n + "). ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[Древо Огонька · U]").setStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core wisp")))));
    }

    public static void sync(ServerPlayer p, PlayerRecord r, int open) {
        Map<String, Float> uses = new HashMap<>();
        r.wispUse.forEach((k, v) -> uses.put(k, v.floatValue()));
        Net.to(p, new WispPacket(r.hasWisp ? Companions.wispLevel(r) : 0, Companions.wispProgress(r), sparks(r),
                new ArrayList<>(r.wispNodes), new ArrayList<>(r.wispFree), uses, r.wispWear, new ArrayList<>(r.wispOres), (int) Math.round(100 - r.wispTired), open));
    }

    /** Server console check: plays a made-up Keeper through the whole tree and a save. */
    public static String selfTest() {
        PlayerRecord r = new PlayerRecord(new java.util.UUID(0, 1));
        r.hasWisp = true;
        if (sparks(r) != 1) return "Wisp tree test: FAILED, sparks at start " + sparks(r);
        r.wispNodes.add("ore");
        if (sparks(r) != 0) return "Wisp tree test: FAILED, spark not spent";
        learn(r, "ore", 3);
        if (sparks(r) != 1) return "Wisp tree test: FAILED, spark not returned";
        r.wispXp = 1000;
        int opened = 1;
        for (Skill s : SKILLS) {
            if (r.wispNodes.contains(s.id)) continue;
            if (!available(r.wispNodes, s) || sparks(r) < 1) return "Wisp tree test: FAILED at " + s.id;
            r.wispNodes.add(s.id);
            opened++;
        }
        if (forgettable(r.wispNodes, r.wispFree, skill("mark")) || !forgettable(r.wispNodes, r.wispFree, skill("shield"))) {
            return "Wisp tree test: FAILED, taking back";
        }
        r.wispUse.put("dash", 5.0 * 6);
        r.wispWear = WispWearItem.CROWN;
        PlayerRecord b = PlayerRecord.load(r.save());
        boolean same = b.wispNodes.equals(r.wispNodes) && b.wispFree.equals(r.wispFree) && b.wispUse.equals(r.wispUse) && b.wispWear == r.wispWear;
        return "Wisp tree test: opened " + opened + ", dash rank " + rank(b, "dash") + ", saved " + same;
    }

    private WispTree() {}
}
