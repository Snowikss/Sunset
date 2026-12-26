package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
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

    // ------------------------------------------------------------------ the siege of the Core

    static int siegeWaves(int keepers) {
        return pick(keepers, 4, 6, 7, 7);
    }

    static int siegeBand(int keepers, int wave) {
        return mobs(keepers, 3 + wave / 2, 5 + wave / 2, 6 + wave / 2, 8 + wave / 2);
    }

    /** From how many sides a wave comes. The first one always comes from one side. */
    static int siegeSides(int keepers, int wave) {
        return wave <= 1 ? 1 : pick(keepers, 1, 2, 2, 3);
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
    static int rootStep(int keepers) {
        return pick(keepers, 70, 36, 30, 26);
    }

    // ------------------------------------------------------------------ admin / CI

    public static String pretend(int n) {
        pretend = n;
        return n == 0 ? "Сила врагов: по тем, кто на месте." : "Сила врагов: как на " + n + " игр.";
    }

    /** One line for each number of Keepers: all shadows of both sieges and the pace of the Root. */
    public static String table() {
        StringBuilder out = new StringBuilder("Crowd:");
        for (int k = 1; k <= MOST; k++) {
            int siege = 0, citadel = 0;
            for (int w = 1; w <= siegeWaves(k); w++) siege += siegeBand(k, w);
            for (int w = 1; w <= citadelWaves(k); w++) citadel += citadelBand(k, w);
            out.append(' ').append(k).append(" siege ").append(siege).append(" citadel ").append(citadel).append(" root ").append(rootStep(k)).append(';');
        }
        return out.toString();
    }

    private Crowd() {}
}
