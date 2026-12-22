package com.snowikss.fadedmarks;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Marks of one recording. Saved every minute, so a crash of the game loses little. */
final class Session {
    /** The clock of the video; without OBS it counts from the entrance into the world. */
    final boolean video;
    private final LocalDateTime began = LocalDateTime.now();
    private final long beganNano = System.nanoTime();
    private final Path folder = FMLPaths.GAMEDIR.get().resolve("marks");
    private final String name = "marks " + began.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"));
    private final List<Sample> samples = new ArrayList<>();
    private final List<Moment> moments = new ArrayList<>();
    private final Map<String, Double> lastTime = new HashMap<>();
    private int own;

    Session(boolean video) {
        this.video = video;
    }

    double now(Obs obs) {
        return video ? obs.videoTime() / 1000.0 : (System.nanoTime() - beganNano) / 1e9;
    }

    int mark(double second) {
        moments.add(new Moment(second, Moment.Kind.MINE, "Метка " + ++own));
        return own;
    }

    /** The same thing again within {@code quietFor} seconds is still the same moment. */
    void moment(double second, Moment.Kind kind, String text, int quietFor) {
        Double last = lastTime.put(text, second);
        if (last == null || second - last > quietFor) moments.add(new Moment(second, kind, text));
    }

    void add(Sample s) {
        if (samples.isEmpty() || s.second > samples.get(samples.size() - 1).second) samples.add(s);
    }

    int size() {
        return samples.size();
    }

    /** Copies the data on the game thread; the writing itself may happen on another one. */
    Runnable save(double fps, String videoFile) {
        List<Sample> seconds = List.copyOf(samples);
        List<Moment> points = List.copyOf(moments);
        return () -> {
            if (seconds.isEmpty()) return;
            try {
                Analyzer a = new Analyzer(seconds, points);
                String clock = began.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));
                String note = video ? "Время считается от начала видео" + (videoFile == null ? "." : " " + fileName(videoFile) + ".")
                        : "OBS не был подключён: время считается от входа в мир, это было " + clock + ". Прибавь разницу с началом своей записи.";
                MarkFiles.write(folder, name, name, a, note, fps);
                StringBuilder csv = new StringBuilder(Sample.csvHeader()).append('\n');
                for (Sample s : seconds) csv.append(s.csv()).append('\n');
                Files.writeString(folder.resolve(name + ".csv"), csv, StandardCharsets.UTF_8);
                if (videoFile != null) {
                    Path path = Path.of(videoFile);
                    String bare = path.getFileName().toString().replaceFirst("\\.[^.]+$", "");
                    MarkFiles.write(path.toAbsolutePath().getParent(), bare, bare + " - метки", a, note, fps);
                }
                FadedMarks.LOG.info("Saved {} moments and {} stretches: {}", a.moments.size(), a.spans.size(), videoFile == null ? folder.resolve(name) : videoFile);
            } catch (IOException | RuntimeException e) {
                FadedMarks.LOG.error("Could not save the marks", e);
            }
        };
    }

    private static String fileName(String path) {
        return path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
    }
}
