package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.network.CirclePacket;
import com.snowikss.fadedworld.network.CirclePacket.Token;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** The circle menu of act 1, the server's half: what lies in the six sectors. */
public final class Circle {
    /** Numbers of the buttons, see CallingActionPacket.ACT1. */
    static final int OPEN = 10, ABOVE = 20, SHADE = 30, MEMORY = 40;
    private static final String[] DO = {"Растит цветы у домика", "Растит землю", "Следит за жителями с края", "Ищет припасы", "Носит припасы от дыры", "Строит ратушу"};
    private static final String[] SWITCH = {"пусть растит землю", "пусть растит цветы", "пусть ищет припасы", "пусть следит за жителями", "пусть строит ратушу", "пусть носит припасы"};
    private static final String[] MEMORIES = {"Колодец", "Танец", "Первая ссора"};
    private static final String[] WHAT = {"Четыре секунды тебя никто не видит.", "Рывок вперёд, но не сквозь стены.", "Десять секунд свет не жжёт."};

    public static void act(ServerPlayer p, int what) {
        Act1State s = Act1State.get(p.server);
        if (what == ABOVE && Hall.table(s)) {
            if (!Act1.inside(p.position()) && !Raids.running()) Act1Story.overlook(p);
            return;
        }
        if (what >= MEMORY && what < MEMORY + RaidPlan.SHARDS.length) {
            int i = what - MEMORY;
            if (i < RaidPlan.site(s.shards) && !Act1.inside(p.position()) && !Raids.running()) Act1Story.memory(List.of(p), i);
            return;
        }
        if (what >= SHADE && what < SHADE + 3) {
            ShadeHelper h = Crew.helper(what - SHADE);
            if (h != null && Crew.home(s, what - SHADE)) Crew.click(p, h);
        }
        send(p);
    }

    static void send(ServerPlayer p) {
        Act1State s = Act1State.get(p.server);
        List<List<Token>> out = new ArrayList<>();
        boolean calm = !Act1.inside(p.position()) && !Raids.running();
        int level = RaidPlan.level(s.xp), site = RaidPlan.site(s.shards), pockets = Act1.pockets(p.server);

        List<Token> home = page(out);
        home.add(new Token("Вынесено", "Всего из-за барьера: " + s.brought + " из " + Act1.GOAL, "" + s.brought, part(s.brought, Act1.GOAL), -1));
        home.add(new Token("Земля", "Наша земля: " + Land.taken() + " из " + LandPlan.GOAL, "" + Land.taken(), part(Land.taken(), LandPlan.GOAL), -1));
        home.add(new Token("Ратуша", Hall.finished(s) ? "Достроена" : "Часть " + (s.stage + 1) + " из " + TownHall.STAGES + ", каждая стоит " + TownHall.PRICE + " припасов", Hall.percent(s) + "%", Hall.percent(s) / 100F, -1));
        if (Talk.lady() != null) home.add(new Token("Близость", "Насколько она тебе верит. Растёт от разговоров", "" + Talk.closeness(p.getUUID()), Talk.closeness(p.getUUID()) / 100F, -1));
        if (Hall.table(s)) home.add(new Token("Сверху", calm ? "Взглянуть на всё с высоты" : "С высоты видно только из дома", "item:minecraft:spyglass", -1, calm ? ABOVE : -1));

        List<Token> shades = page(out);
        for (int k = 0; k < 3; k++) {
            if (!Crew.home(s, k)) {
                shades.add(new Token("???", "Кто-то ещё плачет в темноте", "?", -1, -1));
                continue;
            }
            boolean other = k == 0 ? s.tending : k == 1 ? s.searching : s.building, done = k == 2 && Hall.finished(s);
            int i = k * 2 + (other && !done ? 1 : 0);
            shades.add(new Token(Crew.NAMES[k], DO[i] + (done ? "" : ". Нажми: " + SWITCH[i]), "shade:" + k, -1, done ? -1 : SHADE + k));
        }

        List<Token> raids = page(out);
        raids.add(new Token("Врата", !Hall.finished(s) ? "Проснутся, когда ратуша будет готова" : Raids.running() ? Raids.line(s, p.level().getGameTime()) : "Ждут слева от ратуши. Положи руку на камень", "item:minecraft:lodestone", -1, -1));
        raids.add(new Token("Удачных", "Вылазок было " + s.raids + ", удачных " + s.won + ". Чем их больше, тем труднее деревня", "" + s.won, -1, -1));
        raids.add(new Token("Уровень", "Опыт " + RaidPlan.into(s.xp) + " из " + RaidPlan.cost(level), "" + level, part(RaidPlan.into(s.xp), RaidPlan.cost(level)), -1));

        List<Token> memories = page(out);
        for (int i = 0; i < MEMORIES.length; i++) {
            if (i < site) memories.add(new Token(MEMORIES[i], calm ? "Нажми, чтобы вспомнить" : "Вспоминать лучше дома", "item:minecraft:amethyst_shard", 1, calm ? MEMORY + i : -1));
            else if (i == site) memories.add(new Token("Осколки", "Собрано " + RaidPlan.have(s.shards) + " из " + RaidPlan.SHARDS[i] + ". На каждой вылазке спрятан один", "" + RaidPlan.have(s.shards), part(RaidPlan.have(s.shards), RaidPlan.SHARDS[i]), -1));
            else memories.add(new Token("???", "Ещё не время", "?", -1, -1));
        }

        List<Token> skills = page(out);
        for (int i = 0; i < RaidPlan.SKILLS.length; i++) {
            boolean known = level >= RaidPlan.SKILL_AT[i];
            skills.add(new Token(known ? RaidPlan.SKILLS[i] : "???", known ? WHAT[i] + " Клавиша " + (i + 1) + ", отдых " + RaidPlan.COOLDOWN[i] + " с" : "Откроется на уровне " + RaidPlan.SKILL_AT[i], known ? "" + (i + 1) : "?", known ? 1 : 0, -1));
        }

        List<Token> bag = page(out);
        bag.add(new Token("В запасе", "Кормит землю и идёт на ратушу", "" + s.stock, -1, -1));
        bag.add(new Token("Карманы", "С тобой " + Act1.carried(p) + " из " + pockets, "" + Act1.carried(p), part(Act1.carried(p), pockets), -1));
        Net.to(p, new CirclePacket(out));
    }

    private static float part(int have, int of) {
        return Math.min(1, have / (float) Math.max(1, of));
    }

    private static List<Token> page(List<List<Token>> out) {
        List<Token> l = new ArrayList<>();
        out.add(l);
        return l;
    }

    private Circle() {}
}
