package com.snowikss.fadedworld.act1;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** What act 1 remembers between starts of the server. It is a file of its own: the state of act 0 is never touched. */
public final class Act1State extends SavedData {
    /** What has been carried out to the scrap, by everybody together. */
    int stock;
    boolean done;
    /** Everything ever carried out; the stock can be spent, this only grows. */
    int brought;
    /** Which of the three shadows are home, a bit for each, and what the Scout does. */
    int found;
    boolean searching;
    /** The Gardener grows the land, not flowers. */
    boolean tending;
    /** Where the wall of the light stands, see Home.wall. */
    int ring = HomeLand.WALL[0];
    /** The town hall: stages that stand, blocks laid of the next one (-1 = not paid for yet), whether the Porter builds. */
    int stage, raised = -1;
    /** How often the blade was made better, how many creatures of the Light were put out. */
    int blade, felled, held;
    /** How many phases of the giant are behind us; 3 = it is over. */
    int giant;
    /** How act 1 has ended: 0 = not yet, 1 = the Light sleeps, 2 = it was taken. */
    int ending;
    boolean building;
    /** How many of her words about the land have been said; who has seen the opening. */
    int said;
    /** The raids, see Raids: how many, how many won, what is earned, the number of the village that stands now and how hard it is. */
    int raids, won, xp, seed, hard;
    /** Pieces of memories, the raid of the last one, and the memory (from 1) that is whole but not shown yet. */
    int shards, shardRaid, untold;
    /** The home land: a bit for each part that is ours, the same for those that have bloomed, and which plan stands in the world. */
    int parts, painted, homeBuilt;
    /** Besides the pieces of the night (stock): sparks and keepsakes; see Works for the houses, what was learnt, who was hired and what is being built (-1 = nothing). */
    int sparks, keeps, hired, job = -1, strokes;
    /** What each of the hired shades does, see Folk. */
    int[] jobs = new int[WorksPlan.MOST];
    int[] houses = new int[WorksPlan.HOUSES.length], arts = new int[WorksPlan.ARTS.length];
    CompoundTag seen = new CompoundTag();
    /** What the players and those who talk remember of each other, see Talk. */
    CompoundTag talk = new CompoundTag();
    /** Where each player came from and how they were: uuid -> dim, place, mode, food. */
    CompoundTag guests = new CompoundTag();

    static Act1State get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Act1State::load, Act1State::new, "fadedworld_act1");
    }

    private static Act1State load(CompoundTag t) {
        Act1State s = new Act1State();
        s.stock = t.getInt("stock");
        s.brought = Math.max(s.stock, t.getInt("brought"));
        s.found = t.getInt("found");
        s.searching = t.getBoolean("searching");
        s.tending = t.getBoolean("tending");
        s.stage = t.getInt("stage");
        s.raised = t.contains("raised") ? t.getInt("raised") : -1;
        s.building = t.getBoolean("building");
        s.said = t.getInt("said");
        int[] r = t.getIntArray("raid");
        if (r.length == 8) {
            s.raids = r[0];
            s.won = r[1];
            s.xp = r[2];
            s.seed = r[3];
            s.hard = r[4];
            s.shards = r[5];
            s.shardRaid = r[6];
            s.untold = r[7];
        }
        s.talk = t.getCompound("talk");
        s.seen = t.getCompound("seen");
        s.done = t.getBoolean("done");
        s.parts = t.getInt("parts");
        int[] w = t.getIntArray("works");
        if (w.length == 5) {
            s.sparks = w[0];
            s.keeps = w[1];
            s.hired = w[2];
            s.job = w[3];
            s.strokes = w[4];
        }
        s.blade = t.getInt("blade");
        s.felled = t.getInt("felled");
        s.held = t.getInt("held");
        s.giant = t.getInt("giant");
        s.ending = t.getInt("ending");
        s.houses = java.util.Arrays.copyOf(t.getIntArray("houses"), s.houses.length);
        s.arts = java.util.Arrays.copyOf(t.getIntArray("arts"), s.arts.length);
        s.jobs = java.util.Arrays.copyOf(t.getIntArray("jobs"), s.jobs.length);
        s.painted = t.getInt("painted");
        s.homeBuilt = t.getInt("home_built");
        // what was played in the first village by the hut does not fit this world: it begins anew, only the guests find their way back
        if (s.homeBuilt == 0) {
            Act1State n = new Act1State();
            n.guests = t.getCompound("guests");
            return n;
        }
        s.guests = t.getCompound("guests");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("stock", stock);
        t.putBoolean("done", done);
        t.putInt("brought", brought);
        t.putInt("found", found);
        t.putBoolean("searching", searching);
        t.putBoolean("tending", tending);
        t.putInt("stage", stage);
        t.putInt("raised", raised);
        t.putBoolean("building", building);
        t.putInt("said", said);
        t.putIntArray("raid", new int[]{raids, won, xp, seed, hard, shards, shardRaid, untold});
        t.put("seen", seen.copy());
        t.put("talk", talk.copy());
        t.putInt("parts", parts);
        t.putIntArray("works", new int[]{sparks, keeps, hired, job, strokes});
        t.putInt("blade", blade);
        t.putInt("felled", felled);
        t.putInt("held", held);
        t.putInt("giant", giant);
        t.putInt("ending", ending);
        t.putIntArray("houses", houses.clone());
        t.putIntArray("arts", arts.clone());
        t.putIntArray("jobs", jobs.clone());
        t.putInt("painted", painted);
        t.putInt("home_built", homeBuilt);
        t.put("guests", guests.copy());
        return t;
    }
}
