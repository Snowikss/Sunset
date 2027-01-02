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

    /** The work of a nameless shade: 0 none, 1 hauler, 2 digger, 3 gardener's hand, 4 builder, 5 lamp keeper, 6 watcher. Its clothes and
     * its tool come with it; workAmount then means "at this work". */
    default int jobKind() {
        return 0;
    }

    /** What a nameless shade does when it has nothing to do: 0 sits, 1 naps, 2 plays with a piece of the night. */
    default int idleKind() {
        return 0;
    }

    /** 0..1, smooth: how far it has settled down to that. The kind may change only at 0. */
    default float idleAmount(float partial) {
        return 0;
    }
}
