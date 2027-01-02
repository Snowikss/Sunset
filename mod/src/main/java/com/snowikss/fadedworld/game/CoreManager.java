package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.WhispererEntity;
import com.snowikss.fadedworld.network.FadePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.StatePacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** The heart of the prototype: phases, the opening scene, tasks, contributions, seals and ignitions. */
public final class CoreManager {
    private static final Random RANDOM = new Random();
    private static ServerBossEvent bossBar;
    private static int waveTimer;
    private static long tickCounter;

    /** Cached for blocks and entities that need the center without the server object. */
    public static volatile BlockPos center;
    public static volatile double lightRadius;

    // ------------------------------------------------------------------ lifecycle

    public static void onServerStarted(MinecraftServer server) {
        Scheduler.clear();
        WorldState state = WorldState.get(server);
        ServerLevel level = server.overworld();
        if (state.corePos == null) {
            // A new world starts on the nine blocks around the Core; the circle opens when the players wake it.
            state.prelude = Config.PRELUDE.get();
            placeCoreAtSpawn(level, state);
        }
        List<Integer> radii = radii();
        if (state.prelude && (state.phase == Phase.DORMANT || state.phase == Phase.COUNTDOWN)) {
            state.radius = state.targetRadius = PRELUDE_RADIUS;
        } else if (state.radius <= 0) {
            state.radius = radii.get(0);
            state.targetRadius = radii.get(0);
        }
        if (state.phase == Phase.DORMANT || state.phase == Phase.COUNTDOWN) {
            freezeWorld(server);
            state.phase = Phase.DORMANT;
            state.phaseTicks = 0;
        }
        if (state.phase == Phase.SCENE || state.phase == Phase.QUESTIONS) {
            // The server stopped mid-scene: continue from the evening so nobody is stuck in a black screen.
            beginEvening(server, state);
        }
        bossBar = new ServerBossEvent(Component.literal("Ядро"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        bossBar.setVisible(false);
        updateCache(state);
        state.setDirty();
    }

    public static void onServerStopped() {
        bossBar = null;
        center = null;
        Scheduler.clear();
    }

    static void updateCache(WorldState state) {
        center = state.corePos;
        lightRadius = state.radius;
    }

    private static void placeCoreAtSpawn(ServerLevel level, WorldState state) {
        BlockPos spawn = level.getSharedSpawnPos();
        BlockPos core = findOpenGround(level, spawn);
        prepareSite(level, core);
        level.setBlock(core, ModBlocks.CORE.get().defaultBlockState(), 3);
        state.corePos = core;
        level.setDefaultSpawnPos(core.offset(0, 0, state.prelude ? 1 : 3), 0);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(state.prelude ? 0 : 2, level.getServer());
        FadedWorld.LOGGER.info("Placed the Core at {}", core);
    }

    /** Real ground under a column: skips leaves, logs, plants and snow; null over water or lava. */
    public static BlockPos groundAt(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int min = level.getMinBuildHeight();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, y, z);
        while (m.getY() > min) {
            var bs = level.getBlockState(m);
            if (!bs.getFluidState().isEmpty()) return null;
            boolean soft = bs.isAir() || bs.is(net.minecraft.tags.BlockTags.LEAVES) || bs.is(net.minecraft.tags.BlockTags.LOGS)
                    || bs.canBeReplaced() || !bs.isCollisionShapeFullBlock(level, m);
            if (!soft) return m.above().immutable();
            m.move(0, -1, 0);
        }
        return null;
    }

    /** Is there a tree, water or a wall in the 5x5 space above this spot (9 blocks high, the Core grows up)? */
    private static int clutter(ServerLevel level, BlockPos at) {
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 0; dy <= 8; dy++) {
                    var bs = level.getBlockState(at.offset(dx, dy, dz));
                    if (bs.is(net.minecraft.tags.BlockTags.LOGS) || !bs.getFluidState().isEmpty()) n += 4;
                    else if (!bs.isAir() && !bs.canBeReplaced()) n++;
                }
            }
        }
        return n;
    }

    /** A lava lake beside the Core would burn the trees around it, and the house after them. */
    private static boolean lavaNear(ServerLevel level, BlockPos at) {
        for (int dx = -9; dx <= 9; dx += 3) {
            for (int dz = -9; dz <= 9; dz += 3) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (level.getFluidState(new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z)).is(net.minecraft.tags.FluidTags.LAVA)) return true;
            }
        }
        return false;
    }

    /** Looks around a point for dry ground with open sky: never on a tree crown or in the water. */
    public static BlockPos findOpenGround(ServerLevel level, BlockPos near) {
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int r = 0; r <= 32 && bestScore > 0; r += 2) {
            for (int dx = -r; dx <= r; dx += 2) {
                for (int dz = -r; dz <= r; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos g = groundAt(level, near.getX() + dx, near.getZ() + dz);
                    if (g == null) continue;
                    int score = clutter(level, g) * 4 + r + (lavaNear(level, g) ? 60 : 0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = g;
                    }
                }
            }
            if (best != null && bestScore <= r + 8) break;
        }
        if (best != null) return best;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near.getX(), near.getZ());
        return new BlockPos(near.getX(), y, near.getZ());
    }

    /** A small stone floor under the Core and free space above it. */
    private static void prepareSite(ServerLevel level, BlockPos core) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(core.offset(dx, -1, dz), (Math.abs(dx) == 2 || Math.abs(dz) == 2)
                        ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                        : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
                for (int dy = 0; dy <= 8; dy++) {
                    level.setBlock(core.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    // ------------------------------------------------------------------ prelude (3x3 before the first touch)

    /** Light radius before the first touch: the Core and the eight blocks around it. */
    public static final double PRELUDE_RADIUS = 1.6;
    /** How fast the Wall steps back when the circle opens in the opening scene, blocks per tick (~10 s to 18). */
    private static final double REVEAL_SPEED = 0.08;
    private static boolean revealing;

    /** The eight places around the Core where players stand before the first touch. */
    public static BlockPos preludeSpot(WorldState state, int i) {
        int[][] cells = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        int[] c = cells[Math.floorMod(i, cells.length)];
        return state.corePos.offset(c[0], 0, c[1]);
    }

    /** Puts a player onto a free place around the Core, facing it (no damage, no message). */
    public static void toPreludeSpot(ServerPlayer p, WorldState state) {
        ServerLevel level = p.server.overworld();
        BlockPos best = preludeSpot(state, 0);
        for (int i = 0; i < 8; i++) {
            BlockPos at = preludeSpot(state, i);
            boolean taken = false;
            for (ServerPlayer o : level.players()) {
                if (o != p && o.blockPosition().getX() == at.getX() && o.blockPosition().getZ() == at.getZ()) taken = true;
            }
            if (!taken) {
                best = at;
                break;
            }
        }
        // keep the place standable: something solid below, air for the body
        if (level.getBlockState(best.below()).isAir()) level.setBlock(best.below(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
        level.setBlock(best, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(best.above(), Blocks.AIR.defaultBlockState(), 3);
        double dx = state.corePos.getX() - best.getX(), dz = state.corePos.getZ() - best.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        p.teleportTo(level, best.getX() + 0.5, best.getY(), best.getZ() + 0.5, yaw, 36F); // the Core is right under the crosshair
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }

    /** Before the first touch nobody breaks or builds: the nine blocks must stay as they are. */
    public static boolean preludeLocks(ServerPlayer p) {
        if (p.isCreative()) return false;
        WorldState state = WorldState.get(p.server);
        return state.prelude && state.corePos != null;
    }

    /** Camera scenes, set by the scene system: who sees it, which scene, around what, how long (ticks). */
    @FunctionalInterface
    public interface Film {
        void play(List<ServerPlayer> to, String scene, BlockPos at, int ticks);
    }

    public static Film film = (to, scene, at, ticks) -> { };

    /** How long the prologue flight lasts (ticks): its lines run inside it. */
    public static final int PROLOGUE_TICKS = 560;

    /** First entry into a new world before the touch: the narrator speaks over the flight to the Core, then the player stands by it. */
    private static void prologue(ServerPlayer p, WorldState state) {
        PlayerRecord r = state.player(p.getUUID());
        toPreludeSpot(p, state);
        if (r.heardPrologue) return;
        r.heardPrologue = true;
        state.setDirty();
        film.play(List.of(p), "prologue", state.corePos, PROLOGUE_TICKS);
        UUID id = p.getUUID();
        int delay = 20;
        for (Lines.Line l : Lines.INSTANCE.sequence("scene.prologue")) {
            Scheduler.later(delay, () -> {
                ServerPlayer pp = p.server.getPlayerList().getPlayer(id);
                if (pp == null) return;
                if (l.event() != null && l.event().startsWith("prologue_")) prologueEvent(pp, state, l.event());
                Voices.say(pp.server, l, List.of(pp), Map.of("name", pp.getGameProfile().getName()));
            });
            delay += l.ticks();
        }
    }

    /** Prologue events touch only the one player who watches it. */
    private static void prologueEvent(ServerPlayer p, WorldState state, String event) {
        switch (event) {
            case "prologue_wind" -> p.playNotifySound(ModSounds.AMBIENT_WIND.get(), SoundSource.AMBIENT, 0.6F, 0.9F);
            case "prologue_heartbeat" -> p.playNotifySound(ModSounds.PLAYER_HEARTBEAT.get(), SoundSource.AMBIENT, 0.8F, 0.85F);
            case "prologue_flicker" -> {
                p.playNotifySound(ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
                p.serverLevel().sendParticles(p, ParticleTypes.SMALL_FLAME, true, state.corePos.getX() + 0.5, state.corePos.getY() + 0.7,
                        state.corePos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.01);
            }
            default -> { }
        }
    }

    /**
     * Once per player, when the Core has spoken (or on the first entry after that): it shares what it kept,
     * a little food of this world, wood and saplings, so the first steps in the small circle are not a struggle.
     */
    public static void starterGift(ServerPlayer p, WorldState state) {
        if (p.hasDisconnected() || state.corePos == null) return;
        PlayerRecord r = state.player(p.getUUID());
        if (r.gotStarter) return;
        r.gotStarter = true;
        state.setDirty();
        ItemStack[] gift = {
                new ItemStack(ModItems.ASH_LOAF.get(), 6),
                new ItemStack(ModItems.SMOKED_MEAT.get(), 4),
                new ItemStack(Items.OAK_LOG, 16),
                new ItemStack(Items.OAK_SAPLING, 3),
                new ItemStack(Items.STICK, 12),
                new ItemStack(Items.STONE_PICKAXE),
                new ItemStack(Items.TORCH, 8)
        };
        for (ItemStack s : gift) {
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), ModSounds.CORE_HUM.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
        level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.5, 0.3, 0.01);
        p.sendSystemMessage(Component.literal("Ядро делится тем, что сберегло: немного хлеба, мяса, дерева и запасную кирку. Остальное придётся добыть самим.")
                .withStyle(ChatFormatting.GOLD));
    }

    /** The circle opens: the Wall steps back to the first radius (once per world). */
    public static void reveal(MinecraftServer server, WorldState state) {
        if (!state.prelude) return;
        state.prelude = false;
        List<Integer> radii = radii();
        state.targetRadius = Math.max(state.targetRadius, radii.get(0));
        revealing = true;
        ServerLevel level = server.overworld();
        level.setDefaultSpawnPos(state.corePos.offset(0, 0, 3), 0);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(2, server);
        state.setDirty();
        FadedWorld.LOGGER.info("Prelude over: the circle opens to {}", state.targetRadius);
    }

    public static final int MOVE_RANGE = 48;

    /** Why the Core can't move to the player's feet right now, or null if it can. */
    public static String moveProblem(ServerPlayer p, WorldState state) {
        if (state.corePos == null) return "Ядра нет.";
        if (state.coreMoved) return "Ядро уже переносили. Второй раз оно не сдвинется.";
        if (state.prelude) return "Сначала разбуди Ядро.";
        if (p.level() != p.server.overworld()) return "Ядро может стоять только в обычном мире.";
        if (state.phase == Phase.SCENE || state.phase == Phase.COUNTDOWN || state.phase == Phase.IGNITING) return "Не сейчас: Ядро занято.";
        if (NightEvents.active != NightEvents.Kind.NONE) return "Не сейчас: идёт ночное событие.";
        BlockPos at = p.blockPosition();
        double d = Math.sqrt(at.distSqr(state.corePos));
        if (d > MOVE_RANGE) return "Слишком далеко: не дальше " + MOVE_RANGE + " блоков от Ядра (сейчас " + (int) d + ").";
        if (d < 3) return "Это почти то же место.";
        if (!p.onGround() || p.isInWater()) return "Встань на твёрдую землю.";
        if (level(p).getBlockState(at.below()).is(net.minecraft.tags.BlockTags.LEAVES) || level(p).getBlockState(at.below()).is(net.minecraft.tags.BlockTags.LOGS)) {
            return "Под ногами дерево. Встань на землю.";
        }
        return null;
    }

    private static ServerLevel level(ServerPlayer p) {
        return p.serverLevel();
    }

    /** Moves the Core (once per world) to the player's feet; the light circle, Wall and safe zone follow it. */
    public static boolean moveCore(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        String why = moveProblem(p, state);
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.GRAY));
            return false;
        }
        ServerLevel level = p.server.overworld();
        BlockPos old = state.corePos;
        BlockPos to = p.blockPosition();
        var look = level.getBlockState(old);
        if (state.anchor == null) state.anchor = old;
        level.setBlock(old, Blocks.AIR.defaultBlockState(), 3);
        prepareSite(level, to);
        level.setBlock(to, look.getBlock() instanceof CoreBlock ? look : ModBlocks.CORE.get().defaultBlockState(), 3);
        state.corePos = to;
        state.coreMoved = true;
        state.setDirty();
        updateCache(state);
        level.setDefaultSpawnPos(to.offset(0, 0, 3), 0);
        // Darkness that ended up inside the new safe zone burns away.
        LightItems.cleanseArea(level, to, (int) Math.ceil(safeRadius(state, state.radius)), 20000, false);
        p.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 3.5);
        level.playSound(null, to, ModSounds.CORE_IGNITE.get(), SoundSource.BLOCKS, 1.5F, 1.2F);
        level.sendParticles(ParticleTypes.FLAME, to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.03);
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            o.sendSystemMessage(Component.literal(p.getGameProfile().getName() + " переносит Ядро. Свет следует за ним.").withStyle(ChatFormatting.GOLD));
        }
        FadedWorld.LOGGER.info("Core moved from {} to {}", old, to);
        return true;
    }

    private static void freezeWorld(MinecraftServer server) {
        GameRules rules = server.getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        rules.getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
        rules.getRule(GameRules.RULE_DOINSOMNIA).set(false, server);
        server.overworld().setDayTime(11200);
        server.overworld().setWeatherParameters(24000 * 5, 0, false, false);
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer server) {
        tickCounter++;
        Scheduler.tick();
        Voices.tick(server);
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return;
        ServerLevel level = server.overworld();
        state.phaseTicks++;
        if (state.prelude && state.phase.ordinal() > Phase.SCENE.ordinal()) reveal(server, state); // skipped ahead by a command

        if (state.radius < state.targetRadius) {
            double speed = revealing ? REVEAL_SPEED : Config.BORDER_GROWTH_PER_TICK.get();
            state.radius = Math.min(state.targetRadius, state.radius + speed);
            if (state.radius >= state.targetRadius) revealing = false;
            state.setDirty();
        } else if (state.radius > state.targetRadius) {
            state.radius = state.targetRadius;
        }
        updateCache(state);

        switch (state.phase) {
            case DORMANT -> tickDormant(server, state);
            case COUNTDOWN -> tickCountdown(server, state);
            case SCENE -> tickScene(server, state);
            case QUESTIONS -> {
                if (state.phaseTicks >= Config.QUESTION_WINDOW_SECONDS.get() * 20) beginEvening(server, state);
            }
            case FIRST_EVENING -> {
                long t = level.getDayTime() % 24000;
                if (t >= 13000 && t < 23000) beginFirstNight(server, state);
            }
            case FIRST_NIGHT -> tickFirstNight(server, state, level);
            case IGNITING -> tickIgniting(server, state, level);
            default -> { }
        }

        if (tickCounter % 4 == 0) Border.enforce(server, state);
        else Border.guard(server, state);
        if (tickCounter % 20 == 0) everySecond(server, state, level);
        if (tickCounter % 600 == 0) replaceImpossibleTasks(server, state);
    }

    private static void everySecond(MinecraftServer server, WorldState state, ServerLevel level) {
        long now = System.currentTimeMillis();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRecord r = state.player(p.getUUID());
            r.lastSeenMillis = now;
            r.name = p.getGameProfile().getName();
        }
        state.setDirty();
        Net.toAll(new StatePacket(true, state.corePos, (float) state.radius, (float) safeRadius(state, state.radius), state.phase == Phase.IGNITING, state.stage, label(server, state)));
        Ambience.everySecond(server, state);
        // Nobody online: the world holds its breath (no day/night, no events). Ignition and Darkness growth go on.
        if (state.phase.ordinal() >= Phase.FIRST_EVENING.ordinal()) {
            boolean anyone = !server.getPlayerList().getPlayers().isEmpty();
            var rule = server.getGameRules().getRule(GameRules.RULE_DAYLIGHT);
            if (rule.get() != anyone) rule.set(anyone, server);
        }
        updateBossBar(server, state);
        coreParticles(level, state);
        ShardArts.everySecond(server);
        if (state.phase.ordinal() >= Phase.FIRST_EVENING.ordinal()) LightItems.everySecond(server, state);
        Relics.everySecond(server, state);
        Rays.everySecond(server, state);
        if (state.phase.ordinal() >= Phase.GATHERING.ordinal()) Distortion.everySecond(server, state);
        if (state.phase.ordinal() >= Phase.GATHERING.ordinal()) {
            CoreKeys.everySecond(server, state, level);
            Companions.everySecond(server, state);
            if (Config.DARKNESS_LEARNS.get()) DarknessMind.everySecond(server, state);
            if (Config.AMBUSHES.get()) Ambushes.everySecond(server, state);
            FearDirector.everySecond(server, state);
            Depths.everySecond(server, state);
            Shades.everySecond(server, state);
            Horde.everySecond(server, state);
            DarknessGrowth.everySecond(server, state);
            NightEvents.everySecond(server, state);
            Happenings.everySecond(server, state);
            Tale.everySecond(server, state);
            Memory.everySecond(server, state);
            Finale.everySecond(server, state);
            Citadels.everySecond(server, state);
            FalseLights.everySecond(server, state);
            Machines.everySecond(server, state);
            FightBar.everySecond(server);
            CoreRecipes.everySecond(server, state);
            Settlers.everySecond(server, state);
            Quiet.everySecond(server, state);
            Scars.everySecond(server, state);
            Passage.everySecond(server, state);
            LightFolk.everySecond(server, state);
            KindGuests.everySecond(server, state);
            Fauna.everySecond(server, state);
            Outside.everySecond(server, state);
            Umbra.everySecond(server, state);
            Quests.everySecond(server, state);
            Beasts.everySecond(server, state);
        }
    }

    // ------------------------------------------------------------------ dormant & countdown

    private static void tickDormant(MinecraftServer server, WorldState state) {
        if (state.phaseTicks % 20 != 0) return;
        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        if (online.size() < minToStart(server)) return;
        for (ServerPlayer p : online) {
            if (!state.player(p.getUUID()).ready) return;
        }
        beginCountdown(server, state);
    }

    /** A single-player world starts with one Keeper; a dedicated server waits for the configured number. */
    public static int minToStart(MinecraftServer server) {
        return server.isDedicatedServer() ? Config.MIN_PLAYERS_TO_START.get() : 1;
    }

    public static void beginCountdown(MinecraftServer server, WorldState state) {
        state.phase = Phase.COUNTDOWN;
        FadedWorld.LOGGER.info("The Core wakes, players here: {}", server.getPlayerList().getPlayerCount());
        state.phaseTicks = 0;
        state.setDirty();
        playAll(server, ModSounds.CORE_HUM.get(), 1.0F, 0.6F);
    }

    private static void tickCountdown(MinecraftServer server, WorldState state) {
        int total = Config.START_COUNTDOWN_SECONDS.get() * 20;
        if (state.phaseTicks % 20 == 0 && state.phaseTicks < total) {
            int left = (total - state.phaseTicks) / 20;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.displayClientMessage(Component.literal("Ядро просыпается... " + left).withStyle(ChatFormatting.GOLD), true);
            }
        }
        if (state.phaseTicks >= total) beginScene(server, state);
    }

    // ------------------------------------------------------------------ opening scene

    public static void beginScene(MinecraftServer server, WorldState state) {
        state.phase = Phase.SCENE;
        state.phaseTicks = 0;
        state.sceneStep = 0;
        state.sceneTimer = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            state.player(p.getUUID()).heardIntro = true;
        }
        Ambience.everySecond(server, state);
        state.setDirty();
    }

    private static void tickScene(MinecraftServer server, WorldState state) {
        if (Callings.waiting(server)) return;
        if (state.sceneTimer > 0) {
            state.sceneTimer--;
            return;
        }
        List<Lines.Line> steps = Lines.INSTANCE.sequence("scene.opening");
        if (state.sceneStep >= steps.size()) {
            beginQuestions(server, state);
            return;
        }
        Lines.Line step = steps.get(state.sceneStep++);
        state.sceneTimer = step.ticks();
        runEvent(server, state, step.event());
        List<ServerPlayer> to = targets(server, step.to());
        Voices.say(server, step, to, Map.of());
        state.setDirty();
    }

    private static List<ServerPlayer> targets(MinecraftServer server, String to) {
        List<ServerPlayer> all = new ArrayList<>(server.getPlayerList().getPlayers());
        if ("one".equals(to) && !all.isEmpty()) {
            return List.of(all.get(RANDOM.nextInt(all.size())));
        }
        return all;
    }

    /** Scene events: fade_black:ticks, fade_in:ticks, core_wake, core_flicker, wind, freeze, unfreeze. */
    static void runEvent(MinecraftServer server, WorldState state, String event) {
        if (event == null || event.isEmpty()) return;
        String[] parts = event.split(":");
        String name = parts[0];
        int arg = 40;
        if (parts.length > 1 && parts[1].matches("\\d+")) arg = Integer.parseInt(parts[1]);
        ServerLevel level = server.overworld();
        switch (name) {
            case "fade_black" -> Net.toAll(new FadePacket(1.0F, arg));
            case "fade_in" -> Net.toAll(new FadePacket(0.0F, arg));
            case "freeze" -> {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, arg, 4, false, false));
                }
            }
            case "core_wake" -> {
                setGlow(level, state, 1);
                level.playSound(null, state.corePos, ModSounds.CORE_IGNITE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, state.corePos, 16, 0);
                level.sendParticles(ParticleTypes.FLAME, state.corePos.getX() + 0.5, state.corePos.getY() + 0.7, state.corePos.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.02);
            }
            case "core_flicker" -> {
                level.playSound(null, state.corePos, ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
                level.sendParticles(ParticleTypes.SMALL_FLAME, state.corePos.getX() + 0.5, state.corePos.getY() + 0.7, state.corePos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.01);
            }
            case "reveal" -> reveal(server, state);
            // cinema:<scene>:<ticks> — a camera scene for everyone online
            case "cinema" -> film.play(new ArrayList<>(server.getPlayerList().getPlayers()), parts.length > 1 ? parts[1] : "opening",
                    state.corePos, parts.length > 2 ? Integer.parseInt(parts[2]) : 300);
            case "choose_class" -> Callings.askAll(server);
            case "wind" -> playAll(server, ModSounds.AMBIENT_WIND.get(), 0.6F, 0.9F);
            case "heartbeat" -> playAll(server, ModSounds.PLAYER_HEARTBEAT.get(), 0.8F, 0.85F);
            default -> FadedWorld.LOGGER.warn("Unknown scene event {}", event);
        }
    }

    private static void beginQuestions(MinecraftServer server, WorldState state) {
        reveal(server, state); // if the scene was cut short, the circle still opens
        state.phase = Phase.QUESTIONS;
        state.phaseTicks = 0;
        state.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Scheduler.later(60, () -> starterGift(p, state));
            sendQuestions(p);
        }
    }

    public static void sendQuestions(ServerPlayer p) {
        MutableComponent msg = Component.literal("Спросить Ядро: ").withStyle(ChatFormatting.GOLD);
        String[][] qs = {{"who", "Кто ты?"}, {"dark", "Что такое Тьма?"}, {"why", "Почему мы?"}, {"what", "Что нам делать?"}};
        for (String[] q : qs) {
            msg.append(Component.literal("[" + q[1] + "] ").withStyle(Style.EMPTY
                    .withColor(ChatFormatting.YELLOW)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core ask " + q[0]))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Стоя рядом с Ядром")))));
        }
        if (Trades.available(WorldState.get(p.server))) msg.append(Trades.link());
        p.sendSystemMessage(msg);
    }

    public static void ask(ServerPlayer p, String question) {
        WorldState state = WorldState.get(p.server);
        if (state.phase.ordinal() < Phase.QUESTIONS.ordinal()) {
            p.displayClientMessage(Component.literal("Ядро ещё спит.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!nearCore(p, state, 8)) {
            p.displayClientMessage(Component.literal("Подойди к Ядру, чтобы спросить.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        List<Lines.Line> answer = Lines.INSTANCE.sequence("answer." + question);
        if (answer.isEmpty()) return;
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (nearCore(o, state, 16)) near.add(o);
        }
        int delay = 0;
        for (Lines.Line l : answer) {
            Scheduler.later(delay + 1, () -> Voices.say(p.server, l, near, Map.of("name", p.getGameProfile().getName())));
            delay += l.ticks();
        }
    }

    // ------------------------------------------------------------------ first evening & night

    private static void beginEvening(MinecraftServer server, WorldState state) {
        reveal(server, state); // if the scene was cut short, the circle still opens
        state.phase = Phase.FIRST_EVENING;
        state.phaseTicks = 0;
        GameRules rules = server.getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(true, server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(true, server);
        Net.toAll(new FadePacket(0.0F, 20));
        setGlow(server.overworld(), state, Math.max(1, glowFor(state)));
        sayAll(server, "evening", Map.of());
        state.setDirty();
    }

    private static void beginFirstNight(MinecraftServer server, WorldState state) {
        state.phase = Phase.FIRST_NIGHT;
        state.phaseTicks = 0;
        state.firstNightScareDone = false;
        state.firstNightWhisperDone = false;
        state.setDirty();
    }

    private static void tickFirstNight(MinecraftServer server, WorldState state, ServerLevel level) {
        long t = level.getDayTime() % 24000;
        if (!state.firstNightScareDone && state.phaseTicks > 800) {
            state.firstNightScareDone = true;
            List<ServerPlayer> ps = level.players();
            if (!ps.isEmpty()) {
                ServerPlayer target = ps.get(RANDOM.nextInt(ps.size()));
                WhispererEntity w = FearDirector.spawnNear(level, state, target, ModEntities.WHISPERER.get(), 3, 0.4);
                if (w != null) w.setRetreating(true);
                level.playSound(null, target.blockPosition(), ModSounds.WHISPER.get(), SoundSource.HOSTILE, 0.6F, 0.7F);
            }
        }
        if (!state.firstNightWhisperDone && t >= 18000) {
            state.firstNightWhisperDone = true;
            List<ServerPlayer> ps = level.players();
            if (!ps.isEmpty()) {
                ServerPlayer target = ps.get(RANDOM.nextInt(ps.size()));
                Voices.say(server, Lines.INSTANCE.pick("night.first.whisper"), List.of(target), Map.of("name", target.getGameProfile().getName()));
            }
        }
        if (state.phaseTicks > 400 && (t >= 23300 || t < 12000)) {
            beginMorning(server, state);
        }
    }

    public static void beginMorning(MinecraftServer server, WorldState state) {
        state.phase = Phase.GATHERING;
        state.phaseTicks = 0;
        state.setDirty();
        Net.toAll(new FadePacket(0.0F, 20));     // the scene may have been skipped while the screen was dark
        sayAll(server, "morning", Map.of());
        Scheduler.later(140, () -> assignAllTasks(server, state));
    }

    // ------------------------------------------------------------------ tasks

    public static List<PlayerRecord> activePlayers(MinecraftServer server, WorldState state) {
        long now = System.currentTimeMillis();
        long window = Config.ACTIVE_DAYS.get() * 24L * 3600L * 1000L;
        boolean here = state.alone && !server.getPlayerList().getPlayers().isEmpty();
        List<PlayerRecord> out = new ArrayList<>();
        for (PlayerRecord r : state.players.values()) {
            boolean online = server.getPlayerList().getPlayer(r.id) != null;
            if (online || !here && now - r.lastSeenMillis <= window) out.add(r);
        }
        return out;
    }

    public static double stageCost(MinecraftServer server, WorldState state) {
        int a = Math.max(1, activePlayers(server, state).size());
        double mult = a <= 1 ? 0.6 : Math.max(0.6, 1.0 + 0.4 * (a - 2));
        return Config.BASE_COST.get() * Math.pow(Config.COST_GROWTH.get(), state.stage) * mult * (Path.deedStage(state) ? Config.DEED_COST.get() : 1.0);
    }

    public static double personalCap(MinecraftServer server, WorldState state) {
        int a = Math.max(1, activePlayers(server, state).size());
        double frac = a <= 1 ? 1.0 : Math.max(0.4, 1.4 / a);
        return stageCost(server, state) * frac;
    }

    private static void assignAllTasks(MinecraftServer server, WorldState state) {
        int delay = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            final ServerPlayer fp = p;
            Scheduler.later(delay + 1, () -> assignTask(fp, state, false));
            delay += 120;
        }
    }

    public static void assignTask(ServerPlayer p, WorldState state, boolean reroll) {
        if (state.phase != Phase.GATHERING) return;
        PlayerRecord r = state.player(p.getUUID());
        List<TaskPool.Entry> pool = TaskPool.entries();
        if (pool.isEmpty()) return;
        MinecraftServer server = p.server;
        int a = Math.max(1, activePlayers(server, state).size());
        double share = stageCost(server, state) / a * Config.MIN_SHARE_OF_EQUAL.get() * Callings.share(r);

        Map<String, Integer> delta = new HashMap<>();
        int totalDelta = 0;
        for (TaskPool.Entry e : pool) {
            int now = e.activity(p);
            int d = Math.max(0, now - r.statSnapshot.getOrDefault(e.key(), 0));
            delta.put(e.key(), d);
            totalDelta += d;
        }
        List<TaskPool.Entry> candidates = new ArrayList<>();
        int logsHere = StarterGrove.logsInCircle(p.serverLevel(), state);
        boolean noTrees = logsHere < 8;
        for (TaskPool.Entry e : pool) {
            if (e.key().equals(r.lastTaskKey) || e.key().equals(r.taskKey)) continue;
            // (Almost) no trees in the light: nothing that needs wood (or apples) can be asked.
            if (noTrees && (e.category().equals("wood") || e.key().equals("minecraft:apple"))) continue;
            candidates.add(e);
        }
        if (candidates.isEmpty()) candidates.addAll(pool);

        TaskPool.Entry chosen = null;
        if (totalDelta > 0 && RANDOM.nextDouble() < Config.FAMILIAR_TASK_CHANCE.get()) {
            int sum = 0;
            for (TaskPool.Entry e : candidates) sum += delta.get(e.key());
            if (sum > 0) {
                int roll = RANDOM.nextInt(sum);
                for (TaskPool.Entry e : candidates) {
                    roll -= delta.get(e.key());
                    if (roll < 0) {
                        chosen = e;
                        break;
                    }
                }
            }
        }
        if (chosen == null) {
            // Something new for this player. Early on, only cheap and easy things.
            List<TaskPool.Entry> fresh = new ArrayList<>();
            double maxValue = state.stage == 0 ? 5 : state.stage == 1 ? 8 : 1000;
            for (TaskPool.Entry e : candidates) {
                if (e.value() <= maxValue && delta.get(e.key()) == 0) fresh.add(e);
            }
            if (fresh.isEmpty()) {
                for (TaskPool.Entry e : candidates) if (e.value() <= maxValue) fresh.add(e);
            }
            if (fresh.isEmpty()) fresh = candidates;
            chosen = fresh.get(RANDOM.nextInt(fresh.size()));
        }

        int amount = Math.max(1, (int) Math.round(share / chosen.value() * (0.8 + RANDOM.nextDouble() * 0.4)));
        amount = Math.min(amount, taskLimit(state, chosen));
        if (chosen.category().equals("wood")) {
            // never ask for more wood than half of what grows in the light
            int most = (int) Math.floor(logsHere * 0.5 / logsPer(chosen));
            amount = Math.max(1, Math.min(amount, most));
        }
        amount = roundCount(amount);
        int previous = r.taskAmount;
        double prevPoints = r.hasTask() ? previous * valueOf(r.taskKey) : share;
        double newPoints = amount * chosen.value();

        r.lastTaskKey = r.taskKey.isEmpty() ? r.lastTaskKey : r.taskKey;
        r.taskKey = chosen.key();
        r.taskAmount = amount;
        r.taskDelivered = 0;
        if (reroll) r.rerollUsed = true;
        for (TaskPool.Entry e : pool) r.statSnapshot.put(e.key(), e.activity(p));
        state.setDirty();

        String size = newPoints < prevPoints * 0.8 ? "small" : newPoints > prevPoints * 1.25 ? "large" : "same";
        String tone = toneFor(server, state, r);
        Map<String, String> vars = Map.of("name", r.name, "amount", String.valueOf(amount), "item", chosen.name());
        Lines.Line line = Lines.INSTANCE.pick("task." + size + "." + tone);
        Voices.say(server, line, List.of(p), vars);
        sendTaskInfo(p, state);
    }

    /**
     * The most of one thing a task may ask for: early on a few minutes of work, even alone; the rest of the cost
     * comes from free gifts. Earth and the like dig holes in the small circle where players live, so even less of them.
     */
    static int taskLimit(WorldState state, TaskPool.Entry e) {
        double maxPoints = state.stage == 0 ? 24 : state.stage == 1 ? 40 : state.stage == 2 ? 64 : 1.0E9;
        int maxCount = state.stage == 0 ? 32 : state.stage == 1 ? 48 : state.stage == 2 ? 64 : Integer.MAX_VALUE;
        if (e.category().equals("earth")) maxCount = Math.min(maxCount, 16 + 16 * state.stage);
        return Math.max(1, Math.min(maxCount, (int) Math.floor(maxPoints / e.value())));
    }

    /** Round numbers read better: 23 -> 20, 47 -> 45, 85 -> 80. */
    static int roundCount(int n) {
        if (n >= 50) return n / 10 * 10;
        if (n >= 20) return n / 5 * 5;
        return Math.max(1, n);
    }

    /** Logs it takes to make one of these (a log is worth 4 points; planks 1, sticks 0.5...). */
    private static double logsPer(TaskPool.Entry e) {
        return Math.max(0.05, e.value() / 4.0);
    }

    /**
     * Twice a minute: a wood task that the circle can no longer feed (trees cut down, a tiny circle) is swapped
     * for something else, free, without spending the player's reroll.
     */
    private static void replaceImpossibleTasks(MinecraftServer server, WorldState state) {
        if (state.phase != Phase.GATHERING) return;
        int logs = -1;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRecord r = state.player(p.getUUID());
            if (!r.hasTask() || r.taskComplete()) continue;
            TaskPool.Entry e = TaskPool.byKey(r.taskKey);
            if (e == null) continue;
            // a task given before the limits (or before an update) shrinks to them
            int limit = roundCount(taskLimit(state, e));
            if (r.taskAmount > limit && r.taskAmount > r.taskDelivered + 1) {
                r.taskAmount = Math.max(limit, r.taskDelivered + 1);
                state.setDirty();
                p.sendSystemMessage(Component.literal("Ядро просит меньше: " + e.name() + " теперь " + r.taskAmount + ".").withStyle(ChatFormatting.GOLD));
                sendTaskInfo(p, state);
            }
            if (!(e.category().equals("wood") || e.key().equals("minecraft:apple"))) continue;
            if (logs < 0) logs = StarterGrove.logsInCircle(p.serverLevel(), state);
            int carried = 0;
            for (ItemStack s : p.getInventory().items) if (e.matches(s)) carried += s.getCount();
            int left = r.taskAmount - r.taskDelivered - carried;
            if (left <= 0) continue;
            if (logs >= 8 && left * logsPer(e) <= logs * 0.8) continue;
            p.sendSystemMessage(Component.literal("Ядро видит, что в свете почти не осталось деревьев, и просит другое.").withStyle(ChatFormatting.GOLD));
            assignTask(p, state, false);
        }
    }

    private static double valueOf(String key) {
        TaskPool.Entry e = TaskPool.byKey(key);
        return e == null ? 1.0 : e.value();
    }

    private static String toneFor(MinecraftServer server, WorldState state, PlayerRecord r) {
        List<PlayerRecord> active = activePlayers(server, state);
        double avg = 0;
        for (PlayerRecord o : active) avg += o.totalContributed;
        avg = active.isEmpty() ? 0 : avg / active.size();
        if (r.tasksDone >= 1 && r.totalContributed >= avg * 1.15) return "warm";
        if (r.tasksDone >= 1 && r.totalContributed < avg * 0.6) return "demanding";
        return "neutral";
    }

    public static void sendTaskInfo(ServerPlayer p, WorldState state) {
        PlayerRecord r = state.player(p.getUUID());
        if (!r.hasTask()) {
            p.sendSystemMessage(Component.literal("У тебя нет задания Ядра.").withStyle(ChatFormatting.GRAY));
            return;
        }
        TaskPool.Entry e = TaskPool.byKey(r.taskKey);
        String name = e == null ? r.taskKey : e.name();
        MutableComponent msg = Component.literal("Задание Ядра: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(r.taskAmount + " " + name).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" (сдано " + r.taskDelivered + "/" + r.taskAmount + ") ").withStyle(ChatFormatting.GRAY));
        if (!r.rerollUsed && !r.taskComplete()) {
            msg.append(Component.literal("[попросить другое]").withStyle(Style.EMPTY.withColor(ChatFormatting.DARK_AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core reroll"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Один раз за разжигание")))));
            msg.append(" ");
        }
        msg.append(Trades.link());
        p.sendSystemMessage(msg);
    }

    // ------------------------------------------------------------------ using the Core

    public static void onUse(ServerPlayer p, InteractionHand hand) {
        WorldState state = WorldState.get(p.server);
        PlayerRecord r = state.player(p.getUUID());
        r.name = p.getGameProfile().getName();
        ItemStack stack = p.getItemInHand(hand);
        // Crouching with an empty hand: barter.
        if (stack.isEmpty() && p.isShiftKeyDown() && Trades.available(state)) {
            Trades.open(p);
            return;
        }
        if (stack.isEmpty() && Callings.ask(p)) return;
        switch (state.phase) {
            case DORMANT, COUNTDOWN -> {
                if (!r.ready) {
                    r.ready = true;
                    state.setDirty();
                    p.serverLevel().playSound(null, state.corePos, ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 1.0F, 1.2F);
                    p.displayClientMessage(Component.literal("Ты кладёшь руку на Ядро. Оно едва тёплое.").withStyle(ChatFormatting.GOLD), true);
                } else if (state.phase == Phase.DORMANT && p.server.getPlayerList().getPlayerCount() == 1) {
                    // Alone on the server: a second touch wakes the Core without waiting for anyone.
                    p.displayClientMessage(Component.literal("Ядро просыпается для тебя одного.").withStyle(ChatFormatting.GOLD), true);
                    beginCountdown(p.server, state);
                } else {
                    p.displayClientMessage(Component.literal("Ядро ждёт остальных.").withStyle(ChatFormatting.GRAY), true);
                }
            }
            case SCENE -> { }
            case QUESTIONS, FIRST_EVENING, FIRST_NIGHT -> sendQuestions(p);
            case GATHERING -> gatheringUse(p, state, r, stack);
            case IGNITING -> {
                if (LightItems.tryRecharge(p, stack) || stoke(p, state, stack) || stack.isEmpty() && KeeperWatch.begin(p)) return;
                int left = (state.ignitionTotalTicks - state.ignitionTicks) / 20;
                p.displayClientMessage(Component.literal("Ядро разгорается. Осталось " + time(left) + ". Уголь, тлеющие угольки и осколки Света ускорят его").withStyle(ChatFormatting.GOLD), true);
            }
            case CHAPTER_DONE -> {
                if (LightItems.tryRecharge(p, stack)) return;
                if (stack.isEmpty() && KeeperWatch.begin(p)) return;
                sendQuestions(p);
            }
        }
    }

    private static void gatheringUse(ServerPlayer p, WorldState state, PlayerRecord r, ItemStack stack) {
        MinecraftServer server = p.server;
        if (stack.isEmpty()) {
            if (ignitionReady(server, state)) {
                seal(p, state, r);
            } else {
                sendTaskInfo(p, state);
                sendStatus(p, state);
                KeeperWatch.begin(p);
            }
            return;
        }
        if (LightItems.tryRecharge(p, stack)) return;
        if (CoreKeys.tryInsert(p, state, stack)) return;

        double cost = stageCost(server, state);
        // Special resources: count fully, not limited by the personal cap.
        double special = LightItems.specialValue(stack);
        if (special > 0) {
            int n = stack.getCount();
            double pts = special * n;
            stack.shrink(n);
            addPoints(server, state, r, pts, false);
            feedback(p, state, "+" + fmt(pts) + " искр (особый ресурс)", ModSounds.CORE_SPECIAL.get());
            Voices.say(server, Lines.INSTANCE.pick("contribute.special"), List.of(p), Map.of("name", r.name));
            afterChange(server, state);
            return;
        }

        // Own task.
        if (r.hasTask() && !r.taskComplete() && TaskPool.byKey(r.taskKey) != null && TaskPool.byKey(r.taskKey).matches(stack)) {
            int n = Math.min(stack.getCount(), r.taskRemaining());
            stack.shrink(n);
            r.taskDelivered += n;
            addPoints(server, state, r, n * valueOf(r.taskKey), false);
            if (r.taskComplete()) {
                r.tasksDone++;
                p.serverLevel().playSound(null, state.corePos, ModSounds.CORE_SPECIAL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                Rays.give(server, r, Rays.RAYS_PER_TASK, "задание выполнено");
                Companions.onTaskDone(p, r);
                Voices.say(server, Lines.INSTANCE.pick("task.done"), List.of(p), Map.of("name", r.name));
            } else {
                feedback(p, state, "Задание: " + r.taskDelivered + "/" + r.taskAmount);
            }
            afterChange(server, state);
            return;
        }

        // Covering a partner's task at a higher price.
        if (!r.hasTask() || r.taskComplete()) {
            for (PlayerRecord o : activePlayers(server, state)) {
                if (o == r || !o.hasTask() || o.taskComplete()) continue;
                TaskPool.Entry e = TaskPool.byKey(o.taskKey);
                if (e == null || !e.matches(stack)) continue;
                double mult = Rays.has(r, "k4") ? Math.min(1.2, Config.COVER_MULTIPLIER.get()) : Config.COVER_MULTIPLIER.get();
                int units = Math.min(o.taskRemaining(), (int) Math.floor(stack.getCount() / mult));
                if (units <= 0) {
                    refuse(p, state, "Чтобы покрыть задание " + o.name + ", нужно минимум " + (int) Math.ceil(mult) + " шт.");
                    return;
                }
                int used = (int) Math.ceil(units * mult);
                stack.shrink(used);
                o.taskDelivered += units;
                addPoints(server, state, r, units * e.value(), false);
                if (o.taskComplete()) o.tasksDone++;
                feedback(p, state, "Ты покрыл часть задания " + o.name + ": " + o.taskDelivered + "/" + o.taskAmount + " (потрачено " + used + ")");
                Voices.say(server, Lines.INSTANCE.pick("task.cover"), List.of(p), Map.of("name", r.name, "partner", o.name));
                afterChange(server, state);
                return;
            }
        }

        // Free contribution with Core hunger and the personal cap.
        TaskPool.Entry e = TaskPool.find(stack);
        if (e == null) {
            refuse(p, state, "Ядро не принимает это.");
            return;
        }
        if (state.stagePoints >= cost) {
            refuse(p, state, "Ядру хватает. Ему нужны ваши личные задания.");
            return;
        }
        double room = Math.min(personalCap(server, state) - r.stageContributed, cost - state.stagePoints);
        if (room <= 0.01) {
            refuse(p, state, "Ядро не берёт больше от тебя одного. Пусть поможет напарник.");
            Voices.say(server, Lines.INSTANCE.pick("contribute.cap"), List.of(p), Map.of("name", r.name));
            return;
        }
        int repeats = state.hunger.getOrDefault(e.key(), 0);
        double hungerStep = Config.HUNGER_PER_REPEAT.get() * Rays.less(r, "hunger", 0.2);
        double per = e.value() * Math.max(0.1, Math.pow(1.0 - hungerStep, repeats));
        int n = Math.min(stack.getCount(), Math.max(1, (int) Math.ceil(room / per)));
        stack.shrink(n);
        double pts = Math.min(room, n * per);
        state.hunger.put(e.key(), repeats + 1);
        addPoints(server, state, r, pts, true);
        feedback(p, state, "+" + fmt(pts) + " искр" + (repeats > 0 ? " (Ядро пресытилось: " + Math.round(per / e.value() * 100) + "%)" : ""));
        afterChange(server, state);
    }

    private static final Map<UUID, Long> RETURN_BONUS = new HashMap<>();

    private static void addPoints(MinecraftServer server, WorldState state, PlayerRecord r, double pts, boolean countsToCap) {
        Long until = RETURN_BONUS.get(r.id);
        if (until != null && until > System.currentTimeMillis()) pts *= Config.RETURN_BONUS.get();
        pts *= Math.max(0.5, 1.0 + Rays.stat(r, "sparks") / 100.0);
        state.stagePoints += pts;
        r.totalContributed += pts;
        if (countsToCap) r.stageContributed += pts;
        state.setDirty();
    }

    private static void feedback(ServerPlayer p, WorldState state, String text) {
        feedback(p, state, text, ModSounds.CORE_FEED.get());
    }

    private static void refuse(ServerPlayer p, WorldState state, String text) {
        feedback(p, state, text, ModSounds.CORE_HUM.get());
    }

    private static void feedback(ServerPlayer p, WorldState state, String text, net.minecraft.sounds.SoundEvent sound) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
        p.serverLevel().playSound(null, state.corePos, sound, SoundSource.BLOCKS, 0.8F, 0.95F + RANDOM.nextFloat() * 0.1F);
    }

    private static boolean readyAnnounced;

    static void afterChange(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        level.sendParticles(ParticleTypes.FLAME, state.corePos.getX() + 0.5, state.corePos.getY() + 0.8, state.corePos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), state.corePos.getX() + 0.5, state.corePos.getY() + 0.9, state.corePos.getZ() + 0.5, 16, 0.35, 0.3, 0.35, 0.04);
        if (ignitionReady(server, state)) {
            if (!readyAnnounced) {
                readyAnnounced = true;
                sayAll(server, "ignite.ready", Map.of());
                if (Config.DISCORD_SEALS.get()) Discord.send("🔥 Ядро готово к разжиганию и ждёт печати всех Хранителей.");
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    p.sendSystemMessage(Component.literal("Ядро готово к разжиганию. Поставьте печати: пустой рукой по Ядру.").withStyle(ChatFormatting.GOLD));
                }
            }
        } else {
            readyAnnounced = false;
        }
    }

    public static boolean ignitionReady(MinecraftServer server, WorldState state) {
        if (state.phase != Phase.GATHERING) return false;
        if (state.stagePoints < stageCost(server, state) - 0.001) return false;
        if (CoreKeys.keyNeeded(state) || Path.citadelNeeded(state)) return false;
        for (PlayerRecord r : activePlayers(server, state)) {
            if (r.hasTask() && !r.taskComplete()) return false;
        }
        return true;
    }

    public static int sealsRequired(MinecraftServer server, WorldState state) {
        int a = activePlayers(server, state).size();
        if (a <= 1) return 1;
        if (a == 2) {
            long hours = Config.SOLO_SEAL_HOURS.get();
            if (state.firstSealMillis > 0 && System.currentTimeMillis() - state.firstSealMillis >= hours * 3600_000L) return 1;
            return 2;
        }
        return (a + 1) / 2;
    }

    public static int sealCount(MinecraftServer server, WorldState state) {
        int n = 0;
        for (PlayerRecord r : activePlayers(server, state)) if (r.sealed) n++;
        return n;
    }

    private static void seal(ServerPlayer p, WorldState state, PlayerRecord r) {
        MinecraftServer server = p.server;
        if (r.sealed) {
            refuse(p, state, "Твоя печать уже стоит. Печати: " + sealCount(server, state) + "/" + sealsRequired(server, state));
            return;
        }
        r.sealed = true;
        if (state.firstSealMillis == 0) state.firstSealMillis = System.currentTimeMillis();
        state.setDirty();
        p.serverLevel().playSound(null, state.corePos, ModSounds.CORE_SEAL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Ambience.fx(p.serverLevel(), FxPacket.Kind.LIGHT_RING, state.corePos, 7, 64);
        int have = sealCount(server, state), need = sealsRequired(server, state);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            o.sendSystemMessage(Component.literal(r.name + " ставит печать на Ядро. Печати: " + have + "/" + need).withStyle(ChatFormatting.GOLD));
        }
        if (have >= need) startIgnition(server, state);
    }

    public static void sendStatus(ServerPlayer p, WorldState state) {
        MinecraftServer server = p.server;
        double cost = stageCost(server, state);
        p.sendSystemMessage(Component.literal("Искры: " + fmt(state.stagePoints) + "/" + fmt(cost)
                + " · печати " + sealCount(server, state) + "/" + sealsRequired(server, state)
                + " · свет " + Math.round(state.radius) + " бл.").withStyle(ChatFormatting.GRAY));
        CoreKeys.sendHint(p, state);
        if (Path.citadelNeeded(state)) {
            p.sendSystemMessage(Component.literal("Ядру нужно дело: отбейте у Тьмы одну Цитадель.").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        for (PlayerRecord o : activePlayers(server, state)) {
            if (!o.hasTask()) continue;
            TaskPool.Entry e = TaskPool.byKey(o.taskKey);
            p.sendSystemMessage(Component.literal("  " + o.name + ": " + o.taskDelivered + "/" + o.taskAmount + " " + (e == null ? o.taskKey : e.name())
                    + (o.taskComplete() ? " ✔" : "")).withStyle(o.taskComplete() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
    }

    // ------------------------------------------------------------------ ignition

    public static void startIgnition(MinecraftServer server, WorldState state) {
        List<? extends Integer> minutes = Config.IGNITION_MINUTES.get();
        int m = minutes.isEmpty() ? 20 : minutes.get(Math.min(state.stage, minutes.size() - 1));
        state.phase = Phase.IGNITING;
        state.phaseTicks = 0;
        state.ignitionTicks = 0;
        // Fewer Keepers -> shorter wait. Counted once here, so the timer never jumps and leaving does not speed it up.
        List<? extends Double> scale = Config.IGNITION_PLAYER_SCALE.get();
        int players = Math.max(1, activePlayers(server, state).size());
        double k = scale.isEmpty() ? 1.0 : scale.get(Math.min(players, scale.size()) - 1);
        state.ignitionTotalTicks = Math.max(20, (int) Math.round(m * 60 * 20 * k));
        state.ignitionTrimmed = 0;
        state.ignitionFed = 0;
        hurried = hurriedShown = 0;
        chargeTicks = -1;
        waveTimer = 0;
        Memory.onIgnitionStart();
        state.setDirty();
        ServerLevel level = server.overworld();
        level.playSound(null, state.corePos, ModSounds.CORE_IGNITE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, state.corePos, 14, 0);
        sayAll(server, "ignite.start", Map.of());
        if (Config.DISCORD_IGNITION.get()) Discord.send("✨ Разжигание началось. Осталось " + time(state.ignitionTotalTicks / 20) + ".");
    }

    private static int slowToggle;

    private static void tickIgniting(MinecraftServer server, WorldState state, ServerLevel level) {
        if (state.ignitionTicks >= state.ignitionTotalTicks) {
            // The timer is over: the Core gathers strength for a few seconds, then flashes.
            chargeTicks = Math.max(0, chargeTicks) + 1;
            chargeFx(level, state, chargeTicks);
            if (chargeTicks >= Config.IGNITION_CHARGE_SECONDS.get() * 20) {
                chargeTicks = -1;
                finishIgnition(server, state);
            }
            return;
        }
        // Shadows that nobody is there to see do not hold the Core back.
        boolean slowed = !level.players().isEmpty() && darkMobsInside(level, state);
        if (!slowed || (slowToggle++ & 1) == 0) state.ignitionTicks++;
        if (!slowed && state.ignitionTicks < state.ignitionTotalTicks - 1 && Callings.stokes(server, state)) state.ignitionTicks++;
        if (state.ignitionTicks % 10 == 0) {
            BlockPos c = state.corePos;
            for (ServerPlayer p : level.players()) {
                for (int i = 0; i < 6; i++) {
                    level.sendParticles(p, ParticleTypes.END_ROD, true, c.getX() + 0.5, c.getY() + 1.5 + i * 6 + RANDOM.nextDouble() * 6, c.getZ() + 0.5, 2, 0.15, 1.5, 0.15, 0.01);
                }
            }
        }
        if (state.ignitionTicks % 20 == 0) bites(level, state);
        if (!level.players().isEmpty()) {
            waveTimer++;
            if (waveTimer >= waveInterval(server, state)) {
                waveTimer = 0;
                FearDirector.ignitionWave(server, state);
            }
        }
    }

    /** A shadow that gets to the Core during an ignition takes a little of its fire with it. */
    private static void bites(ServerLevel level, WorldState state) {
        BlockPos c = state.corePos;
        for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, new AABB(c).inflate(3.2), m -> m.isAlive() && c.equals(m.marchesTo()))) {
            state.ignitionTicks = Math.max(0, state.ignitionTicks - 20 * 12);
            state.setDirty();
            level.sendParticles(ParticleTypes.SQUID_INK, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.6, 0.3, 0.03);
            level.playSound(null, c, ModSounds.CORE_HURT.get(), SoundSource.BLOCKS, 0.8F, 1.1F);
            Ambience.fx(level, FxPacket.Kind.HURT, c, 1, 48);
            for (ServerPlayer p : level.players()) p.displayClientMessage(Component.literal("Тень добралась до Ядра: +12 с к разжиганию").withStyle(ChatFormatting.RED), true);
            m.discard();
        }
    }

    /** Ticks of the charge before the flash; -1 = not charging. */
    private static int chargeTicks = -1;

    public static boolean charging(WorldState state) {
        return state.phase == Phase.IGNITING && state.ignitionTicks >= state.ignitionTotalTicks;
    }

    /** Those who have been offered the closing scene of this ignition. */
    private static final java.util.Set<UUID> SCENE_SHOWN = new java.util.HashSet<>();
    /** Ticks of the closing scene after the flash: the wave runs out and the camera comes back. */
    private static final int AFTER_FLASH = 130;

    /** The closing scene: the light of the world runs into the Core, then finishIgnition gives the flash. */
    private static void chargeFx(ServerLevel level, WorldState state, int t) {
        int total = Math.max(1, Config.IGNITION_CHARGE_SECONDS.get() * 20);
        BlockPos c = state.corePos;
        if (t == 1) {
            SCENE_SHOWN.clear();
            Ambience.fx(level, FxPacket.Kind.CHARGE, c, total, 0);
        }
        // The second time for those who have just come back from another world.
        if ((t == 1 || t == 30) && total - t >= 60) {
            double reach = Math.min(48, state.radius + 10);
            List<ServerPlayer> near = new ArrayList<>();
            for (ServerPlayer p : level.players()) {
                if (Math.hypot(p.getX() - c.getX() - 0.5, p.getZ() - c.getZ() - 0.5) < reach && Math.abs(p.getY() - c.getY()) < 24 && SCENE_SHOWN.add(p.getUUID())) near.add(p);
            }
            if (!near.isEmpty()) Cinema.play(near, "ignition", c, total - t + AFTER_FLASH, () -> {
                if (charging(state)) chargeTicks = Math.max(chargeTicks, total);
            });
        }
        // The shadows inside the circle stand and look: what comes out of the Core will burn them.
        if (t % 10 == 1) {
            double r = state.radius + 24;
            for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, new AABB(c).inflate(r, 48, r))) {
                m.setTarget(null);
                m.getNavigation().stop();
                m.getLookControl().setLookAt(c.getX() + 0.5, c.getY() + 3, c.getZ() + 0.5);
            }
        }
        float k = Math.min(1F, t / (float) total);
        double ox = c.getX() + 0.5, oy = c.getY() + 1.5 + state.stage * 0.8, oz = c.getZ() + 0.5;
        int n = 1 + (int) (k * 5);
        for (int i = 0; i < n; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, b = (RANDOM.nextDouble() - 0.5) * Math.PI;
            double r = 7 - k * 3;
            double dx = Math.cos(a) * Math.cos(b), dy = Math.sin(b), dz = Math.sin(a) * Math.cos(b);
            // count 0: the offsets are the velocity, so each spark flies into the Core.
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), ox + dx * r, oy + dy * r, oz + dz * r, 0, -dx, -dy, -dz, r * 0.055);
        }
    }

    /** Waves come more often with more Keepers online; solo stays as it was. */
    private static int waveInterval(MinecraftServer server, WorldState state) {
        List<? extends Double> scale = Config.WAVE_PLAYER_SCALE.get();
        int players = Crowd.online(server);
        double k = scale.isEmpty() ? 1.0 : scale.get(Math.min(players, scale.size()) - 1);
        return Math.max(200, (int) (Config.WAVE_INTERVAL_SECONDS.get() * 20 * k));
    }

    /** Seconds cut lately and for how long the timer still shows them. */
    private static int hurried, hurriedShown;

    /** Shortens the running ignition; the timer on the screen shows by how much. @return ticks really cut */
    static int hurry(WorldState state, int ticks) {
        if (state.phase != Phase.IGNITING || charging(state)) return 0;
        int cut = Math.min(ticks, state.ignitionTotalTicks - state.ignitionTicks - 1);
        if (cut <= 0) return 0;
        state.ignitionTicks += cut;
        state.setDirty();
        hurried = (hurriedShown > 0 ? hurried : 0) + cut / 20;
        hurriedShown = 6;
        return cut;
    }

    /** Seconds one piece of fuel saves; 0 = not fuel. */
    private static int fuel(ItemStack s) {
        if (s.is(net.minecraft.world.item.Items.COAL) || s.is(net.minecraft.world.item.Items.CHARCOAL)) return 2;
        if (s.is(net.minecraft.world.item.Items.COAL_BLOCK)) return 18;
        if (s.is(ModItems.SMOLDERING_EMBER.get())) return 12;
        if (s.is(ModItems.LIGHT_SHARD.get())) return 25;
        return 0;
    }

    /** The Core eats what burns while it is being rekindled: a handful at a time, up to a share of the whole time. @return true if it was fuel */
    private static boolean stoke(ServerPlayer p, WorldState state, ItemStack in) {
        int each = fuel(in) * 20;
        if (each <= 0 || charging(state)) return false;
        int room = (int) (state.ignitionTotalTicks * Config.IGNITION_FUEL_CAP.get()) - state.ignitionFed;
        if (room < 20) {
            p.displayClientMessage(Component.literal("Ядро сыто. Быстрее от топлива оно уже не разгорится.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        int n = Math.min(in.getCount(), Math.max(1, 200 / each));
        n = Math.min(n, (room + each - 1) / each);
        int cut = hurry(state, Math.min(room, n * each));
        if (cut <= 0) return true;
        state.ignitionFed += cut;
        if (!p.isCreative()) in.shrink(n);
        BlockPos c = state.corePos;
        ServerLevel level = p.serverLevel();
        level.playSound(null, c, ModSounds.CORE_FEED.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
        level.sendParticles(ParticleTypes.FLAME, c.getX() + 0.5, c.getY() + 1.6, c.getZ() + 0.5, 24, 0.5, 0.5, 0.5, 0.06);
        int cap = (int) (state.ignitionTotalTicks * Config.IGNITION_FUEL_CAP.get());
        p.displayClientMessage(Component.literal("Ядро разгорается быстрее: −" + Math.max(1, cut / 20) + " с. Сытость " + Math.min(100, 100 * state.ignitionFed / Math.max(1, cap)) + "%").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** A shadow killed near the Core during an ignition cuts a few seconds, up to a share of the whole time. */
    public static void onShadowKilled(ServerPlayer killer, DarkMonster m) {
        WorldState state = WorldState.get(killer.server);
        if (state.phase != Phase.IGNITING || state.corePos == null || charging(state)) return;
        double dx = m.getX() - state.corePos.getX() - 0.5, dz = m.getZ() - state.corePos.getZ() - 0.5;
        double reach = state.radius + 24;
        if (dx * dx + dz * dz > reach * reach) return;
        int cap = (int) (state.ignitionTotalTicks * Config.IGNITION_KILL_CAP.get());
        int cut = Math.min(Config.IGNITION_KILL_SECONDS.get() * 20, cap - state.ignitionTrimmed);
        cut = Math.min(cut, state.ignitionTotalTicks - state.ignitionTicks - 1);
        if (cut <= 0) return;
        state.ignitionTrimmed += cut;
        hurry(state, cut);
        killer.displayClientMessage(Component.literal("Ядро вспыхнуло ярче: −" + (cut / 20) + " с").withStyle(ChatFormatting.GOLD), true);
    }

    public static boolean darkMobsInside(ServerLevel level, WorldState state) {
        BlockPos c = state.corePos;
        double r = state.radius;
        AABB box = new AABB(c).inflate(r + 2, 64, r + 2);
        for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, box)) {
            if (m.isHarmless()) continue;
            double dx = m.getX() - c.getX() - 0.5, dz = m.getZ() - c.getZ() - 0.5;
            if (dx * dx + dz * dz < r * r) return true;
        }
        return false;
    }

    public static void finishIgnition(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        List<Integer> radii = radii();
        state.stage++;
        CoreRecipes.onStageReached(server, state.stage);
        state.targetRadius = radii.get(Math.min(state.stage, radii.size() - 1));
        state.stagePoints = 0;
        state.firstSealMillis = 0;
        state.hunger.clear();
        for (PlayerRecord r : activePlayers(server, state)) Rays.give(server, r, Rays.RAYS_PER_IGNITION, "разжигание");
        for (PlayerRecord r : state.players.values()) {
            r.sealed = false;
            r.stageContributed = 0;
            r.rerollUsed = false;
            if (r.taskComplete()) {
                r.lastTaskKey = r.taskKey;
                r.taskKey = "";
                r.taskAmount = 0;
                r.taskDelivered = 0;
            }
        }
        setGlow(level, state, glowFor(state));
        // The light burns the shadows that came too close.
        BlockPos c = state.corePos;
        for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, new AABB(c).inflate(state.targetRadius + 16, 64, state.targetRadius + 16))) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.8, 0.3, 0.02);
            m.discard();
        }
        Ambience.all(server, ModSounds.CORE_IGNITE_DONE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, c, (float) state.targetRadius + 12, 0);
        DarknessGrowth.onIgnition(state);
        StarterGrove.onIgnition(state);
        boolean last = state.stage >= radii.size() - 1;
        state.phase = last ? Phase.CHAPTER_DONE : Phase.GATHERING;
        state.phaseTicks = 0;
        readyAnnounced = false;
        state.setDirty();
        Memory.onIgnitionDone(server, state);

        sayAll(server, "ignite.done", Map.of());
        if (Config.DISCORD_IGNITION.get()) Discord.send("☀️ Разжигание завершено: свет дошёл до " + (int) state.targetRadius + " блоков от Ядра.");
        Scheduler.later(140, () -> sayAll(server, "zone.narrator", Map.of("radius", String.valueOf((int) state.targetRadius))));
        Scheduler.later(300, () -> {
            List<ServerPlayer> ps = server.getPlayerList().getPlayers();
            if (!ps.isEmpty()) {
                ServerPlayer t = ps.get(RANDOM.nextInt(ps.size()));
                Voices.say(server, Lines.INSTANCE.pick("ignite.darkness"), List.of(t), Map.of("name", t.getGameProfile().getName()));
            }
        });
        if (last) {
            Scheduler.later(460, () -> Path.milestone(server, state));
        } else {
            Scheduler.later(460, () -> assignAllTasks(server, state));
        }
    }

    // ------------------------------------------------------------------ helpers

    public static List<Integer> radii() {
        List<Integer> out = new ArrayList<>();
        for (Integer i : Config.STAGE_RADII.get()) out.add(i);
        if (out.isEmpty()) out.add(18);
        return out;
    }

    private static int glowFor(WorldState state) {
        return Mth.clamp(1 + state.stage, 1, 4);
    }

    public static void setGlow(ServerLevel level, WorldState state, int glow) {
        if (state.corePos == null) return;
        var bs = level.getBlockState(state.corePos);
        if (bs.is(ModBlocks.CORE.get())) {
            level.setBlock(state.corePos, bs.setValue(CoreBlock.GLOW, Mth.clamp(glow, 0, 4)), 3);
        }
    }

    public static void sayAll(MinecraftServer server, String key, Map<String, String> vars) {
        Voices.say(server, Lines.INSTANCE.pick(key), server.getPlayerList().getPlayers(), vars);
    }

    private static void playAll(MinecraftServer server, net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.playNotifySound(sound, SoundSource.AMBIENT, vol, pitch);
        }
    }

    public static boolean nearCore(ServerPlayer p, WorldState state, double dist) {
        return state.corePos != null && p.level() == p.server.overworld()
                && p.position().distanceToSqr(Vec3.atCenterOf(state.corePos)) <= dist * dist;
    }

    private static void coreParticles(ServerLevel level, WorldState state) {
        BlockPos c = state.corePos;
        if (!level.isLoaded(c)) return;
        if (state.phase == Phase.DORMANT || state.phase == Phase.COUNTDOWN) {
            level.sendParticles(ParticleTypes.SMOKE, c.getX() + 0.5, c.getY() + 0.9, c.getZ() + 0.5, 2, 0.15, 0.1, 0.15, 0.005);
        }
    }

    private static List<String> label(MinecraftServer server, WorldState state) {
        List<String> out = new ArrayList<>();
        switch (state.phase) {
            case DORMANT -> {
                int ready = 0, online = 0;
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    online++;
                    if (state.player(p.getUUID()).ready) ready++;
                }
                out.add("§7Ядро спит");
                int need = Math.max(online, minToStart(server));
                out.add("§6Готовы: " + ready + "/" + need);
                out.add(online == 1 && need > 1 && ready == 1 ? "§8ПКМ ещё раз — начать одному" : "§8ПКМ — положить руку");
            }
            case COUNTDOWN -> out.add("§6Пробуждение...");
            case GATHERING -> {
                out.add("§6Искры: " + fmt(state.stagePoints) + "/" + fmt(stageCost(server, state)));
                if (CoreKeys.keyNeeded(state)) out.add("§dНужен Ключ Ядра");
                if (Path.citadelNeeded(state)) out.add("§dНужна отбитая Цитадель");
                if (ignitionReady(server, state)) out.add("§eПечати: " + sealCount(server, state) + "/" + sealsRequired(server, state));
            }
            case IGNITING -> out.add("§eРазжигание: " + time((state.ignitionTotalTicks - state.ignitionTicks) / 20));
            default -> { }
        }
        return out;
    }

    private static com.snowikss.fadedworld.network.TaskPacket taskPacket(WorldState state, PlayerRecord r) {
        if (state.phase != Phase.GATHERING || !r.hasTask()) return com.snowikss.fadedworld.network.TaskPacket.NONE;
        TaskPool.Entry e = TaskPool.byKey(r.taskKey);
        return new com.snowikss.fadedworld.network.TaskPacket(r.taskKey, e == null ? r.taskKey : e.name(), r.taskAmount, r.taskDelivered,
                !r.rerollUsed && r.taskDelivered == 0);
    }

    private static void updateBossBar(MinecraftServer server, WorldState state) {
        if (bossBar == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!bossBar.getPlayers().contains(p)) bossBar.addPlayer(p);
        }
        switch (state.phase) {
            case GATHERING -> {
                double cost = stageCost(server, state);
                bossBar.setVisible(true);
                bossBar.setColor(BossEvent.BossBarColor.YELLOW);
                bossBar.setName(Component.literal("Ядро: " + fmt(state.stagePoints) + " / " + fmt(cost) + " искр"
                        + (ignitionReady(server, state) ? " · печати " + sealCount(server, state) + "/" + sealsRequired(server, state) : "")));
                bossBar.setProgress((float) Mth.clamp(state.stagePoints / cost, 0, 1));
            }
            case IGNITING -> {
                bossBar.setVisible(true);
                bossBar.setColor(BossEvent.BossBarColor.RED);
                boolean slowed = !server.overworld().players().isEmpty() && darkMobsInside(server.overworld(), state);
                if (charging(state)) {
                    bossBar.setName(Component.literal("Ядро набирает силу…"));
                    bossBar.setProgress(1F);
                    break;
                }
                bossBar.setName(Component.literal("Разжигание · " + time((state.ignitionTotalTicks - state.ignitionTicks) / 20)
                        + (hurriedShown > 0 && hurriedShown-- > 0 ? " · −" + time(hurried) : "")
                        + (slowed ? " · Тьма внутри круга!" : "")));
                bossBar.setProgress((float) Mth.clamp(state.ignitionTicks / (double) state.ignitionTotalTicks, 0, 1));
            }
            case CHAPTER_DONE -> {
                bossBar.setVisible(true);
                bossBar.setColor(BossEvent.BossBarColor.YELLOW);
                bossBar.setName(Component.literal("Ядро горит в полную силу"));
                bossBar.setProgress(1F);
            }
            default -> bossBar.setVisible(false);
        }
        int dark = DarknessGrowth.stage(state);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRecord r = state.player(p.getUUID());
            com.snowikss.fadedworld.network.Net.to(p, new com.snowikss.fadedworld.network.HudPacket(bossBar.isVisible(), bossBar.getName().getString(),
                    bossBar.getProgress(), state.phase == Phase.IGNITING, state.stage, (float) r.concern, dark));
            Net.to(p, taskPacket(state, r));
        }
    }

    public static void onLogout(ServerPlayer p) {
        if (bossBar != null) bossBar.removePlayer(p);
        FearDirector.forget(p.getUUID());
    }

    public static void onLogin(ServerPlayer p) {
        if (com.snowikss.fadedworld.act1.Act1.own(p.server)) return;     // the world of act 1: nothing of act 0 is told there
        WorldState state = WorldState.get(p.server);
        PlayerRecord r = state.player(p.getUUID());
        r.name = p.getGameProfile().getName();
        long away = System.currentTimeMillis() - r.lastSeenMillis;
        if (r.lastSeenMillis > 0 && away > Config.RETURN_BONUS_DAYS.get() * 24L * 3600_000L) {
            RETURN_BONUS.put(r.id, System.currentTimeMillis() + 3600_000L);
            Scheduler.later(60, () -> p.sendSystemMessage(Component.literal("С возвращением! Час твои вклады в Ядро стоят в "
                    + Config.RETURN_BONUS.get() + " раза больше.").withStyle(ChatFormatting.GOLD)));
        }
        r.lastSeenMillis = System.currentTimeMillis();
        state.setDirty();
        if (state.phase == Phase.SCENE) {
            r.heardIntro = true;
            return;
        }
        if (state.prelude && (state.phase == Phase.DORMANT || state.phase == Phase.COUNTDOWN)) {
            Scheduler.later(2, () -> {
                ServerPlayer pp = p.server.getPlayerList().getPlayer(r.id);
                if (pp != null) prologue(pp, state);
            });
            return;
        }
        int delay = 100;
        if (state.phase.ordinal() > Phase.SCENE.ordinal() && !r.gotStarter) {
            UUID gid = p.getUUID();
            Scheduler.later(200, () -> {
                ServerPlayer pp = p.server.getPlayerList().getPlayer(gid);
                if (pp != null) starterGift(pp, state);
            });
        }
        if (state.phase.ordinal() > Phase.SCENE.ordinal() && !r.heardIntro) {
            r.heardIntro = true;
            List<Lines.Line> recap = Lines.INSTANCE.sequence("scene.recap");
            UUID id = p.getUUID();
            for (Lines.Line l : recap) {
                Scheduler.later(delay, () -> {
                    ServerPlayer pp = p.server.getPlayerList().getPlayer(id);
                    if (pp != null) Voices.say(pp.server, l, List.of(pp), Map.of("name", pp.getGameProfile().getName()));
                });
                delay += l.ticks();
            }
        }
        if (state.phase == Phase.GATHERING && !r.hasTask()) {
            UUID id = p.getUUID();
            Scheduler.later(delay + 40, () -> {
                ServerPlayer pp = p.server.getPlayerList().getPlayer(id);
                if (pp != null && !state.player(id).hasTask()) assignTask(pp, state, false);
            });
        } else if (state.phase == Phase.GATHERING) {
            Scheduler.later(delay, () -> sendTaskInfo(p, state));
        }
    }

    /** Replays the spoken part of the opening scene for one player. */
    public static void replay(ServerPlayer p) {
        int delay = 1;
        UUID id = p.getUUID();
        for (Lines.Line l : Lines.INSTANCE.sequence("scene.opening")) {
            if ("darkness".equals(l.voice())) continue;
            Scheduler.later(delay, () -> {
                ServerPlayer pp = p.server.getPlayerList().getPlayer(id);
                if (pp != null && !l.text().isEmpty() && !"none".equals(l.voice())) Voices.sayTo(pp, l.voice(), l.text(), l.ticks());
            });
            delay += "none".equals(l.voice()) ? Math.min(l.ticks(), 40) : l.ticks();
        }
    }

    public static double safeRadius(WorldState state, double lightRadius) {
        double f = Math.min(0.9, Config.SAFE_ZONE_FRACTION.get() + state.keysInserted * Config.KEY_SAFE_BONUS.get());
        return Math.max(8, lightRadius * f);
    }

    public static boolean isNaturalSpawnBlocked(WorldState state, double x, double z, MobSpawnType type) {
        if (state.corePos == null) return false;
        if (state.phase.ordinal() < Phase.FIRST_EVENING.ordinal()) return true;
        double dx = x - state.corePos.getX() - 0.5, dz = z - state.corePos.getZ() - 0.5;
        double r = state.radius + 12;
        return dx * dx + dz * dz < r * r;
    }

    public static String fmt(double v) {
        return v >= 100 ? String.valueOf(Math.round(v)) : String.valueOf(Math.round(v * 10) / 10.0);
    }

    public static String time(int seconds) {
        seconds = Math.max(0, seconds);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private CoreManager() {}
}
