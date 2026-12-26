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
 * The small light's own skill tree. Every class has a tree of its own: four paths and, between them, a side skill or two; those without a class
 * have a common one. Growing gives sparks, a spark opens a skill, and an open skill then grows by itself (ranks I..VII) from being used.
 * The first skill of a path opens for free once the light has seen its Keeper do that work. Any choice can be taken back without loss: the spark
 * returns, the rank is remembered. It is remembered through a change of class too, even for skills the new tree does not have.
 * On top of the tree each class has a key skill the light is born with. The definitions are shared with the screen.
 */
public final class WispTree {
    /** Places in every tree; what a place is called depends on the tree. The body shows the first three, see EmberWisp.learned. */
    public enum Path {
        SENSE(0xFFE8B04A, -141),
        FERVOR(0xFFE8704A, -73),
        WARD(0xFF5FC8D8, -39),
        BLAZE(0xFFFF9A3C, -107);

        public final int color;
        /** Direction on the screen, degrees (y goes down). */
        public final double angle;

        Path(int color, double angle) {
            this.color = color;
            this.angle = angle;
        }
    }

    /**
     * base: uses needed for rank II; the next ranks take 3, 6, 10, 18 and 30 times that.
     * from: the skill before it, null for the first of a path. side: stands beside its path, not on it.
     */
    public record Skill(String id, Path path, int tier, String from, boolean side, String title, String desc, String grows, int base) {}

    /** titles: names of the paths in the order of {@link Path}. key: the skill it is born with, null when there is none. */
    public record Tree(String kind, List<String> titles, Skill key, List<Skill> skills) {
        public Skill skill(String id) {
            for (Skill s : skills) if (s.id.equals(id)) return s;
            return null;
        }

        /** The first skill of a path. */
        public Skill root(Path p) {
            for (Skill s : skills) if (s.path == p && s.tier == 1) return s;
            return null;
        }

        public String title(Path p) {
            return titles.get(p.ordinal());
        }

        public int color(Path p) {
            return switch (kind) {
                case "shadow" -> p == Path.WARD ? 0xFFA878F0 : p.color;
                case "binder" -> p == Path.BLAZE ? 0xFF6CCF5A : p == Path.FERVOR ? 0xFFA6BE4A : p.color;
                case "light" -> p == Path.FERVOR ? 0xFFFFD25C : p.color;
                default -> p.color;
            };
        }
    }

    public static final int MAX_RANK = 7;
    private static final int[] RANK_AT = {0, 1, 3, 6, 10, 18, 30};
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII"};
    /** Growth of the light at which each spark comes; the first one is there from the start. Enough for a whole tree. */
    private static final double[] SPARK_AT = {0, 3, 8, 15, 25, 35, 45, 55, 65, 75, 85, 95, 105, 115, 125, 135, 145, 155};

    /** Everything a small light can learn, whichever tree it stands in: the words and how fast it grows. */
    private record Def(String id, String title, String desc, String grows, int base) {}

