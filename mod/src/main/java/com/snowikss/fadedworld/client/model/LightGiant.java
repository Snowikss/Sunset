package com.snowikss.fadedworld.client.model;

/** What the model of the giant wants to know besides the blow itself (strikeAmount, same steps as for the others). */
public interface LightGiant extends LightBeing {
    int SLAM = 0, SWEEP = 1, GATHER = 2;

    /** Which blow is going on. */
    int move();

    /** 0 under the ground, 1 standing. */
    float riseAmount(float partial);

    /** How much of the armour is gone, 0 to 1. */
    float brokenAmount(float partial);
}
