package com.snowikss.fadedworld.data;

public enum Phase {
    /** World is paused, the Core sleeps, players mark themselves ready. */
    DORMANT,
    /** Countdown before the opening scene. */
    COUNTDOWN,
    /** Opening scene is playing. */
    SCENE,
    /** Questions to the Core are open. */
    QUESTIONS,
    /** Day/night cycle runs, Core asks nothing yet. */
    FIRST_EVENING,
    /** The first night. */
    FIRST_NIGHT,
    /** Personal tasks, contributions and seals. */
    GATHERING,
    /** Timed ignition is running. */
    IGNITING,
    /** All chapter 1 ignitions are done. */
    CHAPTER_DONE;

    /** Ordinary life between ignitions; it goes on after the last one too. */
    public boolean calm() {
        return this == GATHERING || this == CHAPTER_DONE;
    }
}