    private static final List<Def> DEFS = List.of(
            new Def("ore", "Нюх на руду", "Чует руду рядом и показывает к ней дорогу. Сам подаёт голос изредка, по просьбе ищет сразу. Какие руды искать, выбираешь ты в меню на R.", "находит руду", 4),
            new Def("pull", "Тёплая тяга", "Подтягивает к тебе вещи, что лежат рядом. Брошенное игроками не трогает. Присядь, чтобы не тянул.", "подтягивает вещи", 40),
            new Def("zeal", "Азарт", "Добыл руду, и огонёк ненадолго ускоряет твои руки.", "ты добываешь руду", 15),
            new Def("vein", "Щедрая жила", "Иногда руда отдаёт на одну добычу больше. С шёлковым касанием не работает.", "жила щедрится", 4),
            new Def("fetch", "Гостинец", "Сам носит мелкие подарки. А по просьбе срубит дикое дерево, добудет руду или соберёт урожай. Постройки не трогает.", "приносит добычу", 3),
            new Def("balls", "Огненный плевок", "Издали плюётся во врага огнём. Ничего вокруг не поджигает.", "попадает плевком", 12),
            new Def("ram", "С разбегу", "Враг подошёл близко, и огонёк с разгона влетает прямо в него и поджигает.", "влетает во врагов", 8),
            new Def("heat", "Белый жар", "Любой его удар по врагу становится сильнее.", "бьёт врагов", 25),
            new Def("burn", "Долгий ожог", "Кого он поджёг, тот горит дольше.", "поджигает врагов", 10),
            new Def("dash", "Бросок", "Когда тень бьёт тебя, огонёк тут же бросается на неё и обжигает.", "бросается на тень", 5),
            new Def("mark", "Зоркость", "Замечает теней рядом и ненадолго подсвечивает их.", "замечает теней", 6),
            new Def("sheaf", "Сноп искр", "Бросок и таран задевают и соседних врагов.", "искры задевают врагов", 5),
            new Def("finish", "Добивание", "Раненого врага огонёк бьёт заметно больнее.", "бьёт раненых", 8),
            new Def("shield", "Тёплый щит", "Тень ранила тебя до половины здоровья, и огонёк прикрывает тебя: сверху ложатся золотые сердца.", "прикрывает тебя", 2),
            new Def("mail", "Тёплая броня", "Часть каждого удара тени огонёк берёт на себя. Сердца в этот миг обводит пламя.", "принимает удары", 12),
            new Def("saver", "Последняя искра", "Быстрее собирается с силами, чтобы снова спасти тебя от смертельного удара.", "ты дерёшься с тенями", 12),
            new Def("dome", "Купол", "Нерушимый свет держится дольше и накрывает друзей рядом.", "накрывает тебя светом", 2),
            new Def("ward", "Оберег", "За Стеной твоё снаряжение искажается медленнее.", "ты бываешь за Стеной", 12),
            new Def("home", "Дорога домой", "Вдали от Ядра попроси (клавиша B или меню на R), и огонёк покажет, в какой стороне дом.", "показывает дорогу", 3),
            new Def("wick", "Бережный огонь", "За Стеной Фонарь Тьмы горит дольше.", "бережёт фонарь", 25),
            new Def("warmth", "Тёплый бок", "В затишье лечит тебя.", "греет тебя", 12),
            new Def("glow", "Дальний свет", "Во Тьме светит дальше, и темнота отступает от тебя на лишние шаги.", "ты бываешь за Стеной", 12),
            new Def("stash", "Чужие тайники", "За Стеной чует сундуки неподалёку и показывает к ним дорогу.", "находит тайник", 2),
            new Def("aura", "Круг тепла", "Быстрее снимает искажение и озабоченность со всех, кто стоит в свете Ядра.", "греет вас у Ядра", 40),
            new Def("bless", "Белый удар", "Сила для последнего удара держится дольше, а огонёк раньше готов её повторить.", "отдаёт тебе силу", 1),
            new Def("grow", "Подпёк", "Рядом с тобой посевы растут быстрее.", "греет грядки", 60),
            new Def("rich", "Щедрая грядка", "Собирая урожай, иногда приносит вдвое больше.", "грядка щедрится", 6),
            new Def("trees", "Лесоруб", "За один раз приносит больше брёвен.", "приносит дерево", 3),
            new Def("feast", "Сытный дымок", "Принёс урожай и заодно накормил тебя.", "кормит тебя", 3),
            new Def("thorn", "Колючая кора", "Шипы держатся на тебе дольше и возвращаются быстрее.", "одевает тебя в шипы", 4),
            new Def("prick", "Острые шипы", "Шипы колют больнее.", "шипы колют врагов", 10),
            new Def("petal", "Лепесток", "Держишь в руке цветок или другую зелень, и огонёк лечит ещё быстрее.", "лечит через цветок", 20),
            new Def("k_shadow", "Ночник", "Он сам просится в темноту и не боится её. За Стеной раздвигает мрак вокруг тебя, без просьб и без отдыха.", "", 1),
            new Def("k_light", "Нерушимый свет", "Клавиша Z: несколько секунд тебя не берёт никакой удар. А раз в пару минут сам спасает от смертельного.", "", 1),
            new Def("k_keeper", "Отданный огонь", "Клавиша Z в свете Ядра: лечит тебя целиком, и следующий удар твоей руки станет для врага последним. Потом огонёк минуту серый и ничего не может. За Стену он не ходит, зато сам снимает со всех вокруг искажение и озабоченность.", "", 1),
            new Def("k_binder", "Живой огонь", "Рубит и собирает урожай без усталости. Лечит, пока держишь в руке цветок, даже во Тьме. Ударят тебя, и ты оденешься в шипы. Сам не дерётся.", "", 1));

    private static final List<String> SENSE = List.of("ore", "pull", "zeal", "vein", "+fetch<ore");

