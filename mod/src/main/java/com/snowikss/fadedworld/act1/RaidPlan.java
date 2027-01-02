package com.snowikss.fadedworld.act1;

/** The numbers of the raids, without Minecraft: how hard, how long, what is earned. tools/act1/RaidPlanTest.java. */
public final class RaidPlan {
    static final String[] SKILLS = {"Уйти во тьму", "Проскользнуть", "Прохлада"};
    /** The level that opens each skill, and how long it rests, in seconds. */
    static final int[] SKILL_AT = {1, 2, 4}, COOLDOWN = {45, 18, 60};
    static final int HIDE = 4, COOL = 10, DASH = 7, CAUGHT = 60, QUIET = 50, SHARD = 20, HARDEST = 4;
    /** Pieces of each memory, one after another. */
    static final int[] SHARDS = {2, 5, 9};

    static int hard(int won) {
        return Math.min(HARDEST, (won + 1) / 2);
    }

    static int need(int hard, int players) {
        return (int) Math.ceil((8 + 2 * hard) * (1 + 0.6 * (Math.max(1, players) - 1)));
    }

    static int seconds(int hard) {
        return 540 + 30 * hard;
    }

    static int earned(int things, int hard, boolean won, boolean quiet) {
        return things * (won ? 8 : 4) + (won ? 30 + 20 * hard + (quiet ? QUIET : 0) : 0);
    }

    /** What it takes from this level to the next. */
    static int cost(int level) {
        return 100 + 50 * level;
    }

    static int level(int xp) {
        int n = 0;
        while (xp >= cost(n)) xp -= cost(n++);
        return n;
    }

    static int into(int xp) {
        int n = 0;
        while (xp >= cost(n)) xp -= cost(n++);
        return xp;
    }

    /** The skill this level opens, or -1. */
    static int opens(int level) {
        for (int i = 0; i < SKILL_AT.length; i++) if (SKILL_AT[i] == level) return i;
        return -1;
    }

    /** Which memory is being gathered now: as many as are whole. */
    static int site(int shards) {
        int i = 0;
        while (i < SHARDS.length && shards >= SHARDS[i]) shards -= SHARDS[i++];
        return i;
    }

    /** Pieces of it that are there. */
    static int have(int shards) {
        for (int i = 0; i < SHARDS.length && shards >= SHARDS[i]; i++) shards -= SHARDS[i];
        return shards;
    }

    private RaidPlan() {}
}
