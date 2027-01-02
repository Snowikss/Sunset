package com.snowikss.fadedworld.client.model;

/** What the model of the giant wants to know besides the blow itself (strikeAmount, same steps as for the others). */
public interface LightGiant extends LightBeing {
    int SLAM = 0, SWEEP = 1, GATHER = 2;
    /** Only in the second phase, with the hammer. */
    int SMASH = 3, SWING = 4;
    /** Only in the third phase: spears of light from behind its back, and a ray from its heart. */
    int LANCES = 5, RAY = 6;

    /** Which blow is going on. */
    int move();

    /** 0 under the ground, 1 standing. */
    float riseAmount(float partial);

    /** How much of the armour is gone, 0 to 1. */
    float brokenAmount(float partial);

    /** 0 the first phase, 1 the second, 2 the third. Up to 1 it breaks down and takes its hammer out of the air; up to 2 the last stone flies off and only light is left. */
    float phaseAmount(float partial);

    /** In the sky: how many feathers of each wing are shot away, from the longest on, 0 to 6. */
    default int feathersLost(boolean right) {
        return 0;
    }
}