    private static final List<Tree> TREES = List.of(
            tree("", List.of("Чутьё", "Пыл", "Оберег", "Пламя"), SENSE, List.of("dash", "mark", "sheaf", "shield"), List.of("ward", "home", "wick", "warmth"), List.of("balls", "ram", "heat", "burn")),
            tree("light", List.of("Чутьё", "Заслон", "Оберег", "Пламя"), SENSE, List.of("shield", "mail", "saver", "dome", "+dash<shield"), List.of("ward", "home", "wick", "warmth"), List.of("balls", "ram", "heat", "burn")),
            tree("shadow", List.of("Чутьё", "Охота", "Тропа", "Пламя"), SENSE, List.of("dash", "mark", "sheaf", "finish"), List.of("glow", "home", "stash", "warmth", "+wick<glow"), List.of("balls", "ram", "heat", "burn")),
            tree("keeper", List.of("Чутьё", "Дозор", "Очаг", "Пламя"), SENSE, List.of("dash", "mark", "sheaf", "shield"), List.of("aura", "mail", "warmth", "bless"), List.of("balls", "ram", "heat", "burn")),
            tree("binder", List.of("Чутьё", "Шипы", "Оберег", "Сад"), SENSE, List.of("thorn", "prick", "mail", "shield"), List.of("ward", "home", "petal", "warmth", "+wick<ward"), List.of("grow", "rich", "trees", "feast")));

    /** Lists of ids by path, each following the one before; «+id<from» is a side skill. */
    private static Tree tree(String kind, List<String> titles, List<String> sense, List<String> fervor, List<String> ward, List<String> blaze) {
        List<Skill> all = new ArrayList<>();
        List<List<String>> paths = List.of(sense, fervor, ward, blaze);
        for (Path p : Path.values()) {
            String from = null;
            int tier = 1;
            for (String id : paths.get(p.ordinal())) {
                int mark = id.indexOf('<');
                if (mark > 0) all.add(make(id.substring(1, mark), p, 2, id.substring(mark + 1), true));
                else {
                    all.add(make(id, p, tier++, from, false));
                    from = id;
                }
            }
        }
        return new Tree(kind, titles, kind.isEmpty() ? null : make("k_" + kind, Path.WARD, 0, null, true), List.copyOf(all));
    }

    private static Skill make(String id, Path p, int tier, String from, boolean side) {
        for (Def d : DEFS) if (d.id.equals(id)) return new Skill(id, p, tier, from, side, d.title, d.desc, d.grows, d.base);
        throw new IllegalArgumentException(id);
    }

    /** The tree of a class, the common one for no class or an unknown one. */
    public static Tree tree(String kind) {
        for (Tree t : TREES) if (t.kind.equals(kind)) return t;
        return TREES.get(0);
    }

    public static Tree tree(PlayerRecord r) {
        return tree(r.rayClass);
    }

    /** 0 for no class, else the place of the class among {@link Rays.Branch} plus one: the colour of the light. */
    public static int hue(String kind) {
        Rays.Branch b = Rays.Branch.of(kind);
        return b == null ? 0 : b.ordinal() + 1;
    }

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

    /** The skill in whichever tree has it: its words and its growth are the same everywhere. */
    public static Skill skill(String id) {
        for (Tree t : TREES) {
            if (t.key != null && t.key.id.equals(id)) return t.key;
            Skill s = t.skill(id);
            if (s != null) return s;
        }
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
            case "balls" -> "Урон " + num(ballDamage(rank)) + ", раз в " + ballSeconds(rank) + " с";
            case "ram" -> "Урон " + num(ramDamage(rank)) + ", раз в " + num(ramSeconds(rank)) + " с";
            case "heat" -> "Урон огонька +" + heatPercent(rank) + "%";
            case "burn" -> "Ожог длится " + burnSeconds(rank) + " с";
            case "dash" -> "Урон " + num(dashDamage(rank)) + ", отдых " + dashCooldown(rank) + " с";
            case "mark" -> "Видит на " + markRadius(rank) + " бл.";
            case "sheaf" -> "Задевает ещё до " + sheafTargets(rank);
            case "finish" -> "Раненым урон +" + finishPercent(rank) + "%";
            case "shield" -> "Золотых сердец " + shieldHearts(rank) + ", отдых " + shieldCooldown(rank) + " с";
            case "mail" -> "Берёт на себя " + mailPercent(rank) + "%";
            case "saver" -> "Спасает раз в " + saverSeconds(rank) + " с";
            case "dome" -> "Держится " + num(domeTicks(rank) / 20F) + " с, друзьям на " + domeRadius(rank) + " бл.";
            case "ward" -> "Искажение −" + wardPercent(rank) + "%";
            case "home" -> "След на " + homeLength(rank) + " бл.";
            case "wick" -> "Экономит " + wickPercent(rank) + "%";
            case "warmth" -> "Сердце раз в " + warmthSeconds(rank) + " с";
            case "glow" -> "Светит дальше на " + glowBlocks(rank) + " бл.";
            case "stash" -> "Чует на " + stashRadius(rank) + " бл., отдых " + stashSeconds(rank) + " с";
            case "aura" -> "Быстрее на " + auraPercent(rank) + "%";
            case "bless" -> "Сила держится " + blessSeconds(rank) + " с, отдых " + blessRest(rank) + " с";
            case "grow" -> "Греет на " + growRadius(rank) + " бл.";
            case "rich" -> "Шанс " + richPercent(rank) + "%";
            case "trees" -> "Брёвен ещё +" + treesMore(rank);
            case "feast" -> "Сытость +" + feastFood(rank);
            case "thorn" -> "Держатся " + thornSeconds(rank) + " с, отдых " + thornRest(rank) + " с";
            case "prick" -> "Урон " + num(prickDamage(rank));
            case "petal" -> "Полсердца раз в " + petalSeconds(rank) + " с";
            case "k_shadow" -> "Работает всегда";
            case "k_light" -> "Отдых " + KEY_LIGHT_REST + " с";
            case "k_keeper" -> "Отдых " + blessRest(0) + " с, из них минуту он серый";
            case "k_binder" -> "Отдых между делами " + GARDEN_REST + " с";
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
    public static int cropLimit(int rank) { return 12 + rank * 4; }

    private static String num(float v) {
        return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v).replace('.', ',');
    }

