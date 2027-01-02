package com.snowikss.fadedworld.act1;

/** The numbers of the fights, without Minecraft. What a blow does is heat, like that of the beams: at 1 the player is thrown back to the tree. */
final class FoePlan {
    static final int HOUND = 0, LAMPLIGHTER = 1, BELL = 2, KNIGHT = 3;

    /** health, speed when it hunts, from how far it strikes, how long a blow lasts and the rest after it (ticks), what the blow does, how far it throws. */
    record Kind(double health, double speed, double reach, int blow, int rest, double heat, double push) {}

    static final Kind[] KINDS = {
            new Kind(16, 1.15, 2.6, 22, 24, 0.26, 0.3),
            new Kind(24, 0.95, 3.4, 32, 34, 0.22, 0.4),
            new Kind(36, 0.70, 5.5, 44, 90, 0.16, 1.1),
            new Kind(34, 0.85, 3.0, 34, 40, 0.34, 1.3)};

    /** The kinds after the last are the gentle ones, see Wild. */
    static double health(int kind) {
        return kind < KINDS.length ? KINDS[kind].health() : 20;
    }

    /** Who stands at each beacon. One new kind at a time; the first is met when the first blade is in the hand. */
    static final int[][] GUARDS = {{}, {}, {HOUND}, {HOUND, HOUND}, {LAMPLIGHTER, HOUND}, {LAMPLIGHTER, HOUND, HOUND}, {BELL, HOUND, HOUND}, {KNIGHT, LAMPLIGHTER}, {KNIGHT, BELL, HOUND}};

    /** Who wanders about in each part, far from its beacon. */
    static final int[][] ROAM = {{HOUND}, {HOUND}, {HOUND}, {HOUND, HOUND}, {HOUND, LAMPLIGHTER}, {LAMPLIGHTER, HOUND}, {HOUND, BELL}, {KNIGHT, HOUND}, {KNIGHT, LAMPLIGHTER, HOUND}};

    /** Who comes when the Light wants a part back, by how many parts are ours: 3, 4, and so on. */
    static final int[][] WAVES = {{HOUND, HOUND}, {HOUND, HOUND, LAMPLIGHTER}, {LAMPLIGHTER, HOUND, HOUND}, {BELL, HOUND, HOUND}, {BELL, LAMPLIGHTER, HOUND, HOUND}, {KNIGHT, LAMPLIGHTER, HOUND}, {KNIGHT, BELL, HOUND, HOUND}};
    /** Ticks: between two of them, and how long one of them must work at a beacon until it burns again. */
    static final int CALM = 20 * 60 * 11, RELIGHT = 20 * 18;

    static int[] wave(int taken) {
        return taken < 3 ? new int[0] : WAVES[Math.min(WAVES.length, taken - 2) - 1];
    }

    /** The blow lands at this part of it; until here it can still be broken off. */
    static final double LANDS = 0.55, BLADE = 4, ARROW = 0.8, AMBUSH = 2.5, SIGHT = 15, LEASH = 30;
    static final int SWING = 9;

    /** cos of the half angle between where one looks and where the other is. */
    static double facing(double yaw, double dx, double dz) {
        double d = Math.hypot(dx, dz);
        if (d < 1e-6) return 1;
        double a = Math.toRadians(yaw);
        return (-Math.sin(a) * dx + Math.cos(a) * dz) / d;
    }

    /** What a cut does. `cos`: how much the foe faces the one who cuts; `busy`: in the middle of a blow or out of breath after it; `aware`: it knows of him. 0 = it rings on the shield. */
    static double cut(int kind, double cos, boolean busy, boolean aware) {
        if (!aware) return BLADE * AMBUSH;
        if (cos < -0.3) return BLADE * 1.5;
        if (kind == KNIGHT && !busy && cos > 0.2) return 0;
        return BLADE;
    }

    static boolean sees(double yaw, double dx, double dz, boolean sneaking, boolean aware) {
        double d = Math.hypot(dx, dz);
        if (aware) return d < SIGHT * 1.5;
        return d < (sneaking ? 1.6 : 3.5) || d < (sneaking ? SIGHT * 0.6 : SIGHT) && facing(yaw, dx, dz) > 0.35;
    }

    private FoePlan() {}
}
