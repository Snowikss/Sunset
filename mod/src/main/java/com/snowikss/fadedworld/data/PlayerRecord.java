package com.snowikss.fadedworld.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PlayerRecord {
    public final UUID id;
    public String name = "?";
    public long lastSeenMillis;
    public boolean ready;
    public boolean heardIntro;

    /** Total points this player has given to the Core, all time. */
    public double totalContributed;
    /** Points given in the current stage (counts toward the cap). */
    public double stageContributed;

    /** Current task: pool key, amount asked, amount delivered. */
    public String taskKey = "";
    public int taskAmount;
    public int taskDelivered;
    public int tasksDone;
    public boolean rerollUsed;
    public String lastTaskKey = "";
    /** Statistic counts at the moment of the last task, used to see what the player did since. */
    public Map<String, Integer> statSnapshot = new HashMap<>();

    public boolean sealed;

    /** "Concern" bar 0..100: deaths and kills with the Darkness blade fill it; it fades near the Core. */
    public double concern;

    /** Personal whispers, so they can be reread. */
    public List<String> whispers = new ArrayList<>();
    /** «Лучи» skill tree: unspent points, chosen class (branch) and unlocked nodes. */
    public int rays;
    public String rayClass = "";
    public java.util.Set<String> rayNodes = new java.util.LinkedHashSet<>();

    public PlayerRecord(UUID id) {
        this.id = id;
    }

    public boolean hasTask() {
        return !taskKey.isEmpty() && taskAmount > 0;
    }

    public boolean taskComplete() {
        return hasTask() && taskDelivered >= taskAmount;
    }

    public int taskRemaining() {
        return Math.max(0, taskAmount - taskDelivered);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("name", name);
        t.putLong("lastSeen", lastSeenMillis);
        t.putBoolean("ready", ready);
        t.putBoolean("heardIntro", heardIntro);
        t.putDouble("total", totalContributed);
        t.putDouble("stage", stageContributed);
        t.putString("taskKey", taskKey);
        t.putInt("taskAmount", taskAmount);
        t.putInt("taskDelivered", taskDelivered);
        t.putInt("tasksDone", tasksDone);
        t.putBoolean("rerollUsed", rerollUsed);
        t.putString("lastTaskKey", lastTaskKey);
        t.putBoolean("sealed", sealed);
        t.putDouble("concern", concern);
        CompoundTag snap = new CompoundTag();
        statSnapshot.forEach(snap::putInt);
        t.put("snap", snap);
        ListTag w = new ListTag();
        for (String s : whispers) w.add(StringTag.valueOf(s));
        t.put("whispers", w);
        t.putInt("rays", rays);
        t.putString("rayClass", rayClass);
        t.putString("rayNodes", String.join(",", rayNodes));
        return t;
    }

    public static PlayerRecord load(CompoundTag t) {
        PlayerRecord r = new PlayerRecord(t.getUUID("id"));
        r.name = t.getString("name");
        r.lastSeenMillis = t.getLong("lastSeen");
        r.ready = t.getBoolean("ready");
        r.heardIntro = t.getBoolean("heardIntro");
        r.totalContributed = t.getDouble("total");
        r.stageContributed = t.getDouble("stage");
        r.taskKey = t.getString("taskKey");
        r.taskAmount = t.getInt("taskAmount");
        r.taskDelivered = t.getInt("taskDelivered");
        r.tasksDone = t.getInt("tasksDone");
        r.rerollUsed = t.getBoolean("rerollUsed");
        r.lastTaskKey = t.getString("lastTaskKey");
        r.sealed = t.getBoolean("sealed");
        r.concern = t.getDouble("concern");
        CompoundTag snap = t.getCompound("snap");
        for (String k : snap.getAllKeys()) r.statSnapshot.put(k, snap.getInt(k));
        ListTag w = t.getList("whispers", Tag.TAG_STRING);
        for (int i = 0; i < w.size(); i++) r.whispers.add(w.getString(i));
        r.rays = t.getInt("rays");
        r.rayClass = t.getString("rayClass");
        for (String n : t.getString("rayNodes").split(",")) if (!n.isEmpty()) r.rayNodes.add(n);
        return r;
    }
}
