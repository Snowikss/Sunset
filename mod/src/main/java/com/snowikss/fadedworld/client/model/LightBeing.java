package com.snowikss.fadedworld.client.model;

/** What the models of the creatures of the Light (act 1) ask of their entity. */
public interface LightBeing {
    /** How far the blow has gone: 0 no blow, up to 0.45 the lift, about 0.55 the hit, 1 the end. */
    float strikeAmount(float partial);

    /** Smooth 0..1. The Hound tracks, the Knight hides behind his shield, the Deer is frightened, the Cat shares its shade. */
    float alertAmount(float partial);
}
