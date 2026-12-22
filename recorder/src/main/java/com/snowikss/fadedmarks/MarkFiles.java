package com.snowikss.fadedmarks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * The same marks in three forms: .txt to read, .srt which any editor (and any video player) shows as a track of captions,
 * .edl which DaVinci Resolve imports as timeline markers.
 */
public final class MarkFiles {
    private static final int CAPTION = 4;

    private MarkFiles() {
    }

    public static void write(Path folder, String name, String textName, Analyzer a, String clockNote, double fps) throws IOException {
        Files.createDirectories(folder);
        // The byte order mark keeps Russian letters readable in old Windows programs.
        Files.writeString(folder.resolve(textName + ".txt"), "\uFEFF" + text(a, clockNote).replace("\n", "\r\n"), StandardCharsets.UTF_8);
        Files.writeString(folder.resolve(name + ".srt"), srt(a), StandardCharsets.UTF_8);
        Files.writeString(folder.resolve(name + ".edl"), edl(a, fps), StandardCharsets.UTF_8);
    }

    static String text(Analyzer a, String clockNote) {
        StringBuilder b = new StringBuilder("МЕТКИ ДЛЯ МОНТАЖА\n\n");
        b.append("Длина: ").append(time(a.length)).append(". Можно подрезать: ").append(time(a.total(Span.Advice.TRIM)))
                .append(". Стройки на таймлапс: ").append(time(a.total(Span.Advice.TIMELAPSE))).append(".\n").append(clockNote).append('\n');
        if (!a.micHeard) b.append("Микрофон в OBS не слышно, поэтому «молча» здесь может быть ошибкой: проверяй на слух.\n");
        moments(b, "ТВОИ МЕТКИ (клавиша)", a, Moment.Kind.MINE);
        moments(b, "МОМЕНТЫ", a, Moment.Kind.EVENT, Moment.Kind.LOUD);
        spans(b, "ПРОВЕРЬ, ПРЕЖДЕ ЧЕМ РЕЗАТЬ: тихо, но, может, ты прислушиваешься", a, Span.Advice.KEEP);
        spans(b, "НА ТАЙМЛАПС", a, Span.Advice.TIMELAPSE);
        spans(b, "МОЖНО ПОДРЕЗАТЬ ИЛИ УСКОРИТЬ", a, Span.Advice.TRIM);
        moments(b, "ГОВОРИТ СЮЖЕТ", a, Moment.Kind.STORY);
        return b.toString();
    }

    private static void moments(StringBuilder b, String title, Analyzer a, Moment.Kind... kinds) {
        List<Moment> list = a.moments.stream().filter(m -> List.of(kinds).contains(m.kind())).toList();
        if (list.isEmpty()) return;
        b.append('\n').append(title).append('\n');
        for (Moment m : list) b.append(time((int) m.second())).append("  ").append(m.text()).append('\n');
    }

    private static void spans(StringBuilder b, String title, Analyzer a, Span.Advice advice) {
        List<Span> list = a.spans.stream().filter(s -> s.kind().advice == advice).toList();
        if (list.isEmpty()) return;
        b.append('\n').append(title).append('\n');
        for (Span s : list) {
            b.append(time(s.from())).append(" - ").append(time(s.to())).append("  ").append(s.kind().text).append(" (").append(length(s.length())).append(")\n");
        }
    }

    /** One caption at a time: some editors refuse overlapping ones. A moment interrupts the stretch it falls into. */
    static String srt(Analyzer a) {
        String[] label = new String[a.length];
        for (Span s : a.spans) {
            for (int i = s.from(); i < s.to(); i++) label[i] = caption(s);
        }
        for (int pass = 0; pass < 2; pass++) {
            for (Moment m : a.moments) {
                // Own marks are drawn last, so that nothing covers them.
                if ((m.kind() == Moment.Kind.MINE) != (pass == 1)) continue;
                for (int i = (int) m.second(); i < Math.min(a.length, (int) m.second() + CAPTION); i++) label[i] = caption(m);
            }
        }
        StringBuilder b = new StringBuilder();
        int number = 1;
        for (int i = 0; i < a.length; ) {
            int end = i;
            while (end < a.length && java.util.Objects.equals(label[end], label[i])) end++;
            if (label[i] != null) b.append(number++).append('\n').append(time(i)).append(",000 --> ").append(time(end)).append(",000\n").append(label[i]).append("\n\n");
            i = end;
        }
        return b.toString();
    }

    static String edl(Analyzer a, double fps) {
        record Mark(double second, int length, String color, String text) {
        }
        List<Mark> marks = new java.util.ArrayList<>();
        for (Moment m : a.moments) {
            marks.add(new Mark(m.second(), 0, m.kind() == Moment.Kind.MINE ? "Red" : m.kind() == Moment.Kind.STORY ? "Purple" : "Yellow", caption(m)));
        }
        for (Span s : a.spans) {
            marks.add(new Mark(s.from(), s.length(), switch (s.kind().advice) {
                case TRIM -> "Blue";
                case TIMELAPSE -> "Cyan";
                case KEEP -> "Green";
            }, caption(s)));
        }
        marks.sort((x, y) -> Double.compare(x.second, y.second));
        StringBuilder b = new StringBuilder("TITLE: Marks\nFCM: NON-DROP FRAME\n\n");
        int rate = (int) Math.round(fps), number = 1;
        for (Mark m : marks) {
            // Timelines of DaVinci Resolve start at one hour; timecode counts frames, also when there are 59.94 of them in a second.
            long frame = Math.round(m.second * fps) + 3600L * rate;
            String from = timecode(frame, rate), to = timecode(frame + 1, rate);
            b.append(String.format(Locale.ROOT, "%03d  001      V     C        %s %s %s %s  \n |C:ResolveColor%s |M:%s |D:%d\n\n",
                    number++, from, to, from, to, m.color, m.text, Math.max(1, Math.round(m.length * fps))));
        }
        return b.toString();
    }

    private static String caption(Moment m) {
        return switch (m.kind()) {
            case MINE -> "★ " + m.text();
            case STORY -> "Сюжет: " + m.text();
            default -> "! " + m.text();
        };
    }

    private static String caption(Span s) {
        return switch (s.kind().advice) {
            case TRIM -> "[подрезать] ";
            case TIMELAPSE -> "[таймлапс] ";
            case KEEP -> "[проверь] ";
        } + s.kind().text;
    }

    private static String timecode(long frame, int rate) {
        long s = frame / rate;
        return String.format(Locale.ROOT, "%02d:%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60, frame % rate);
    }

    static String time(int s) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }

    private static String length(int s) {
        return s < 60 ? s + " с" : s / 60 + " мин " + s % 60 + " с";
    }
}
