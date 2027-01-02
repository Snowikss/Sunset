package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.network.CirclePacket.Token;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import java.util.List;

/** The houses in the glade, what sparks teach, and the nameless shades that come for a keepsake. Ordered in the circle menu; prices are in {@link WorksPlan}. */
final class Works {
    /** Numbers of the buttons in the circle. */
    static final int HOUSE = 50, ART = 60, HIRE = 70;
    private static final int STROKES = 40, GATHER = 20 * 120;
    /** Where each house stands. */
    static final Spot[] PLACE = HomeLand.HOUSES.toArray(new Spot[0]);
    private static final int[] LOOK = {CandleHouseBlock.GARDENER, CandleHouseBlock.SCOUT, CandleHouseBlock.PORTER, -1};
    private static final net.minecraft.core.Direction[] FRONT = {net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.NORTH};

    static int level(Act1State s, int house) {
        return s.houses[house];
    }

    static int art(Act1State s, int art) {
        return s.arts[art];
    }

    /** What has been built already. */
    static void ready(ServerLevel level, Act1State s) {
        for (int k = 0; k < LOOK.length; k++) show(level, s, k);
    }

    static void show(ServerLevel level, Act1State s, int k) {
        if (s.houses[k] > 0 && LOOK[k] >= 0) Models.place(level, LOOK[k], -1, PLACE[k], FRONT[k]);
    }

    // ------------------------------------------------------------------ orders

    /** Why it cannot be had now, or null. */
    private static String shut(Act1State s, int house) {
        int who = WorksPlan.HOUSES[house].owner();
        if (who >= 0 && !Crew.home(s, who)) return "Нужна тень: " + Crew.NAMES[who];
        if (!Crew.home(s, 2)) return "Нужен строитель";
        return house == WorksPlan.POOL && s.stage < 2 ? "Нужна вторая часть дома" : s.stage < 1 ? "Сначала дом" : null;
    }

