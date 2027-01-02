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
    /** Where each player came from and how they were: uuid -> dim, place, mode, food. */
    CompoundTag guests = new CompoundTag();

    static Act1State get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Act1State::load, Act1State::new, "fadedworld_act1");
    }

    private static Act1State load(CompoundTag t) {
        Act1State s = new Act1State();
        s.built = t.getInt("built");
        s.stock = t.getInt("stock");
        s.done = t.getBoolean("done");
        s.guests = t.getCompound("guests");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("built", built);
        t.putInt("stock", stock);
        t.putBoolean("done", done);
        t.put("guests", guests.copy());
        return t;
    }
}
