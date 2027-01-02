package com.snowikss.fadedworld.client.model;

/** What the model of a beast of the night side asks of its entity. Strike runs 0..1 through one blow, the hit is at 0.5. */
public interface NightBeast extends LightBeing {
    /** 0 on the ground, 1 in the air; only the round birds and the heron use it. */
    default float airAmount(float partial) {
        return 0;
    }
}
