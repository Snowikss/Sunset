package com.snowikss.fadedworld.game;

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
import net.minecraft.sounds.SoundEvents;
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
 * the other two only their first two rings. Points come from own tasks and from every ignition.
 * Prototype size: 4 rings × 3 branches; the full tree grows from this frame.
 */
public final class Rays {
    public static final int OFF_BRANCH_MAX_RING = 2;
    public static final int RAYS_PER_TASK = 1;
    public static final int RAYS_PER_IGNITION = 2;
    private static final UUID KEEPER_HP = UUID.fromString("0c1d6a7e-3f52-4a8e-b0e4-7f3a9d21c5b4");

    public enum Branch {
        LIGHT("light", "Светоносец", ChatFormatting.GOLD),
        SHADOW("shadow", "Теневик", ChatFormatting.DARK_PURPLE),
        KEEPER("keeper", "Хранитель Ядра", ChatFormatting.AQUA);

        public final String id, title;
        public final ChatFormatting color;

        Branch(String id, String title, ChatFormatting color) {
            this.id = id;
            this.title = title;
            this.color = color;
        }

        public static Branch of(String id) {
            for (Branch b : values()) if (b.id.equals(id)) return b;
            return null;
        }
    }

    /** second != null: a hybrid node on the seam of two paths, opened by having both neighbours of the previous ring. */
    public record Node(String id, Branch branch, Branch second, int ring, int cost, String title, String desc) {
        Node(String id, Branch branch, int ring, int cost, String title, String desc) {
            this(id, branch, null, ring, cost, title, desc);
        }

        public boolean hybrid() {
            return second != null;
        }

        public boolean in(Branch b) {
            return branch == b || second == b;
        }
    }

