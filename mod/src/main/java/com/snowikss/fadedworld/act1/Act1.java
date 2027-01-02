package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.Act1Map.Tile;
import com.snowikss.fadedworld.act1.StealthBrain.Observation;
import com.snowikss.fadedworld.act1.StealthBrain.Settings;
import com.snowikss.fadedworld.network.FadePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.StealthPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The first piece of act 1, on placeholders: a world of its own, a village of the light, villagers who notice, things to carry out.
 * What is seen and how fast is decided by {@link StealthBrain}; this class gives it eyes and walks the villagers. Nothing of act 0 is read or changed.
 */
public final class Act1 {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("act1_test"));
    /** The land of the raids, see RaidLand and RaidBuild. */
    public static final ResourceKey<Level> RAID = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("act1_raid"));
    private static final int PLAN = 13, GROUND = 64, STEP = 4, FLAGS = 2 | 16;
    static final int IN_CHEST = 2, GOAL = 24, REFILL = 20 * 150, LAMP_OUT = 20 * 45;
    /** The folder of the world that is for act 1 alone: whoever comes in there is in act 1 at once. A server with this level-name does the same. */
    public static final String WORLD = "fadedworld_act1";
    private static final double REACH = 4.5;
    private static final UUID WEIGHT = UUID.fromString("5b0d5d5c-7e0b-4f0e-9a55-0c1f6c3c2a11");

    private static final class Watch {
        final int route;
        LightVillager body;
        int next, pause;
        /** The lamp this one goes to light again. */
        Spot errand;

        Watch(int route) {
            this.route = route;
        }
    }

    // ------------------------------------------------------------------ one visit; it does not outlive the server

    /** Where the players are at work now: the village by the hut, or the land of a raid. */
    private static Act1Map map;
    /** The land of the raid that runs, and the village that waits at home meanwhile; null between raids. */
    private static RaidLand raid;
    private static Act1Map home;
    private static RaidBuild builder;
    private static StealthBrain.Village village;
    private static final List<Watch> WATCHES = new ArrayList<>();
    private static final Map<UUID, StealthBrain.LightBudget> BUDGETS = new HashMap<>();
    private static final Map<UUID, Integer> CARRIED = new HashMap<>();
    /** Where anybody of the village saw a player last. */
    private static final Map<UUID, Vec3> SEEN = new HashMap<>();
    /** What is left in a chest and when it is full again; when a lamp burns again by itself. */
    private static final Map<Spot, Integer> LEFT = new HashMap<>();
    private static final Map<Spot, Long> FULL_AT = new HashMap<>(), LIT_AT = new HashMap<>();
    private static final Map<UUID, Long> CLICKED = new HashMap<>();
    private static final Set<UUID> DEBUG = new HashSet<>(), LEAVING = new HashSet<>();
    private static Settings settings = Settings.tuned();

    public static boolean isHere(Level level) {
        return level.dimension() == DIMENSION || level.dimension() == RAID;
    }

    public static boolean own(MinecraftServer server) {
        var folder = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return folder != null && folder.toString().equals(WORLD);
    }

    static int pockets(MinecraftServer server) {
        return Act1State.get(server).stage >= 3 ? 8 : 6;
    }

    /** What the town hall gives to everybody. */
    static void perks(Act1State s) {
        if (s.stage >= 2 && settings.lightBudgetMaxSeconds() == Settings.tuned().lightBudgetMaxSeconds()) setLight((int) (settings.lightBudgetMaxSeconds() * 4 / 3));
    }

    private static ServerLevel level(MinecraftServer server) {
        return server.getLevel(raid != null ? RAID : DIMENSION);
    }

    static void clear() {
        map = home = null;
        raid = null;
        builder = null;
        village = null;
        settings = Settings.tuned();
        WATCHES.clear();
        for (Map<?, ?> m : List.of(BUDGETS, CARRIED, SEEN, LEFT, FULL_AT, LIT_AT, CLICKED)) m.clear();
        DEBUG.clear();
        LEAVING.clear();
        Crew.clear();
        Land.clear();
        Talk.clear();
        Raids.clear();
    }

    /** Room for one of the shadows to stand. */
    static boolean free(Spot s) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (map.at(s.x() + x, 0, s.z() + z) != Tile.AIR) return false;
        return true;
    }

    /** Where the barrier stands now: Act1State.ring, at hand for those who ask all the time. */
    static int ring = Act1Map.WIDE;
    private static final double TEAR = 6;

    /** A place in the middle of a column: where the feet of somebody are who stands there. */
    private static Vec3 floor(double x, double z) {
        return new Vec3(x, GROUND + (raid != null ? raid.height(Mth.floor(x), Mth.floor(z)) : 0), z);
    }

    private static Spot start() {
        return raid != null ? new Spot(0, raid.height(0, RaidLand.IN.z()), RaidLand.IN.z()) : Act1Map.START;
    }

    static Spot memory() {
        return raid != null ? new Spot(RaidLand.OLD.x(), raid.height(RaidLand.OLD.x(), RaidLand.OLD.z()), RaidLand.OLD.z()) : Act1Map.MEMORY;
    }

    private static BlockPos at(Spot s) {
        return new BlockPos(s.x(), GROUND + s.y(), s.z());
    }

    static Vec3 feet(Spot s) {
        return new Vec3(s.x() + 0.5, GROUND + s.y(), s.z() + 0.5);
    }

    static boolean inside(Vec3 p) {
        // on a raid everything is the land of the light but for the tear one has come through
        if (raid != null) return Math.hypot(p.x - 0.5 - RaidLand.IN.x(), p.z - 0.5 - RaidLand.IN.z()) > TEAR;
        return Act1Map.within(p.x - 0.5, p.z - 0.5, ring);
    }

    // ------------------------------------------------------------------ coming and going

    /** @return what went wrong, or null. */
    public static String start(ServerPlayer p) {
        ServerLevel level = level(p.server);
        if (level == null) return "Мира акта 1 нет: перезапусти игру с новой сборкой.";
        if (isHere(p.level())) return "Ты уже здесь. Выйти: /act1 leave";
        if (com.snowikss.fadedworld.game.Rescue.isFallen(p.getUUID()) || !p.isAlive()) return "Сначала встань на ноги.";
        if (com.snowikss.fadedworld.game.Memory.isMemory(p.level()) || com.snowikss.fadedworld.game.Finale.isHere(p.level())) return "Отсюда нельзя, вернись сначала к Ядру.";
        ready(level);
        Act1State state = Act1State.get(p.server);
        CompoundTag t = new CompoundTag();
        t.putString("dim", p.level().dimension().location().toString());
        t.putDouble("x", p.getX());
        t.putDouble("y", p.getY());
        t.putDouble("z", p.getZ());
        t.putFloat("yaw", p.getYRot());
        t.putFloat("pitch", p.getXRot());
        t.putInt("mode", p.gameMode.getGameModeForPlayer().getId());
        t.putInt("food", p.getFoodData().getFoodLevel());
        t.putFloat("saturation", p.getFoodData().getSaturationLevel());
        state.guests.put(p.getStringUUID(), t);
        state.setDirty();
        p.stopRiding();
        toHut(p, level);
        p.setGameMode(GameType.ADVENTURE);
        if (!state.seen.contains(p.getStringUUID())) {
            state.seen.putBoolean(p.getStringUUID(), true);
            MinecraftServer server = p.server;
            UUID id = p.getUUID();
            com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
                ServerPlayer now = server.getPlayerList().getPlayer(id);
                if (now != null && isHere(now.level())) Act1Story.opening(now);
            });
        }
        say(p, "Акт 1, проба. За барьером деревня света: вынеси оттуда " + GOAL + " припасов сюда, в домик, и верни земле тьму. Куда идти, покажет стрелка справа внизу.", ChatFormatting.LIGHT_PURPLE);
        say(p, "ПКМ по бочке: взять. ПКМ по фонарю: погасить. На свету тебя видят быстрее и ты выгораешь, в тени отдыхаешь." + (own(p.server) ? "" : " Выйти: /act1 leave"), ChatFormatting.GRAY);
        return null;
    }

    public static boolean leave(ServerPlayer p) {
        if (!isHere(p.level())) return false;
        CompoundTag t = Act1State.get(p.server).guests.getCompound(p.getStringUUID());
        ResourceLocation id = ResourceLocation.tryParse(t.getString("dim"));
        ServerLevel to = id == null || t.isEmpty() ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (to != null) p.teleportTo(to, t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yaw"), t.getFloat("pitch"));
        else {
            BlockPos s = p.server.overworld().getSharedSpawnPos();
            p.teleportTo(p.server.overworld(), s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0, 0);
        }
        gone(p);
        return true;
    }

    /** Whatever way the player left by: they are as they were before. */
    static void gone(ServerPlayer p) {
        Act1State state = Act1State.get(p.server);
        CompoundTag t = state.guests.getCompound(p.getStringUUID());
        forget(p.getUUID());
        weigh(p, 0);
        if (t.isEmpty()) return;
        state.guests.remove(p.getStringUUID());
        state.setDirty();
        p.setGameMode(GameType.byId(t.getInt("mode")));
        p.getFoodData().setFoodLevel(t.getInt("food"));
        p.getFoodData().setSaturation(t.getFloat("saturation"));
        p.fallDistance = 0;
    }

    private static void forget(UUID id) {
        if (village != null) village.removePlayer(id);
        BUDGETS.remove(id);
        CARRIED.remove(id);
        SEEN.remove(id);
        CLICKED.remove(id);
        LEAVING.remove(id);
        Crew.forget(id);
    }

    /** Whoever logs out inside the village does not get away with what is in the pockets. */
    static void onLogin(ServerPlayer p) {
        if (!isHere(p.level())) {
            // the server went down between the step out and the save
            if (Act1State.get(p.server).guests.contains(p.getStringUUID())) gone(p);
            enter(p);
            return;
        }
        weigh(p, 0);
        ready(level(p.server));
        // the raid is over, or has begun without them
        if (p.level() != level(p.server)) {
            toHut(p, level(p.server));
            return;
        }
        if (inside(p.position())) toHut(p, level(p.server));
    }

    /** In the world of act 1 there is nowhere else to be. */
    static void enter(ServerPlayer p) {
        if (!own(p.server)) return;
        MinecraftServer server = p.server;
        UUID id = p.getUUID();
        com.snowikss.fadedworld.game.Scheduler.later(3, () -> {
            ServerPlayer now = server.getPlayerList().getPlayer(id);
            if (now != null && !isHere(now.level())) start(now);
        });
    }

    static void onLogout(ServerPlayer p) {
        forget(p.getUUID());
        DEBUG.remove(p.getUUID());
    }

    private static void toHut(ServerPlayer p, ServerLevel level) {
        Vec3 v = feet(start());
        p.fallDistance = 0;
        p.teleportTo(level, v.x, v.y, v.z, 180, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Caught or burnt out: dark before the eyes, and back at the hut with empty hands. Nobody dies. */
    private static void thrownOut(ServerPlayer p, String why) {
        UUID id = p.getUUID();
        if (!LEAVING.add(id)) return;
        boolean pulled = Talk.pulls(p);
        int lost = pulled ? 0 : CARRIED.getOrDefault(id, 0);
        if (!pulled) {
            CARRIED.remove(id);
            weigh(p, 0);
        }
        Raids.caught();
        village.removePlayer(id);
        SEEN.remove(id);
        Crew.forget(id);
        MinecraftServer server = p.server;
        Net.to(p, new FadePacket(1.0F, 8));
        p.playNotifySound(com.snowikss.fadedworld.registry.ModSounds.act1("caught"), SoundSource.PLAYERS, 0.9F, 1);
        com.snowikss.fadedworld.game.Scheduler.later(12, () -> {
            LEAVING.remove(id);
            ServerPlayer now = server.getPlayerList().getPlayer(id);
            if (now == null || !isHere(now.level())) return;
            BUDGETS.remove(id);
            toHut(now, level(server));
            Net.to(now, new FadePacket(0.0F, 25));
            say(now, pulled ? "Она дотянулась и выдернула тебя оттуда. Ноша цела." : why + (lost > 0 ? " Всё из карманов осталось у них: " + lost + "." : ""), ChatFormatting.LIGHT_PURPLE);
        });
    }

    static void say(ServerPlayer p, String text, ChatFormatting colour) {
        Net.to(p, new com.snowikss.fadedworld.network.NotePacket(text, colour.getColor() == null ? 0xB79AE8 : colour == ChatFormatting.LIGHT_PURPLE ? 0xB79AE8 : colour.getColor()));
    }

    // ------------------------------------------------------------------ the place

    private static void ready(ServerLevel level) {
        if (map != null) return;
        Act1State state = Act1State.get(level.getServer());
        ring = state.ring;
        map = new Act1Map();
        village = new StealthBrain.Village(settings);
        boolean fresh = state.built != PLAN;
        if (fresh) build(level, state);
        Land.ready(level, state, map, fresh);
        Hall.ready(level, state, fresh);
        Talk.ready(state);
        // the stone at which the Ray comes down
        for (int i = 0; i < 3; i++) level.setBlock(at(Talk.PERCH).above(i), (i == 2 ? Blocks.AMETHYST_BLOCK : Blocks.POLISHED_BLACKSTONE).defaultBlockState(), FLAGS);
        Raids.build(level);
        perks(state);
        for (Spot s : map.chests) fill(level, s);
        for (Spot s : map.lamps) light(level, s, true);
        for (int i = 0; i < map.routes.size(); i++) WATCHES.add(new Watch(i));
    }

    static boolean remembers() {
        return map != null && map.at(memory().x(), 0, memory().z()) == Tile.MEMORY;
    }

    /** The barrier and the lit meadow before it. Where the light stood until now, up to `old`, it leaves burnt ground. */
    static void barrier(ServerLevel level, boolean cracked, int old) {
        int r = old + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            long d = Math.round(Math.hypot(x, z));
            if (d < Act1Map.RING || d > old) continue;
            BlockState ground = d > ring ? ModBlocks.ASH_SOIL.get().defaultBlockState() : look(x == 0 && z > 0 ? Tile.PATH : Tile.GRASS);
            BlockPos p = new BlockPos(x, GROUND - 1, z);
            if (level.getBlockState(p) != ground) level.setBlock(p, ground, FLAGS);
            Garden.Plant plant = d < ring ? Act1Map.meadow(x, z, ring) : null;
            for (int y = 0; y < 8; y++) {
                p = new BlockPos(x, GROUND + y, z);
                BlockState want = Act1Map.glass(x, y, z, ring, cracked) ? look(Tile.GLASS) : y == 0 && plant != null ? look(plant) : Blocks.AIR.defaultBlockState();
                if (level.getBlockState(p) != want) level.setBlock(p, want, FLAGS);
            }
        }
    }

    /** One step back. Whoever stands where the barrier comes to stand is moved off it. */
    static void retreat(ServerLevel level, Act1State state) {
        int old = ring;
        ring = state.ring = Math.max(Act1Map.RING, old - Act1Map.STEP);
        state.setDirty();
        barrier(level, state.cracked, old);
        for (Watch w : WATCHES) if (w.body != null) {
            double d = Math.hypot(w.body.getX() - 0.5, w.body.getZ() - 0.5), to = ring - 2;
            if (d > to) w.body.teleportTo((w.body.getX() - 0.5) * to / d + 0.5, GROUND, (w.body.getZ() - 0.5) * to / d + 0.5);
        }
        for (ServerPlayer p : level.players()) {
            double d = Math.hypot(p.getX() - 0.5, p.getZ() - 0.5), to = d < ring ? ring - 1.4 : ring + 1.4;
            if (!p.isSpectator() && Math.abs(d - ring) < 1.2) p.teleportTo(level, (p.getX() - 0.5) * to / d + 0.5, p.getY(), (p.getZ() - 0.5) * to / d + 0.5, p.getYRot(), p.getXRot());
            level.playSound(null, p.blockPosition(), com.snowikss.fadedworld.registry.ModSounds.act1("tear"), SoundSource.BLOCKS, 1, 0.7F);
            say(p, ring == Act1Map.RING ? "Свет ушёл к самым домам. Дальше ему отступать некуда." : "Свет отступил. Брошенная земля ждёт тебя.", ChatFormatting.LIGHT_PURPLE);
        }
        for (int i = 0; i < 90; i++) {
            double a = i * Math.PI * 2 / 90, r = ring + 1 + level.random.nextDouble() * (old - ring);
            for (ServerPlayer p : level.players()) {
                level.sendParticles(p, net.minecraft.core.particles.ParticleTypes.END_ROD, true, Math.cos(a) * r + 0.5, GROUND + 0.4, Math.sin(a) * r + 0.5, 3, 0.5, 0.6, 0.5, 0.03);
                level.sendParticles(p, net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, true, Math.cos(a) * r + 0.5, GROUND + 0.2, Math.sin(a) * r + 0.5, 1, 0.5, 0.1, 0.5, 0.01);
            }
        }
        Crew.moved();
    }

    /** For the films: a raid into the land of this number. */
    public static RaidLand raidLand(ServerPlayer p, int seed) {
        Act1State s = Act1State.get(p.server);
        s.seed = seed;
        s.hard = 2;
        Raids.begin(p.serverLevel(), s);
        return raid;
    }

    /** For the films. */
    public static int retreat(ServerPlayer p) {
        Land.shrink(p.serverLevel(), Act1State.get(p.server), map);
        return ring;
    }

    // ------------------------------------------------------------------ the raids

    /** Begins to set the next land while the hands lie on the stone; it goes on a little every time. */
    static void prepare(MinecraftServer server, Act1State state) {
        ServerLevel to = server.getLevel(RAID);
        if (to == null || raid != null) return;
        builder = new RaidBuild(to, new RaidLand(state.seed, state.hard));
        hold(to, true);
    }

    static void unprepare(MinecraftServer server) {
        if (raid != null || builder == null) return;
        builder = null;
        hold(server.getLevel(RAID), false);
    }

    /** The people of the whole land are awake while a raid runs, not only those around the players. */
    private static void hold(ServerLevel level, boolean on) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) level.setChunkForced(x, z, on);
    }

    private static void people(ServerLevel level) {
        for (Spot s : map.chests) fill(level, s);
        for (Spot s : map.lamps) light(level, s, true);
        for (int i = 0; i < map.routes.size(); i++) WATCHES.add(new Watch(i));
        for (Watch w : WATCHES) body(level, w);
    }

    private static void leaveVillage() {
        for (Watch w : WATCHES) if (w.body != null) w.body.discard();
        WATCHES.clear();
        for (Map<?, ?> m : List.of(SEEN, LEFT, FULL_AT, LIT_AT, BUDGETS)) m.clear();
        village = new StealthBrain.Village(settings);
    }

    /** All who are here go through the gate. */
    static void setOut(ServerLevel from, Act1State state) {
        MinecraftServer server = from.getServer();
        if (builder == null) prepare(server, state);
        if (builder == null) return;
        RaidLand land = builder.land();
        while (!builder.work(8000)) { }
        builder = null;
        List<ServerPlayer> all = new ArrayList<>(from.players());
        leaveVillage();
        home = map;
        map = raid = land;
        ServerLevel to = level(server);
        people(to);
        for (ServerPlayer p : all) toHut(p, to);
    }

    /** And back again, with whatever they have; the village by the hut is as it was. */
    static void comeHome(MinecraftServer server) {
        if (raid == null) return;
        ServerLevel from = level(server);
        List<ServerPlayer> all = new ArrayList<>(from.players());
        leaveVillage();
        map = home;
        raid = null;
        home = null;
        hold(from, false);
        ServerLevel to = level(server);
        people(to);
        for (ServerPlayer p : all) {
            LEAVING.remove(p.getUUID());
            CARRIED.remove(p.getUUID());
            weigh(p, 0);
            toHut(p, to);
        }
    }

    static boolean away() {
        return raid != null;
    }

    /** The tear in the light they have come through, and what is brought goes home through. */
    private static void tear(ServerLevel level) {
        Vec3 c = feet(start());
        level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y + 1.4, c.z + 1.5, 10, 0.7, 1.1, 0.15, 0.01);
        for (int i = 0; i < 10; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            Vec3 at = floor(c.x + Math.cos(a) * TEAR, c.z + Math.sin(a) * TEAR);
            level.sendParticles(ModParticles.DARK_WISP.get(), at.x, at.y + 0.1, at.z, 1, 0.2, 0.05, 0.2, 0.005);
        }
    }

    /** The look of each house hangs on the middle of its roof, that of a thing lies in its middle. */
    private static void houses(ServerLevel level) {
        for (int i = 0; i < map.houses.size(); i++) {
            Act1Map.Home h = map.houses.get(i);
            level.setBlock(new BlockPos(h.x(), GROUND + CandleHouseBlock.ROOF, h.z()), thing(i % 3).setValue(CandleHouseBlock.FACING, Direction.fromDelta(h.dx(), 0, h.dz())), FLAGS);
        }
        for (Act1Map.Prop p : map.props) level.setBlock(new BlockPos(p.x(), GROUND, p.z()), thing(p.kind()).setValue(CandleHouseBlock.FACING, Direction.fromDelta(p.dx(), 0, p.dz())), FLAGS);
        map.tiles.forEach((s, t) -> {
            if (t == Tile.HAY && s.y() == 0) level.setBlock(at(s), thing(Math.floorMod(s.x() * 5 + s.z() * 3, 3) == 0 ? CandleHouseBlock.CRATES : CandleHouseBlock.HAY).setValue(CandleHouseBlock.FACING, side(s)), FLAGS);
        });
    }

    private static void build(ServerLevel level, Act1State state) {
        {
            int r = Act1Map.EDGE + 6;
            for (BlockPos p : BlockPos.betweenClosed(-r, GROUND - 1, -r, r, state.built != 0 ? GROUND + 20 : GROUND - 1, r)) {
                BlockState want = p.getY() < GROUND ? ModBlocks.ASH_SOIL.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
                if (!level.getBlockState(p).is(want.getBlock())) level.setBlock(p, want, FLAGS);
            }
        }
        map.tiles.forEach((s, t) -> {
            if (t != Tile.CROWN) level.setBlock(at(s), look(t), FLAGS);     // the trees are bare until the land is ours
        });
        new Garden(map, 0).all.forEach((s, p) -> level.setBlock(at(s), look(p), FLAGS));
        houses(level);
        barrier(level, state.cracked, Act1Map.WIDE);
        state.built = PLAN;
        state.setDirty();
    }

    static BlockState upper(net.minecraft.world.level.block.Block b) {
        return b.defaultBlockState().setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
    }

    static BlockState look(Garden.Plant p) {
        return switch (p) {
            case PAVED -> Blocks.MUD_BRICKS.defaultBlockState();
            case PAVED_WORN -> Blocks.PACKED_MUD.defaultBlockState();
            case PAVED_RIM -> Blocks.BRICKS.defaultBlockState();
            case WORN -> Blocks.DIRT_PATH.defaultBlockState();
            case PEBBLES -> Blocks.COARSE_DIRT.defaultBlockState();
            case SOIL -> Blocks.ROOTED_DIRT.defaultBlockState();
            case PODZOL -> Blocks.PODZOL.defaultBlockState();
            case MOSS -> Blocks.MOSS_BLOCK.defaultBlockState();
            case GRASS -> Blocks.GRASS.defaultBlockState();
            case FERN -> Blocks.FERN.defaultBlockState();
            case DAISY -> Blocks.OXEYE_DAISY.defaultBlockState();
            case DANDELION -> Blocks.DANDELION.defaultBlockState();
            case POPPY -> Blocks.POPPY.defaultBlockState();
            case CORNFLOWER -> Blocks.CORNFLOWER.defaultBlockState();
            case TULIP_RED -> Blocks.RED_TULIP.defaultBlockState();
            case TULIP_ORANGE -> Blocks.ORANGE_TULIP.defaultBlockState();
            case TULIP_WHITE -> Blocks.WHITE_TULIP.defaultBlockState();
            case TULIP_PINK -> Blocks.PINK_TULIP.defaultBlockState();
            case ALLIUM -> Blocks.ALLIUM.defaultBlockState();
            case BLUET -> Blocks.AZURE_BLUET.defaultBlockState();
            case PETALS -> Blocks.PINK_PETALS.defaultBlockState().setValue(net.minecraft.world.level.block.PinkPetalsBlock.AMOUNT, 4);
            case WHEAT -> ModBlocks.BED_WHEAT.get().defaultBlockState();
            case CARROT -> ModBlocks.BED_CARROTS.get().defaultBlockState();
            case BEET -> ModBlocks.BED_BEETS.get().defaultBlockState();
            case ROSE -> Blocks.ROSE_BUSH.defaultBlockState();
            case ROSE_TOP -> upper(Blocks.ROSE_BUSH);
            case LILAC -> Blocks.LILAC.defaultBlockState();
            case LILAC_TOP -> upper(Blocks.LILAC);
            case PEONY -> Blocks.PEONY.defaultBlockState();
            case PEONY_TOP -> upper(Blocks.PEONY);
            case SUNFLOWER -> Blocks.SUNFLOWER.defaultBlockState();
            case SUNFLOWER_TOP -> upper(Blocks.SUNFLOWER);
            case BLOOM, BLOOM_TOP -> Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        };
    }

    static BlockState thing(int kind) {
        return ModBlocks.CANDLE_HOUSE.get().defaultBlockState().setValue(CandleHouseBlock.KIND, kind);
    }

    /** One of four sides, always the same for a place. */
    static Direction side(Spot s) {
        return Direction.from2DDataValue(Math.floorMod(s.x() * 7 + s.z() * 13 + s.x() * s.z(), 4));
    }

    static BlockState chest(Spot s, boolean empty) {
        return thing(empty ? CandleHouseBlock.CHEST_EMPTY : CandleHouseBlock.CHEST).setValue(CandleHouseBlock.FACING, side(s));
    }

    private static boolean isChest(BlockState b) {
        return b.is(ModBlocks.CANDLE_HOUSE.get()) && (b.getValue(CandleHouseBlock.KIND) == CandleHouseBlock.CHEST || b.getValue(CandleHouseBlock.KIND) == CandleHouseBlock.CHEST_EMPTY);
    }

    static BlockState look(Tile t) {
        return switch (t) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
            case PATH -> Blocks.DIRT_PATH.defaultBlockState();
            case PLANKS -> Blocks.SPRUCE_PLANKS.defaultBlockState();
            case WALL, LOG, ROOF, HAY, PROP, HEART_BASE -> ModBlocks.CANDLE_WALL.get().defaultBlockState();
            case GLASS -> Blocks.BARRIER.defaultBlockState();
            case HEDGE -> Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            case CHEST -> thing(CandleHouseBlock.CHEST);
            case POST -> ModBlocks.CANDLE_POST.get().defaultBlockState();
            case LAMP -> thing(CandleHouseBlock.LAMP).setValue(CandleHouseBlock.LIT, true);
            case HEART -> thing(CandleHouseBlock.HEART).setValue(CandleHouseBlock.LIT, true);
            case GLOOM -> ModBlocks.GLOOM_GRASS.get().defaultBlockState();
            case TRUNK -> Blocks.DARK_OAK_LOG.defaultBlockState();
            case CROWN -> Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            case HUT -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            case SCRAP -> Blocks.CRYING_OBSIDIAN.defaultBlockState();
            case MEMORY -> Blocks.GILDED_BLACKSTONE.defaultBlockState();
            case MEMORY_TOP -> Blocks.AMETHYST_CLUSTER.defaultBlockState();
        };
    }

    /** An open chest is an empty one. */
    private static void fill(ServerLevel level, Spot s) {
        LEFT.put(s, IN_CHEST);
        FULL_AT.remove(s);
        level.setBlock(at(s), chest(s, false), FLAGS);
    }

    private static void light(ServerLevel level, Spot s, boolean on) {
        if (on) LIT_AT.remove(s);
        else LIT_AT.put(s, level.getGameTime() + LAMP_OUT);
        level.setBlock(at(s), look(Tile.LAMP).setValue(CandleHouseBlock.LIT, on), FLAGS);
    }

    private static int lightAt(ServerLevel level, ServerPlayer p) {
        BlockPos b = BlockPos.containing(p.position());
        return Math.max(level.getBrightness(LightLayer.BLOCK, b), level.getBrightness(LightLayer.BLOCK, b.above()));
    }

    // ------------------------------------------------------------------ the player's hands

    static void onUse(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        if (map == null || p.isSpectator() || LEAVING.contains(p.getUUID())) return;
        long now = level.getGameTime();
        if (CLICKED.getOrDefault(p.getUUID(), 0L) > now) return;
        if (raid == null && (Crew.use(p, pos) || Land.use(p, pos)) || Raids.use(p, pos)) {
            CLICKED.put(p.getUUID(), now + 10);
            return;
        }
        Spot chest = chest(pos), lamp = lamp(pos);
        if (chest != null) {
            int left = LEFT.getOrDefault(chest, 0), have = CARRIED.getOrDefault(p.getUUID(), 0);
            if (left <= 0 || have >= pockets(p.server)) return;
            CLICKED.put(p.getUUID(), now + 10);
            CARRIED.put(p.getUUID(), have + 1);
            weigh(p, have + 1);
            LEFT.put(chest, left - 1);
            if (left == 1) {
                FULL_AT.put(chest, now + REFILL);
                level.setBlock(at(chest), chest(chest, true), FLAGS);
            }
            level.playSound(null, pos, com.snowikss.fadedworld.registry.ModSounds.act1("take"), SoundSource.BLOCKS, 0.9F, 1);
        } else if (lamp != null && !LIT_AT.containsKey(lamp)) {
            CLICKED.put(p.getUUID(), now + 10);
            light(level, lamp, false);
            level.playSound(null, at(lamp), com.snowikss.fadedworld.registry.ModSounds.act1("lamp_out"), SoundSource.BLOCKS, 0.8F, 1);
            Vec3 c = Vec3.atCenterOf(at(lamp));
            level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.01);
            call(lamp);
        }
    }

    private static Spot chest(BlockPos pos) {
        for (Spot s : map.chests) if (at(s).equals(pos)) return s;
        return null;
    }

    private static Spot lamp(BlockPos pos) {
        for (Spot s : map.lamps) if (pos.getX() == s.x() && pos.getZ() == s.z() && pos.getY() >= GROUND + s.y() - 2 && pos.getY() <= GROUND + s.y()) return s;
        return null;
    }

    /** The nearest one with nothing to do comes to light the lamp again. */
    private static void call(Spot lamp) {
        Watch best = null;
        double far = 26 * 26;
        for (Watch w : WATCHES) {
            if (w.body == null || w.errand != null || w.body.state() != 0) continue;
            double d = w.body.distanceToSqr(feet(lamp));
            if (d < far) {
                far = d;
                best = w;
            }
        }
        if (best == null) return;
        best.errand = lamp;
        best.pause = 30;
        best.body.getNavigation().stop();
    }

    /** Every thing in the pockets makes the step a little slower. */
    private static void weigh(ServerPlayer p, int things) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(WEIGHT);
        if (things > 0) speed.addTransientModifier(new AttributeModifier(WEIGHT, "fadedworld act1 load", -Talk.weight(p.getUUID()) * things, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static String hint(ServerPlayer p) {
        String shade = raid != null ? "" : Crew.hint(p);
        if (!shade.isEmpty()) return shade;
        if (!(p.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return "";
        if (raid == null && Crew.flowerAt(hit.getBlockPos())) return "ПКМ: взять цветок";
        String gate = Raids.hint(Act1State.get(p.server), p, hit.getBlockPos());
        if (!gate.isEmpty()) return gate;
        Spot chest = chest(hit.getBlockPos());
        if (chest != null) {
            int left = LEFT.getOrDefault(chest, 0);
            return left <= 0 ? "Пусто" : CARRIED.getOrDefault(p.getUUID(), 0) >= pockets(p.server) ? "Карманы полны" : "ПКМ: взять (" + left + ")";
        }
        String lantern = raid != null ? "" : Land.hint(hit.getBlockPos());
        if (!lantern.isEmpty()) return lantern;
        Spot lamp = lamp(hit.getBlockPos());
        return lamp == null ? "" : LIT_AT.containsKey(lamp) ? "Погашен" : "ПКМ: погасить";
    }

    private static void deposit(ServerPlayer p) {
        if (raid == null && p.distanceToSqr(feet(Act1Map.SCRAP)) > 3.2 * 3.2) return;
        int have = take(p);
        if (have > 0) bring(p.serverLevel(), have, raid != null ? "Ушло домой через разлом" : "Осколок принял припасы");
    }

    /** Empties the pockets. */
    static int take(ServerPlayer p) {
        Integer have = CARRIED.remove(p.getUUID());
        if (have == null) return 0;
        Talk.brought(p, have, pockets(p.server));
        weigh(p, 0);
        return have;
    }

    static void bring(ServerLevel level, int have, String how) {
        Act1State state = Act1State.get(level.getServer());
        state.stock += have;
        state.brought += have;
        Land.feed(have);
        state.setDirty();
        Spot heart = raid != null ? start() : Act1Map.SCRAP;
        Vec3 c = Vec3.atCenterOf(at(heart));
        level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y + 0.6, c.z, 20, 0.4, 0.4, 0.4, 0.02);
        level.playSound(null, at(heart), com.snowikss.fadedworld.registry.ModSounds.act1("give"), SoundSource.BLOCKS, 0.9F, 1);
        for (ServerPlayer o : level.players()) say(o, how + ": +" + have + ", в запасе " + state.stock + ".", ChatFormatting.LIGHT_PURPLE);
        Raids.brought(level, have);
    }

    // ------------------------------------------------------------------ time

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % STEP != 0) return;
        ServerLevel level = level(server);
        // nobody is hungry here, whatever else goes on; and whoever was left in the other of our two worlds is fetched
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) if (isHere(p.level())) {
            full(p);
            if (level != null && p.level() != level && p.isAlive() && !LEAVING.contains(p.getUUID())) {
                ready(level);
                weigh(p, 0);
                CARRIED.remove(p.getUUID());
                toHut(p, level);
            }
        }
        if (level == null || level.players().isEmpty()) return;
        ready(level);
        if (builder != null && raid == null && builder.work(1700)) builder = null;
        long now = level.getGameTime();
        for (Spot s : map.chests) if (FULL_AT.containsKey(s) && FULL_AT.get(s) <= now) fill(level, s);
        for (Spot s : map.lamps) if (LIT_AT.containsKey(s) && LIT_AT.get(s) <= now) light(level, s, true);

        double dt = STEP / 20.0;
        Map<UUID, ServerPlayer> active = new HashMap<>();
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            keep(p);
            if (p.isSpectator() || p.isCreative() || LEAVING.contains(p.getUUID())) continue;
            active.put(p.getUUID(), p);
        }
        for (Watch w : WATCHES) body(level, w);

        Map<UUID, Map<UUID, Observation>> eyes = new HashMap<>();
        for (Watch w : WATCHES) {
            Map<UUID, Observation> sees = new HashMap<>();
            for (ServerPlayer p : active.values()) if (inside(p.position()) && !Raids.hidden(p.getUUID(), now)) sees.put(p.getUUID(), look(level, w.body, p));
            eyes.put(w.body.getUUID(), sees);
        }
        boolean before = village.isAlarm();
        Set<UUID> caught = village.tick(dt, active.keySet(), eyes);
        StealthBrain brain = new StealthBrain(settings);
        for (Watch w : WATCHES) for (var e : eyes.get(w.body.getUUID()).entrySet()) {
            if (brain.isVisible(e.getValue()) || brain.isAudible(e.getValue())) SEEN.put(e.getKey(), active.get(e.getKey()).position());
        }
        if (village.isAlarm() && !before) {
            for (ServerPlayer p : active.values()) p.playNotifySound(com.snowikss.fadedworld.registry.ModSounds.act1("alarm"), SoundSource.NEUTRAL, 1, 1);
            Talk.alarm();
            Raids.alarm();
        } else if (!village.isAlarm() && before) {
            SEEN.clear();
        }
        for (Watch w : WATCHES) walk(level, w, active);
        Act1State state = Act1State.get(server);
        if (raid == null) {
            Land.tick(level, state, map, dt);
            Act1Story.land(level, state);
            Talk.tick(level, state);
        } else if (now % 8 < STEP) tear(level);
        if (raid == null && Hall.finished(state) && Land.taken() >= LandPlan.GOAL && !state.done) {
            state.done = true;
            for (ServerPlayer o : level.players()) say(o, "Земля ваша, ратуша стоит!", ChatFormatting.GOLD);
        }
        if (raid == null) Crew.tick(level, state, active.values(), STEP);
        Raids.tick(level, state);
        Raids.tell(level, state);
        // the raid has begun or ended in this very moment
        if (level != level(server)) return;

        for (ServerPlayer p : active.values()) {
            UUID id = p.getUUID();
            boolean in = inside(p.position());
            int light = lightAt(level, p);
            StealthBrain.LightBudget b = BUDGETS.computeIfAbsent(id, k -> new StealthBrain.LightBudget(settings));
            b.tick(dt, in && light >= settings.normalLightFrom() && Crew.shielded(p, dt) || Raids.cool(id, now) ? 0 : light, in);
            if (in && caught.contains(id)) thrownOut(p, raid != null ? "Поймали и вышвырнули к разлому." : "Поймали и выставили за барьер.");
            else if (in && b.isEmpty()) thrownOut(p, raid != null ? "Свет выжег тебя, разлом втянул обратно." : "Свет выжег тебя, осколок вернул обратно.");
            else {
                if (!in) deposit(p);
                report(level, p, b, light, in);
            }
        }
    }

    private static void full(ServerPlayer p) {
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(20);
        p.getFoodData().setExhaustion(0);
    }

    /** Nobody gets hungry here or walks off into the empty land. */
    private static void keep(ServerPlayer p) {
        double d = Math.hypot(p.getX(), p.getZ());
        if (p.isSpectator() || p.isCreative()) return;
        int edge = raid != null ? RaidLand.REACH - 1 : Act1Map.EDGE;
        if (d > edge + 1) {
            double k = (edge - 1) / d;
            p.teleportTo(p.serverLevel(), p.getX() * k, floor(p.getX() * k, p.getZ() * k).y, p.getZ() * k, p.getYRot(), p.getXRot());
            p.displayClientMessage(Component.literal("Дальше пока пусто.").withStyle(ChatFormatting.DARK_GRAY), true);
        }
    }

    private static void body(ServerLevel level, Watch w) {
        if (w.body != null && !w.body.isRemoved() && w.body.level() == level) return;
        if (w.body != null) village.removeWatcher(w.body.getUUID());
        Spot[] way = map.routes.get(w.route);
        LightVillager v = ModEntities.LIGHT_VILLAGER.get().create(level);
        Vec3 c = feet(way[0]);
        v.moveTo(c.x, c.y, c.z, 0, 0);
        v.setKind(w.route);
        w.body = v;
        w.next = 1;
        w.pause = 0;
        w.errand = null;
        level.addFreshEntity(v);
        village.addWatcher(v.getUUID());
    }

    private static Observation look(ServerLevel level, LightVillager v, ServerPlayer p) {
        Vec3 eye = v.getEyePosition(), to = p.position().subtract(v.position());
        double yaw = Math.toDegrees(Math.atan2(-to.x, to.z));
        double angle = Mth.clamp(Mth.wrapDegrees(yaw - v.getYHeadRot()), -180, 180);
        boolean sight = open(level, v, eye, p.getEyePosition()) || open(level, v, eye, p.position().add(0, p.getBbHeight() * 0.5, 0));
        return new Observation(v.position().distanceTo(p.position()), angle, sight, lightAt(level, p), p.isCrouching(), p.isSprinting(),
                CARRIED.getOrDefault(p.getUUID(), 0), new StealthBrain.Position(p.getX(), p.getY(), p.getZ()));
    }

    private static boolean open(ServerLevel level, LightVillager v, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, v)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ the villagers' feet

    private static void walk(ServerLevel level, Watch w, Map<UUID, ServerPlayer> active) {
        LightVillager v = w.body;
        StealthBrain.Watcher mind = village.addWatcher(v.getUUID());
        // the people of the light never set foot outside the dome: at its edge they stop, look out and go back
        double off = Math.hypot(v.getX() - 0.5, v.getZ() - 0.5), rim = (raid != null ? RaidLand.REACH : ring) - 1.6;
        if (off > rim) {
            double k = (rim - 0.4) / off;
            Vec3 back = floor((v.getX() - 0.5) * k + 0.5, (v.getZ() - 0.5) * k + 0.5);
            v.getNavigation().stop();
            v.teleportTo(back.x, raid != null ? back.y : v.getY(), back.z);
            v.setDeltaMovement(Vec3.ZERO);
            w.pause = Math.max(w.pause, 30);
        }
        // in a wide land only those who are near run to the noise
        boolean near = raid == null || village.searchTargets().stream().map(SEEN::get).anyMatch(s -> s != null && v.distanceToSqr(s) < 42 * 42);
        int state = village.isAlarm() && near ? 2 : mind.state() == StealthBrain.State.CALM ? 0 : 1;
        if (state == 1 && v.state() == 0) level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1, 0.8F);
        if (state != v.state()) {
            v.setState(state);
            v.getNavigation().stop();
            w.pause = state == 1 ? 24 : 0;
        }
        if (state == 2) {
            chase(w, active);
            return;
        }
        if (state == 1) {
            // First a long look, then a few slow steps to where it was.
            Vec3 where = suspect(mind, active);
            if (where == null) return;
            v.getLookControl().setLookAt(where.x, where.y + 1.4, where.z, 30, 30);
            if (w.pause > 0) {
                w.pause -= STEP;
                v.setYRot(Mth.approachDegrees(v.getYRot(), v.getYHeadRot(), 20));
            } else if (v.getNavigation().isDone() && v.position().distanceTo(where) > 2 && Math.hypot(where.x - 0.5, where.z - 0.5) < rim - 1) go(v, where, 0.62);
            return;
        }
        if (w.pause > 0) {
            w.pause -= STEP;
            // looks left and right while standing
            double a = Math.toRadians(v.yBodyRot) + Math.sin(v.tickCount * 0.06 + w.route) * 0.9;
            v.getLookControl().setLookAt(v.getX() - Math.sin(a) * 6, v.getEyeY(), v.getZ() + Math.cos(a) * 6, 8, 20);
            return;
        }
        if (w.errand != null) {
            if (!LIT_AT.containsKey(w.errand)) w.errand = null;
            else if (v.distanceToSqr(feet(w.errand).add(0, -2, 0)) < 2.2 * 2.2) {
                light(level, w.errand, true);
                level.playSound(null, at(w.errand), com.snowikss.fadedworld.registry.ModSounds.act1("lamp_lit"), SoundSource.BLOCKS, 0.9F, 1);
                w.errand = null;
                w.pause = 30;
            } else if (v.getNavigation().isDone() && !go(v, feet(w.errand).add(0, -2, 0), 0.75)) w.errand = null;
            return;
        }
        Spot[] way = map.routes.get(w.route);
        Vec3 to = feet(way[w.next]);
        if (v.position().distanceToSqr(to) < 1.3 * 1.3) {
            w.next = (w.next + 1) % way.length;
            w.pause = 50 + v.getRandom().nextInt(40);
            v.getNavigation().stop();
        } else if (v.getNavigation().isDone()) go(v, to, village.isAlert() ? 0.72 : 0.62);
    }

    /** Runs after whoever was seen closest; nobody in sight: looks around where they were. */
    private static void chase(Watch w, Map<UUID, ServerPlayer> active) {
        LightVillager v = w.body;
        Vec3 best = null;
        for (UUID id : village.searchTargets()) {
            Vec3 s = SEEN.get(id);
            if (s != null && active.containsKey(id) && (best == null || v.distanceToSqr(s) < v.distanceToSqr(best))) best = s;
        }
        if (best == null) best = raid != null ? v.position() : Vec3.ZERO.add(0, GROUND, 0);
        double d = Math.hypot(best.x - 0.5, best.z - 0.5), most = raid != null ? RaidLand.REACH - 3 : ring - 2;
        if (d > most) best = new Vec3((best.x - 0.5) * most / d + 0.5, best.y, (best.z - 0.5) * most / d + 0.5);
        w.errand = null;
        if (v.position().distanceTo(best) < 2.5 && village.unseenSeconds() > 0.5) {
            if (v.getNavigation().isDone()) {
                double a = v.getRandom().nextDouble() * Math.PI * 2, r = 4 + v.getRandom().nextDouble() * 5;
                go(v, floor(best.x + Math.cos(a) * r, best.z + Math.sin(a) * r), 0.9);
            }
            return;
        }
        if (village.unseenSeconds() == 0) v.getLookControl().setLookAt(best.x, best.y + 1.4, best.z, 40, 30);
        if (village.unseenSeconds() == 0 && v.tickCount % 8 < STEP || v.getNavigation().isDone()) go(v, best, 1.12);
    }

    private static Vec3 suspect(StealthBrain.Watcher mind, Map<UUID, ServerPlayer> active) {
        Vec3 out = null;
        double most = -1;
        for (UUID id : active.keySet()) {
            double n = mind.notice(id);
            if (n <= most || mind.state(id) == StealthBrain.State.CALM || !SEEN.containsKey(id)) continue;
            most = n;
            out = SEEN.get(id);
        }
        return out;
    }

    private static boolean go(LightVillager v, Vec3 to, double speed) {
        return v.getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    // ------------------------------------------------------------------ what the player is told

    private static void report(ServerLevel level, ServerPlayer p, StealthBrain.LightBudget b, int light, boolean in) {
        double notice = 0;
        LightVillager who = null;
        for (Watch w : WATCHES) {
            double n = village.addWatcher(w.body.getUUID()).notice(p.getUUID());
            if (n > notice) {
                notice = n;
                who = w.body;
            }
        }
        float toward = who == null ? Float.NaN : (float) Math.toDegrees(Math.atan2(-(who.getX() - p.getX()), who.getZ() - p.getZ()));
        int mood = village.isAlarm() ? 2 : notice >= settings.suspiciousThreshold() ? 1 : village.isAlert() ? 3 : 0;
        int seconds = village.isAlarm() ? (int) Math.ceil(settings.alarmTimeoutSeconds() - village.unseenSeconds()) : (int) Math.ceil(village.alertRemainingSeconds());
        Todo todo = todo(p, in);
        Net.to(p, new StealthPacket((float) (notice / settings.maxNotice()), mood, seconds, toward, (float) (b.remainingSeconds() / b.maxSeconds()), light, in,
                CARRIED.getOrDefault(p.getUUID(), 0), pockets(p.server), Act1State.get(p.server).brought, GOAL, Land.taken(), LandPlan.GOAL, Hall.percent(Act1State.get(p.server)), hint(p),
                (int) Math.ceil(b.remainingSeconds() / (light >= settings.brightLightFrom() ? settings.brightDrainRate() : settings.normalDrainRate()) + Crew.shield(p)), todo.what, (float) todo.where.x, (float) todo.where.z,
                Raids.line(Act1State.get(p.server), level.getGameTime()), Raids.part(Act1State.get(p.server)), Raids.skills(Act1State.get(p.server), p.getUUID(), level.getGameTime())));
        // a thin light over the place to go to, for this player only
        if (!todo.what.isEmpty() && p.tickCount % 12 < STEP) for (int i = 0; i < 5; i++) level.sendParticles(p, ParticleTypes.END_ROD, true, todo.where.x, todo.where.y + 1.2 + i * 0.7, todo.where.z, 1, 0.05, 0.2, 0.05, 0);
        if (DEBUG.contains(p.getUUID())) {
            p.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT, "заметность %.0f · свет %d · запас %.0f/%.0f с · до ближайшего %.1f · без вида %.0f с",
                    notice, light, b.remainingSeconds(), b.maxSeconds(), nearest(p), village.unseenSeconds())), true);
        }
    }

    private record Todo(String what, Vec3 where) {}

    /** The next step, in plain words, and the place it is about. */
    private static Todo todo(ServerPlayer p, boolean in) {
        if (raid != null) {
            int have = CARRIED.getOrDefault(p.getUUID(), 0);
            Vec3 out = feet(start());
            List<Spot> full = map.chests.stream().filter(s -> LEFT.getOrDefault(s, 0) > 0).toList();
            if (village.isAlarm()) return new Todo("Уйди в темноту или беги к разлому", out);
            if (Raids.shardLeft(Act1State.get(p.server)) && p.distanceToSqr(feet(memory())) < 24 * 24) return new Todo("Здесь что-то знакомое", feet(memory()));
            if (have >= pockets(p.server)) return new Todo("Карманы полны, неси к разлому", out);
            if (full.isEmpty()) return new Todo("Сундуки пусты, подожди", out);
            return new Todo(!in ? "Держись темноты, там тебя почти не видно" : have > 0 ? "Возьми ещё или неси к разлому" : "Возьми припасы из сундука", closest(p, full));
        }
        List<Spot> holes = holes(Act1State.get(p.server));
        Vec3 idle = Crew.idleBuilder(Act1State.get(p.server));
        int have = CARRIED.getOrDefault(p.getUUID(), 0);
        Spot lost = Crew.lostAt(Act1State.get(p.server));
        if (!in && have == 0 && lost != null) return new Todo("Кто-то плачет в темноте, найди", feet(lost));
        String calls = in || have > 0 ? "" : Talk.calls(p, Act1State.get(p.server));
        if (!calls.isEmpty()) return new Todo(calls, Talk.at(calls));
        if (!in && have == 0 && idle != null) return new Todo("Скажи Прорве строить ратушу", idle);
        Act1State now = Act1State.get(p.server);
        if (!in && have == 0 && Hall.gate(now) && now.raids == 0) return new Todo("Врата проснулись: положи руки на камень", feet(Raids.GATE));
        // all that had to be shown has been shown: the card goes away
        if (!in && have == 0 && Hall.finished(now)) return new Todo("", feet(Raids.GATE));
        if (!in && have == 0 && !Raids.running() && Land.burning() != null) return new Todo("Фонарь жжёт нашу землю, погаси", feet(Land.burning()).add(0, -2, 0));
        if (!in) return have > 0 ? new Todo("Отнеси припасы в домик", feet(Act1Map.SCRAP)) : new Todo("Проберись в деревню через дыру", closest(p, holes));
        if (village.isAlarm()) return new Todo("Беги через дыру или прячься", closest(p, holes));
        List<Spot> full = map.chests.stream().filter(s -> LEFT.getOrDefault(s, 0) > 0).toList();
        if (Raids.shardLeft(Act1State.get(p.server)) && p.distanceToSqr(feet(Act1Map.MEMORY)) < 14 * 14) return new Todo("Здесь что-то знакомое", feet(Act1Map.MEMORY));
        if (have >= pockets(p.server)) return new Todo("Карманы полны, выноси", closest(p, holes));
        if (full.isEmpty()) return new Todo(have > 0 ? "Бочки пусты, выноси" : "Бочки пусты, подожди", closest(p, holes));
        return new Todo(have > 0 ? "Возьми ещё или выноси" : "Возьми припасы из бочки", closest(p, full));
    }

    static List<Spot> holes(Act1State state) {
        return Act1Map.holes(ring, state.cracked);
    }

    private static Vec3 closest(ServerPlayer p, List<Spot> from) {
        return from.stream().map(Act1::feet).min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(p.position());
    }

    private static double nearest(ServerPlayer p) {
        return WATCHES.stream().filter(w -> w.body != null).mapToDouble(w -> w.body.distanceTo(p)).min().orElse(0);
    }

    // ------------------------------------------------------------------ commands

    static boolean toggleDebug(ServerPlayer p) {
        if (DEBUG.remove(p.getUUID())) return false;
        DEBUG.add(p.getUUID());
        return true;
    }

    static void setLight(int seconds) {
        settings = settings.withLightBudgetMaxSeconds(seconds);
        BUDGETS.clear();
    }

    /** The village as on the first day; everybody who is there stands at the hut again. */
    public static void reset(MinecraftServer server) {
        comeHome(server);
        unprepare(server);
        ServerLevel level = level(server);
        if (level == null) return;
        Set<UUID> debug = new HashSet<>(DEBUG);
        for (Watch w : WATCHES) if (w.body != null) w.body.discard();
        Crew.discard();
        Talk.discard();
        clear();
        DEBUG.addAll(debug);
        Act1State state = Act1State.get(server);
        state.stock = state.brought = state.found = 0;
        state.searching = state.tending = state.cracked = state.building = false;
        state.stage = state.said = 0;
        state.raids = state.won = state.xp = state.seed = state.hard = state.shards = state.shardRaid = state.untold = 0;
        state.raised = -1;
        state.seen = new CompoundTag();
        state.land = new CompoundTag();
        state.talk = new CompoundTag();
        state.done = false;
        if (state.built != 0) state.built = -1;
        state.setDirty();
        ready(level);
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            weigh(p, 0);
            toHut(p, level);
        }
    }

    // ------------------------------------------------------------------ for the tests

    public static String status(ServerPlayer p) {
        return "here " + isHere(p.level()) + ", mode " + p.gameMode.getGameModeForPlayer().getName() + ", villagers " + WATCHES.stream().filter(w -> w.body != null && w.body.isAlive()).count()
                + ", alarm " + (village != null && village.isAlarm()) + ", carried " + CARRIED.getOrDefault(p.getUUID(), 0) + ", stock " + Act1State.get(p.server).stock
                + ", inside " + inside(p.position()) + ", lamps out " + LIT_AT.size();
    }

    public static LightVillager villager(int i) {
        return WATCHES.size() > i ? WATCHES.get(i).body : null;
    }

    /** The first one who has noticed something. */
    public static LightVillager alerted() {
        return WATCHES.stream().map(w -> w.body).filter(b -> b != null && b.state() > 0).findFirst().orElse(null);
    }

    public static BlockPos chestAt(int i) {
        return at(map.chests.get(i));
    }

    public static BlockPos lampAt(int i) {
        return at(map.lamps.get(i));
    }

    public static void touch(ServerPlayer p, BlockPos pos) {
        CLICKED.remove(p.getUUID());
        onUse(p, pos);
    }

    /** All three shadows home at once, and where they are. */
    public static void gather(ServerPlayer p) {
        Crew.gather(p.serverLevel(), Act1State.get(p.server));
    }

    /** The tests begin without the opening and look at it later. */
    public static void seen(ServerPlayer p) {
        Act1State.get(p.server).seen.putBoolean(p.getStringUUID(), true);
    }

    public static void opening(ServerPlayer p) {
        Act1Story.opening(p);
    }

    /** The whole town hall at once, on credit. */
    public static String raise(ServerPlayer p) {
        Act1State s = Act1State.get(p.server);
        s.stock += TownHall.PRICE * TownHall.STAGES;
        for (int i = 0; i < 3000 && !Hall.finished(s); i++) Hall.work(p.serverLevel(), s);
        return "stages " + s.stage + ", percent " + Hall.percent(s) + ", pockets " + pockets(p.server) + ", light " + (settings.lightBudgetMaxSeconds() > Settings.tuned().lightBudgetMaxSeconds())
                + ", table " + Hall.table(s, at(TownHall.TABLE));
    }

    /** A place on a road of the raid's land, by its part from the heart to the end; for the films. */
    public static Vec3 onRoad(int road, double part) {
        double[] at = raid.way(road).get((int) (part * (raid.way(road).size() - 1)));
        return floor(at[0] + 0.5, at[1] + 0.5);
    }

    /** A raid begun at once, with the experience for all skills. */
    public static String raid(ServerPlayer p) {
        Act1State s = Act1State.get(p.server);
        s.xp = 1000;
        s.won = 4;
        int before = map.chests.hashCode();
        touch(p, at(Raids.GATE));
        String asked = Raids.line(s, p.level().getGameTime());
        Raids.begin(p.serverLevel(), s);
        p = p.server.getPlayerList().getPlayer(p.getUUID());
        ServerLevel there = p.serverLevel();
        int stand = (int) map.chests.stream().filter(c -> isChest(there.getBlockState(at(c)))).count();
        return "asked " + !asked.isEmpty() + ", away " + (raid != null && p.level().dimension() == RAID) + ", running " + Raids.running() + ", other " + (before != map.chests.hashCode()) + ", chests " + stand + " of " + map.chests.size() + ", walkers " + WATCHES.size();
    }

    /** The three skills, the old place and the end of the raid. */
    public static String raided(ServerPlayer p) {
        Act1State s = Act1State.get(p.server);
        long now = p.level().getGameTime();
        Vec3 from = p.position();
        for (int i = 0; i < 3; i += 2) Raids.skill(p, i);
        for (int i = 0; i < 4 && p.position().distanceTo(from) < 1; i++) {     // a hay bale may stand in front
            p.setYRot(i * 90);
            Raids.skill(p, 1);
        }
        boolean hid = Raids.hidden(p.getUUID(), now), cool = Raids.cool(p.getUUID(), now), slid = p.position().distanceTo(from) >= 1;
        LEAVING.remove(p.getUUID());     // the villagers may have got hold of the player meanwhile
        touch(p, at(memory()));
        int had = s.xp;
        bring(p.serverLevel(), 40, "Проба");
        return "hidden " + hid + ", cool " + cool + ", slid " + slid + ", shards " + s.shards + ", over " + !Raids.running() + ", earned " + (s.xp > had) + ", won " + s.won;
    }

    public static void skill(ServerPlayer p, int n) {
        if (!isHere(p.level()) || map == null) return;
        if (n >= Circle.OPEN) Circle.act(p, n);
        else Raids.skill(p, n);
    }

    static int carried(ServerPlayer p) {
        return CARRIED.getOrDefault(p.getUUID(), 0);
    }

    public static ShadeHelper lady() {
        return Talk.lady();
    }

    public static OldRay ray() {
        return Talk.ray();
    }

    public static String talked(ServerPlayer p) {
        return "met " + Talk.flag(p.getUUID(), "met") + ", closeness " + Talk.closeness(p.getUUID());
    }

    /** The land grown for some seconds at once, and painted. */
    public static String grow(ServerPlayer p, double seconds, int things) {
        ServerLevel level = p.serverLevel();
        Act1State state = Act1State.get(p.server);
        Land.grow(level, state, map, seconds, things);
        int before = Land.taken();
        boolean grass = level.getBlockState(new BlockPos(LandPlan.CRACK_LAND.x() * 4, GROUND - 1, LandPlan.CRACK_LAND.z() * 4)).is(ModBlocks.GLOOM_GRASS.get());
        // read back from what is saved
        Land.clear();
        Land.ready(level, state, map, false);
        return "taken " + before + ", kept " + (Land.taken() == before) + ", grass " + grass + ", crack " + level.getBlockState(at(Act1Map.holes(ring, true).get(3))).isAir() + ", voice " + (Land.voice() > 0.1) + ", barrier " + ring;
    }

    public static ShadeHelper shade(int kind) {
        return Crew.helper(kind);
    }

    public static BlockPos flowerSpot() {
        return Crew.flowerSpot();
    }

    public static double shield(ServerPlayer p) {
        return Crew.shield(p);
    }

    /** Without players: builds the place, checks that it stands, lets the villagers think. */
    static String selfTest(MinecraftServer server) {
        ServerLevel level = level(server);
        if (level == null) return "Act1: no dimension";
        ready(level);
        int lamps = 0, chests = 0;
        for (Spot s : map.lamps) if (level.getBlockState(at(s)).getLightEmission(level, at(s)) == 15) lamps++;
        for (Spot s : map.chests) if (isChest(level.getBlockState(at(s)))) chests++;
        BlockPos s = at(Act1Map.START);
        boolean ground = level.getBlockState(s).isAir() && !level.getBlockState(s.below()).isAir() && level.getBlockState(new BlockPos(50, GROUND - 1, 0)).is(ModBlocks.ASH_SOIL.get());
        for (Watch w : WATCHES) body(level, w);
        String out = "Act1: lamps " + lamps + ", chests " + chests + ", ground " + ground + ", villagers " + Arrays.toString(WATCHES.stream().mapToInt(w -> w.body.kind()).toArray());
        for (Watch w : WATCHES) w.body.discard();
        return out;
    }

    private Act1() {}
}
