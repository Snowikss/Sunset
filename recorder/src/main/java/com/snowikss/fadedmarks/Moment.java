package com.snowikss.fadedmarks;

/** A point of the recording worth looking at. */
public record Moment(double second, Kind kind, String text) {
    public enum Kind {
        /** The player pressed the key. */
        MINE,
        EVENT,
        LOUD,
        /** The story speaks: there are many of these, so they are listed apart. */
        STORY
    }
}
