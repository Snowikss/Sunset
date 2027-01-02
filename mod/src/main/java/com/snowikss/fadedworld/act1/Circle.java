package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.network.CirclePacket;
import com.snowikss.fadedworld.network.CirclePacket.Line;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** The circle menu of act 1, the server's half: six pages of plain words and a few buttons. */
public final class Circle {
    /** Numbers of the buttons, see CallingActionPacket.ACT1. */
    static final int OPEN = 10, ABOVE = 20, SHADE = 30, MEMORY = 40;
    private static final String[] DO = {"Растит цветы у домика", "Растит землю", "Следит за жителями с края", "Ищет припасы", "Ждёт у дыры и носит", "Строит ратушу"};
    private static final String[] SWITCH = {"Пусть растит землю", "Пусть растит цветы", "Пусть ищет припасы", "Пусть следит за жителями", "Пусть строит ратушу", "Пусть носит припасы"};
    private static final String[] GIFTS = {"стол с картой", "дольше держитесь на свету", "карманы на 8 припасов"};
    private static final String[] MEMORIES = {"Колодец", "Танец", "Первая ссора"};
    private static final String[] WHAT = {"Четыре секунды тебя никто не видит.", "Рывок вперёд. Сквозь стены не проходит.", "Десять секунд свет не жжёт."};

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
        List<List<Line>> out = new ArrayList<>();
        boolean calm = !Act1.inside(p.position()) && !Raids.running();

        List<Line> home = page(out);
        say(home, "Вынесено: " + s.brought + " из " + Act1.GOAL);
        say(home, "Земля наша: " + Land.taken() + " из " + LandPlan.GOAL);
        say(home, "Ратуша: " + Hall.percent(s) + "%");
        for (int i = 0; i < GIFTS.length; i++) say(home, (s.stage > i ? "✔ " : "· ") + "часть " + (i + 1) + ": " + GIFTS[i]);
        if (Talk.lady() != null) say(home, "Близость с ней: " + Talk.closeness(p.getUUID()) + " из 100");
        if (Hall.table(s)) home.add(new Line(calm ? "Взглянуть сверху" : "Сверху видно только из дома", calm ? ABOVE : -1));

        List<Line> shades = page(out);
        for (int k = 0; k < 3; k++) {
            if (!Crew.home(s, k)) {
                say(shades, "Кто-то ещё плачет в темноте");
                continue;
            }
            boolean other = k == 0 ? s.tending : k == 1 ? s.searching : s.building;
            say(shades, Crew.NAMES[k] + ". " + (k == 2 && Hall.finished(s) ? DO[4] : DO[k * 2 + (other ? 1 : 0)]) + ".");
            if (k != 2 || !Hall.finished(s)) shades.add(new Line(SWITCH[k * 2 + (other ? 1 : 0)], SHADE + k));
        }

        List<Line> raids = page(out);
        int level = RaidPlan.level(s.xp);
        if (!Hall.finished(s)) say(raids, "Врата слева от домика проснутся, когда ратуша будет готова.");
        else {
            say(raids, Raids.running() ? Raids.line(s, p.level().getGameTime()) : "Врата слева от ратуши ждут. Положи руку на камень.");
            say(raids, "За барьером каждый раз другая деревня. Чем больше удачных вылазок, тем она труднее.");
            say(raids, "Вылазок: " + s.raids + ", удачных: " + s.won);
            say(raids, "Уровень " + level + ", опыт " + RaidPlan.into(s.xp) + " из " + RaidPlan.cost(level));
        }

        List<Line> memories = page(out);
        int site = RaidPlan.site(s.shards);
        for (int i = 0; i < MEMORIES.length; i++) {
            if (i < site) memories.add(new Line(calm ? "Вспомнить: " + MEMORIES[i] : MEMORIES[i], calm ? MEMORY + i : -1));
            else if (i == site) say(memories, "Осколки: " + RaidPlan.have(s.shards) + " из " + RaidPlan.SHARDS[i]);
            else say(memories, "???");
        }
        say(memories, "На каждой вылазке можно найти один осколок. Они не теряются.");

        List<Line> skills = page(out);
        for (int i = 0; i < RaidPlan.SKILLS.length; i++) {
            boolean known = level >= RaidPlan.SKILL_AT[i];
            say(skills, known ? (i + 1) + ". " + RaidPlan.SKILLS[i] + ". " + WHAT[i] + " Отдых " + RaidPlan.COOLDOWN[i] + " с." : "Откроется на уровне " + RaidPlan.SKILL_AT[i]);
        }

        List<Line> bag = page(out);
        say(bag, "В запасе: " + s.stock);
        say(bag, "Вынесено за всё время: " + s.brought);
        say(bag, "В карманах: " + Act1.carried(p));
        say(bag, "Припасы кормят землю и идут на ратушу. Часть ратуши стоит " + TownHall.PRICE + ".");
        Net.to(p, new CirclePacket(out));
    }

    private static List<Line> page(List<List<Line>> out) {
        List<Line> l = new ArrayList<>();
        out.add(l);
        return l;
    }

    private static void say(List<Line> page, String text) {
        page.add(new Line(text, -1));
    }

    private Circle() {}
}