    public static final List<Node> NODES = List.of(
            new Node("l1", Branch.LIGHT, 1, 1, "Тёплые ладони", "+10% искр за любые вклады"),
            new Node("l2", Branch.LIGHT, 2, 1, "Ясный свет", "Искажение снаряжения растёт на 40% медленнее"),
            new Node("l3", Branch.LIGHT, 3, 2, "Пламя Ядра", "+20% урона по теням"),
            new Node("l4", Branch.LIGHT, 4, 3, "Сердце света", "Регенерация в безопасной зоне"),
            new Node("s1", Branch.SHADOW, 1, 1, "Тихий шаг", "Напряжение растёт на 30% медленнее"),
            new Node("s2", Branch.SHADOW, 2, 1, "Долгий фитиль", "Фонарь Тьмы горит вдвое дольше"),
            new Node("s3", Branch.SHADOW, 3, 2, "Клинок сумрака", "Клинок Тьмы бьёт теней ещё сильнее и не копит озабоченность"),
            new Node("s4", Branch.SHADOW, 4, 3, "Кожа тени", "-20% урона от теней"),
            new Node("k1", Branch.KEEPER, 1, 1, "Сытость Ядра", "Голод Ядра на повторы вдвое слабее"),
            new Node("k2", Branch.KEEPER, 2, 1, "Крепкая рука", "Поднимаешь напарника вдвое быстрее"),
            new Node("k3", Branch.KEEPER, 3, 2, "Тепло Ядра", "+4 к здоровью"),
            new Node("k4", Branch.KEEPER, 4, 3, "Опора", "Покрыть задание напарника стоит ×1.2 вместо ×1.5, очистка у Ядра втрое быстрее"),
            new Node("ls2", Branch.LIGHT, Branch.SHADOW, 2, 2, "Равновесие", "Перегонный куб отдаёт 3 осколка вместо 2"),
            new Node("ls3", Branch.LIGHT, Branch.SHADOW, 3, 3, "Сумеречный клинок", "Тень, убитая Клинком Тьмы, в четверти случаев роняет тлеющий уголёк"),
            new Node("sk2", Branch.SHADOW, Branch.KEEPER, 2, 2, "Заступник", "-15% урона от теней, когда рядом (8 бл.) есть другой Хранитель"),
            new Node("sk3", Branch.SHADOW, Branch.KEEPER, 3, 3, "Ночной дозор", "Ночью тени в 16 блоках от тебя видны сквозь стены"),
            new Node("kl2", Branch.KEEPER, Branch.LIGHT, 2, 2, "Общий огонь", "+10% искр за вклады, пока напарник в сети"),
            new Node("kl3", Branch.KEEPER, Branch.LIGHT, 3, 3, "Свет Ядра", "Фонарь Света сам заряжается в безопасной зоне"));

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
        return available(r.rayClass, r.rayNodes, n);
    }

    /** Sends the tree to the player's screen (open = open it now). */
    public static void sync(ServerPlayer p, boolean open) {
        PlayerRecord r = WorldState.get(p.server).player(p.getUUID());
        com.snowikss.fadedworld.network.Net.to(p, new com.snowikss.fadedworld.network.RaysStatePacket(
                r.rays, r.rayClass, new ArrayList<>(r.rayNodes), open));
    }

    /** Whether a node can be opened next (ignoring the cost). Shared by the server and the screen. */
    public static boolean available(String rayClass, java.util.Collection<String> nodes, Node n) {
        if (nodes.contains(n.id) || rayClass.isEmpty() || lockedFor(rayClass, n)) return false;
        if (n.ring == 1) return true;
        for (Node parent : parents(n)) if (!nodes.contains(parent.id)) return false;
        return true;
    }

    /** Off-path limit: other paths only up to ring 2; a hybrid of ring 3 needs your own path on one side. */
    public static boolean lockedFor(String rayClass, Node n) {
        if (rayClass.isEmpty()) return false;
        boolean main = n.branch.id.equals(rayClass) || (n.second != null && n.second.id.equals(rayClass));
        return !main && n.ring > OFF_BRANCH_MAX_RING;
    }

    /** Nodes that must be open first: the previous ring of the path, or both neighbours for a hybrid. */
    public static List<Node> parents(Node n) {
        List<Node> out = new ArrayList<>();
        if (n.ring <= 1) return out;
        for (Node o : NODES) {
            if (o.hybrid() || o.ring != n.ring - 1) continue;
            if (o.branch == n.branch || (n.second != null && o.branch == n.second)) out.add(o);
        }
        return out;
    }

    /** Chat version of the tree (fallback: /core rays chat). */
    public static void show(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        p.sendSystemMessage(Component.literal("— Древо Лучей · свободно: " + r.rays + " —").withStyle(ChatFormatting.GOLD));
        if (r.rayClass.isEmpty()) {
            p.sendSystemMessage(Component.literal("Выбери путь. Его ветка откроется целиком, остальные только первые два круга. Сменить путь потом можно лишь особым способом.")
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
        }
        for (Branch b : Branch.values()) {
            p.sendSystemMessage(Component.literal(b.title).withStyle(b.color, ChatFormatting.BOLD));
            for (Node n : NODES) {
                if (n.branch != b) continue;
                boolean got = r.rayNodes.contains(n.id);
                boolean locked = lockedFor(r.rayClass, n);
                MutableComponent c = Component.literal("  " + n.ring + (n.hybrid() ? " ◆ " + n.branch.title + " + " + n.second.title + ": " : ". ") + n.title + " (" + n.cost + ") · " + n.desc + " ")
                        .withStyle(got ? ChatFormatting.GREEN : locked ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY);
                if (got) c.append(Component.literal("✔").withStyle(ChatFormatting.GREEN));
                else if (available(r, n)) {
                    c.append(Component.literal(r.rays >= n.cost ? "[открыть]" : "[нужно " + n.cost + "]").setStyle(Style.EMPTY
                            .withColor(r.rays >= n.cost ? ChatFormatting.AQUA : ChatFormatting.DARK_AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core rays unlock " + n.id))));
                } else if (locked) c.append(Component.literal("только для этого пути").withStyle(ChatFormatting.DARK_GRAY));
                p.sendSystemMessage(c);
            }
        }
    }

    public static String branchHint(Branch b) {
        return switch (b) {
            case LIGHT -> "Свет и вклады: больше искр, меньше искажения, сильнее против теней";
            case SHADOW -> "Вылазки во Тьму: тише, дольше, опаснее для теней";
            case KEEPER -> "Опора команды: Ядро, напарник, живучесть";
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
        s.setDirty();
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        p.sendSystemMessage(Component.literal("Твой путь: " + b.title + ".").withStyle(b.color));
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
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.3F);
        p.displayClientMessage(Component.literal("Открыто: " + n.title + ".").withStyle(ChatFormatting.GREEN), true);
        sync(p, false);
    }

    /** Admin: full refund (the in-game way to reset will come with the Citadels). */
    public static void reset(PlayerRecord r) {
        for (String id : r.rayNodes) {
            Node n = node(id);
            if (n != null) r.rays += n.cost;
        }
        r.rayNodes.clear();
        r.rayClass = "";
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRecord r = state.players.get(p.getUUID());
            AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                boolean want = has(r, "k3");
                boolean present = hp.getModifier(KEEPER_HP) != null;
                if (want && !present) hp.addPermanentModifier(new AttributeModifier(KEEPER_HP, "fadedworld keeper", 4.0, AttributeModifier.Operation.ADDITION));
                if (!want && present) {
                    hp.removeModifier(KEEPER_HP);
                    if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
                }
            }
            boolean safe = Border.distToCenter(state, p.position()) < CoreManager.safeRadius(state, state.radius);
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
