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
    private static final String[] MEMORIES = {"Колодец", "Танец", "Первая ссора"};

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

        // only names, numbers and what a click does: the rest is for the player to find out
        List<Token> home = page(out);
        home.add(new Token("Вынесено", s.brought + " из " + Act1.GOAL, "" + s.brought, part(s.brought, Act1.GOAL), -1));
        home.add(new Token("Земля", Land.taken() + " из " + LandPlan.GOAL, "" + Land.taken(), part(Land.taken(), LandPlan.GOAL), -1));
        home.add(new Token("Ратуша", "", Hall.percent(s) + "%", Hall.percent(s) / 100F, -1));
        if (Talk.lady() != null) home.add(new Token("Близость", "", "" + Talk.closeness(p.getUUID()), Talk.closeness(p.getUUID()) / 100F, -1));
        home.add(!Hall.table(s) ? lock("Ратуша") : new Token("Сверху", calm ? "Взглянуть" : "Только из дома", "item:minecraft:spyglass", -1, calm ? ABOVE : -1));

        List<Token> shades = page(out);
        for (int k = 0; k < 3; k++) {
            if (!Crew.home(s, k)) {
                shades.add(new Token("???", "", "?", -1, -1));
                continue;
            }
            boolean other = k == 0 ? s.tending : k == 1 ? s.searching : s.building, done = k == 2 && Hall.finished(s);
            shades.add(new Token(Crew.NAMES[k], DO[k * 2 + (other && !done ? 1 : 0)], "shade:" + k, -1, done ? -1 : SHADE + k));
        }

        List<Token> raids = page(out);
        if (!Hall.finished(s)) raids.add(shut("Нужна ратуша"));
        else {
            raids.add(new Token("Врата", Raids.running() ? Raids.line(s, p.level().getGameTime()) : "", "item:minecraft:lodestone", -1, -1));
            raids.add(new Token("Удачных", s.won + " из " + s.raids, "" + s.won, -1, -1));
            raids.add(new Token("Уровень", "Опыт " + RaidPlan.into(s.xp) + " из " + RaidPlan.cost(level), "" + level, part(RaidPlan.into(s.xp), RaidPlan.cost(level)), -1));
        }

        List<Token> memories = page(out);
        if (s.raids == 0) memories.add(shut("Нужна вылазка"));
        else for (int i = 0; i < MEMORIES.length; i++) {
            if (i < site) memories.add(new Token(MEMORIES[i], calm ? "Вспомнить" : "Только из дома", "item:minecraft:amethyst_shard", 1, calm ? MEMORY + i : -1));
            else if (i == site) memories.add(new Token("Осколки", RaidPlan.have(s.shards) + " из " + RaidPlan.SHARDS[i], "" + RaidPlan.have(s.shards), part(RaidPlan.have(s.shards), RaidPlan.SHARDS[i]), -1));
            else memories.add(lock("???"));
        }

        List<Token> skills = page(out);
        if (!Hall.finished(s)) skills.add(shut("Нужна ратуша"));
        else for (int i = 0; i < RaidPlan.SKILLS.length; i++) {
            skills.add(level < RaidPlan.SKILL_AT[i] ? lock("Уровень " + RaidPlan.SKILL_AT[i]) : new Token(RaidPlan.SKILLS[i], "Клавиша " + (i + 1), "" + (i + 1), 1, -1));
        }

        List<Token> bag = page(out);
        bag.add(new Token("В запасе", "", "" + s.stock, -1, -1));
        bag.add(new Token("Карманы", Act1.carried(p) + " из " + pockets, "" + Act1.carried(p), part(Act1.carried(p), pockets), -1));
        Net.to(p, new CirclePacket(out));
    }

    /** A token that is not open yet, with what opens it. */
    private static Token lock(String by) {
        return new Token(by, "", "lock", -1, -1);
    }

    /** Alone on a page it locks the whole sector. */
    private static Token shut(String by) {
        return new Token("", by, "lock", -1, -2);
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
