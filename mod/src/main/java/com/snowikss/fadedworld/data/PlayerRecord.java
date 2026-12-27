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
    /** Saw the prologue (the flight to the Core before the first touch). */
    public boolean heardPrologue;
    /** Got the Core's first gift: a little food and wood (once per player). */
    public boolean gotStarter;
    /** The Core has already spoken to this player on their first way under the ground, and on the first way below the old stone. */
    public boolean mineFirst, mineDeep;
    /** Scenes with a flying camera this player has already seen in full. */
    public final java.util.Set<String> seenScenes = new java.util.LinkedHashSet<>();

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
    /** Other paths opened in full by a Star of crossroads, and Stars used but not yet spent on a path. */
    public final java.util.Set<String> rayOpen = new java.util.LinkedHashSet<>();
    public int raySpare;
    /** Which make of the tree the nodes belong to, see Rays.TREE. */
    public int rayTree = com.snowikss.fadedworld.game.Rays.TREE;
    /** Seconds a Shadow has already spent beyond the Wall on their own breath; the day the Core last thanked a Grower. */
    public double darkSpent;
    public long thanksDay = -1;
    /** The very first path this player chose: it never changes and gives the clothes and the glow. */
    public String firstClass = "";
    /** What of them is shown: 1 clothes, 2 glow, 3 both, 0 nothing. */
    public int garb = 3;
    /** Companions. */
    public boolean hasWisp, hasEcho, echoBroken, echoAway, wispSpoke, wispSpoke2;
    /** Traits of the small light the player has already been told about, comma separated. */
    public String wispSeen = "";
    /** The small light's tree: open skills, those of them learned for free, and how much each one has been used. */
    public final java.util.Set<String> wispNodes = new java.util.LinkedHashSet<>(), wispFree = new java.util.LinkedHashSet<>();
    public final Map<String, Double> wispUse = new HashMap<>();
    /** What the small light wears, 0 for nothing. */
    public int wispWear;
    /** The class whose tree the small light stands in, see WispTree.replant. */
    public String wispTree = "";
    /** Times it was stroked, and how tired it is, 0..100. */
    public int wispPets;
    public double wispTired;
    /** Kinds of ore the small light shows and brings, see WispTree.ORES. */
    public final java.util.Set<String> wispOres = new java.util.LinkedHashSet<>(com.snowikss.fadedworld.game.WispTree.ORES_FIRST);
    public double wispXp, echoGrowth;
    public int wispMine, wispFight, wispExplore, bladeKills;
    public float echoHp = 20;
    public long echoReturnAt;

    /** The quest shown on the screen and on the compass, empty for none. */
    public String questPin = "";

    /** Own marks on the land, see game/Marks. */
    public record Mark(int number, String title, long at, int color) {}

    public final List<Mark> marks = new ArrayList<>();
    /** Who has been killed how many times, by the id of the kind, see game/Foes. */
    public final Map<String, Integer> foes = new java.util.LinkedHashMap<>();

    /** Barter at the Core: the day of the last exchange and how often each offer was used that day. */
    public long tradeDay = -1;
    public final Map<String, Integer> trades = new HashMap<>();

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
        t.putBoolean("heardPrologue", heardPrologue);
        t.putBoolean("gotStarter", gotStarter);
        t.putBoolean("mineFirst", mineFirst);
        t.putBoolean("mineDeep", mineDeep);
        t.putString("seenScenes", String.join(",", seenScenes));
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
        t.putString("rayOpen", String.join(",", rayOpen));
        t.putInt("raySpare", raySpare);
        t.putInt("rayTree", rayTree);
        t.putDouble("darkSpent", darkSpent);
        t.putLong("thanksDay", thanksDay);
        t.putString("firstClass", firstClass);
        t.putInt("garb", garb);
        CompoundTag c = new CompoundTag();
        c.putBoolean("wisp", hasWisp);
        c.putBoolean("echo", hasEcho);
        c.putBoolean("echoBroken", echoBroken);
        c.putBoolean("echoAway", echoAway);
        c.putBoolean("spoke", wispSpoke);
        c.putBoolean("spoke2", wispSpoke2);
        c.putString("wispSeen", wispSeen);
        c.putString("wispNodes", String.join(",", wispNodes));
        c.putString("wispFree", String.join(",", wispFree));
        CompoundTag use = new CompoundTag();
        wispUse.forEach(use::putDouble);
        c.put("wispUse", use);
        c.putInt("wispWear", wispWear);
        c.putString("wispTree", wispTree);
        c.putInt("wispPets", wispPets);
        c.putDouble("wispTired", wispTired);
        c.putString("wispOres", String.join(",", wispOres));
        c.putDouble("wispXp", wispXp);
        c.putDouble("echoGrowth", echoGrowth);
        c.putInt("mine", wispMine);
        c.putInt("fight", wispFight);
        c.putInt("explore", wispExplore);
        c.putInt("bladeKills", bladeKills);
        c.putFloat("echoHp", echoHp);
        c.putLong("echoReturn", echoReturnAt);
        t.put("companions", c);
        CompoundTag tr = new CompoundTag();
        trades.forEach(tr::putInt);
        t.put("trades", tr);
        t.putLong("tradeDay", tradeDay);
        t.putString("questPin", questPin);
        ListTag ms = new ListTag();
        for (Mark m : marks) {
            CompoundTag q = new CompoundTag();
            q.putInt("n", m.number);
            q.putString("title", m.title);
            q.putLong("at", m.at);
            q.putInt("color", m.color);
            ms.add(q);
        }
        t.put("marks", ms);
        CompoundTag fs = new CompoundTag();
        foes.forEach(fs::putInt);
        t.put("foes", fs);
        return t;
    }

    public static PlayerRecord load(CompoundTag t) {
        PlayerRecord r = new PlayerRecord(t.getUUID("id"));
        r.name = t.getString("name");
        r.lastSeenMillis = t.getLong("lastSeen");
        r.ready = t.getBoolean("ready");
        r.heardIntro = t.getBoolean("heardIntro");
        r.heardPrologue = t.getBoolean("heardPrologue");
        r.gotStarter = t.getBoolean("gotStarter");
        r.mineFirst = t.getBoolean("mineFirst");
        r.mineDeep = t.getBoolean("mineDeep");
        for (String n : t.getString("seenScenes").split(",")) if (!n.isEmpty()) r.seenScenes.add(n);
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
        for (String n : t.getString("rayOpen").split(",")) if (!n.isEmpty()) r.rayOpen.add(n);
        r.raySpare = t.getInt("raySpare");
        r.rayTree = t.contains("rayTree") ? t.getInt("rayTree") : 1;
        r.darkSpent = t.getDouble("darkSpent");
        r.thanksDay = t.contains("thanksDay") ? t.getLong("thanksDay") : -1;
        r.firstClass = t.getString("firstClass");
        r.garb = t.contains("garb") ? t.getInt("garb") : 3;
        CompoundTag tr = t.getCompound("trades");
        for (String k : tr.getAllKeys()) r.trades.put(k, tr.getInt(k));
        r.tradeDay = t.contains("tradeDay") ? t.getLong("tradeDay") : -1;
        r.questPin = t.getString("questPin");
        ListTag ms = t.getList("marks", Tag.TAG_COMPOUND);
        for (int i = 0; i < ms.size(); i++) {
            CompoundTag q = ms.getCompound(i);
            r.marks.add(new Mark(q.getInt("n"), q.getString("title"), q.getLong("at"), q.getInt("color")));
        }
        CompoundTag fs = t.getCompound("foes");
        for (String k : fs.getAllKeys()) r.foes.put(k, fs.getInt(k));
        CompoundTag c = t.getCompound("companions");
        r.hasWisp = c.getBoolean("wisp");
        r.hasEcho = c.getBoolean("echo");
        r.echoBroken = c.getBoolean("echoBroken");
        r.echoAway = c.getBoolean("echoAway");
        r.wispSpoke = c.getBoolean("spoke");
        r.wispSpoke2 = c.getBoolean("spoke2");
        r.wispSeen = c.getString("wispSeen");
        for (String n : c.getString("wispNodes").split(",")) if (!n.isEmpty()) r.wispNodes.add(n);
        for (String n : c.getString("wispFree").split(",")) if (!n.isEmpty()) r.wispFree.add(n);
        CompoundTag use = c.getCompound("wispUse");
        for (String k : use.getAllKeys()) r.wispUse.put(k, use.getDouble(k));
        r.wispWear = c.getInt("wispWear");
        r.wispTree = c.getString("wispTree");
        r.wispPets = c.getInt("wispPets");
        r.wispTired = c.getDouble("wispTired");
        if (c.contains("wispOres")) {
            r.wispOres.clear();
            for (String n : c.getString("wispOres").split(",")) if (!n.isEmpty()) r.wispOres.add(n);
        }
        r.wispXp = c.getDouble("wispXp");
        r.echoGrowth = c.getDouble("echoGrowth");
        r.wispMine = c.getInt("mine");
        r.wispFight = c.getInt("fight");
        r.wispExplore = c.getInt("explore");
        r.bladeKills = c.getInt("bladeKills");
        r.echoHp = c.contains("echoHp") ? c.getFloat("echoHp") : 20F;
        r.echoReturnAt = c.getLong("echoReturn");
        return r;
    }
}
