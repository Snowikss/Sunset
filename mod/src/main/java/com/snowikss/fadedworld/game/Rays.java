package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * «Лучи»: the personal skill tree. Three branches = classes. The chosen class opens its whole branch,
 * the others only their first three rings, until a Star of crossroads opens one of them in full. Points come from own tasks and from every ignition.
 * Prototype size: 4 rings × 3 branches; the full tree grows from this frame.
 */
public final class Rays {
    public static final int OFF_BRANCH_MAX_RING = 3;
    public static final int RAYS_PER_TASK = 2;
    public static final int RAYS_PER_IGNITION = 3;
    private static final UUID KEEPER_HP = UUID.fromString("0c1d6a7e-3f52-4a8e-b0e4-7f3a9d21c5b4");

    public enum Branch {
        LIGHT("light", "Светоносец", ChatFormatting.GOLD, -135),
        SHADOW("shadow", "Теневик", ChatFormatting.DARK_PURPLE, -45),
        KEEPER("keeper", "Хранитель Ядра", ChatFormatting.AQUA, 45),
        BINDER("binder", "Связующий", ChatFormatting.GREEN, 135);

        public final String id, title;
        public final ChatFormatting color;
        /** Direction of the path on the tree screen, degrees (screen y goes down). */
        public final double angle;

        Branch(String id, String title, ChatFormatting color, double angle) {
            this.id = id;
            this.title = title;
            this.color = color;
            this.angle = angle;
        }

        public static Branch of(String id) {
            for (Branch b : values()) if (b.id.equals(id)) return b;
            return null;
        }

        public Branch next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /**
     * A node. second != null: a hybrid on the seam of two paths. stats: summed bonuses (see stat()).
     * angle: position on the screen, degrees.
     */
    public record Node(String id, Branch branch, Branch second, int ring, int cost, String title, String desc,
                       java.util.Map<String, Integer> stats, double angle, boolean keystone) {
        public boolean hybrid() {
            return second != null;
        }

        public boolean in(Branch b) {
            return branch == b || second == b;
        }

        public boolean notable() {
            return keystone || cost >= 2 && second == null;
        }
    }

    public static final int RINGS = 7;
    private static final int[] RING_SIZE = {1, 2, 3, 4, 4, 3, 1};

    private record Minor(String title, String stat, int value) {}

    private record Special(String id, String title, String desc, java.util.Map<String, Integer> stats) {}

    private static final java.util.Map<Branch, List<Minor>> MINORS = java.util.Map.of(
            Branch.LIGHT, List.of(new Minor("Искра", "sparks", 3), new Minor("Жар", "dmg", 4), new Minor("Чистое пламя", "distort", 6), new Minor("Острый свет", "mining", 6)),
            Branch.SHADOW, List.of(new Minor("Тишина", "tension", 5), new Minor("Фитиль", "lantern", 15), new Minor("Укус", "dmg", 4), new Minor("Вуаль", "armor", 4)),
            Branch.KEEPER, List.of(new Minor("Опека", "hp", 2), new Minor("Сытость", "hunger", 6), new Minor("Рука помощи", "rescue", 15), new Minor("Стойкость", "armor", 3), new Minor("Доля", "sparks", 2)),
            Branch.BINDER, List.of(new Minor("Привязанность", "bond", 8), new Minor("Плечом к плечу", "armor", 3), new Minor("Спокойствие", "tension", 4), new Minor("Чутьё", "mining", 4)));

    private static java.util.Map<String, Integer> st(Object... kv) {
        java.util.Map<String, Integer> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return m;
    }

