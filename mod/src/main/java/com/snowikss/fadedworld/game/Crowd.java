package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * How hard a fight is for one, two, three and four Keepers. Only those who are here now count: online for what comes
 * to the Core, near the place for everything else. The price of an ignition, tasks and seals are counted in CoreManager.
 */
public final class Crowd {
    public static final int MOST = 4;
    /** Admin/test: act as if there were this many Keepers. 0 = count the real ones. */
    private static int pretend;

    static void clear() {
        pretend = 0;
    }

    /** A test without players: big events go on although nobody is online. */
    static boolean pretending() {
        return pretend > 0;
    }

    static int of(int players) {
        return pretend > 0 ? pretend : Math.max(1, Math.min(MOST, players));
    }

    /** Keepers on the server now, 1 to 4. */
    public static int online(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!p.isSpectator()) n++;
        return of(n);
    }

    /** Keepers within r blocks, 1 to 4. */
    public static int near(ServerLevel level, BlockPos at, double r) {
        Vec3 c = Vec3.atCenterOf(at);
        int n = 0;
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(c) < r * r) n++;
        return of(n);
    }

    /** The value for this many Keepers. */
    static int pick(int keepers, int one, int two, int three, int four) {
        return switch (keepers) {
            case 1 -> one;
            case 2 -> two;
            case 3 -> three;
            default -> four;
        };
    }

    /** How many shadows; for a company the config can make it more or less. Alone it stays as it is. */
    static int mobs(int keepers, int one, int two, int three, int four) {
        int n = pick(keepers, one, two, three, four);
        return keepers <= 1 ? n : Math.max(1, (int) Math.round(n * Config.COMPANY_STRENGTH.get()));
    }

    // ------------------------------------------------------------------ early nights and late ones

    /** How far the Epoch has come: 1 after the first ignition (and before it), 2 after the second, 3 later. Full strength only comes at 3. */
    static int age(WorldState state) {
        return Math.max(1, Math.min(3, state.stage));
    }

    /** How many shadows at this time of the Epoch: a company starts with about two thirds, but never with less than one Keeper alone. */
    static int mobs(int age, int keepers, int one, int two, int three, int four) {
        int n = mobs(keepers, one, two, three, four);
        return keepers <= 1 ? n : Math.max(one, (int) Math.round(n * (age <= 1 ? 0.65 : age == 2 ? 0.85 : 1)));
    }

    // ------------------------------------------------------------------ the siege of the Core

    /** The first siege of a world is always a small one, the second is not the biggest yet, however many ignitions there were. */
    static int siegeAge(WorldState state) {
        return Math.min(age(state), state.sieges + 1);
    }

    static int siegeWaves(int age, int keepers) {
        return age <= 1 ? 3 : age == 2 ? pick(keepers, 4, 5, 5, 5) : pick(keepers, 4, 6, 7, 7);
    }

    static int siegeBand(int age, int keepers, int wave) {
        int more = wave / 2;
        return age <= 1 ? mobs(keepers, 2 + more, 3 + more, 4 + more, 5 + more)
                : age == 2 ? mobs(keepers, 2 + more, 4 + more, 5 + more, 7 + more) : mobs(keepers, 3 + more, 5 + more, 6 + more, 8 + more);
    }

    /** From how many sides a wave comes. The first one always comes from one side, and so does the whole first siege. */
    static int siegeSides(int age, int keepers, int wave) {
        return wave <= 1 || age <= 1 ? 1 : Math.min(age, pick(keepers, 1, 2, 2, 3));
    }

    /** Whether somebody heavy walks in this wave. */
    static boolean siegeHeavy(int age, int keepers, int wave, int waves) {
        return age >= 2 && (wave == waves || age >= 3 && keepers > 1 && wave % 3 == 0);
    }

    // ------------------------------------------------------------------ the siege of a Citadel

    static int citadelWaves(int keepers) {
        return pick(keepers, 3, 5, 6, 6);
    }

    static int citadelBand(int keepers, int wave) {
        return mobs(keepers, 2 + wave, 3 + wave, 4 + wave, 6 + wave);
    }

    // ------------------------------------------------------------------ the Root

    /** Ticks for one block of the Root. */
    static int rootStep(int age, int keepers) {
        return age <= 1 ? pick(keepers, 85, 44, 37, 32) : pick(keepers, 70, 36, 30, 26);
    }

    // ------------------------------------------------------------------ the end of the Epoch

    /** Bowls that have to burn at once. */
    static int finaleBowls(int keepers) {
        return pick(keepers, 2, 3, 4, 4);
    }

    /** Its life against this many, one Keeper is 1. */
    public static double finaleLife(int keepers) {
        return pick(of(keepers), 100, 170, 240, 310) / 100.0;
    }

    /** Ticks between its great blows. */
    public static int finaleRest(int keepers) {
        return pick(of(keepers), 190, 165, 150, 140);
    }

    /** What falls besides one for each Keeper. */
    public static int finaleRain(int keepers) {
        return pick(of(keepers), 2, 3, 4, 5);
    }

    // ------------------------------------------------------------------ admin / CI

    public static String pretend(int n) {
        pretend = n;
        return n == 0 ? "Сила врагов: по тем, кто на месте." : "Сила врагов: как на " + n + " игр.";
    }

    /** One line for each number of Keepers: all shadows of a siege of the Core early, in the middle and late, of a Citadel, and the pace of the Root early and late. */
    public static String table() {
        StringBuilder out = new StringBuilder("Crowd:");
        for (int k = 1; k <= MOST; k++) {
            out.append(' ').append(k).append(" siege");
            for (int age = 1; age <= 3; age++) {
                int siege = 0;
                for (int w = 1; w <= siegeWaves(age, k); w++) siege += siegeBand(age, k, w);
                out.append(age == 1 ? " " : "/").append(siege);
            }
            int citadel = 0;
            for (int w = 1; w <= citadelWaves(k); w++) citadel += citadelBand(k, w);
            out.append(" citadel ").append(citadel).append(" root ").append(rootStep(1, k)).append('/').append(rootStep(3, k)).append(';');
        }
        return out.toString();
    }

    private Crowd() {}
}
