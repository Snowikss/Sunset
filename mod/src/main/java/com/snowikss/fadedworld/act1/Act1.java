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
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("act1_home"));
    /** The first village by the hut, no longer played in: whoever still stands there is fetched. */
    private static final ResourceKey<Level> OLD = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("act1_test"));
    /** The land of the raids, see RaidLand and RaidBuild. */
    public static final ResourceKey<Level> RAID = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("act1_raid"));
    private static final int GROUND = 64, STEP = 4, FLAGS = 2 | 16;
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
        /** A noise this one goes to look at, and how long yet. */
        Vec3 lure;
        int patience;

        Watch(int route) {
            this.route = route;
        }
    }

    // ------------------------------------------------------------------ one visit; it does not outlive the server

    /** Where the players are now: the land of the Darkness, or that of a raid. */
    private static Act1Map map;
    /** The land of the raid that runs, and the village that waits at home meanwhile; null between raids. */
    private static RaidLand raid;
    private static RaidBuild builder;
    private static StealthBrain.Village village;
    private static final List<Watch> WATCHES = new ArrayList<>();
    private static final Map<UUID, StealthBrain.LightBudget> BUDGETS = new HashMap<>();
    private static final Map<UUID, Integer> CARRIED = new HashMap<>();
    /** How many of the carried things are sparks, and how many are keepsakes. */
    private static final Map<UUID, int[]> RARE = new HashMap<>();
    /** Where anybody of the village saw a player last. */
    private static final Map<UUID, Vec3> SEEN = new HashMap<>();
    /** What is left in a chest and when it is full again; when a lamp burns again by itself. */
    private static final Map<Spot, Integer> LEFT = new HashMap<>();
    private static final Map<Spot, Long> FULL_AT = new HashMap<>(), LIT_AT = new HashMap<>();
    private static final Map<UUID, Long> CLICKED = new HashMap<>();
    private static final Set<UUID> DEBUG = new HashSet<>(), LEAVING = new HashSet<>();
    private static Settings settings = Settings.tuned();

    public static boolean isHere(Level level) {
        return level.dimension() == DIMENSION || level.dimension() == RAID || level.dimension() == OLD;
    }

    public static boolean own(MinecraftServer server) {
        var folder = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return folder != null && folder.toString().equals(WORLD);
    }

    static int pockets(MinecraftServer server) {
        Act1State s = Act1State.get(server);
        return (s.stage >= 3 ? 8 : 6) + (Works.level(s, WorksPlan.SHOP) >= 1 ? 2 : 0);
    }

    /** What the house and the sparks give to everybody. */
    static void perks(Act1State s) {
        Settings t = Settings.tuned();
        settings = t.with(1 - 0.17 * Works.art(s, WorksPlan.QUIET), t.lightBudgetMaxSeconds() * (s.stage >= 2 ? 4 / 3.0 : 1) * (1 + 0.2 * Works.art(s, WorksPlan.HARDY)));
    }

    private static ServerLevel level(MinecraftServer server) {
        return server.getLevel(raid != null ? RAID : DIMENSION);
    }

    static void clear() {
        map = null;
        raid = null;
        builder = null;
        village = null;
        settings = Settings.tuned();
        WATCHES.clear();
        for (Map<?, ?> m : List.of(BUDGETS, CARRIED, RARE, SEEN, LEFT, FULL_AT, LIT_AT, CLICKED)) m.clear();
        DEBUG.clear();
        LEAVING.clear();
        Crew.clear();
        Home.clear();
        Talk.clear();
        Raids.clear();
        Foes.clear();
        Rooms.clear();
        Hauls.clear();
        Giant.clear();
        Folk.clear();
        Wild.clear();
        Beasts.clear();
    }

    /** Room for one of the shadows to stand. */
    static boolean free(Spot s) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (map.at(s.x() + x, 0, s.z() + z) != Tile.AIR) return false;
        return true;
    }

    private static final double TEAR = 6;

    /** A place in the middle of a column: where the feet of somebody are who stands there. */
    private static Vec3 floor(double x, double z) {
        return new Vec3(x, GROUND + (raid != null ? raid.height(Mth.floor(x), Mth.floor(z)) : Home.land().height(Mth.floor(x), Mth.floor(z))), z);
    }

    private static Spot start() {
        return raid != null ? new Spot(0, raid.height(0, RaidLand.IN.z()), RaidLand.IN.z()) : HomeLand.WAKE;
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
        return false;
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
        Foes.disarm(p);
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
        RARE.remove(id);
        Home.forget(id);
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
        p.teleportTo(level, v.x, v.y, v.z, raid != null ? 180 : 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Caught or burnt out: dark before the eyes, and back at the hut with empty hands. Nobody dies. */
    private static void thrownOut(ServerPlayer p, String why) {
        UUID id = p.getUUID();
        if (!LEAVING.add(id)) return;
        boolean pulled = raid == null || Talk.pulls(p);     // at home nobody takes anything away
        int lost = pulled ? 0 : CARRIED.getOrDefault(id, 0);
        if (!pulled) {
            CARRIED.remove(id);
        RARE.remove(id);
            weigh(p, 0);
        }
        Hauls.lose(p);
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
            Home.forget(id);
            toHut(now, level(server));
            Net.to(now, new FadePacket(0.0F, 25));
            say(now, pulled && raid != null ? "Она дотянулась и выдернула тебя оттуда. Ноша цела." : why + (lost > 0 ? " Всё из карманов осталось у них: " + lost + "." : ""), ChatFormatting.LIGHT_PURPLE);
        });
    }

    /** Back to the tree, in peace. */
    static void home(ServerPlayer p) {
        Net.to(p, new FadePacket(1.0F, 8));
        com.snowikss.fadedworld.game.Scheduler.later(12, () -> {
            if (!isHere(p.level())) return;
            toHut(p, level(p.server));
            Net.to(p, new FadePacket(0.0F, 30));
        });
    }

    static void say(ServerPlayer p, String text, ChatFormatting colour) {
        Net.to(p, new com.snowikss.fadedworld.network.NotePacket(text, colour.getColor() == null ? 0xB79AE8 : colour == ChatFormatting.LIGHT_PURPLE ? 0xB79AE8 : colour.getColor()));
    }

    // ------------------------------------------------------------------ the place

    private static void ready(ServerLevel level) {
        if (map != null) return;
        Act1State state = Act1State.get(level.getServer());
        map = Home.land();
        perks(state);
        village = new StealthBrain.Village(settings);
        Home.ready(level, state);
        Hall.ready(level, state);
        Talk.ready(state);
        level.setBlock(at(Talk.PERCH), Blocks.CHISELED_DEEPSLATE.defaultBlockState(), FLAGS);     // the stone at which the Ray comes down
        Works.ready(level, state);
    }

    static boolean remembers() {
        return map != null && map.at(memory().x(), 0, memory().z()) == Tile.MEMORY;
    }

    /** For the films: up to the giant, in this phase; then what it does. */
    public static void giant(ServerPlayer p, int phase) {
        Act1State s = Act1State.get(p.server);
        if (Giant.body() == null) {
            s.giant = phase;
            Giant.enter(p.serverLevel(), s, List.of(p));
        } else Giant.jump(s, phase, List.of(p));
    }

    public static void giantDoes(ServerPlayer p, int what, int ticks) {
        Giant.order(p, what, ticks);
    }

    /** For the films: the last choice is made. */
    public static void giantEnds(ServerPlayer p, int how) {
        Talk.hush(p.server);
        Giant.end(how);
    }

    public static final Vec3 ARENA = new Vec3(Giant.CX + 0.5, Giant.CY, Giant.CZ + 0.5);

    /** For the films: so many nameless friends at work, and where the first of each kind of the inhabitants is. */
    public static void folk(ServerPlayer p, int friends) {
        Folk.gather(p.serverLevel(), Act1State.get(p.server), friends);
    }

    /** who: 0 to 5 = a nameless shade, 10 = the cat, 11 = the deer, 20 = a foe that wanders, 30 to 34 = a burnt animal, 40 to 44 = one that is well. */
    public static net.minecraft.world.entity.Entity inhabitant(int who) {
        if (who >= 30) return Beasts.first(who % 10, who < 40);
        if (who >= 20) return Foes.roamer();
        if (who >= 10) return Wild.first(who - 6);
        List<ShadeHelper> all = Folk.bodies();
        return who < all.size() ? all.get(who) : null;
    }

    /** For the films: nobody sees the players. */
    public static boolean blind;

    public static int house(int kind) {
        return Rooms.house(kind);
    }

    /** Where a thing of a house stands, null = there is none. */
    public static Vec3 thingOf(int house, String what) {
        RoomPlan.Piece o = Rooms.piece(house, what);
        return o == null ? null : Rooms.place(o);
    }

    public static void handOn(ServerPlayer p, int house, String what) {
        RoomPlan.Piece o = Rooms.piece(house, what);
        if (o == null) return;
        if (o.use()) Rooms.press(p, o);
        else touch(p, Rooms.block(o));
    }

    /** For the films: a raid into the land of this number. */
    public static RaidLand raidLand(ServerPlayer p, int seed) {
        Act1State s = Act1State.get(p.server);
        s.seed = seed;
        s.hard = 2;
        Raids.begin(p.serverLevel(), s);
        return raid;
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
        Foes.discard();
        Folk.discard();
        Wild.discard();
        Beasts.discard();
        Home.hold(from, false);
        map = raid = land;
        ServerLevel to = level(server);
        Rooms.furnish(to, land, state.seed);
        people(to);
        for (ServerPlayer p : all) {
            toHut(p, to);
            if (Works.level(state, WorksPlan.FLOWERS) >= 2) Crew.give(p);
            if (Works.level(state, WorksPlan.POOL) >= 1) Raids.cooled(p, to.getGameTime() + 20 * 30);
        }
        showing = Works.level(state, WorksPlan.NEST) >= 2 ? to.getGameTime() + 20 * 30 : 0;
    }

    /** And back again, with whatever they have; the village by the hut is as it was. */
    static void comeHome(MinecraftServer server) {
        if (raid == null) return;
        ServerLevel from = level(server);
        List<ServerPlayer> all = new ArrayList<>(from.players());
        leaveVillage();
        map = Home.land();
        raid = null;
        Rooms.clear();
        Hauls.clear();
        hold(from, false);
        ServerLevel to = level(server);
        people(to);
        for (ServerPlayer p : all) {
            LEAVING.remove(p.getUUID());
            CARRIED.remove(p.getUUID());
            RARE.remove(p.getUUID());
            weigh(p, 0);
            toHut(p, to);
        }
    }

    /** Until when everybody of the land is seen through walls. */
    private static long showing;

    /** What the Scout's nest gives on a raid: the rare things shine, and at first the people do. */
    private static void nest(ServerLevel level, Act1State s, long now) {
        if (now % 20 < STEP) for (Watch w : WATCHES) if (w.body != null && w.body.hasGlowingTag() != (now < showing)) w.body.setGlowingTag(now < showing);
        if (Works.level(s, WorksPlan.NEST) < 1 || now % 12 >= STEP) return;
        for (Spot c : map.chests) {
            int left = LEFT.getOrDefault(c, 0);
            if (left <= 0 || loot(c, left) == WorksPlan.NIGHT && (left < 2 || loot(c, left - 1) == WorksPlan.NIGHT)) continue;
            Vec3 v = feet(c);
            for (ServerPlayer p : level.players()) level.sendParticles(p, ParticleTypes.WITCH, true, v.x, v.y + 1.6, v.z, 3, 0.1, 0.9, 0.1, 0);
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
        return thing(empty ? CandleHouseBlock.CHEST_EMPTY : CandleHouseBlock.CHEST).setValue(CandleHouseBlock.FACING, Rooms.front(s) != null ? Rooms.front(s) : side(s));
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
        if (raid != null && Hauls.put(p)) return;
        if (raid == null && (Crew.use(p, pos) || Home.use(p, pos)) || Raids.use(p, pos) || raid != null && Rooms.use(p, pos)) {
            CLICKED.put(p.getUUID(), now + 10);
            return;
        }
        Spot chest = chest(pos), lamp = lamp(pos);
        if (chest != null) {
            int left = LEFT.getOrDefault(chest, 0);
            if (left <= 0 || !gain(p, loot(chest, left))) return;
            CLICKED.put(p.getUUID(), now + 10);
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

    private static int loot(Spot chest, int left) {
        return WorksPlan.loot(Act1State.get(net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer()).seed, chest.x(), chest.z(), left);
    }

    /** Takes a thing of this kind, if there is room for it. */
    static boolean gain(ServerPlayer p, int kind) {
        if (!pocket(p)) return false;
        if (kind == WorksPlan.NIGHT) return true;
        RARE.computeIfAbsent(p.getUUID(), k -> new int[3])[kind]++;
        say(p, kind == WorksPlan.SPARK ? "Искра! На искрах растут умения." : "Чья-то памятка. Дома кто-нибудь её узнает.", ChatFormatting.LIGHT_PURPLE);
        return true;
    }

    /** One thing more in the pockets, if there is room for it. */
    static boolean pocket(ServerPlayer p) {
        int have = carried(p);
        if (have >= pockets(p.server)) return false;
        CARRIED.put(p.getUUID(), have + 1);
        weigh(p, have + 1);
        return true;
    }

    static Spot chest(BlockPos pos) {
        for (Spot s : map.chests) if (at(s).equals(pos)) return s;
        return null;
    }

    private static Spot lamp(BlockPos pos) {
        for (Spot s : map.lamps) if (pos.getX() == s.x() && pos.getZ() == s.z() && pos.getY() >= GROUND + s.y() - 2 && pos.getY() <= GROUND + s.y()) return s;
        return null;
    }

    /** A noise: the two nearest who are calm go and look. */
    static void lure(Vec3 to) {
        List<Watch> near = new ArrayList<>(WATCHES);
        near.removeIf(w -> w.body == null || w.body.state() == 2 || w.body.position().distanceToSqr(to) > 24 * 24);
        near.sort(java.util.Comparator.comparingDouble(w -> w.body.position().distanceToSqr(to)));
        for (Watch w : near.subList(0, Math.min(2, near.size()))) {
            w.lure = to;
            w.patience = 20 * 14;
            w.pause = 16;
            w.body.getNavigation().stop();
        }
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
        if (raid != null && Hauls.holds(p)) return "ПКМ: поставить";
        if (!(p.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return "";
        if (raid == null && Crew.flowerAt(hit.getBlockPos())) return "ПКМ: взять цветок";
        String gate = Raids.hint(Act1State.get(p.server), p, hit.getBlockPos());
        if (!gate.isEmpty()) return gate;
        String room = raid == null ? "" : Rooms.hint(p, hit.getBlockPos());
        if (!room.isEmpty()) return room;
        Spot chest = chest(hit.getBlockPos());
        if (chest != null) {
            int left = LEFT.getOrDefault(chest, 0);
            return left <= 0 ? "Пусто" : CARRIED.getOrDefault(p.getUUID(), 0) >= pockets(p.server) ? "Карманы полны" : "ПКМ: взять (" + left + ")";
        }
        String lantern = raid != null ? "" : Home.hint(p, Act1State.get(p.server), hit.getBlockPos());
        if (!lantern.isEmpty()) return lantern;
        Spot lamp = lamp(hit.getBlockPos());
        return lamp == null ? "" : LIT_AT.containsKey(lamp) ? "Погашен" : "ПКМ: погасить";
    }

    /** The chest of a house is torn out with all that is in it, and a little more that lay under a false bottom. */
    static boolean tear(ServerPlayer p, Spot chest) {
        int left = LEFT.getOrDefault(chest, 0);
        if (left <= 0 || Hauls.holds(p)) return false;
        int[] inside = {2, 1, 1};
        for (; left > 0; left--) inside[loot(chest, left)]++;
        LEFT.remove(chest);
        FULL_AT.remove(chest);
        p.serverLevel().setBlock(at(chest), Blocks.AIR.defaultBlockState(), FLAGS);
        Hauls.tear(p, at(chest), inside);
        return true;
    }

    private static void deposit(ServerPlayer p) {
        int[] chest = raid == null ? null : Hauls.home(p);
        if (chest != null) bring(p.serverLevel(), chest[0] + chest[1] + chest[2], "Сундук ушёл домой целиком", chest);
        if (raid == null && p.distanceToSqr(feet(Hall.TABLE)) > 3.5 * 3.5) return;
        int[] rare = RARE.remove(p.getUUID());
        int have = take(p);
        if (have > 0) bring(p.serverLevel(), have, raid != null ? "Ушло домой через разлом" : "Дом принял", rare);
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
        bring(level, have, how, null);
    }

    /** rare: how many of these things are sparks and keepsakes, null = none. */
    private static void bring(ServerLevel level, int have, String how, int[] rare) {
        Act1State state = Act1State.get(level.getServer());
        int sparks = rare == null ? 0 : Math.min(have, rare[WorksPlan.SPARK]), keeps = rare == null ? 0 : Math.min(have - sparks, rare[WorksPlan.KEEP]), night = have - sparks - keeps;
        state.stock += night;
        state.sparks += sparks;
        state.keeps += keeps;
        state.brought += have;
        state.setDirty();
        Spot heart = raid != null ? start() : Hall.TABLE;
        Vec3 c = Vec3.atCenterOf(at(heart));
        level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y + 0.6, c.z, 20, 0.4, 0.4, 0.4, 0.02);
        level.playSound(null, at(heart), com.snowikss.fadedworld.registry.ModSounds.act1("give"), SoundSource.BLOCKS, 0.9F, 1);
        for (ServerPlayer o : level.players()) say(o, how + ": " + (night > 0 ? "осколки +" + night : "") + (sparks > 0 ? (night > 0 ? ", " : "") + "искры +" + sparks : "") + (keeps > 0 ? (night + sparks > 0 ? ", " : "") + "памятки +" + keeps : "") + ".", ChatFormatting.LIGHT_PURPLE);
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
        if (level != null && raid == null && map != null) Home.hold(level, !level.players().isEmpty());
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
            for (ServerPlayer p : active.values()) if (!blind && inside(p.position()) && !Raids.hidden(p.getUUID(), now) && !Rooms.hides(p)) sees.put(p.getUUID(), look(level, w.body, p));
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
            Home.tick(level, state, dt);
            Works.tick(level, state);
            Foes.tick(level, state, active.values(), STEP);
            Giant.tick(level, state, active.values());
            Folk.tick(level, state, STEP);
            Wild.tick(level, state, active.values(), STEP);
            Beasts.tick(level, state, active.values(), STEP);
            Act1Story.land(level, state);
            Talk.tick(level, state);
        } else {
            if (now % 8 < STEP) tear(level);
            nest(level, state, now);
            Rooms.tick(level);
            Hauls.tick(level);
        }
        if (raid == null) Crew.tick(level, state, active.values(), STEP);
        Raids.tick(level, state);
        Raids.tell(level, state);
        // the raid has begun or ended in this very moment
        if (level != level(server)) return;

        for (ServerPlayer p : active.values()) {
            // among the houses the hands are free: nobody there is cut
            if (now % 20 < STEP) {
                if (raid == null) Foes.arm(p, state);
                else Foes.disarm(p);
            }
            UUID id = p.getUUID();
            boolean in = inside(p.position());
            int light = Rooms.hides(p) ? 0 : lightAt(level, p), beam = raid != null ? 0 : Giant.fights(p) ? Giant.burn(p, dt) : Home.burn(p, state, dt, Crew.shield(p) > 0 && Crew.shielded(p, dt) || Raids.cool(id, now) || Raids.hidden(id, now));
            StealthBrain.LightBudget b = BUDGETS.computeIfAbsent(id, k -> new StealthBrain.LightBudget(settings));
            b.tick(dt, in && light >= settings.normalLightFrom() && Crew.shielded(p, dt) || Raids.cool(id, now) ? 0 : light, in);
            if (in && caught.contains(id)) thrownOut(p, raid != null ? "Поймали и вышвырнули к разлому." : "Поймали и выставили за барьер.");
            else if (in && b.isEmpty()) thrownOut(p, raid != null ? "Свет выжег тебя, разлом втянул обратно." : "Свет выжег тебя, осколок вернул обратно.");
            else if (Home.heat(id) >= 1) thrownOut(p, Giant.fights(p) ? "Он сжёг тебя дотла. Она собрала тебя заново у дерева." : "Луч выжег тебя дотла. Она собрала тебя заново у дерева.");
            else {
                if (!in) deposit(p);
                report(level, p, b, light, in, beam);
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
        if (p.isSpectator() || p.isCreative() || raid == null && Giant.fights(p)) return;
        int edge = raid != null ? RaidLand.REACH - 1 : Act1State.get(p.server).ring - 1;
        if (d > edge + 1) {
            double k = (edge - 1) / d;
            p.teleportTo(p.serverLevel(), p.getX() * k, floor(p.getX() * k, p.getZ() * k).y, p.getZ() * k, p.getYRot(), p.getXRot());
            p.displayClientMessage(Component.literal("Дальше пока не пройти.").withStyle(ChatFormatting.DARK_GRAY), true);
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
        double off = Math.hypot(v.getX() - 0.5, v.getZ() - 0.5), rim = RaidLand.REACH - 1.6;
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
        if (w.lure != null) {
            w.patience -= STEP;
            if (v.position().distanceToSqr(w.lure) < 2.4 * 2.4) {
                w.lure = null;
                w.pause = 90;
            } else if (w.patience <= 0 || v.getNavigation().isDone() && !go(v, w.lure, 0.8)) w.lure = null;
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
            // who lives in a house sits there for long and looks out of the door for a moment
            w.pause = raid != null && w.route >= raid.hosts ? w.next == 1 ? 420 + v.getRandom().nextInt(200) : 110 : 50 + v.getRandom().nextInt(40);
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
        double d = Math.hypot(best.x - 0.5, best.z - 0.5), most = RaidLand.REACH - 3;
        if (d > most) best = new Vec3((best.x - 0.5) * most / d + 0.5, best.y, (best.z - 0.5) * most / d + 0.5);
        w.errand = null;
        w.lure = null;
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

    private static void report(ServerLevel level, ServerPlayer p, StealthBrain.LightBudget b, int light, boolean in, int beam) {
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
        Net.to(p, new StealthPacket((float) (notice / settings.maxNotice()), mood, seconds, toward, raid == null ? (float) (1 - Home.heat(p.getUUID())) : (float) (b.remainingSeconds() / b.maxSeconds()), raid == null ? beam == 2 ? 15 : 0 : light, in || beam == 2 || Home.heat(p.getUUID()) > 0.02,
                CARRIED.getOrDefault(p.getUUID(), 0), pockets(p.server), Act1State.get(p.server).brought, GOAL, Home.taken(Act1State.get(p.server)), HomeLand.PARTS, Hall.percent(Act1State.get(p.server)), hint(p),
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
            return new Todo(!in ? "Держись темноты, там тебя почти не видно" : have > 0 ? "Возьми ещё или неси к разлому" : "Загляни в сундук", closest(p, full));
        }
        return homeTodo(p, Act1State.get(p.server));
    }

    private static final String[] HIDES = {"Кто-то плачет у озера, найди", "Кто-то шуршит в лесу, найди", "Кто-то вздыхает в старой деревне, найди"};

    /** At home: first a few pieces of the night, then a beacon, then whoever hid from it, and so on; one thing at a time. */
    private static Todo homeTodo(ServerPlayer p, Act1State s) {
        String giant = Giant.line(p);
        if (giant != null) return new Todo(giant, Giant.body().position().add(0, 6, 0));
        if (Foes.target() >= 0) return new Todo("Свет зажигает маяк: " + HomeLand.PART.get(Foes.target()).name() + (Foes.relit() > 0 ? ", " + Foes.relit() + "%" : ""), feet(Home.land().beacons.get(Foes.target())));
        int have = carried(p);
        Spot gift = Home.nextGift(p, s);
        if (have > 0 && (have >= pockets(p.server) || gift == null || s.brought == 0 && have >= 3)) return new Todo("Отнеси осколки ночи в дом", feet(Hall.TABLE));
        if (s.brought < 3 && gift != null) return new Todo(have == 0 ? "Собери осколки ночи на поляне" : "Возьми ещё осколок", feet(gift));
        int lost = Crew.lost(s), beacon = Home.nextBeacon(s);
        if (lost >= 0) return new Todo(HIDES[lost], feet(Crew.lostAt(s)));
        if (s.found != 7 && beacon >= 0) return new Todo("Погаси маяк: " + HomeLand.PART.get(beacon).name(), feet(Home.land().beacons.get(beacon)));
        Vec3 idle = Crew.idleBuilder(s);
        if (idle != null) return new Todo("Скажи Прорве строить дом", idle);
        if (s.stage == 0 && s.raised < 0 && s.stock < TownHall.PRICE) {
            if (gift != null) return new Todo("Дому нужны осколки ночи: " + s.stock + " из " + TownHall.PRICE, feet(gift));
            return have > 0 ? new Todo("Отнеси осколки ночи в дом", feet(Hall.TABLE)) : new Todo("Осколки растут заново, осмотрись пока", feet(Hall.TABLE));
        }
        if (s.stage == 0) return new Todo("Прорва растит дом", feet(Hall.TABLE));
        String calls = Talk.calls(p, s);
        if (!calls.isEmpty()) return new Todo(calls, Talk.at(calls));
        if (s.raids == 0) return new Todo("Врата проснулись: положи руки на камень", feet(Raids.GATE));
        if (s.job < 0 && Arrays.stream(s.houses).sum() == 0 && s.stock >= 10) return new Todo("Открой круг, сектор «Дом»: пора строиться", feet(Hall.TABLE));
        if (beacon >= 0) return new Todo("Погаси маяк: " + HomeLand.PART.get(beacon).name(), feet(Home.land().beacons.get(beacon)));
        if (Home.taken(s) == HomeLand.PARTS && s.stage < 2) return new Todo("Дому нужна вторая часть", feet(Hall.TABLE));
        if (Giant.open(s)) return new Todo("Трещина в свете. Он там", feet(Giant.crack()));
        // all that had to be shown has been shown: the card goes away
        return new Todo("", feet(Raids.GATE));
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
        state.searching = state.tending = state.building = false;
        state.parts = state.painted = 0;
        state.homeBuilt = -1;
        state.stage = state.said = 0;
        state.raids = state.won = state.xp = state.seed = state.hard = state.shards = state.shardRaid = state.untold = 0;
        state.raised = state.job = -1;
        state.sparks = state.keeps = state.hired = state.strokes = 0;
        state.giant = state.ending = state.blade = state.felled = state.held = 0;
        Arrays.fill(state.jobs, 0);
        Arrays.fill(state.houses, 0);
        Arrays.fill(state.arts, 0);
        state.seen = new CompoundTag();
        state.talk = new CompoundTag();
        state.done = false;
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
        return "stages " + s.stage + ", percent " + Hall.percent(s) + ", pockets " + pockets(p.server) + ", light " + (settings.lightBudgetMaxSeconds() > Settings.tuned().lightBudgetMaxSeconds());
    }

    /** For the film: all three shadows are home, and the Light comes for this part. */
    public static boolean attack(MinecraftServer server, int part) {
        Act1State s = Act1State.get(server);
        if (raid != null || map == null || Foes.target() >= 0 || Home.lit(s, part)) return false;
        s.found = 7;
        Foes.begin(server.getLevel(DIMENSION), s, Home.land(), part);
        return true;
    }

    /** The Light comes at once, for the first part that is ours. */
    public static boolean attack(MinecraftServer server) {
        Act1State s = Act1State.get(server);
        if (raid != null || map == null || Foes.target() >= 0 || Home.taken(s) < 3) return false;
        for (int i = 0; i < HomeLand.PARTS; i++) if (!Home.lit(s, i)) {
            Foes.begin(server.getLevel(DIMENSION), s, Home.land(), i);
            return true;
        }
        return false;
    }

    public static Vec3 beacon(int i) {
        return feet(Home.land().beacons.get(i));
    }

    /** For the film of a fight. */
    public static void strike(ServerPlayer p, net.minecraft.world.entity.Entity who) {
        Foes.hit(p, who);
    }

    /** For the film of the glade: one more thing stands there, on credit. 0, 1, 5 the parts of the house, 2 to 4 the homes of the shadows. */
    public static void grow(ServerPlayer p, int step) {
        Act1State s = Act1State.get(p.server);
        ServerLevel level = p.server.getLevel(DIMENSION);
        if (step == 0 || step == 1 || step == 5) {
            s.stock += TownHall.PRICE;
            for (int was = s.stage, i = 0; i < 1000 && s.stage == was && !Hall.finished(s); i++) Hall.work(level, s);
        } else {
            s.houses[step - 2] = 1;
            Works.show(level, s, step - 2);
        }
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

    /** For the tests and films: this beacon is put out. */
    public static String take(ServerPlayer p, int beacon) {
        Act1State s = Act1State.get(p.server);
        Home.take(p.serverLevel(), s, beacon);
        return "parts " + Home.taken(s) + ", blooming " + Home.blooming() + ", ring " + s.ring;
    }

    public static String landStatus(ServerPlayer p) {
        Act1State s = Act1State.get(p.server);
        return "parts " + Home.taken(s) + ", blooming " + Home.blooming() + ", ring " + s.ring + ", heat " + String.format(java.util.Locale.ROOT, "%.2f", Home.heat(p.getUUID())) + ", card " + todo(p, false).what;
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
        HomeLand l = Home.land();
        int lamps = 0, gifts = 0;
        for (Spot b : l.beacons) if (level.getBlockState(at(b).above(CandleHouseBlock.height(CandleHouseBlock.BEACON))).is(ModBlocks.CANDLE_HOUSE.get())) lamps++;
        for (Spot g : l.gifts.keySet()) if (level.getBlockState(at(g)) == thing(CandleHouseBlock.PIECE)) gifts++;
        BlockPos w = at(HomeLand.WAKE);
        boolean ground = level.getBlockState(w).isAir() && !level.getBlockState(w.below()).isAir();
        boolean wall = level.getBlockState(new BlockPos(HomeLand.WALL[0], GROUND + l.height(HomeLand.WALL[0], 0) + 5, 0)).is(Blocks.BARRIER);
        String out = "Act1: beacons " + lamps + ", gifts " + gifts + ", ground " + ground + ", wall " + wall;
        return out;
    }

    private Act1() {}
}