    /** Notables by branch and ring. Ids of the first version are kept so saved trees stay valid. */
    private static Special special(Branch b, int ring) {
        return switch (b) {
            case LIGHT -> switch (ring) {
                case 1 -> new Special("l1", "Тёплые ладони", "+10% искр за любые вклады", st("sparks", 10));
                case 2 -> new Special("l2", "Ясный свет", "Искажение снаряжения растёт на 40% медленнее", st("distort", 40));
                case 4 -> new Special("l3", "Пламя Ядра", "+20% урона по теням", st("dmg", 20));
                case 5 -> new Special("kl3", "Свет Ядра", "Фонарь Света сам заряжается в безопасной зоне", st());
                case 6 -> new Special("l4", "Сердце света", "Регенерация в безопасной зоне", st());
                case 7 -> new Special("l7", "Второе солнце", "+25% искр за вклады, но Тьма тянется к тебе: напряжение растёт на 25% быстрее", st("sparks", 25, "tension", -25));
                default -> null;
            };
            case SHADOW -> switch (ring) {
                case 1 -> new Special("s1", "Тихий шаг", "Напряжение растёт на 30% медленнее", st("tension", 30));
                case 2 -> new Special("s2", "Долгий фитиль", "Фонарь Тьмы горит вдвое дольше", st("lantern", 100));
                case 4 -> new Special("s3", "Клинок сумрака", "Клинок Тьмы бьёт теней ещё сильнее и не копит озабоченность", st());
                case 6 -> new Special("s4", "Кожа тени", "-20% урона от теней", st("armor", 20));
                case 7 -> new Special("s7", "Своя среди теней", "Тени замечают тебя только вблизи, как с Фонарём Тьмы. Цена: −4 к здоровью", st("hp", -4));
                default -> null;
            };
            case KEEPER -> switch (ring) {
                case 1 -> new Special("k1", "Сытость Ядра", "Голод Ядра на повторы вдвое слабее", st("hunger", 50));
                case 2 -> new Special("k2", "Крепкая рука", "Поднимаешь напарника вдвое быстрее", st("rescue", 100));
                case 4 -> new Special("k3", "Тепло Ядра", "+4 к здоровью", st("hp", 4));
                case 5 -> new Special("kl2", "Общий огонь", "+10% искр за вклады, пока напарник в сети", st());
                case 6 -> new Special("k4", "Опора", "Покрыть задание напарника стоит ×1.2 вместо ×1.5, очистка у Ядра втрое быстрее", st());
                case 7 -> new Special("k7", "Сердце Хранителя", "Рядом с другим игроком (16 бл.) +15% урона и регенерация. В одиночку −10% урона", st());
                default -> null;
            };
            case BINDER -> switch (ring) {
                case 1 -> new Special("b1", "Первый зов", "Спутники растут на 25% быстрее", st("bond", 25));
                case 2 -> new Special("b2", "Понимание", "Спутники реже ошибаются и быстрее откликаются на тебя", st());
                case 4 -> new Special("b3", "Общий щит", "Спутник принимает на себя больше ударов", st());
                case 5 -> new Special("b5", "Яркий отклик", "Умения спутников восстанавливаются вдвое быстрее", st());
                case 6 -> new Special("b4", "Зов из Тьмы", "Разбитый спутник возвращается через пару минут, а не ночью", st());
                case 7 -> new Special("b7", "Узы", "Спутники могут вырасти дальше обычного и почти не ошибаются. Цена: −10% твоего урона", st("dmg", -10));
                default -> null;
            };
        };
    }

