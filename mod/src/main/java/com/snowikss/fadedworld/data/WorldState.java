package com.snowikss.fadedworld.data;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** All shared progress of the server. Stored with the overworld. */
public class WorldState extends SavedData {
    private static final String NAME = "fadedworld";

    public BlockPos corePos;
    /** Where the Core first stood: ruins, Citadels and Key sites are laid out around it, so they stay put if the Core moves. */
    public BlockPos anchor;
    public boolean coreMoved;
    /** New world before the first touch: only the 3x3 around the Core is lit; the circle opens in the opening scene. */
    /** Set by an admin: only those who are online count, nobody waits for a Keeper who is away. */
    public boolean alone;
    public boolean prelude;
    /** The Core spot whose light circle was last checked for trees, water and animals. */
    public BlockPos groveFor;
    /** Which version of the starter circle check ran for groveFor (a newer one runs again in old worlds). */
    public int groveRev;
    public boolean veinPending = true; // a sure vein of Darkness ore near the edge is still to be laid
    public int herdPending;        // animals still to come into the newly lit ground
    public long herdEmptySince;    // game time since the circle has had no animals (0 = it has some)
    public Phase phase = Phase.DORMANT;
    public int stage;               // number of finished ignitions
    public double radius;           // current light radius (animated)
    public double targetRadius;     // radius the border wave moves toward
    public double stagePoints;      // points gathered toward the next ignition
    public long firstSealMillis;    // 0 = no seal yet in this stage
    public int ignitionTicks;       // progress of the running ignition
    public int ignitionTotalTicks;
    public int ignitionTrimmed;     // ticks cut off this ignition by shadows killed near the Core
    public int ignitionFed;         // ticks cut off this ignition by fuel thrown into the Core
    public int sceneStep;
    public int sceneTimer;
    public int phaseTicks;
    public boolean firstNightScareDone;
    public boolean firstNightWhisperDone;
    /** Darkness growth: seconds with someone online plus pushes from ignitions. */
    public long darkSeconds;
    /** Core Keys: how many were inserted, and the current Key site in Darkness. */
    public int keysInserted;
    public BlockPos keySite;
    public boolean keySiteBuilt;
    public boolean keyGuardSpawned;
    /** Forge loads by block position: dark shards, embers, light shards, hammer strikes. */
    public final Map<Long, int[]> forgeLoads = new HashMap<>();
    /** The Darkness learns: habit counters of the Keepers and the answers it has found. */
    public final Map<String, Double> habits = new HashMap<>();
    public final java.util.Set<String> adapted = new java.util.HashSet<>();
    /** Night events: the last night day that had one, the light radius before a Root bit it, blocks to clean up. */
    public long lastNightDay = -1;
    /** Sieges of the Core so far: they grow one by one. */
    public int sieges;
    public double nightShrink;
    public final LongOpenHashSet eventBlocks = new LongOpenHashSet();
    /** Citadels: index -> data (built, taken, sphere given, pos). */
    public CompoundTag citadels = new CompoundTag();
    /** Core machines: pos -> kind, mode, mix, buffer. And when they last worked (for catch-up after downtime). */
    public CompoundTag machines = new CompoundTag();
    public long machinesLastMillis;
    /** Life around the Core: see Settlers. */
    public CompoundTag settlers = new CompoundTag();
    /** The place beyond the Wall: see Quiet. */
    public CompoundTag quiet = new CompoundTag();
    /** Long stories and what the Keepers chose in them: see Memory and Tale. */
    public CompoundTag tales = new CompoundTag();
    /** Rare guests with a light: see LightFolk. */
    public CompoundTag lights = new CompoundTag();
    /** The Surveyor and what waits beyond the Wall: see Outside. */
    public CompoundTag outside = new CompoundTag();
    /** What stands between each player and the Darkness in person: see Umbra. */
    public CompoundTag umbra = new CompoundTag();
    /** Halls of the rare beasts: see Beasts. */
    public CompoundTag beasts = new CompoundTag();
    public final it.unimi.dsi.fastutil.ints.IntOpenHashSet builtRuins = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
    public final Map<UUID, PlayerRecord> players = new LinkedHashMap<>();
    /** How many times each item was given outside of tasks in this stage (Core hunger). */
    public final Map<String, Integer> hunger = new HashMap<>();
    public final List<String> journal = new ArrayList<>();
    public final LongOpenHashSet darkenedChunks = new LongOpenHashSet();

