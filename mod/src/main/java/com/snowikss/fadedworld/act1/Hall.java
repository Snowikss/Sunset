package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/** The town hall in the game: what stands of it, what it costs and what it gives. The plan is {@link TownHall}. */
final class Hall {
    private static final String[] GIFTS = {"врата рядом проснулись, а тебе клинок сумерек. Им гасят тех, кто стережёт маяки.", "в тёплом доме вы крепнете: на свету держитесь дольше. И лук сумерек на стене теперь твой.", "нашлась сумка побольше: в карманы влезает восемь припасов."};

    static boolean finished(Act1State s) {
        return s.stage >= TownHall.STAGES;
    }

    /** The gate wakes with the first part. */
    static boolean gate(Act1State s) {
        return s.stage >= 1;
    }

    /** He can lay a block now: a stage is paid for, or there is enough to pay for the next one. */
    static boolean can(Act1State s) {
        return !finished(s) && (s.raised >= 0 || s.stock >= TownHall.PRICE);
    }

    static int percent(Act1State s) {
        if (finished(s)) return 100;
        double part = s.raised < 0 ? 0 : (double) s.raised / TownHall.STROKES;
        return (int) ((s.stage + part) * 100 / TownHall.STAGES);
    }

    /** Where the pieces of the night are laid down, and where the Porter stands while he works. */
    static final Spot TABLE = new Spot(0, HomeLand.FLAT, 2), SITE = new Spot(6, HomeLand.FLAT, -10);

    static void ready(ServerLevel level, Act1State s) {
        show(level, s);
    }

    /** What stands of it now. */
    private static void show(ServerLevel level, Act1State s) {
        int age = Math.min(2, s.stage);
        Models.place(level, CandleHouseBlock.TREE_HOUSE + age, age > 0 ? CandleHouseBlock.TREE_HOUSE + age - 1 : -1, new Spot(0, HomeLand.FLAT, 0), net.minecraft.core.Direction.NORTH);
        // her room: the hearth, the table, the chair
        if (s.stage >= 1) Models.place(level, CandleHouseBlock.HEARTH, -1, new Spot(0, HomeLand.FLAT, 0), net.minecraft.core.Direction.NORTH);
        Raids.build(level, gate(s));
        // the last part brings a way of lamps to the door
        if (finished(s)) for (int z : new int[]{-12, -17}) for (int x : new int[]{-3, 3}) Models.place(level, CandleHouseBlock.DUSK_LAMP, -1, new Spot(x, HomeLand.FLAT, z), net.minecraft.core.Direction.NORTH);
    }

    /** One more stroke of his. */
    static void work(ServerLevel level, Act1State s) {
        if (!can(s)) return;
        if (s.raised < 0) {
            s.stock -= TownHall.PRICE;
            s.raised = 0;
        }
        s.raised++;
        double a = level.random.nextDouble() * Math.PI * 2, up = level.random.nextDouble() * (6 + s.stage * 6);
        level.sendParticles(com.snowikss.fadedworld.registry.ModParticles.DARK_WISP.get(), Math.cos(a) * 5 + 0.5, 64 + HomeLand.FLAT + up, Math.sin(a) * 5 + 0.5, 6, 0.5, 0.8, 0.5, 0.02);
        BlockPos p = at(SITE);
        if (s.raised % 3 == 0) level.playSound(null, p, com.snowikss.fadedworld.registry.ModSounds.act1("build"), SoundSource.BLOCKS, 0.8F, 1);
        s.setDirty();
        if (s.raised < TownHall.STROKES) return;
        s.raised = -1;
        s.stage++;
        show(level, s);
        Act1.perks(s);
        level.playSound(null, p, com.snowikss.fadedworld.registry.ModSounds.act1("stage"), SoundSource.BLOCKS, 1, 1);
        for (ServerPlayer o : level.players()) Act1.say(o, "Дом вырос, часть " + s.stage + " из " + TownHall.STAGES + ": " + GIFTS[s.stage - 1], ChatFormatting.LIGHT_PURPLE);
    }

    private static BlockPos at(Spot s) {
        return new BlockPos(s.x(), 64 + s.y(), s.z());
    }

    private Hall() {}
}