    private static Special seamSpecial(Branch a, int ring) {
        return switch (a) {
            case LIGHT -> ring == 2 ? new Special("ls2", "Равновесие", "Перегонный куб отдаёт 3 осколка вместо 2", st())
                    : ring == 3 ? new Special("ls3", "Сумеречный клинок", "Тень, убитая Клинком Тьмы, в четверти случаев роняет тлеющий уголёк", st()) : null;
            case SHADOW -> ring == 2 ? new Special("sk2", "Заступник", "-15% урона от теней, когда рядом (8 бл.) есть другой Хранитель", st())
                    : ring == 3 ? new Special("sk3", "Ночной дозор", "Ночью тени в 16 блоках от тебя видны сквозь стены", st()) : null;
            case KEEPER -> ring == 2 ? new Special("kb2", "Верный след", "Когда у тебя мало здоровья, спутник понемногу лечит тебя", st())
                    : ring == 3 ? new Special("kb3", "Дом зовёт", "+2 к здоровью, спутники растут на 15% быстрее", st("hp", 2, "bond", 15)) : null;
            case BINDER -> ring == 2 ? new Special("bl2", "Отблеск", "Спутник раньше учится искать руду и замечает руду Света", st())
                    : ring == 3 ? new Special("bl3", "Искристый рой", "+5% искр, спутники растут на 10% быстрее", st("sparks", 5, "bond", 10)) : null;
        };
    }

    private static final String[] SEAM_NAMES = {"Сумерки", "Тень очага", "Тёплые узы", "Светлый путь"};
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII"};

    public static final List<Node> NODES = build();

    private static List<Node> build() {
        List<Node> out = new ArrayList<>();
        for (Branch b : Branch.values()) {
            List<Minor> pool = MINORS.get(b);
            int k = 0;
            for (int r = 1; r <= RINGS; r++) {
                int n = RING_SIZE[r - 1];
                double step = Math.min(30.0, 72.0 / r);
                int notableAt = n / 2;
                for (int j = 0; j < n; j++) {
                    double a = b.angle + (j - (n - 1) / 2.0) * step;
                    Special sp = j == notableAt ? special(b, r) : null;
                    if (sp != null) {
                        int cost = r == RINGS ? 5 : r >= 4 ? 3 : r >= 2 ? 2 : 1;
                        out.add(new Node(sp.id, b, null, r, cost, sp.title, sp.desc, sp.stats, a, r == RINGS));
                    } else {
                        Minor m = pool.get(k++ % pool.size());
                        out.add(new Node(b.id.charAt(0) + "m" + r + j, b, null, r, 1, m.title + " " + ROMAN[r], describe(st(m.stat, m.value)), st(m.stat, m.value), a, false));
                    }
                }
            }
        }
        for (Branch a : Branch.values()) {
            Branch b = a.next();
            double seam = a.angle + 45;
            for (int r = 2; r <= 5; r++) {
                Special sp = seamSpecial(a, r);
                String id = (a.id.charAt(0) + "" + b.id.charAt(0) + r);
                if (sp != null) {
                    out.add(new Node(sp.id, a, b, r, r == 2 ? 2 : 3, sp.title, sp.desc, sp.stats, seam, false));
                } else {
                    Minor ma = MINORS.get(a).get(r % MINORS.get(a).size());
                    Minor mb = MINORS.get(b).get((r + 1) % MINORS.get(b).size());
                    java.util.Map<String, Integer> stats = st(ma.stat, ma.value);
                    stats.merge(mb.stat, mb.value, Integer::sum);
                    out.add(new Node(id, a, b, r, 2, SEAM_NAMES[a.ordinal()] + " " + ROMAN[r - 3], describe(stats), stats, seam, false));
                }
            }
        }
        // About the neighbours around the Core, not about strength: a side path that nothing else needs, open to every path.
        double k = Branch.KEEPER.angle;
        out.add(new Node("kf1", Branch.KEEPER, null, 2, 1, "Доброе слово", "Жители у Ядра быстрее к тебе привыкают", st(), k, false));
        out.add(new Node("kf2", Branch.KEEPER, null, 3, 1, "Открытая дверь", "Жители чаще заглядывают к тебе в гости", st(), k - 12, false));
        out.add(new Node("kf3", Branch.KEEPER, null, 3, 1, "Полный дом", "В гости приходит больше Светлячков, и сидят они дольше", st(), k + 12, false));
        out.add(new Node("kf4", Branch.KEEPER, null, 4, 1, "Долгая память", "Жители почти не остывают к тебе, даже если ты надолго ушёл во Тьму", st(), k, false));
        // The same for those who do not only fight on the other side.
        double q = Branch.SHADOW.angle;
        out.add(new Node("sf1", Branch.SHADOW, null, 2, 1, "Лёгкая поступь", "Там, где ценят тишину, тебя почти не слышно", st(), q, false));
        out.add(new Node("sf2", Branch.SHADOW, null, 3, 1, "Честный торг", "Сделки с Тьмой обходятся тебе дешевле", st(), q - 12, false));
        out.add(new Node("sf3", Branch.SHADOW, null, 3, 1, "Глубокие корни", "Посаженное тобой за Стеной укрывает больше места", st(), q + 12, false));
        return List.copyOf(out);
    }