    // Blows of the light. All of them also grow with its own steps and with «Белый жар», see Companions.blow.
    public static float ballDamage(int rank) { return 2.5F + rank * 0.75F; }
    public static int ballSeconds(int rank) { return rank >= 5 ? 3 : rank >= 2 ? 4 : 5; }
    public static float ramDamage(int rank) { return 4 + rank; }
    public static float ramSeconds(int rank) { return 8 - rank * 0.5F; }
    public static float dashDamage(int rank) { return 3 + rank; }
    public static int dashCooldown(int rank) { return 16 - rank; }
    public static int heatPercent(int rank) { return rank * 8; }
    /** 0: without the skill. */
    public static int burnSeconds(int rank) { return 3 + rank; }
    public static int finishPercent(int rank) { return 25 + rank * 15; }
    public static int markRadius(int rank) { return 8 + rank * 2; }
    public static int sheafTargets(int rank) { return 1 + rank / 2; }

    public static int shieldHearts(int rank) { return rank >= 6 ? 6 : rank >= 3 ? 4 : 2; }
    public static int shieldCooldown(int rank) { return 90 - rank * 8; }
    public static int mailPercent(int rank) { return 6 + rank * 3; }
    public static int saverSeconds(int rank) { return 120 - rank * 8; }
    public static int domeTicks(int rank) { return 60 + rank * 10; }
    public static int domeRadius(int rank) { return rank == 0 ? 0 : 2 + rank; }
    public static final int KEY_LIGHT_REST = 90;

    public static int wardPercent(int rank) { return 26 + rank * 4; }
    public static int homeLength(int rank) { return 4 + rank * 2; }
    public static int wickPercent(int rank) { return 10 + rank * 5; }
    public static int warmthSeconds(int rank) { return 11 - rank; }
    public static int glowBlocks(int rank) { return rank * 2; }
    public static int stashRadius(int rank) { return 10 + rank * 3; }
    public static int stashSeconds(int rank) { return 120 - rank * 10; }

    public static int auraPercent(int rank) { return rank * 30; }
    public static int blessSeconds(int rank) { return 10 + rank * 3; }
    public static int blessRest(int rank) { return 240 - rank * 20; }
    /** So long the light is grey and good for nothing afterwards. */
    public static final int GREY = 60;

    public static int growRadius(int rank) { return 3 + rank; }
    public static int richPercent(int rank) { return 10 + rank * 8; }
    public static int treesMore(int rank) { return rank * 4; }
    public static int feastFood(int rank) { return 2 + rank / 2; }
    public static int thornSeconds(int rank) { return 8 + rank * 2; }
    public static int thornRest(int rank) { return 40 - rank * 2; }
    public static float prickDamage(int rank) { return 2 + rank; }
    public static int petalSeconds(int rank) { return rank >= 6 ? 1 : rank >= 3 ? 2 : rank >= 1 ? 3 : 4; }
    /** Seconds between two errands in the garden or for wood of a light that does not tire of them. */
    public static final int GARDEN_REST = 15;

    /** Whether the skill can be opened next (ignoring sparks). */
    public static boolean available(Collection<String> open, Skill s) {
        return !open.contains(s.id) && (s.tier == 1 || open.contains(s.from));
    }

