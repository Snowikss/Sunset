package com.snowikss.fadedworld.act1;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** What act 1 remembers between starts of the server. It is a file of its own: the state of act 0 is never touched. */
public final class Act1State extends SavedData {
    /** Which plan of the village stands in the world, 0 = none. */
    int built;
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
    /** The land we hold, see Land; the fourth hole in the barrier is open. */
    CompoundTag land = new CompoundTag();
    boolean cracked;
    /** Where the barrier stands, see LandPlan.ring. */
    int ring = Act1Map.WIDE;
    /** The town hall: stages that stand, blocks laid of the next one (-1 = not paid for yet), whether the Porter builds. */
    int stage, raised = -1;
    boolean building;
    /** How many of her words about the land have been said; who has seen the opening. */
    int said;
    /** The raids, see Raids: how many, how many won, what is earned, the number of the village that stands now and how hard it is. */
    int raids, won, xp, seed, hard;
    /** Pieces of memories, the raid of the last one, and the memory (from 1) that is whole but not shown yet. */
    int shards, shardRaid, untold;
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
        s.built = t.getInt("built");
        s.stock = t.getInt("stock");
        s.brought = Math.max(s.stock, t.getInt("brought"));
        s.found = t.getInt("found");
        s.searching = t.getBoolean("searching");
        s.tending = t.getBoolean("tending");
        s.cracked = t.getBoolean("cracked");
        s.ring = t.contains("ring") ? t.getInt("ring") : s.cracked ? Act1Map.RING : Act1Map.WIDE;
        s.land = t.getCompound("land");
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
        s.guests = t.getCompound("guests");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("built", built);
        t.putInt("stock", stock);
        t.putBoolean("done", done);
        t.putInt("brought", brought);
        t.putInt("found", found);
        t.putBoolean("searching", searching);
        t.putBoolean("tending", tending);
        t.putBoolean("cracked", cracked);
        t.putInt("ring", ring);
        t.putInt("stage", stage);
        t.putInt("raised", raised);
        t.putBoolean("building", building);
        t.putInt("said", said);
        t.putIntArray("raid", new int[]{raids, won, xp, seed, hard, shards, shardRaid, untold});
        t.put("seen", seen.copy());
        t.put("talk", talk.copy());
        t.put("land", land.copy());
        t.put("guests", guests.copy());
        return t;
    }
}
