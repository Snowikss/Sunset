package com.snowikss.fadedworld.client.model;

/** What the models of the three shadow workers of act 1 ask of their entity. Both amounts go smoothly from 0 to 1. */
public interface ShadeWorker {
    /** The Gardener waters, the Scout looks out with his goggles on, the Porter hammers. */
    float workAmount(float partial);

    /** The Scout sniffs at the ground, the Porter carries a bundle of planks; the Gardener has nothing of the kind. */
    float loadAmount(float partial);
}
