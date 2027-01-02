package com.snowikss.fadedworld.client.model;

/** What the models of the three shadow workers of act 1 ask of their entity. Both amounts go smoothly from 0 to 1. */
public interface ShadeWorker {
    /** The Gardener waters, the Scout looks out with his goggles on, the Porter hammers. */
    float workAmount(float partial);

    /** The Scout sniffs at the ground, the Porter carries a bundle of planks; the Gardener has nothing of the kind. */
    float loadAmount(float partial);

    /** What the Darkness does at home: 0 nothing, 1 stirs the pot, 2 sweeps, 3 waters the flowers, 4 sits in her chair and knits, 5 pours tea, 6 wipes the shelves. */
    default int chore() {
        return 0;
    }

    /** 0..1, smooth: how far she has taken it up. The chore may change only at 0. */
    default float choreAmount(float partial) {
        return 0;
    }
}