    /** A button of the circle was pressed. */
    static boolean press(ServerPlayer p, int what) {
        Act1State s = Act1State.get(p.server);
        if (what >= HOUSE && what < HOUSE + WorksPlan.HOUSES.length) {
            int k = what - HOUSE, next = s.houses[k];
            if (shut(s, k) != null || s.job >= 0 || s.raised >= 0 || next >= 2 || s.stock < WorksPlan.HOUSES[k].price()[next]) return true;
            s.stock -= WorksPlan.HOUSES[k].price()[next];
            s.job = k;
            s.strokes = 0;
            tell(p, "Прорва берётся за дело: " + WorksPlan.HOUSES[k].name() + ".");
        } else if (what >= ART && what < ART + WorksPlan.ARTS.length) {
            int k = what - ART, next = s.arts[k];
            if (next >= WorksPlan.ARTS_PRICE.length || s.sparks < WorksPlan.ARTS_PRICE[next]) return true;
            s.sparks -= WorksPlan.ARTS_PRICE[next];
            s.arts[k]++;
            Act1.perks(s);
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 60, 0.4, 0.6, 0.4, 0.6);
            p.serverLevel().playSound(null, p.blockPosition(), ModSounds.act1("stage"), SoundSource.PLAYERS, 0.8F, 1.3F);
            tell(p, WorksPlan.ARTS[k] + ": " + WorksPlan.ARTS_GIVE[k] + ".");
        } else if (what == HIRE) {
            if (s.hired >= WorksPlan.MOST || s.keeps < WorksPlan.hire(s.hired)) return true;
            s.keeps -= WorksPlan.hire(s.hired);
            s.hired++;
            p.serverLevel().playSound(null, p.blockPosition(), ModSounds.act1("scout"), SoundSource.NEUTRAL, 0.9F, 0.8F);
            tell(p, "Кто-то узнал свою вещь и пришёл. Теперь он тоже собирает осколки ночи.");
        } else return false;
        s.setDirty();
        return true;
    }

    private static void tell(ServerPlayer p, String text) {
        for (ServerPlayer o : p.serverLevel().players()) Act1.say(o, text, ChatFormatting.LIGHT_PURPLE);
    }

    // ------------------------------------------------------------------ the work

    static boolean waits(Act1State s) {
        return s.job >= 0;
    }

    /** One stroke of the Porter at the house that was ordered. */
    static void work(ServerLevel level, Act1State s) {
        if (s.job < 0) return;
        Spot at = PLACE[s.job];
        level.sendParticles(ModParticles.DARK_WISP.get(), at.x() + 0.5, 64.6 + at.y() + level.random.nextDouble() * 3, at.z() + 0.5, 8, 1.6, 0.6, 1.6, 0.02);
        BlockPos p = BlockPos.containing(Act1.feet(at));
        if (++s.strokes % 3 == 0) level.playSound(null, p, ModSounds.act1("build"), SoundSource.BLOCKS, 0.8F, 1.1F);
        s.setDirty();
        if (s.strokes < STROKES) return;
        int k = s.job;
        s.houses[k]++;
        show(level, s, k);
        s.job = -1;
        s.strokes = 0;
        level.playSound(null, p, ModSounds.act1("stage"), SoundSource.BLOCKS, 1, 1.15F);
        for (ServerPlayer o : level.players()) Act1.say(o, WorksPlan.HOUSES[k].name() + (s.houses[k] == 1 ? " готов: " : " вырос: ").replace("готов:", k == 2 || k == 3 ? "готова:" : k == 1 ? "готово:" : "готов:").replace("вырос:", k == 2 || k == 3 ? "выросла:" : k == 1 ? "выросло:" : "вырос:")
                + WorksPlan.HOUSES[k].gives()[s.houses[k] - 1] + ".", ChatFormatting.LIGHT_PURPLE);
    }

    static void tick(ServerLevel level, Act1State s) {
        if (s.hired > 0 && level.getGameTime() % (GATHER / s.hired / 4 * 4) < 4) {
            s.stock++;
            s.setDirty();
        }
    }

    // ------------------------------------------------------------------ the circle

    static void houses(Act1State s, List<Token> page) {
        for (int k = 0; k < WorksPlan.HOUSES.length; k++) {
            WorksPlan.House h = WorksPlan.HOUSES[k];
            String shut = shut(s, k);
            int have = s.houses[k];
            if (shut != null) page.add(new Token(h.name(), shut, "lock", -1, -1));
            else if (s.job == k) page.add(new Token(h.name(), "Строится", s.strokes * 100 / STROKES + "%", (float) s.strokes / STROKES, -1));
            else if (have >= 2) page.add(new Token(h.name(), h.gives()[1], "II", 1, -1));
            else {
                int price = h.price()[have];
                boolean can = s.stock >= price && s.job < 0 && s.raised < 0;
                page.add(new Token(h.name(), (have == 0 ? "Построить: " : "Улучшить: ") + h.gives()[have] + ". Осколков " + s.stock + " из " + price, have == 0 ? "+" : "I", Math.min(1, s.stock / (float) price), can ? HOUSE + k : -1));
            }
        }
    }

    static void arts(Act1State s, List<Token> page) {
        for (int k = 0; k < WorksPlan.ARTS.length; k++) {
            int have = s.arts[k];
            boolean whole = have >= WorksPlan.ARTS_PRICE.length;
            int price = whole ? 0 : WorksPlan.ARTS_PRICE[have];
            page.add(new Token(WorksPlan.ARTS[k], WorksPlan.ARTS_GIVE[k] + (whole ? "" : ". Искр " + s.sparks + " из " + price), have + "/" + WorksPlan.ARTS_PRICE.length, whole ? 1 : Math.min(1, s.sparks / (float) price), !whole && s.sparks >= price ? ART + k : -1));
        }
    }

    static Token hire(Act1State s) {
        if (s.hired >= WorksPlan.MOST) return new Token("Безымянные", "Собирают осколки ночи", "" + s.hired, 1, -1);
        int price = WorksPlan.hire(s.hired);
        return new Token("Безымянные", "Позвать ещё одного собирать осколки. Памяток " + s.keeps + " из " + price, s.hired == 0 ? "+" : "" + s.hired, Math.min(1, s.keeps / (float) price), s.keeps >= price ? HIRE : -1);
    }

    private Works() {}
}