    /** The side paths about neighbours, on both sides. */
    private static boolean folk(Node n) {
        return n.id.startsWith("kf") || n.id.startsWith("sf");
    }

    public static String describe(java.util.Map<String, Integer> stats) {
        List<String> parts = new ArrayList<>();
        stats.forEach((key, v) -> {
            int a = Math.abs(v);
            parts.add(switch (key) {
                case "sparks" -> (v >= 0 ? "+" : "−") + a + "% искр за вклады";
                case "dmg" -> (v >= 0 ? "+" : "−") + a + "% урона по теням";
                case "distort" -> "Искажение растёт на " + a + "% " + (v >= 0 ? "медленнее" : "быстрее");
                case "mining" -> "+" + a + "% к скорости добычи";
                case "tension" -> "Напряжение растёт на " + a + "% " + (v >= 0 ? "медленнее" : "быстрее");
                case "lantern" -> "Фонарь Тьмы горит на " + a + "% дольше";
                case "armor" -> "−" + a + "% урона от теней";
                case "hp" -> (v >= 0 ? "+" : "−") + a + " к здоровью";
                case "hunger" -> "Голод Ядра на повторы слабее на " + a + "%";
                case "rescue" -> "Поднимаешь напарника на " + a + "% быстрее";
                case "bond" -> "Спутники растут на " + a + "% быстрее";
                default -> key + " " + v;
            });
        });
        return String.join(", ", parts);
    }

    /** Sum of a bonus over the player's open nodes. */
    public static int stat(PlayerRecord r, String key) {
        if (r == null) return 0;
        int sum = 0;
        for (String id : r.rayNodes) {
            Node n = node(id);
            if (n != null) sum += n.stats.getOrDefault(key, 0);
        }
        return sum;
    }

    public static int stat(Player p, String key) {
        if (!(p instanceof ServerPlayer sp)) return 0;
        return stat(WorldState.get(sp.server).players.get(sp.getUUID()), key);
    }

    /** Multiplier 1 - stat% (for "slower" bonuses), never below the floor. */
    public static double less(PlayerRecord r, String key, double floor) {
        return Math.max(floor, 1.0 - stat(r, key) / 100.0);
    }

    public static Node node(String id) {
        for (Node n : NODES) if (n.id.equals(id)) return n;
        return null;
    }

    public static boolean has(PlayerRecord r, String id) {
        return r != null && r.rayNodes.contains(id);
    }

    public static boolean has(Player p, String id) {
        if (!(p instanceof ServerPlayer sp)) return false;
        WorldState s = WorldState.get(sp.server);
        PlayerRecord r = s.players.get(sp.getUUID());
        return has(r, id);
    }

