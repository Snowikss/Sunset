package com.snowikss.fadedworld.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Tiny server-side "do this in N ticks" queue for spacing out lines. Not saved: only for short delays. */
public final class Scheduler {
    private record Job(long due, Runnable run) {}

    private static final List<Job> JOBS = new ArrayList<>();
    private static long now;

    public static void later(int ticks, Runnable r) {
        JOBS.add(new Job(now + Math.max(1, ticks), r));
    }

    public static void tick() {
        now++;
        List<Job> due = new ArrayList<>();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
            Job j = it.next();
            if (j.due <= now) {
                due.add(j);
                it.remove();
            }
        }
        for (Job j : due) j.run.run();
    }

    public static void clear() {
        JOBS.clear();
    }

    private Scheduler() {}
}
