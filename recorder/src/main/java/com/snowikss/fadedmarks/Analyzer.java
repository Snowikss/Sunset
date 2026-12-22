package com.snowikss.fadedmarks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * Turns seconds into labelled stretches. Silence alone never means boring: a player who froze next to something dangerous,
 * or who stands and looks around, is listening, and that is told apart from being away from the keyboard.
 */
public final class Analyzer {
    /** Seconds around speech, danger and moments that are never called boring. */
    private static final int AROUND_SPEECH = 3, AROUND_DANGER = 5, BEFORE_MOMENT = 8, AFTER_MOMENT = 5, AROUND_SCARY = 15;

    public final List<Span> spans = new ArrayList<>();
    public final List<Moment> moments = new ArrayList<>();
    public final int length;
    public final boolean micHeard;

    private final Sample[] at;
    private final Span.Kind[] kind;

    public Analyzer(List<Sample> samples, List<Moment> found) {
        length = samples.isEmpty() ? 0 : samples.get(samples.size() - 1).second + 1;
        at = new Sample[length];
        kind = new Span.Kind[length];
        for (Sample s : samples) at[s.second] = s;

        micHeard = samples.stream().anyMatch(s -> s.mic > -90);
        float threshold = speechThreshold(samples);
        boolean[] talk = mask(i -> at[i] != null && (at[i].voice || at[i].mic > threshold));
        moments.addAll(found);
        addLoud(threshold);
        moments.sort((a, b) -> Double.compare(a.second(), b.second()));

        boolean[] danger = widen(mask(i -> at[i] != null && at[i].danger), AROUND_DANGER, AROUND_DANGER);
        boolean[] scary = widen(mask(i -> at[i] != null && (at[i].scary || at[i].danger)), AROUND_SCARY, AROUND_SCARY);
        boolean[] talking = widen(talk, AROUND_SPEECH, AROUND_SPEECH);
        boolean[] special = new boolean[length];
        for (Moment m : moments) {
            for (int i = Math.max(0, (int) m.second() - BEFORE_MOMENT); i < Math.min(length, m.second() + AFTER_MOMENT); i++) special[i] = true;
        }
        boolean[] quiet = mask(i -> at[i] != null && !talking[i] && !danger[i] && !special[i]);

        put(mask(i -> at[i] == null), 1, 5, Span.Kind.AWAY);
        // Talking does not spoil a timelapse: a whole house is one stretch.
        builds();
        put(mask(i -> quiet[i] && at[i].paused), 1, 3, Span.Kind.PAUSE);
        put(mask(i -> quiet[i] && at[i].digging), 6, 20, Span.Kind.DIG, quiet);
        put(mask(i -> quiet[i] && at[i].screen), 3, 15, Span.Kind.SCREEN, quiet);
        still(talking, special, scary);
        put(mask(i -> quiet[i] && at[i].moving), 5, 40, Span.Kind.WALK, quiet);

        for (int i = 0; i < length; ) {
            int end = i;
            while (end < length && kind[end] == kind[i]) end++;
            if (kind[i] != null) spans.add(new Span(i, end, kind[i]));
            i = end;
        }
    }

    public int total(Span.Advice advice) {
        return spans.stream().filter(s -> s.kind().advice == advice).mapToInt(Span::length).sum();
    }

    /** Rooms and microphones differ, so the noise of this recording itself is the starting point. */
    private static float speechThreshold(List<Sample> samples) {
        double[] levels = samples.stream().mapToDouble(s -> s.mic).filter(m -> m > -90).sorted().toArray();
        if (levels.length == 0) return 0;
        // If a noise gate silences the pauses, only speech is left above -90 dB and there is no noise to measure.
        boolean gate = levels.length < samples.size() * 0.8;
        return gate ? -50 : (float) Math.min(-25, Math.max(-50, levels[levels.length / 10] + 10));
    }

    private void addLoud(float threshold) {
        double[] speech = Arrays.stream(at).filter(s -> s != null && s.mic > threshold).mapToDouble(s -> s.mic).sorted().toArray();
        if (speech.length < 30) return;
        double loud = Math.max(speech[speech.length / 2] + 9, -20);
        int last = -100;
        for (int i = 0; i < length; i++) {
            if (at[i] == null || at[i].mic < loud) continue;
            if (i - last > 12) moments.add(new Moment(i, Moment.Kind.LOUD, "Громко: крик или смех"));
            last = i;
        }
    }

    private void builds() {
        int gap = 25;
        for (int i = 0; i < length; i++) {
            if (at[i] == null || at[i].placed == 0) continue;
            int last = i, blocks = 0, fights = 0;
            for (int j = i; j < length && j - last <= gap && at[j] != null; j++) {
                if (at[j].danger) fights++;
                if (at[j].placed > 0) {
                    last = j;
                    blocks += at[j].placed;
                }
            }
            if (last - i >= 60 && blocks >= 20 && fights * 4 < last - i) fill(i, last + 1, Span.Kind.BUILD);
            i = last;
        }
    }

    private void still(boolean[] talking, boolean[] special, boolean[] scary) {
        boolean[] still = mask(i -> at[i] != null && kind[i] == null && !talking[i] && !special[i]
                && !at[i].moving && !at[i].digging && at[i].placed == 0 && !at[i].screen && !at[i].paused);
        for (int i = 0; i < length; i++) {
            if (!still[i]) continue;
            int end = i;
            while (end < length && still[end]) end++;
            for (int from = i; from < end; ) {
                boolean tense = scary[from], away = !at[from].input;
                int to = from;
                while (to < end && scary[to] == tense && (tense || !at[to].input == away)) to++;
                if (tense) {
                    // Nobody listens for minutes without touching the mouse.
                    int touched = to;
                    while (touched > from && !at[touched - 1].input) touched--;
                    int listen = Math.min(to, touched + 60);
                    if (listen - from >= 6) fill(from, listen, Span.Kind.LISTEN);
                    if (to - listen >= 20) fill(listen, to, Span.Kind.AFK);
                } else if (away && to - from >= 20) {
                    fill(from, to, Span.Kind.AFK);
                }
                from = to;
            }
            i = end;
        }
        put(mask(i -> still[i] && kind[i] == null), 1, 20, Span.Kind.STILL);
    }

    private void put(boolean[] on, int gap, int least, Span.Kind as) {
        put(on, gap, least, as, null);
    }

    /** Marks runs of a mask: breaks up to {@code gap} seconds are bridged where {@code through} allows it. */
    private void put(boolean[] on, int gap, int least, Span.Kind as, boolean[] through) {
        for (int i = 0; i < length; i++) {
            if (!on[i] || kind[i] != null) continue;
            int last = i;
            for (int j = i + 1; j < length && j - last <= gap && kind[j] == null && (on[j] || through == null || through[j]); j++) {
                if (on[j]) last = j;
            }
            if (last + 1 - i >= least) fill(i, last + 1, as);
            i = last;
        }
    }

    private void fill(int from, int to, Span.Kind as) {
        for (int i = from; i < to; i++) if (kind[i] == null) kind[i] = as;
    }

    private boolean[] mask(IntPredicate test) {
        boolean[] out = new boolean[length];
        for (int i = 0; i < length; i++) out[i] = test.test(i);
        return out;
    }

    private static boolean[] widen(boolean[] in, int before, int after) {
        boolean[] out = new boolean[in.length];
        for (int i = 0; i < in.length; i++) {
            if (in[i]) Arrays.fill(out, Math.max(0, i - before), Math.min(in.length, i + after + 1), true);
        }
        return out;
    }
}