    public static void give(MinecraftServer server, PlayerRecord r, int n, String why) {
        r.rays += n;
        ServerPlayer p = server.getPlayerList().getPlayer(r.id);
        if (p != null) {
            p.sendSystemMessage(Component.literal("+" + n + " " + word(n) + " (" + why + "). ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal("[Древо Лучей · K]").setStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core rays")))));
            sync(p, false);
        }
    }

    public static String word(int n) {
        int m = n % 10;
        if (n % 100 >= 11 && n % 100 <= 14) return "Лучей";
        return m == 1 ? "Луч" : (m >= 2 && m <= 4) ? "Луча" : "Лучей";
    }

    private static boolean available(PlayerRecord r, Node n) {
        return available(r.rayClass, r.rayOpen, r.rayNodes, n);
    }

    /** Sends the tree to the player's screen (open = open it now). */
    public static void sync(ServerPlayer p, boolean open) {
        PlayerRecord r = WorldState.get(p.server).player(p.getUUID());
        com.snowikss.fadedworld.network.Net.to(p, new com.snowikss.fadedworld.network.RaysStatePacket(
                r.rays, r.rayClass, new ArrayList<>(r.rayNodes), new ArrayList<>(r.rayOpen), r.raySpare, r.firstClass, r.garb, open));
    }

    /** Whether a node can be opened next (ignoring the cost). Shared by the server and the screen. */
    public static boolean available(String rayClass, java.util.Collection<String> opened, java.util.Collection<String> nodes, Node n) {
        if (nodes.contains(n.id) || rayClass.isEmpty() || lockedFor(rayClass, opened, n)) return false;
        if (n.ring == 1) return true;
        for (Node parent : parents(n)) if (!nodes.contains(parent.id)) return false;
        return true;
    }

    /** Off-path limit: other paths only up to ring 3; a hybrid further out needs your own or an opened path on one side. */
    public static boolean lockedFor(String rayClass, java.util.Collection<String> opened, Node n) {
        if (rayClass.isEmpty() || folk(n)) return false;
        boolean main = n.branch.id.equals(rayClass) || opened.contains(n.branch.id)
                || n.second != null && (n.second.id.equals(rayClass) || opened.contains(n.second.id));
        return !main && n.ring > OFF_BRANCH_MAX_RING;
    }

    private static double angDist(double a, double b) {
        double d = Math.abs(a - b) % 360;
        return d > 180 ? 360 - d : d;
    }

    private static Node closest(Branch b, int ring, double angle) {
        Node best = null;
        for (Node o : NODES) {
            if (o.hybrid() || folk(o) || o.branch != b || o.ring != ring) continue;
            if (best == null || angDist(o.angle, angle) < angDist(best.angle, angle)) best = o;
        }
        return best;
    }

    /** Nodes that must be open first: the previous ring of the path, or both neighbours for a hybrid. */
    private static final java.util.Map<String, List<Node>> PARENTS = new java.util.HashMap<>();

    public static List<Node> parents(Node n) {
        return PARENTS.computeIfAbsent(n.id, k -> {
            List<Node> out = new ArrayList<>();
            if (n.ring <= 1) return out;
            if (folk(n)) {
                out.add(n.id.equals("sf1") ? node("s1") : n.id.startsWith("sf") ? node("sf1") : n.id.equals("kf1") ? node("k1") : n.id.equals("kf4") ? node("kf2") : node("kf1"));
                return out;
            }
            Node a = closest(n.branch, n.ring - 1, n.angle);
            if (a != null) out.add(a);
            if (n.second != null) {
                Node b = closest(n.second, n.ring - 1, n.angle);
                if (b != null) out.add(b);
            }
            return out;
        });
    }

    /** Chat version of the tree (fallback: /core rays chat). */
    public static void show(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        p.sendSystemMessage(Component.literal("— Древо Лучей · свободно: " + r.rays + " —").withStyle(ChatFormatting.GOLD));
        if (r.rayClass.isEmpty()) {
            p.sendSystemMessage(Component.literal("Выбери путь. Его ветка откроется целиком, остальные только до третьего круга. Сменить путь потом можно лишь особым способом.")
                    .withStyle(ChatFormatting.GRAY));
            MutableComponent line = Component.literal("");
            for (Branch b : Branch.values()) {
                line.append(Component.literal("[" + b.title + "] ").setStyle(Style.EMPTY.withColor(b.color)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core rays class " + b.id))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(branchHint(b))))));
            }
            p.sendSystemMessage(line);
        } else {
            Branch mine = Branch.of(r.rayClass);
            p.sendSystemMessage(Component.literal("Путь: " + (mine == null ? r.rayClass : mine.title)).withStyle(mine == null ? ChatFormatting.WHITE : mine.color));
            if (r.raySpare > 0) {
                MutableComponent line = Component.literal("Звезда распутья откроет целиком: ").withStyle(ChatFormatting.GOLD);
                for (Branch b : Branch.values()) {
                    if (canOpen(r, b)) line.append(Component.literal("[" + b.title + "] ").setStyle(Style.EMPTY.withColor(b.color)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core rays open " + b.id))));
                }
                p.sendSystemMessage(line);
            }
        }
        for (Branch b : Branch.values()) {
            p.sendSystemMessage(Component.literal(b.title).withStyle(b.color, ChatFormatting.BOLD));
            for (Node n : NODES) {
                if (n.branch != b) continue;
                boolean got = r.rayNodes.contains(n.id);
                boolean locked = lockedFor(r.rayClass, r.rayOpen, n);
                MutableComponent c = Component.literal("  " + n.ring + (n.hybrid() ? " ◆ " + n.branch.title + " + " + n.second.title + ": " : ". ") + n.title + " (" + n.cost + ") · " + n.desc + " ")
                        .withStyle(got ? ChatFormatting.GREEN : locked ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY);
                if (got) c.append(Component.literal("✔").withStyle(ChatFormatting.GREEN));
                else if (available(r, n)) {
                    c.append(Component.literal(r.rays >= n.cost ? "[открыть]" : "[нужно " + n.cost + "]").setStyle(Style.EMPTY
                            .withColor(r.rays >= n.cost ? ChatFormatting.AQUA : ChatFormatting.DARK_AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core rays unlock " + n.id))));
                } else if (locked) c.append(Component.literal("нужна Звезда распутья").withStyle(ChatFormatting.DARK_GRAY));
                p.sendSystemMessage(c);
            }
        }
    }

    public static String branchHint(Branch b) {
        return switch (b) {
            case LIGHT -> "Свет и вклады: больше искр, меньше искажения, сильнее против теней";
            case SHADOW -> "Вылазки во Тьму: тише, дольше, опаснее для теней";
            case KEEPER -> "Опора команды: Ядро, напарник, живучесть";
            case BINDER -> "Тем, кто идёт не один";
        };
    }

    public static void chooseClass(ServerPlayer p, String id) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        Branch b = Branch.of(id);
        if (b == null) return;
        if (!r.rayClass.isEmpty()) {
            p.sendSystemMessage(Component.literal("Путь уже выбран.").withStyle(ChatFormatting.GRAY));
            return;
        }
        r.rayClass = b.id;
        // Without this a path opened by a Star would be lost when it becomes the main one.
        if (r.rayOpen.remove(b.id)) r.raySpare++;
        s.setDirty();
        p.playNotifySound(ModSounds.UI_RAYS_KEYSTONE.get(), SoundSource.MASTER, 0.8F, 1.0F);
        p.sendSystemMessage(Component.literal("Твой путь: " + b.title + ".").withStyle(b.color));
        rememberFirst(p, r);
        sync(p, false);
    }

    public static void unlock(ServerPlayer p, String id) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        Node n = node(id);
        if (n == null || !available(r, n)) {
            p.sendSystemMessage(Component.literal("Этот узел сейчас не открыть.").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (r.rays < n.cost) {
            p.sendSystemMessage(Component.literal("Не хватает Лучей: нужно " + n.cost + ", есть " + r.rays + ".").withStyle(ChatFormatting.GRAY));
            return;
        }
        r.rays -= n.cost;
        r.rayNodes.add(n.id);
        s.setDirty();
        p.playNotifySound(n.keystone() ? ModSounds.UI_RAYS_KEYSTONE.get() : ModSounds.UI_RAYS_UNLOCK.get(), SoundSource.MASTER, 0.8F, 0.94F + n.ring * 0.03F);
        p.displayClientMessage(Component.literal("Открыто: " + n.title + ".").withStyle(ChatFormatting.GREEN), true);
        sync(p, false);
    }

    // ---------------------------------------------------------------- the Star of crossroads

    /** Stars that can still be of use: every path but the main one can be opened once. */
    public static boolean needsStar(PlayerRecord r) {
        return r.rayOpen.size() + r.raySpare < Branch.values().length - 1;
    }

    public static boolean canOpen(PlayerRecord r, Branch b) {
        return b != null && r.raySpare > 0 && !r.rayClass.isEmpty() && !b.id.equals(r.rayClass) && !r.rayOpen.contains(b.id);
    }

    /** Spends a used Star on one path: from now on it goes as far as the main one. */
    public static void openPath(ServerPlayer p, String id) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        Branch b = Branch.of(id);
        if (!canOpen(r, b)) {
            p.sendSystemMessage(Component.literal("Этот путь сейчас не открыть.").withStyle(ChatFormatting.GRAY));
            return;
        }
        r.raySpare--;
        r.rayOpen.add(b.id);
        s.setDirty();
        p.playNotifySound(ModSounds.UI_RAYS_KEYSTONE.get(), SoundSource.MASTER, 0.8F, 1.15F);
        p.sendSystemMessage(Component.literal("Путь «" + b.title + "» открыт до самого края.").withStyle(b.color));
        sync(p, false);
    }

    // ---------------------------------------------------------------- the clothes of the first path

    /** Whoever chose before the game began to remember it: the path they are on counts as the first. */
    private static void rememberFirst(ServerPlayer p, PlayerRecord r) {
        if (!r.firstClass.isEmpty() || r.rayClass.isEmpty()) return;
        r.firstClass = r.rayClass;
        WorldState.get(p.server).setDirty();
        p.sendSystemMessage(Component.literal("Первый выбор не забывается: теперь на тебе знак твоего пути. Снять или надеть: древо Лучей (K), кнопка «Облик».").withStyle(ChatFormatting.GOLD));
        com.snowikss.fadedworld.network.Net.toAll(new com.snowikss.fadedworld.network.GarbPacket(false, java.util.Map.of(r.id, look(r))));
    }

    /** The order of the path in the low bits, what is shown above them; -1 for nothing yet. */
    private static int look(PlayerRecord r) {
        Branch b = Branch.of(r.firstClass);
        return b == null ? -1 : b.ordinal() | (r.garb & 3) << 2;
    }

    /** Both, only the clothes, only the glow, nothing, and round again. */
    public static void nextGarb(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        if (r.firstClass.isEmpty()) return;
        r.garb = new int[]{3, 2, 0, 1}[r.garb & 3];
        s.setDirty();
        com.snowikss.fadedworld.network.Net.toAll(new com.snowikss.fadedworld.network.GarbPacket(false, java.util.Map.of(r.id, look(r))));
        sync(p, false);
    }

    /** The newcomer learns how everybody looks, everybody learns how the newcomer looks. */
    public static void onLogin(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord mine = s.player(p.getUUID());
        rememberFirst(p, mine);
        java.util.Map<UUID, Integer> all = new java.util.HashMap<>();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) all.put(o.getUUID(), look(s.player(o.getUUID())));
        all.put(p.getUUID(), look(mine));
        com.snowikss.fadedworld.network.Net.to(p, new com.snowikss.fadedworld.network.GarbPacket(true, all));
        com.snowikss.fadedworld.network.Net.toAll(new com.snowikss.fadedworld.network.GarbPacket(false, java.util.Map.of(p.getUUID(), look(mine))));
        sync(p, false);
    }

    /** /core admin paths */
    public static String selfTest() {
        PlayerRecord r = new PlayerRecord(new UUID(5, 5));
        r.rayClass = r.firstClass = "light";
        Node far = node("s4");
        for (Node n : NODES) if (n.in(Branch.SHADOW) && !n.hybrid() && n.ring < far.ring) r.rayNodes.add(n.id);
        boolean before = available(r, far), early = canOpen(r, Branch.SHADOW);
        r.raySpare = 1;
        boolean own = canOpen(r, Branch.LIGHT), can = canOpen(r, Branch.SHADOW);
        r.raySpare--;
        r.rayOpen.add("shadow");
        boolean after = available(r, far), other = lockedFor(r.rayClass, r.rayOpen, node("k4"));
        r.garb = 1;
        PlayerRecord back = PlayerRecord.load(r.save());
        boolean saved = back.rayOpen.contains("shadow") && back.firstClass.equals("light") && back.garb == 1;
        reset(back);
        return "Paths: before " + before + ", early " + early + ", own " + own + ", can " + can + ", after " + after + ", other locked " + other
                + ", saved " + saved + ", reset gives back " + back.raySpare + ", first " + back.firstClass + ", old record garb " + PlayerRecord.load(oldRecord()).garb;
    }

    private static net.minecraft.nbt.CompoundTag oldRecord() {
        var t = new PlayerRecord(new UUID(5, 6)).save();
        for (String k : new String[]{"rayOpen", "raySpare", "firstClass", "garb"}) t.remove(k);
        return t;
    }

    /** Full refund. Paths opened by Stars can be chosen anew; the first path stays remembered. */
    public static void reset(PlayerRecord r) {
        for (String id : r.rayNodes) {
            Node n = node(id);
            if (n != null) r.rays += n.cost;
        }
        r.rayNodes.clear();
        r.rayClass = "";
        r.raySpare += r.rayOpen.size();
        r.rayOpen.clear();
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRecord r = state.players.get(p.getUUID());
            AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                int want = stat(r, "hp");
                AttributeModifier cur = hp.getModifier(KEEPER_HP);
                if (cur == null ? want != 0 : cur.getAmount() != want) {
                    if (cur != null) hp.removeModifier(KEEPER_HP);
                    if (want != 0) hp.addPermanentModifier(new AttributeModifier(KEEPER_HP, "fadedworld rays", want, AttributeModifier.Operation.ADDITION));
                    if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
                }
            }
            boolean safe = Border.distToCenter(state, p) < CoreManager.safeRadius(state, state.radius);
            if (has(r, "k7") && nearOther(p, 16)) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
            if (has(r, "l4") && safe) {
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
            }
            if (has(r, "kl3") && safe) {
                for (net.minecraft.world.item.ItemStack s : p.getInventory().items) {
                    if (s.getItem() instanceof LightLanternItem && LightLanternItem.charge(s) < LightLanternItem.maxCharge(s)) {
                        LightLanternItem.setCharge(s, Math.min(LightLanternItem.maxCharge(s), LightLanternItem.charge(s) + 2));
                    }
                }
            }
            if (has(r, "sk3") && p.serverLevel().isNight()) {
                for (com.snowikss.fadedworld.entity.DarkMonster m : p.serverLevel().getEntitiesOfClass(com.snowikss.fadedworld.entity.DarkMonster.class,
                        new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(16))) {
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false));
                }
            }
        }
    }

    public static boolean nearOther(ServerPlayer p, double dist) {
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o != p && !o.isSpectator() && o.distanceToSqr(p) < dist * dist) return true;
        }
        return false;
    }

    public static List<String> summary(PlayerRecord r) {
        List<String> out = new ArrayList<>();
        for (String id : r.rayNodes) {
            Node n = node(id);
            if (n != null) out.add(n.title);
        }
        return out;
    }

    private Rays() {}
}
