package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Home;
import com.snowikss.fadedworld.act1.Act1Map.Spot;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What stands in the houses of the Light and where, read from houses/candle_room_*_places.txt. No Minecraft in here. */
final class RoomPlan {
    static final String[] HOUSES = {"tall", "stub", "goose"};
    /** The small things one can carry off, in the order of their kinds. */
    static final String[] TRINKETS = {"honey", "pie", "egg", "candlestick", "bell", "clock", "mirror", "musicbox"};
    private static final double[] OFTEN = {0.18, 0.36, 0.54, 0.69, 0.82, 0.88, 0.94, 1};

    /** what: wardrobe, dresser, chest, loot or use_...; cell: its block, y from the floor; x, y, z: its foot; fx, fz: where its front looks. All of it in the world. */
    record Piece(int house, String what, Spot cell, double x, double y, double z, int fx, int fz) {
        boolean is(String s) {
            return what.equals(s);
        }

        boolean use() {
            return what.startsWith("use_");
        }

        boolean loud() {
            return what.endsWith("_noise");
        }
    }

    private static final Map<String, List<String[]>> FILES = new ConcurrentHashMap<>();

    private static List<String[]> file(String name) {
        return FILES.computeIfAbsent(name, k -> {
            try (InputStream in = RoomPlan.class.getResourceAsStream("/assets/fadedworld/houses/" + name + ".txt")) {
                if (in == null) throw new IOException("no " + name);
                List<String[]> out = new ArrayList<>();
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) if (!line.isBlank() && !line.startsWith("#")) out.add(line.trim().split("\\s+"));
                return out;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** As it lies when the front of the house looks along dx, dz; it was made with the front to the north. */
    private static double[] turned(double x, double z, Home h) {
        return new double[]{-z * h.dx() - x * h.dz(), x * h.dx() - z * h.dz()};
    }

    /** Cells of the floor and above that the room itself fills: beds, tables, stoves, and the two things one can search. */
    static List<Spot> solid(int kind, Home h) {
        List<Spot> out = new ArrayList<>();
        for (String[] n : file("candle_room_" + HOUSES[kind])) out.add(cell(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]), h));
        for (Piece p : pieces(0, kind, h)) for (int y = 0; y < (p.is("wardrobe") ? 3 : p.is("dresser") ? 1 : 0); y++) out.add(new Spot(p.cell.x(), y, p.cell.z()));
        return out;
    }

    private static Spot cell(double x, double y, double z, Home h) {
        double[] t = turned(x, z, h);
        return new Spot(h.x() + (int) Math.round(t[0]), (int) Math.floor(y), h.z() + (int) Math.round(t[1]));
    }

    static List<Piece> pieces(int house, int kind, Home h) {
        List<Piece> out = new ArrayList<>();
        for (String[] n : file("candle_room_" + HOUSES[kind] + "_places")) {
            double x = Double.parseDouble(n[1]), y = Double.parseDouble(n[2]), z = Double.parseDouble(n[3]), yaw = Math.toRadians(Double.parseDouble(n[4]));
            double[] t = turned(x, z, h), f = turned(-Math.sin(yaw), Math.cos(yaw), h);
            out.add(new Piece(house, n[0], cell(x, y, z, h), h.x() + 0.5 + t[0], y, h.z() + 0.5 + t[1], (int) Math.round(f[0]), (int) Math.round(f[1])));
        }
        return out;
    }

    static Piece chest(int house, int kind, Home h) {
        for (Piece p : pieces(house, kind, h)) if (p.is("chest")) return p;
        throw new IllegalStateException();
    }

    // ------------------------------------------------------------------ what is in them, always the same for the same land

    private static double luck(int seed, Piece p, int k) {
        return HomeLand.hash(p.cell.x() * 3 + seed % 7919, p.cell.z() * 3 + p.cell.y() - seed % 104729, 200 + k);
    }

    /** Not every shelf is laid. */
    static boolean there(int seed, Piece p) {
        return luck(seed, p, 6) < 0.6;
    }

    static int trinket(int seed, Piece p) {
        double n = luck(seed, p, 1);
        int i = 0;
        while (n >= OFTEN[i]) i++;
        return i;
    }

    /** Dear things are keepsakes, things that give light are sparks, the rest is good for building. */
    static int worth(int trinket) {
        return trinket < 3 ? WorksPlan.NIGHT : trinket < 5 ? WorksPlan.SPARK : WorksPlan.KEEP;
    }

    /** Half of the chests are locked. */
    static boolean locked(int seed, Piece chest) {
        return luck(seed, chest, 2) < 0.5;
    }

    /** In which of the two the key of the house lies. */
    static boolean key(int seed, Piece chest, Piece here) {
        return here.is(luck(seed, chest, 3) < 0.5 ? "wardrobe" : "dresser");
    }

    /** What else one finds there: a kind of loot, or -1. */
    static int inside(int seed, Piece p) {
        double n = luck(seed, p, 4);
        return n < 0.3 ? -1 : n < 0.72 ? WorksPlan.NIGHT : n < 0.92 ? WorksPlan.SPARK : WorksPlan.KEEP;
    }

    /** A picture, a pot, a bed: now and then something is hidden there. */
    static int hidden(int seed, Piece p) {
        double n = luck(seed, p, 5);
        return n < 0.72 ? -1 : n < 0.88 ? WorksPlan.NIGHT : WorksPlan.SPARK;
    }

    private RoomPlan() {}
}