    public static WorldState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(WorldState::load, WorldState::new, NAME);
    }

    public PlayerRecord player(UUID id) {
        return players.computeIfAbsent(id, PlayerRecord::new);
    }

    public void addJournal(String line) {
        journal.add(line);
        while (journal.size() > 200) journal.remove(0);
        setDirty();
    }

    public BlockPos anchor() {
        return anchor != null ? anchor : corePos;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        if (corePos != null) t.put("core", NbtUtils.writeBlockPos(corePos));
        if (anchor != null) t.put("anchor", NbtUtils.writeBlockPos(anchor));
        t.putBoolean("coreMoved", coreMoved);
        t.putBoolean("alone", alone);
        t.putBoolean("prelude", prelude);
        if (groveFor != null) t.put("groveFor", NbtUtils.writeBlockPos(groveFor));
        t.putInt("groveRev", groveRev);
        t.putInt("herdPending", herdPending);
        t.putBoolean("veinDone", !veinPending);
        t.putLong("herdEmptySince", herdEmptySince);
        t.putString("phase", phase.name());
        t.putInt("stage", stage);
        t.putDouble("radius", radius);
        t.putDouble("targetRadius", targetRadius);
        t.putDouble("stagePoints", stagePoints);
        t.putLong("firstSeal", firstSealMillis);
        t.putInt("ignitionTicks", ignitionTicks);
        t.putInt("ignitionTotal", ignitionTotalTicks);
        t.putInt("ignitionTrimmed", ignitionTrimmed);
        t.putInt("ignitionFed", ignitionFed);
        t.putInt("sceneStep", sceneStep);
        t.putInt("sceneTimer", sceneTimer);
        t.putInt("phaseTicks", phaseTicks);
        t.putBoolean("nightScare", firstNightScareDone);
        t.putBoolean("nightWhisper", firstNightWhisperDone);
        t.putLong("darkSeconds", darkSeconds);
        t.putInt("keys", keysInserted);
        if (keySite != null) t.put("keySite", NbtUtils.writeBlockPos(keySite));
        t.putBoolean("keySiteBuilt", keySiteBuilt);
        t.putBoolean("keyGuard", keyGuardSpawned);
        CompoundTag fl = new CompoundTag();
        forgeLoads.forEach((k, v) -> fl.putIntArray(Long.toString(k), v));
        t.put("forges", fl);
        CompoundTag hb = new CompoundTag();
        habits.forEach(hb::putDouble);
        t.put("habits", hb);
        t.putString("adapted", String.join(",", adapted));
        t.putLong("lastNightDay", lastNightDay);
        t.putInt("sieges", sieges);
        t.putDouble("nightShrink", nightShrink);
        t.put("eventBlocks", new LongArrayTag(eventBlocks.toLongArray()));
        t.put("citadels", citadels);
        t.put("machines", machines);
        t.putLong("machinesLastMillis", machinesLastMillis);
        t.put("settlers", settlers);
        t.put("quiet", quiet);
        t.put("tales", tales);
        t.put("lights", lights);
        t.put("outside", outside);
        t.put("umbra", umbra);
        t.put("beasts", beasts);
        t.putIntArray("ruins", builtRuins.toIntArray());
        ListTag ps = new ListTag();
        for (PlayerRecord r : players.values()) ps.add(r.save());
        t.put("players", ps);
        CompoundTag h = new CompoundTag();
        hunger.forEach(h::putInt);
        t.put("hunger", h);
        ListTag j = new ListTag();
        for (String s : journal) j.add(StringTag.valueOf(s));
        t.put("journal", j);
        t.put("darkened", new LongArrayTag(darkenedChunks.toLongArray()));
        return t;
    }

    public static WorldState load(CompoundTag t) {
        WorldState s = new WorldState();
        if (t.contains("core")) s.corePos = NbtUtils.readBlockPos(t.getCompound("core"));
        if (t.contains("anchor")) s.anchor = NbtUtils.readBlockPos(t.getCompound("anchor"));
        s.coreMoved = t.getBoolean("coreMoved");
        s.alone = t.getBoolean("alone");
        s.prelude = t.getBoolean("prelude");
        if (t.contains("groveFor")) s.groveFor = NbtUtils.readBlockPos(t.getCompound("groveFor"));
        s.groveRev = t.getInt("groveRev");
        s.herdPending = t.getInt("herdPending");
        s.veinPending = !t.getBoolean("veinDone");
        s.herdEmptySince = t.getLong("herdEmptySince");
        try {
            s.phase = Phase.valueOf(t.getString("phase"));
        } catch (IllegalArgumentException e) {
            s.phase = Phase.DORMANT;
        }
        s.stage = t.getInt("stage");
        s.radius = t.getDouble("radius");
        s.targetRadius = t.getDouble("targetRadius");
        s.stagePoints = t.getDouble("stagePoints");
        s.firstSealMillis = t.getLong("firstSeal");
        s.ignitionTicks = t.getInt("ignitionTicks");
        s.ignitionTotalTicks = t.getInt("ignitionTotal");
        s.ignitionTrimmed = t.getInt("ignitionTrimmed");
        s.ignitionFed = t.getInt("ignitionFed");
        s.sceneStep = t.getInt("sceneStep");
        s.sceneTimer = t.getInt("sceneTimer");
        s.phaseTicks = t.getInt("phaseTicks");
        s.firstNightScareDone = t.getBoolean("nightScare");
        s.firstNightWhisperDone = t.getBoolean("nightWhisper");
        s.darkSeconds = t.getLong("darkSeconds");
        s.keysInserted = t.getInt("keys");
        if (t.contains("keySite")) s.keySite = NbtUtils.readBlockPos(t.getCompound("keySite"));
        s.keySiteBuilt = t.getBoolean("keySiteBuilt");
        s.keyGuardSpawned = t.getBoolean("keyGuard");
        s.sieges = t.getInt("sieges");
        s.lastNightDay = t.contains("lastNightDay") ? t.getLong("lastNightDay") : -1;
        s.nightShrink = t.getDouble("nightShrink");
        for (long l : t.getLongArray("eventBlocks")) s.eventBlocks.add(l);
        s.citadels = t.getCompound("citadels");
        s.machines = t.getCompound("machines");
        s.machinesLastMillis = t.getLong("machinesLastMillis");
        s.settlers = t.getCompound("settlers");
        s.quiet = t.getCompound("quiet");
        s.tales = t.getCompound("tales");
        s.lights = t.getCompound("lights");
        s.outside = t.getCompound("outside");
        s.umbra = t.getCompound("umbra");
        s.beasts = t.getCompound("beasts");
        CompoundTag hb = t.getCompound("habits");
        for (String k : hb.getAllKeys()) s.habits.put(k, hb.getDouble(k));
        for (String a : t.getString("adapted").split(",")) if (!a.isEmpty()) s.adapted.add(a);
        CompoundTag fl = t.getCompound("forges");
        for (String k : fl.getAllKeys()) {
            int[] v = fl.getIntArray(k);
            if (v.length == 4) s.forgeLoads.put(Long.parseLong(k), v);
        }
        for (int i : t.getIntArray("ruins")) s.builtRuins.add(i);
        ListTag ps = t.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < ps.size(); i++) {
            PlayerRecord r = PlayerRecord.load(ps.getCompound(i));
            s.players.put(r.id, r);
        }
        CompoundTag h = t.getCompound("hunger");
        for (String k : h.getAllKeys()) s.hunger.put(k, h.getInt(k));
        ListTag j = t.getList("journal", Tag.TAG_STRING);
        for (int i = 0; i < j.size(); i++) s.journal.add(j.getString(i));
        for (long l : t.getLongArray("darkened")) s.darkenedChunks.add(l);
        return s;
    }
}
