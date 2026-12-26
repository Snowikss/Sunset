package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.FadePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. While the Core is being rekindled it remembers, and the Keepers may walk into what it remembers: a few islands of the
 * old world in a dimension of its own, each with a riddle and nobody to fight, and a choice at the end. Going there is never
 * needed: the ignition ends by itself. Whoever stays guards the Core. Nothing there can hurt; a fall leads back to the start of the island.
 */
public final class Memory {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, FadedWorld.id("memory"));
    private static final Random RANDOM = new Random();
    private static final int HEIGHT = 120, SPACING = 512, FLAGS = 2 | 16;

    enum Kind { LAMPS, BRIDGE, ORCHARD, SLEEPER, CHOICE }

    /** What the Keepers did with the memory. */
    enum Gift { CORE, SELF, DARK }

    // ------------------------------------------------------------------ state of one visit; it does not outlive the server

    private static boolean running, admin;
    private static int age, total;
    private static BlockPos door;
    private static final List<Room> ROOMS = new ArrayList<>();
    /** The first island that is not solved yet. */
    private static int current;
    private static final Set<UUID> GUESTS = new HashSet<>();
    private static final Map<UUID, Integer> CROUCH = new HashMap<>();
    private static final Set<UUID> MOVING = new HashSet<>();
    private static ServerBossEvent bar;
    private static Gift gift;
    /** Ticks the Keepers have won for the ignition; counted when they leave, so that a won minute does not shorten their own visit. */
    private static int saved;
    private static int openIn = -1;
    private static boolean testing;

    public static boolean isMemory(Level level) {
        return level.dimension() == DIMENSION;
    }

    public static boolean isRunning() {
        return running;
    }

    static void clear() {
        running = admin = testing = false;
        door = null;
        ROOMS.clear();
        GUESTS.clear();
        CROUCH.clear();
        MOVING.clear();
        bar = null;
        gift = null;
        openIn = -1;
        current = age = total = saved = 0;
    }

    private static ServerLevel level(MinecraftServer server) {
        return server.getLevel(DIMENSION);
    }

    // ------------------------------------------------------------------ beginning and end

    /** The door opens a little after the flash of the beginning. */
    static void onIgnitionStart() {
        gift = null;
        openIn = 40;
    }

    private static boolean open(MinecraftServer server, WorldState state, int seconds) {
        ServerLevel level = level(server);
        if (running || level == null || state.corePos == null || seconds < 150) return false;
        List<Kind> kinds = new ArrayList<>(List.of(Kind.LAMPS, Kind.BRIDGE, Kind.ORCHARD, Kind.SLEEPER));
        Collections.shuffle(kinds, RANDOM);
        // The island seen last time does not open the next visit.
        String last = state.tales.getString("lastRoom");
        if (kinds.get(0).name().equals(last)) Collections.swap(kinds, 0, 2);
        int n = seconds < 540 ? 2 : seconds < 1100 ? 3 : 4;
        int slot = state.tales.getInt("slot");
        state.tales.putInt("slot", slot + 1);
        state.tales.putString("lastRoom", kinds.get(0).name());
        state.setDirty();
        ROOMS.clear();
        int hard = Math.min(3, state.stage);
        for (int i = 0; i <= n; i++) {
            Kind k = i < n ? kinds.get(i) : Kind.CHOICE;
            ROOMS.add(room(k, level, new BlockPos(i * SPACING, HEIGHT, slot * SPACING), hard));
        }
        ROOMS.get(0).build();
        current = 0;
        age = 0;
        total = seconds;
        saved = 0;
        running = true;
        gift = null;
        door = doorSpot(server.overworld(), state);
        bar = new ServerBossEvent(Component.literal("Память Ядра"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        return true;
    }

    private static void spend(MinecraftServer server, WorldState state) {
        int cut = saved > 0 && !admin ? CoreManager.hurry(state, saved) : 0;
        saved = 0;
        if (cut < 20) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal("Ядро вспомнило и разгорается быстрее: −" + CoreManager.time(cut / 20) + ".").withStyle(ChatFormatting.GOLD));
        }
    }

    private static BlockPos doorSpot(ServerLevel level, WorldState state) {
        BlockPos c = state.corePos;
        // First a little away from the Core, then farther up or down a slope, at last on the stone floor under the Core itself.
        for (int r : new int[]{4, 5, 6, 7, 3, 9, 11, 2}) for (int i = 0; i < 8; i++) {
            double a = Math.PI / 2 + i * Math.PI / 4;
            BlockPos q = new BlockPos((int) Math.round(c.getX() + Math.cos(a) * r), c.getY(), (int) Math.round(c.getZ() + Math.sin(a) * r));
            for (int dy = 4; dy >= -4; dy--) {
                BlockPos p = q.above(dy);
                if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)
                        && free(level, p) && free(level, p.above())) return p;
            }
        }
        return c.south(2);
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
    }

    /** Everybody wakes up beside the Core. Things they dropped come with them. */
    private static void close(MinecraftServer server, WorldState state) {
        if (!running) return;
        spend(server, state);
        ServerLevel level = level(server);
        boolean finished = gift != null;
        for (ServerPlayer p : new ArrayList<>(level.players())) sendHome(p, state);
        for (UUID id : GUESTS) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && !finished) {
                p.sendSystemMessage(Component.literal(current == 0 ? "Воспоминание погасло. Ядро не обижается."
                        : "Воспоминание погасло. Ты запомнил то, что успел.").withStyle(ChatFormatting.GRAY));
            }
        }
        if (bar != null) bar.removeAllPlayers();
        for (Room r : ROOMS) r.remove(server.overworld(), state);
        running = admin = false;
        ROOMS.clear();
        GUESTS.clear();
        CROUCH.clear();
        bar = null;
        door = null;
    }

    /** Called when the Core flashes: what was given to it is still there afterwards. */
    static void onIgnitionDone(MinecraftServer server, WorldState state) {
        if (gift == Gift.CORE) {
            state.stagePoints = CoreManager.stageCost(server, state) * 0.12;
            state.setDirty();
            Scheduler.later(60, () -> bloom(server.overworld(), state));
        }
        gift = null;
    }

    /** Flowers of the old world come up around the Core, only on wild grass. */
    private static int bloom(ServerLevel level, WorldState state) {
        int n = 0;
        for (int i = 0; i < 160 && n < 26; i++) {
            BlockPos q = Settlers.openSpot(level, state, 5, Math.min(24, state.radius * 0.8), 1);
            if (q == null || !level.getBlockState(q).isAir()) continue;
            BlockState flower = (n % 3 == 0 ? Blocks.PINK_PETALS : n % 3 == 1 ? Blocks.OXEYE_DAISY : Blocks.CORNFLOWER).defaultBlockState();
            if (!Settlers.isWild(level, q.below()) || Settlers.looksBuilt(level, q.below()) || !flower.canSurvive(level, q)) continue;
            level.setBlock(q, flower, 3);
            spark(level, ModParticles.LIGHT_MOTE.get(), q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
            n++;
        }
        return n;
    }

    static void onLogin(ServerPlayer p) {
        if (!isMemory(p.level())) return;
        if (running) bar.addPlayer(p);
        else sendHome(p, WorldState.get(p.server));
    }

    static void onLogout(ServerPlayer p) {
        MOVING.remove(p.getUUID());
        CROUCH.remove(p.getUUID());
        if (bar != null) bar.removePlayer(p);
    }

    private static void sendHome(ServerPlayer p, WorldState state) {
        BlockPos c = state.corePos != null ? state.corePos : p.server.overworld().getSharedSpawnPos();
        BlockPos at = door != null ? door : doorSpot(p.server.overworld(), state);
        float yaw = (float) Math.toDegrees(Math.atan2(c.getZ() - at.getZ(), c.getX() - at.getX())) - 90;
        if (bar != null) bar.removePlayer(p);
        p.fallDistance = 0;
        p.teleportTo(p.server.overworld(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        Net.to(p, new FadePacket(0.0F, 20));
    }

    /** The screen goes dark, then the step is made. */
    private static void step(ServerPlayer p, Runnable to) {
        if (!MOVING.add(p.getUUID())) return;
        MinecraftServer server = p.server;
        UUID id = p.getUUID();
        Net.to(p, new FadePacket(1.0F, 12));
        p.playNotifySound(ModSounds.CORE_SPECIAL.get(), SoundSource.AMBIENT, 0.7F, 0.8F);
        Scheduler.later(14, () -> {
            MOVING.remove(id);
            CROUCH.remove(id);
            ServerPlayer now = server.getPlayerList().getPlayer(id);
            if (now == null) return;
            if (running) to.run();
            Net.to(now, new FadePacket(0.0F, 25));
        });
    }

    private static void enter(ServerPlayer p, int index) {
        Room r = ROOMS.get(index);
        boolean first = GUESTS.add(p.getUUID());
        r.arrive(p);
        bar.addPlayer(p);
        if (first) Voices.sayTo(p, "narrator", "Не бойтесь. Это не сон. Это было на самом деле, просто давно.", 120);
        r.explain(p);
    }

    // ------------------------------------------------------------------ time

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (testing) return;
        if (state.phase == Phase.IGNITING && openIn > 0 && !server.getPlayerList().getPlayers().isEmpty() && --openIn == 0) {
            int left = (state.ignitionTotalTicks - state.ignitionTicks) / 20;
            if (Config.IGNITION_MEMORY.get() && open(server, state, left)) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    Voices.sayTo(p, "core", "Пока я разгораюсь, я вспоминаю. Хотите увидеть, каким всё было?", 120);
                    p.sendSystemMessage(Component.literal("Рядом с Ядром открылось воспоминание. Встань в свет и присядь, чтобы войти. "
                            + "Можно и не ходить: Разжигание закончится само. Кто останется, постережёт Ядро и может подбросить в него угля, тлеющих угольков или осколков Света, чтобы ускорить дело.").withStyle(ChatFormatting.GOLD));
                }
            }
        }
        if (!running) return;
        ServerLevel level = level(server);
        if (!admin && (state.phase != Phase.IGNITING || CoreManager.charging(state))) {
            close(server, state);
            return;
        }
        age++;
        if (admin && age > 3600) {
            close(server, state);
            return;
        }
        Room room = ROOMS.get(current);
        int left = admin ? total - age : (state.ignitionTotalTicks - state.ignitionTicks) / 20;
        bar.setName(Component.literal("Память Ядра " + (current + 1) + " из " + ROOMS.size() + " · " + room.status() + " · " + CoreManager.time(Math.max(0, left)) + (saved > 0 ? " · выиграно " + CoreManager.time(saved / 20) : "")));
        // Nobody is left inside, or the won time is all that remains.
        if (saved > 0 && (level.players().isEmpty() && MOVING.isEmpty() || !admin && left * 20 <= saved)) spend(server, state);
        bar.setProgress(Math.max(0, Math.min(1, left / (float) Math.max(1, total))));
        for (ServerPlayer p : level.players()) {
            if (left == 60 || left == 20) p.sendSystemMessage(Component.literal("Ядро просыпается. Воспоминание погаснет через " + left + " секунд.").withStyle(ChatFormatting.GRAY));
        }
        room.second();
    }

    public static void tick(MinecraftServer server) {
        if (!running || testing) return;
        WorldState state = WorldState.get(server);
        ServerLevel level = level(server);
        int t = server.getTickCount();
        doors(server, state, level, t);
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (MOVING.contains(p.getUUID()) || p.isSpectator()) continue;
            p.fallDistance = 0;
            int i = roomOf(p);
            Room r = ROOMS.get(i);
            if (p.getY() < HEIGHT - 14) {
                step(p, () -> r.arrive(p));
                continue;
            }
            // A solved island has a light that leads on; whoever comes later starts at the first unsolved one.
            if (i < current) {
                if (t % 5 == 0) pillar(level, r.gate(), ParticleTypes.END_ROD);
                if (p.distanceToSqr(r.gate()) < 1.5 * 1.5) step(p, () -> enter(p, current));
            }
            Vec3 back = r.home();
            if (t % 8 == 0) pillar(level, back, ModParticles.LIGHT_MOTE.get());
            if (p.distanceToSqr(back) < 1.6 * 1.6) {
                if (held(p, 25, "Присядь, чтобы вернуться к Ядру")) step(p, () -> sendHome(p, state));
            } else if (!(r instanceof Choice)) CROUCH.remove(p.getUUID());
        }
        ROOMS.get(current).tick(t);
    }

    private static void doors(MinecraftServer server, WorldState state, ServerLevel memory, int t) {
        if (door == null) return;
        ServerLevel level = server.overworld();
        Vec3 c = Vec3.atBottomCenterOf(door);
        if (t % 3 == 0) {
            double a = t * 0.12;
            for (int i = 0; i < 3; i++) {
                double b = a + i * Math.PI * 2 / 3, y = c.y + (t % 60) / 60.0 * 2.6;
                spark(level, ParticleTypes.END_ROD, c.x + Math.cos(b) * 0.9, y, c.z + Math.sin(b) * 0.9, 1, 0, 0, 0, 0);
            }
            spark(level, ParticleTypes.CHERRY_LEAVES, c.x, c.y + 2.4, c.z, 1, 0.5, 0.2, 0.5, 0);
        }
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || MOVING.contains(p.getUUID()) || Rescue.isFallen(p.getUUID()) || p.distanceToSqr(c) > 1.7 * 1.7) continue;
            if (held(p, 25, "Присядь, чтобы войти в воспоминание")) step(p, () -> enter(p, current));
        }
    }

    /** Counts how long somebody has been crouching at a place. */
    private static boolean held(ServerPlayer p, int ticks, String hint) {
        if (!p.isCrouching()) {
            CROUCH.remove(p.getUUID());
            if (p.tickCount % 20 == 0) p.displayClientMessage(Component.literal(hint).withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        return CROUCH.merge(p.getUUID(), 1, Integer::sum) >= ticks;
    }

    private static int roomOf(Entity p) {
        return Math.max(0, Math.min(ROOMS.size() - 1, (int) Math.floor((p.getX() + SPACING / 2.0) / SPACING)));
    }

    private static void pillar(ServerLevel level, Vec3 c, ParticleOptions what) {
        for (int y = 0; y < 5; y++) spark(level, what, c.x, c.y + y * 0.7, c.z, 1, 0.12, 0.2, 0.12, 0.002);
    }

    /** Particles that are seen from the whole island, not only from close by. */
    private static void spark(ServerLevel level, ParticleOptions what, double x, double y, double z, int n, double sx, double sy, double sz, double speed) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(x, y, z) < 96 * 96) level.sendParticles(p, what, true, x, y, z, n, sx, sy, sz, speed);
    }

    private static void solved(MinecraftServer server) {
        Room r = ROOMS.get(current);
        ServerLevel level = r.level;
        WorldState state = WorldState.get(server);
        r.onSolved();
        saved += total * 20 / 16;
        if (current + 1 < ROOMS.size()) {
            ROOMS.get(current + 1).build();
            current++;
        }
        for (ServerPlayer p : level.players()) {
            PlayerRecord rec = state.player(p.getUUID());
            rec.concern = Math.max(0, rec.concern - 6);
            hand(p, new ItemStack(ModItems.SMOLDERING_EMBER.get(), 2));
            p.playNotifySound(ModSounds.EVENT_WON.get(), SoundSource.AMBIENT, 0.6F, 1.2F);
            p.sendSystemMessage(Component.literal("Ядро вспомнило. Разжигание станет короче, когда вы вернётесь. Дальше ведёт столб света.").withStyle(ChatFormatting.GOLD));
        }
        state.setDirty();
    }

    private static void hand(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    // ------------------------------------------------------------------ clicks

    /** @return true if the click belongs to the memory and nothing else may happen. */
    static boolean onUse(ServerPlayer p, BlockPos pos) {
        if (running && !MOVING.contains(p.getUUID())) ROOMS.get(current).use(pos);
        return true;
    }

    // ------------------------------------------------------------------ islands

    private static Room room(Kind k, ServerLevel level, BlockPos o, int hard) {
        return switch (k) {
            case LAMPS -> new Lamps(level, o, hard);
            case BRIDGE -> new Bridge(level, o, hard);
            case ORCHARD -> new Orchard(level, o, hard);
            case SLEEPER -> new Sleeper(level, o, hard);
            case CHOICE -> new Choice(level, o, hard);
        };
    }

    /** One island. {@code o} is where a visitor stands on arrival, looking east. */
    private abstract static class Room {
        final ServerLevel level;
        final BlockPos o;
        final int hard;
        final Set<BlockPos> placed = new HashSet<>();
        boolean built, done;

        Room(ServerLevel level, BlockPos o, int hard) {
            this.level = level;
            this.o = o;
            this.hard = hard;
        }

        abstract void make();

        abstract String status();

        abstract String task();

        /** Where the light that leads on appears. */
        abstract Vec3 gate();

        void second() {}

        void tick(int t) {}

        void use(BlockPos pos) {}

        void onSolved() {
            done = true;
        }

        /** Tests: finish the island the way a player would. */
        abstract boolean solve();

        void build() {
            if (built) return;
            built = true;
            make();
        }

        void explain(ServerPlayer p) {
            p.sendSystemMessage(Component.literal(task()).withStyle(ChatFormatting.YELLOW));
        }

        Vec3 home() {
            return new Vec3(o.getX() - 3.5, o.getY(), o.getZ() + 0.5);
        }

        void arrive(ServerPlayer p) {
            p.fallDistance = 0;
            p.teleportTo(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, -90, 0);
        }

        List<ServerPlayer> here() {
            List<ServerPlayer> out = new ArrayList<>();
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && !MOVING.contains(p.getUUID()) && ROOMS.get(roomOf(p)) == this) out.add(p);
            }
            return out;
        }

        void hint(String text) {
            for (ServerPlayer p : here()) p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.YELLOW), true);
        }

        void set(BlockPos p, BlockState s) {
            BlockPos q = p.immutable();
            level.setBlock(q, s, FLAGS);
            if (s.isAir()) placed.remove(q);
            else placed.add(q);
        }

        /** A piece of land hanging in the air: grass on top, stone tapering below. */
        void island(int cx, int cz, int dy, double r) {
            double phase = RANDOM.nextDouble() * 6;
            int m = (int) Math.ceil(r) + 1;
            for (int dx = -m; dx <= m; dx++) for (int dz = -m; dz <= m; dz++) {
                double a = Math.atan2(dz, dx), edge = r + Math.sin(a * 3 + phase) * r * 0.08 + Math.sin(a * 5 + phase * 2) * 0.4;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > edge) continue;
                int deep = 1 + (int) Math.round((1 - d / edge) * r * 0.75 + RANDOM.nextDouble() * 1.4);
                for (int y = 0; y < deep; y++) {
                    Block b = y == 0 ? Blocks.GRASS_BLOCK : y < 3 ? Blocks.DIRT : RANDOM.nextInt(5) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE;
                    BlockPos q = o.offset(cx + dx, dy - 1 - y, cz + dz);
                    if (y == 0 || !level.getBlockState(q).is(Blocks.GRASS_BLOCK)) set(q, b.defaultBlockState());
                }
            }
        }

        void meadow(int cx, int cz, int dy, double r, double thick) {
            int m = (int) r;
            for (int dx = -m; dx <= m; dx++) for (int dz = -m; dz <= m; dz++) {
                BlockPos q = o.offset(cx + dx, dy, cz + dz);
                if (dx * dx + dz * dz > r * r || RANDOM.nextDouble() > thick || !level.getBlockState(q).isAir() || !level.getBlockState(q.below()).is(Blocks.GRASS_BLOCK)) continue;
                Block b = switch (RANDOM.nextInt(9)) {
                    case 0 -> Blocks.OXEYE_DAISY;
                    case 1 -> Blocks.CORNFLOWER;
                    case 2 -> Blocks.DANDELION;
                    case 3, 4 -> Blocks.PINK_PETALS;
                    default -> Blocks.GRASS;
                };
                set(q, b.defaultBlockState());
            }
        }

        void tree(int cx, int cz, int dy) {
            int h = 5 + RANDOM.nextInt(2);
            BlockState leaves = Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int dx = -4; dx <= 4; dx++) for (int dy2 = -1; dy2 <= 3; dy2++) for (int dz = -4; dz <= 4; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz + dy2 * dy2 * 2.6);
                if (d > 3.9 || d > 3.1 && RANDOM.nextInt(3) == 0) continue;
                BlockPos q = o.offset(cx + dx, dy + h + dy2 - 1, cz + dz);
                if (level.getBlockState(q).isAir()) set(q, leaves);
            }
            for (int y = 0; y < h; y++) set(o.offset(cx, dy + y, cz), Blocks.CHERRY_LOG.defaultBlockState());
        }

        /** Clears the way at head height, so that nobody arrives inside a crown. */
        void clearing(BlockPos p) {
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 2, 1))) if (!level.getBlockState(q).isAir()) set(q, Blocks.AIR.defaultBlockState());
        }

        void remove(ServerLevel over, WorldState state) {
            for (BlockPos p : new ArrayList<>(placed)) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
            placed.clear();
            if (!built) return;
            for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(80, 140, 80))) {
                BlockPos c = state.corePos;
                over.addFreshEntity(new ItemEntity(over, c.getX() + 0.5, c.getY() + 1, c.getZ() + 3.5, e.getItem().copy()));
                e.discard();
            }
        }

        boolean standable(BlockPos p) {
            return !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
        }
    }

    // ------------------------------------------------------------------ 1: a house whose lamps remember a tune

    private static final class Lamps extends Room {
        private static final int[] TUNE = {0, 4, 7, 11, 14};
        final List<BlockPos> lamps = new ArrayList<>();
        final List<Integer> order = new ArrayList<>();
        int round, playing = -1, wait = 80, entered, idle, dark;
        int lit = -1;

        Lamps(ServerLevel level, BlockPos o, int hard) {
            super(level, o, hard);
        }

        int rounds() {
            return 3 + (hard >= 2 ? 1 : 0);
        }

        @Override
        void make() {
            island(6, 0, 0, 13);
            // A house without one wall: a table is still laid inside.
            for (int x = 11; x <= 16; x++) for (int z = -3; z <= 3; z++) {
                boolean wall = x == 16 || Math.abs(z) == 3, post = (x == 11 || x == 16) && Math.abs(z) == 3;
                set(o.offset(x, -1, z), Blocks.CHERRY_PLANKS.defaultBlockState());
                for (int y = 0; y < 4; y++) {
                    if (post) set(o.offset(x, y, z), Blocks.STRIPPED_CHERRY_LOG.defaultBlockState());
                    else if (wall && y < 3) set(o.offset(x, y, z), (y == 1 && (z == 0 || x == 13 || x == 14) ? Blocks.GLASS : Blocks.WHITE_TERRACOTTA).defaultBlockState());
                }
            }
            for (int k = 0; k <= 4; k++) for (int x = 10; x <= 17; x++) {
                set(o.offset(x, 3 + k, -4 + k), Blocks.CHERRY_PLANKS.defaultBlockState());
                set(o.offset(x, 3 + k, 4 - k), Blocks.CHERRY_PLANKS.defaultBlockState());
            }
            set(o.offset(14, 0, 0), Blocks.CHERRY_FENCE.defaultBlockState());
            set(o.offset(14, 1, 0), Blocks.WHITE_CARPET.defaultBlockState());
            set(o.offset(15, 0, -2), Blocks.BOOKSHELF.defaultBlockState());
            set(o.offset(15, 0, 2), Blocks.CRAFTING_TABLE.defaultBlockState());
            set(o.offset(13, 2, -2), Blocks.LANTERN.defaultBlockState());
            set(o.offset(13, 1, -2), Blocks.CHERRY_FENCE.defaultBlockState());
            set(o.offset(13, 0, -2), Blocks.CHERRY_FENCE.defaultBlockState());
            for (int i = 0; i < 5; i++) {
                double a = Math.toRadians(-64 + i * 32);
                BlockPos p = o.offset((int) Math.round(Math.cos(a) * 7), 0, (int) Math.round(Math.sin(a) * 7));
                set(p, Blocks.CHERRY_FENCE.defaultBlockState());
                set(p.above(), Blocks.REDSTONE_LAMP.defaultBlockState());
                lamps.add(p.above());
            }
            tree(-1, 8, 0);
            tree(4, -10, 0);
            meadow(6, 0, 0, 13, 0.3);
            clearing(o);
            next();
        }

        private void next() {
            order.clear();
            int n = 3 + round, before = -1;
            for (int i = 0; i < n; i++) {
                int k;
                do k = RANDOM.nextInt(lamps.size()); while (k == before);
                order.add(k);
                before = k;
            }
            entered = 0;
            replay(50);
        }

        private void replay(int pause) {
            playing = 0;
            wait = pause;
            entered = 0;
            idle = 0;
        }

        private void flash(int i, int ticks) {
            if (lit >= 0) light(lit, false);
            lit = i;
            dark = ticks;
            light(i, true);
            BlockPos p = lamps.get(i);
            level.playSound(null, p, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2.0F, (float) Math.pow(2, (TUNE[i] - 7) / 12.0));
            spark(level, ModParticles.LIGHT_MOTE.get(), p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.02);
        }

        private void light(int i, boolean on) {
            set(lamps.get(i), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, on));
        }

        @Override
        void tick(int t) {
            if (done) return;
            if (lit >= 0 && --dark <= 0) {
                light(lit, false);
                lit = -1;
            }
            if (here().isEmpty()) return;
            if (playing < 0) {
                if (++idle > 300) replay(10);
                return;
            }
            if (--wait > 0) return;
            if (playing < order.size()) {
                flash(order.get(playing++), 10);
                wait = 16;
            } else {
                playing = -1;
                hint("Повтори: коснись фонарей в том же порядке");
            }
        }

        @Override
        void use(BlockPos pos) {
            int i = lamps.indexOf(pos);
            if (i < 0) i = lamps.indexOf(pos.above());
            if (i < 0 || done || playing >= 0) return;
            idle = 0;
            if (order.get(entered) != i) {
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
                hint("Не так. Послушай ещё раз");
                replay(45);
                return;
            }
            flash(i, 8);
            if (++entered < order.size()) return;
            if (++round >= rounds()) solved(level.getServer());
            else {
                hint("Да. А дальше было так");
                next();
            }
        }

        @Override
        void onSolved() {
            super.onSolved();
            for (int i = 0; i < lamps.size(); i++) light(i, true);
        }

        @Override
        String status() {
            return "повтори мелодию фонарей: " + Math.min(round + 1, rounds()) + " из " + rounds();
        }

        @Override
        String task() {
            return "Здесь был дом, и каждый вечер фонари зажигали под одну и ту же мелодию. Запомни порядок и повтори его, касаясь фонарей.";
        }

        @Override
        Vec3 gate() {
            return new Vec3(o.getX() + 9.5, o.getY(), o.getZ() + 0.5);
        }

        @Override
        boolean solve() {
            for (int guard = 0; guard < 40 && !done; guard++) {
                playing = -1;
                use(lamps.get(order.get(entered)));
            }
            return done && lamps.size() == 5;
        }
    }

    // ------------------------------------------------------------------ 2: a bridge that is only remembered

    private static final class Bridge extends Room {
        final List<BlockPos> path = new ArrayList<>();
        int far, wave = -1;

        Bridge(ServerLevel level, BlockPos o, int hard) {
            super(level, o, hard);
        }

        @Override
        void make() {
            island(0, 0, 0, 7);
            tree(-2, -5, 0);
            meadow(0, 0, 0, 7, 0.35);
            int x = 7, z = 0, end = 30 + hard * 5;
            for (int i = 4; i <= 7; i++) path.add(o.offset(i, -1, 0));
            while (x < end) {
                int run = 3 + RANDOM.nextInt(3);
                for (int i = 0; i < run && x < end; i++) path.add(o.offset(++x, -1, z));
                if (x >= end) break;
                int turn = (2 + RANDOM.nextInt(3)) * (z > 5 ? -1 : z < -5 ? 1 : RANDOM.nextBoolean() ? 1 : -1);
                for (int i = 0; i < Math.abs(turn); i++) path.add(o.offset(x, -1, z += Integer.signum(turn)));
            }
            far = end + 7;
            island(far, z, 0, 8);
            tree(far + 3, z + 4, 0);
            tree(far + 2, z - 5, 0);
            meadow(far, z, 0, 8, 0.35);
            for (int i = 0; i < 4; i++) path.add(o.offset(++x, -1, z));
            for (BlockPos p : path) for (int dz = 0; dz <= 1; dz++) for (int dx = 0; dx <= 1; dx++) {
                BlockPos q = p.offset(dx, 0, dz);
                if (level.getBlockState(q).isAir()) set(q, Blocks.BARRIER.defaultBlockState());
            }
            target = path.get(path.size() - 1).above();
            clearing(o);
            clearing(target);
        }

        BlockPos target;

        @Override
        void tick(int t) {
            if (done) return;
            List<ServerPlayer> here = here();
            if (here.isEmpty()) return;
            // The whole way shows itself now and then, one step after another.
            int period = 260 + hard * 40;
            if (t % period == 0) {
                wave = 0;
                hint("Смотри и запоминай");
            }
            if (wave >= 0 && t % 2 == 0) {
                if (wave < path.size()) {
                    BlockPos p = path.get(wave++);
                    spark(level, ParticleTypes.END_ROD, p.getX() + 1, p.getY() + 1.1, p.getZ() + 1, 2, 0.3, 0, 0.3, 0.001);
                    if (wave % 4 == 0) level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.8F + wave / 80F);
                } else wave = -1;
            }
            for (ServerPlayer p : here) {
                // Close by it can be felt with the feet.
                if (t % 6 == 0) for (BlockPos q : path) {
                    if (p.distanceToSqr(q.getX() + 1, q.getY() + 1, q.getZ() + 1) < 1.9 * 1.9) {
                        spark(level, ModParticles.LIGHT_MOTE.get(), q.getX() + 1, q.getY() + 1.05, q.getZ() + 1, 1, 0.5, 0, 0.5, 0);
                    }
                }
                if (p.getX() > o.getX() + far - 6 && p.getY() > o.getY() - 1.5) {
                    solved(level.getServer());
                    return;
                }
            }
        }

        @Override
        void onSolved() {
            super.onSolved();
            for (BlockPos p : new ArrayList<>(placed)) if (level.getBlockState(p).is(Blocks.BARRIER)) set(p, Blocks.CHERRY_PLANKS.defaultBlockState());
        }

        @Override
        String status() {
            return "перейди по мосту, которого не видно";
        }

        @Override
        String task() {
            return "Здесь был мост. Он ещё держит, хотя его не видно. Время от времени он вспоминает себя: запомни дорогу и перейди. Упасть не страшно.";
        }

        @Override
        Vec3 gate() {
            return Vec3.atBottomCenterOf(target).add(2, 0, 0);
        }

        @Override
        boolean solve() {
            BlockPos before = null;
            for (BlockPos p : path) {
                if (!standable(p.above()) && before != null && p.getX() > o.getX() + 7 && p.getX() < o.getX() + far - 8) return false;
                if (before != null && before.distManhattan(p) != 1) return false;
                before = p;
            }
            solved(level.getServer());
            return done;
        }
    }

    // ------------------------------------------------------------------ 3: lights in a garden, some of them are lies

    private static final class Orchard extends Room {
        private static final class Light {
            Vec3 home, at;
            boolean lie;
            double turn;
        }

        final List<Light> lights = new ArrayList<>();
        final List<BlockPos> spots = new ArrayList<>();
        int found;

        Orchard(ServerLevel level, BlockPos o, int hard) {
            super(level, o, hard);
        }

        int need() {
            return 5 + hard;
        }

        @Override
        void make() {
            island(6, 0, 0, 12);
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(-100 + i * 40 + RANDOM.nextInt(9)), d = 17.5;
                int dy = RANDOM.nextInt(3) - 1, x = 6 + (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d);
                island(x, z, dy, 3.2);
                // A low arch of planks: nobody has to jump well to pick a light.
                for (double k = 10; k <= 15.5; k += 0.5) {
                    int px = 6 + (int) Math.round(Math.cos(a) * k), pz = (int) Math.round(Math.sin(a) * k);
                    int py = (int) Math.round(dy * Math.max(0, Math.min(1, (k - 11) / 3.5)));
                    BlockPos q = o.offset(px, py - 1, pz);
                    if (level.getBlockState(q).isAir() && level.getBlockState(q.below()).isAir()) set(q, Blocks.CHERRY_PLANKS.defaultBlockState());
                }
                spots.add(o.offset(x, dy, z));
                meadow(x, z, dy, 3, 0.4);
            }
            tree(2, 6, 0);
            tree(9, -6, 0);
            tree(11, 5, 0);
            for (int i = 0; i < 9; i++) {
                double a = i * 0.7, d = 3 + i % 4 * 1.8;
                spots.add(o.offset(6 + (int) Math.round(Math.cos(a) * d), 0, (int) Math.round(Math.sin(a) * d)));
            }
            meadow(6, 0, 0, 11, 0.35);
            clearing(o);
            clearing(BlockPos.containing(gate()));
            Collections.shuffle(spots, RANDOM);
            int n = need() + 3;
            for (int i = 0; i < n; i++) add(spots.get(i % spots.size()), i >= need());
        }

        private void add(BlockPos p, boolean lie) {
            Light l = new Light();
            l.home = Vec3.atBottomCenterOf(p).add(0, 1.3, 0);
            l.at = l.home;
            l.lie = lie;
            l.turn = RANDOM.nextDouble() * 6;
            lights.add(l);
        }

        @Override
        void tick(int t) {
            if (done || t % 2 != 0) return;
            List<ServerPlayer> here = here();
            if (here.isEmpty()) return;
            for (Light l : new ArrayList<>(lights)) {
                l.turn += 0.05 + hard * 0.012;
                l.at = l.home.add(Math.cos(l.turn) * 1.1, Math.sin(l.turn * 1.7) * 0.3, Math.sin(l.turn) * 1.1);
                boolean cold = l.lie && (int) (l.turn * 10) % 24 < 4;
                spark(level, cold ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, l.at.x, l.at.y, l.at.z, 1, 0.03, 0.03, 0.03, 0.001);
                spark(level, cold ? ModParticles.DARK_WISP.get() : ModParticles.LIGHT_MOTE.get(), l.at.x, l.at.y, l.at.z, 1, 0.08, 0.08, 0.08, 0.002);
                for (ServerPlayer p : here) {
                    if (p.position().add(0, 1, 0).distanceToSqr(l.at) < 1.3 * 1.3) {
                        touch(l, p);
                        break;
                    }
                }
                if (done) return;
            }
        }

        private void touch(Light l, ServerPlayer p) {
            lights.remove(l);
            BlockPos at = BlockPos.containing(l.at);
            if (l.lie) {
                level.playSound(null, at, ModSounds.WHISPER.get(), SoundSource.AMBIENT, 0.8F, 1.0F);
                spark(level, ModParticles.DARK_WISP.get(), l.at.x, l.at.y, l.at.z, 16, 0.2, 0.2, 0.2, 0.02);
                if (found > 0) {
                    found--;
                    add(spots.get(RANDOM.nextInt(spots.size())), false);
                }
                hint("Этот был чужой. Один огонёк улетел обратно");
                return;
            }
            found++;
            level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 1.5F, 0.8F + found * 0.1F);
            spark(level, ParticleTypes.END_ROD, l.at.x, l.at.y, l.at.z, 12, 0.1, 0.1, 0.1, 0.05);
            if (found >= need()) solved(level.getServer());
        }

        @Override
        String status() {
            return "собери огоньки: " + found + " из " + need();
        }

        @Override
        String task() {
            return "Летом в этом саду ловили светлячков. Собери огоньки, но приглядись к каждому: некоторые выдают себя холодной вспышкой.";
        }

        @Override
        Vec3 gate() {
            return new Vec3(o.getX() + 6.5, o.getY(), o.getZ() + 0.5);
        }

        @Override
        boolean solve() {
            int lies = 0;
            for (Light l : new ArrayList<>(lights)) {
                if (l.lie) lies++;
                else if (!done) touch(l, null);
            }
            return done && lies == 3;
        }
    }

    // ------------------------------------------------------------------ 4: a field where something sleeps

    private static final class Sleeper extends Room {
        private static final int LENGTH = 44;
        final Map<UUID, Vec3> stood = new HashMap<>();
        final Map<UUID, Integer> noise = new HashMap<>();
        /** Counts down inside a part: walking, warning, listening. */
        int part, left = 100;
        private com.snowikss.fadedworld.entity.SlumbererEntity giant;

        Sleeper(ServerLevel level, BlockPos o, int hard) {
            super(level, o, hard);
        }

        @Override
        void make() {
            for (int x = 0; x <= LENGTH + 6; x += 6) island(x, x == 0 || x >= LENGTH ? 0 : RANDOM.nextInt(3) - 1, 0, 7);
            for (int x = 5; x < LENGTH - 2; x++) for (int z = -5; z <= 5; z++) {
                BlockPos q = o.offset(x, 0, z);
                if (Math.abs(z) < 2 || !level.getBlockState(q).isAir() || !level.getBlockState(q.below()).is(Blocks.GRASS_BLOCK)) continue;
                if (RANDOM.nextInt(12) == 0) set(q, Blocks.HAY_BLOCK.defaultBlockState());
                else if (RANDOM.nextInt(3) != 0) {
                    set(q.below(), Blocks.FARMLAND.defaultBlockState());
                    set(q, ((net.minecraft.world.level.block.CropBlock) Blocks.WHEAT).getStateForAge(7));
                }
            }
            tree(-3, 4, 0);
            island(LENGTH + 12, 0, 0, 8.5);
            meadow(0, 0, 0, 6, 0.3);
            meadow(LENGTH + 4, 0, 0, 6, 0.3);
            clearing(o);
            clearing(BlockPos.containing(gate()));
        }

        @Override
        void tick(int t) {
            if (done) return;
            List<ServerPlayer> here = here();
            if (here.isEmpty()) return;
            wakeUp();
            if (--left <= 0) {
                part = (part + 1) % 3;
                left = part == 0 ? 90 + RANDOM.nextInt(70 - hard * 10) : part == 1 ? 26 - hard * 2 : 55 + RANDOM.nextInt(25);
                if (part == 1) level.playSound(null, o.offset(LENGTH / 2, 0, 0), SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 6.0F, 0.7F);
                if (part == 1) hint("Он шевельнулся. Замри!");
                if (part == 0) hint("Спит. Можно идти");
                noise.clear();
                stood.clear();
                giant.setMood(part);
            }
            if (part == 0 && t % 70 == 0) level.playSound(null, giant.blockPosition().west(6), SoundEvents.FOX_SLEEP, SoundSource.AMBIENT, 4.0F, 0.5F);
            for (ServerPlayer p : here) {
                if (p.getX() > o.getX() + LENGTH) {
                    solved(level.getServer());
                    return;
                }
                if (part != 2 || p.getX() < o.getX() + 4) continue;
                Vec3 now = p.position(), before = stood.put(p.getUUID(), now);
                if (before == null || Math.hypot(now.x - before.x, now.z - before.z) < 0.03 || noise.merge(p.getUUID(), 1, Integer::sum) < 6) continue;
                noise.remove(p.getUUID());
                stood.remove(p.getUUID());
                p.playNotifySound(ModSounds.PLAYER_HEARTBEAT.get(), SoundSource.AMBIENT, 1.0F, 0.8F);
                p.displayClientMessage(Component.literal("Он вздохнул, и ветер унёс тебя назад").withStyle(ChatFormatting.GRAY), true);
                double x = Math.max(o.getX() + 0.5, p.getX() - 12);
                for (int i = 0; i < 24; i++) level.sendParticles(ParticleTypes.CLOUD, o.getX() + LENGTH + 5.5 - RANDOM.nextInt(12), o.getY() + 1.6 + RANDOM.nextDouble(), o.getZ() + RANDOM.nextDouble() * 3 - 1, 0, -1, 0.02, 0, 0.7);
                step(p, () -> p.teleportTo(level, x, o.getY() + 0.2, o.getZ() + 0.5, -90, 0));
            }
        }

        /** The giant is made when somebody is there to see it: it is never saved, so an empty place forgets it. */
        private void wakeUp() {
            if (giant != null && !giant.isRemoved()) return;
            giant = com.snowikss.fadedworld.registry.ModEntities.SLUMBERER.get().create(level);
            if (giant == null) throw new IllegalStateException("no slumberer");
            giant.moveTo(o.getX() + LENGTH + 12.5, o.getY(), o.getZ() + 0.5, 90, 0);
            giant.yBodyRot = giant.yBodyRotO = giant.yHeadRot = giant.yHeadRotO = 90;
            giant.setMood(part);
            level.addFreshEntity(giant);
        }

        @Override
        void onSolved() {
            super.onSolved();
            if (giant != null) giant.setMood(0);
        }

        @Override
        void remove(ServerLevel over, WorldState state) {
            if (giant != null) giant.discard();
            giant = null;
            super.remove(over, state);
        }

        @Override
        String status() {
            return part == 0 ? "иди, пока он спит" : part == 1 ? "он шевелится" : "он слушает, замри";
        }

        @Override
        String task() {
            return "За полем спит кто-то очень большой. Перейди поле: иди, пока он спит, а когда услышишь колокол, замри и не двигайся.";
        }

        @Override
        Vec3 gate() {
            return new Vec3(o.getX() + LENGTH + 3.5, o.getY(), o.getZ() + 2.5);
        }

        @Override
        boolean solve() {
            for (int x = 0; x <= LENGTH + 2; x++) if (!standable(o.offset(x, 0, 0))) return false;
            solved(level.getServer());
            return done;
        }
    }

    // ------------------------------------------------------------------ the last island: what to do with the memory

    private static final class Choice extends Room {
        private static final int HOLD = 120;
        final Map<Gift, BlockPos> altars = new HashMap<>();
        Gift held;
        int hold;

        Choice(ServerLevel level, BlockPos o, int hard) {
            super(level, o, hard);
        }

        @Override
        void make() {
            island(6, 0, 0, 12);
            // The old sun, small and warm, over its bowl.
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (dx * dx + dz * dz <= 5) set(o.offset(7 + dx, -1, dz), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dy * dy + dz * dz <= 5) set(o.offset(7 + dx, 5 + dy, dz), ((dx + dy + dz) % 2 == 0 ? Blocks.SHROOMLIGHT : Blocks.OCHRE_FROGLIGHT).defaultBlockState());
            }
            altar(Gift.CORE, 14, 0, ModBlocks.LIGHT_BLOCK.get().defaultBlockState());
            altar(Gift.SELF, 6, 8, Blocks.CHERRY_WOOD.defaultBlockState());
            altar(Gift.DARK, 6, -8, ModBlocks.SHADED_STONE.get().defaultBlockState());
            tree(0, 7, 0);
            tree(0, -7, 0);
            tree(13, 6, 0);
            meadow(6, 0, 0, 12, 0.35);
            clearing(o);
            for (BlockPos p : altars.values()) clearing(p);
        }

        private void altar(Gift g, int x, int z, BlockState s) {
            BlockPos p = o.offset(x, 0, z);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(p.offset(dx, -1, dz), s);
            altars.put(g, p);
        }

        private static String says(Gift g) {
            return switch (g) {
                case CORE -> "Отдать память Ядру: оно разгорится быстрее и запомнит, как цвели сады";
                case SELF -> "Оставить память себе: Лучи и осколки Света каждому, кто здесь был";
                case DARK -> "Отпустить память во Тьму: она успокоится и отступит на время";
            };
        }

        @Override
        void tick(int t) {
            if (done) return;
            Gift wanted = null;
            boolean quarrel = false;
            int kneeling = 0;
            for (Map.Entry<Gift, BlockPos> e : altars.entrySet()) {
                Vec3 c = Vec3.atBottomCenterOf(e.getValue());
                if (t % 6 == 0) pillar(level, c, e.getKey() == Gift.CORE ? ParticleTypes.END_ROD : e.getKey() == Gift.SELF ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.SCULK_SOUL);
                for (ServerPlayer p : here()) {
                    if (p.distanceToSqr(c) > 1.9 * 1.9) continue;
                    if (!p.isCrouching()) {
                        if (t % 20 == 0) p.displayClientMessage(Component.literal(says(e.getKey()) + ". Присядь, если согласен").withStyle(ChatFormatting.YELLOW), true);
                        continue;
                    }
                    kneeling++;
                    if (wanted != null && wanted != e.getKey()) quarrel = true;
                    wanted = e.getKey();
                }
            }
            if (kneeling == 0 || quarrel || wanted != held) {
                if (quarrel && t % 20 == 0) hint("Вы выбрали разное. Договоритесь");
                hold = 0;
                held = quarrel ? null : wanted;
                return;
            }
            hold++;
            if (hold % 20 == 0) {
                hint(says(held) + ": " + (HOLD - hold) / 20);
                level.playSound(null, altars.get(held), ModSounds.CORE_HUM.get(), SoundSource.AMBIENT, 1.0F, 0.8F + hold / 200F);
            }
            if (hold >= HOLD) choose(held);
        }

        private void choose(Gift g) {
            done = true;
            gift = g;
            MinecraftServer server = level.getServer();
            WorldState state = WorldState.get(server);
            state.tales.putInt("gift_" + g.name().toLowerCase(java.util.Locale.ROOT), state.tales.getInt("gift_" + g.name().toLowerCase(java.util.Locale.ROOT)) + 1);
            state.setDirty();
            if (testing) return;
            List<ServerPlayer> all = new ArrayList<>();
            for (UUID id : GUESTS) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) all.add(p);
            }
            for (ServerPlayer p : level.players()) p.playNotifySound(ModSounds.CORE_IGNITE_DONE.get(), SoundSource.AMBIENT, 0.8F, 1.1F);
            switch (g) {
                case CORE -> {
                    saved += total * 20 / 5;
                    for (ServerPlayer p : all) Voices.sayTo(p, "core", "Я помню. Я снова помню, зачем горю.", 100);
                }
                case SELF -> {
                    for (ServerPlayer p : all) {
                        Rays.give(server, state.player(p.getUUID()), 2, "память о прежнем мире");
                        hand(p, new ItemStack(ModItems.LIGHT_SHARD.get(), 3));
                        Voices.sayTo(p, "narrator", "Они оставили это себе. Я бы, наверное, сделал так же.", 110);
                    }
                }
                case DARK -> {
                    state.darkSeconds = Math.max(0, state.darkSeconds - 3600);
                    for (ServerPlayer p : all) {
                        PlayerRecord r = state.player(p.getUUID());
                        r.concern = Math.max(0, r.concern - 25);
                        hand(p, new ItemStack(ModItems.DARK_SHARD.get(), 3));
                        Voices.sayTo(p, "darkness", "Вы отдали это мне? Мне давно ничего не отдавали.", 110);
                    }
                }
            }
            state.setDirty();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(Component.literal(switch (g) {
                case CORE -> "Память отдана Ядру.";
                case SELF -> "Память осталась у Хранителей.";
                case DARK -> "Память ушла во Тьму.";
            }).withStyle(ChatFormatting.GOLD));
            Scheduler.later(140, () -> {
                if (running) close(server, state);
            });
        }

        @Override
        String status() {
            return done ? "решено" : "выбери, кому отдать память";
        }

        @Override
        String task() {
            return "Это всё, что осталось от того утра. Подойди к каждому из трёх мест и реши, кому отдать память. Если вас несколько, решайте вместе.";
        }

        @Override
        Vec3 gate() {
            return home();
        }

        @Override
        boolean solve() {
            for (BlockPos p : altars.values()) if (!standable(p)) return false;
            choose(Gift.SELF);
            return altars.size() == 3;
        }
    }

    // ------------------------------------------------------------------ admin and tests

    /** Opens a memory now, whatever the Core is doing. */
    public static String adminOpen(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (!open(server, state, 1500)) return "Memory: could not open";
        admin = true;
        return "Memory opened at " + door.getX() + " " + door.getY() + " " + door.getZ();
    }

    public static String adminRoom(ServerPlayer p, int i) {
        if (!running) return "Memory: not open";
        int to = Math.min(i, ROOMS.size() - 1);
        for (int k = 0; k <= to; k++) ROOMS.get(k).build();
        current = to;
        enter(p, to);
        Room r = ROOMS.get(to);
        return "Memory island " + to + ": " + r.getClass().getSimpleName() + " at " + r.o.getX() + " " + r.o.getY() + " " + r.o.getZ();
    }

    /** Opens a memory whose first island is of this kind (for pictures). */
    public static String adminShow(ServerPlayer p, String kind) {
        if (!running) return "Memory: not open";
        for (Kind k : Kind.values()) {
            if (!k.name().equalsIgnoreCase(kind)) continue;
            Room old = ROOMS.get(0), r = room(k, old.level, old.o, old.hard);
            old.remove(p.serverLevel(), WorldState.get(p.server));
            ROOMS.set(0, r);
            return adminRoom(p, 0);
        }
        return "Memory: no such island";
    }

    public static void adminClose(MinecraftServer server) {
        close(server, WorldState.get(server));
        gift = null;
    }

    /** Admin/test: builds each island, checks that it can be walked and finishes it. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        ServerLevel level = level(server);
        if (level == null) return "Memory: no dimension";
        if (running) return "Memory: busy";
        StringBuilder out = new StringBuilder("Memory:");
        testing = true;
        int left = 0;
        try {
            int slot = state.tales.getInt("slot");
            state.tales.putInt("slot", slot + 1);
            for (int hard = 0; hard <= 3; hard += 3) for (Kind k : Kind.values()) {
                ROOMS.clear();
                Room r = room(k, level, new BlockPos(0, HEIGHT, slot * SPACING), hard);
                ROOMS.add(r);
                current = 0;
                r.build();
                boolean start = r.standable(r.o) && r.standable(BlockPos.containing(r.home())), gate = r.standable(BlockPos.containing(r.gate()));
                boolean ok = r.solve();
                Set<BlockPos> all = new HashSet<>(r.placed);
                r.remove(server.overworld(), state);
                for (BlockPos p : all) if (!level.getBlockState(p).isAir()) left++;
                out.append(' ').append(k.name().toLowerCase(java.util.Locale.ROOT)).append(!start ? " no start" : !gate ? " no gate" : ok ? " ok" : " broken");
            }
            // The gift counted by the test is not the players' choice.
            state.tales.putInt("gift_self", Math.max(0, state.tales.getInt("gift_self") - 2));
        } finally {
            clear();
        }
        BlockPos d = doorSpot(server.overworld(), state);
        return out.append(", left ").append(left).append(", door ").append(free(server.overworld(), d)).toString();
    }

    private Memory() {}
}