    /** Whether the skill can be taken back: it was bought, and nothing further on its path hangs on it. */
    public static boolean forgettable(Tree tree, Collection<String> open, Collection<String> free, Skill s) {
        if (!open.contains(s.id) || free.contains(s.id)) return false;
        for (Skill o : tree.skills) if (s.id.equals(o.from) && open.contains(o.id)) return false;
        return true;
    }

    // ------------------------------------------------------------------ server

    public static int sparks(PlayerRecord r) {
        if (!r.hasWisp) return 0;
        int n = 0;
        for (double at : SPARK_AT) if (r.wispXp >= at) n++;
        for (String id : r.wispNodes) if (!r.wispFree.contains(id)) n--;
        return Math.max(0, n);
    }

    /**
     * Moves the light into the tree of its Keeper's class. Skills this tree does not have, or that lost the way to them, fold up: their sparks
     * are free again by themselves. Ranks stay in the memory, and what was learned by watching opens again as soon as a tree has it.
     *
     * @return whether the tree is another one now
     */
    static boolean replant(PlayerRecord r) {
        if (r.wispTree.equals(r.rayClass)) return false;
        r.wispTree = r.rayClass;
        Tree t = tree(r);
        r.wispNodes.removeIf(id -> t.skill(id) == null);
        for (Skill s : t.skills) if (r.wispFree.contains(s.id)) r.wispNodes.add(s.id);
        // From the first ones on, so that a whole branch goes when its beginning is gone.
        for (Skill s : t.skills) if (s.from != null && !r.wispFree.contains(s.id) && !r.wispNodes.contains(s.from)) r.wispNodes.remove(s.id);
        return true;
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
        Skill s = tree(r).skill(id);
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
        Skill s = tree(r).skill(id);
        if (s == null || !forgettable(tree(r), r.wispNodes, r.wispFree, s)) return;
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
                new ArrayList<>(r.wispNodes), new ArrayList<>(r.wispFree), uses, r.wispWear, new ArrayList<>(r.wispOres), (int) Math.round(100 - r.wispTired), r.rayClass, open));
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
        Tree common = tree("");
        for (Skill s : common.skills) {
            if (r.wispNodes.contains(s.id)) continue;
            if (!available(r.wispNodes, s) || sparks(r) < 1) return "Wisp tree test: FAILED at " + s.id;
            r.wispNodes.add(s.id);
            opened++;
        }
        if (forgettable(common, r.wispNodes, r.wispFree, common.skill("mark")) || !forgettable(common, r.wispNodes, r.wispFree, common.skill("shield"))) {
            return "Wisp tree test: FAILED, taking back";
        }
        r.wispUse.put("dash", 5.0 * 6);
        r.wispWear = WispWearItem.CROWN;
        PlayerRecord b = PlayerRecord.load(r.save());
        boolean same = b.wispNodes.equals(r.wispNodes) && b.wispFree.equals(r.wispFree) && b.wispUse.equals(r.wispUse) && b.wispWear == r.wispWear;
        return "Wisp tree test: opened " + opened + ", dash rank " + rank(b, "dash") + ", saved " + same + ". " + classTest(b);
    }

    /** The same light goes through all the classes and back: nothing it has grown may be lost on the way. */
    private static String classTest(PlayerRecord r) {
        StringBuilder out = new StringBuilder("Wisp classes:");
        for (Rays.Branch b : Rays.Branch.values()) {
            r.rayClass = b.id;
            if (!replant(r) || replant(r)) return "Wisp classes: FAILED, not replanted for " + b.id;
            Tree t = tree(r);
            for (String id : r.wispNodes) {
                Skill s = t.skill(id);
                if (s == null || s.from != null && !r.wispNodes.contains(s.from)) return "Wisp classes: FAILED, " + id + " hangs in the air of " + b.id;
            }
            int left = SPARK_AT.length + 1;
            while (r.wispNodes.size() < t.skills.size() && left-- > 0) {
                for (Skill s : t.skills) if (available(r.wispNodes, s) && sparks(r) > 0) r.wispNodes.add(s.id);
            }
            out.append(' ').append(b.id).append(' ').append(r.wispNodes.size()).append('/').append(t.skills.size());
        }
        r.rayClass = "";
        replant(r);
        PlayerRecord again = PlayerRecord.load(r.save());
        return out + ", kept " + (rank(again, "ore") > 0 && rank(skill("dash"), again.wispUse.getOrDefault("dash", 0.0)) == 4 && again.wispTree.isEmpty());
    }

    private WispTree() {}
}
