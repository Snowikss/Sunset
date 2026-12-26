package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The night director: at most one big event per night, only while someone is online (everything pauses when all
 * leave). Root of Darkness, Siege of the Core, the Split, or a counterattack on a retaken Citadel.
 */
public final class NightEvents {
    private static final Random RANDOM = new Random();

    public enum Kind { NONE, ROOT, SIEGE, SPLIT, COUNTER }

    static Kind active = Kind.NONE;
    private static ServerBossEvent bar;
    private static boolean suppress;
    /** Keepers online, looked at every second: whoever leaves takes their share of the shadows along. */
    private static int keepers = 1;
    private static boolean guarded;
    /** How grown up the running siege is, 1 to 3. */
    private static int siegeAge = 1;
    private static final List<Kind> DECK = new ArrayList<>();

    // Root
    private static BlockPos heart;
    private static final List<int[]> PATH = new ArrayList<>();
    private static final List<BlockPos> PLACED = new ArrayList<>();
    private static int stepTimer, pause, annoyed, buffer = -1;

    // Siege
    private static final List<DarkMonster> MOBS = new ArrayList<>();
    private static int wave, waves, waveTimer, afterLast;

    // Split
    private static final List<BlockPos> RIFTS = new ArrayList<>();
    private static final List<Integer> RIFT_PROGRESS = new ArrayList<>();
    private static int splitLeft, splitAge, splitTime;

    /** The growing end of the Root, or null. */
    static BlockPos rootHead() {
        return active == Kind.ROOT && !PLACED.isEmpty() ? PLACED.get(PLACED.size() - 1) : null;
    }

    /** Somebody small hits the Root: it loses about a quarter of its speed, however many they are. */
    static void annoyRoot() {
        annoyed = 40;
    }

    /** From dusk, a little before anyone can lie down, until the first light. */
    private static boolean lateHours(ServerLevel level) {
        long t = level.getDayTime() % 24000;
        return t >= 12300 && t < 23000;
    }

    public static boolean isActive() {
        return active != Kind.NONE;
    }

    public static boolean isNight(ServerLevel level) {
        long t = level.getDayTime() % 24000;
        return t >= 13000 && t < 23000;
    }

    // ------------------------------------------------------------------ lifecycle

    public static void onServerStarted(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        cleanup(server.overworld(), state);
        if (state.nightShrink > 0) {
            state.targetRadius = state.nightShrink;
            state.nightShrink = 0;
            state.setDirty();
        }
    }

    public static void clear() {
        active = Kind.NONE;
        bar = null;
        PATH.clear();
        PLACED.clear();
        MOBS.clear();
        RIFTS.clear();
        RIFT_PROGRESS.clear();
        heart = null;
        DECK.clear();
    }

    /** The heart of the Root while it lives, for sound. */
    static BlockPos rootHeart() {
        return active == Kind.ROOT ? heart : null;
    }

    private static void cleanup(ServerLevel level, WorldState state) {
        suppress = true;
        for (long l : state.eventBlocks.toLongArray()) {
            BlockPos p = BlockPos.of(l);
            // The chunk is loaded if need be: the list is emptied below, a block that is skipped would stay in the world for good.
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.DARK_ROOT.get()) || s.is(ModBlocks.ROOT_HEART.get()) || s.is(ModBlocks.RIFT.get())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        suppress = false;
        state.eventBlocks.clear();
        state.setDirty();
    }

    private static void startBar(MinecraftServer server, String name, BossEvent.BossBarColor color) {
        bar = new ServerBossEvent(Component.literal(name), color, BossEvent.BossBarOverlay.PROGRESS);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) bar.addPlayer(p);
    }

    public static void onLogin(ServerPlayer p) {
        if (bar != null) bar.addPlayer(p);
    }

    public static void onLogout(ServerPlayer p) {
        if (bar != null) bar.removePlayer(p);
    }

    private static void end(MinecraftServer server, WorldState state) {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        if (active == Kind.ROOT) {
            wither(server.overworld(), state);
            // Its guards live only as long as it does.
            for (DarkMonster m : MOBS) {
                if (!m.isAlive()) continue;
                server.overworld().sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 14, 0.3, 0.8, 0.3, 0.02);
                m.discard();
            }
            FightBar.end("root");
        }
        for (BlockPos r : RIFTS) removeEventBlock(server.overworld(), state, r);
        RIFTS.clear();
        RIFT_PROGRESS.clear();
        MOBS.clear();
        active = Kind.NONE;
        CoreManager.setGlow(server.overworld(), state, Math.max(1, Math.min(4, 1 + state.stage)));
    }

    private static void say(MinecraftServer server, String voice, String text) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Voices.sayTo(p, voice, text, Math.max(80, text.length() * 3));
    }

    private static void won(MinecraftServer server) {
        Ambience.all(server, ModSounds.EVENT_WON.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
    }

    private static void lost(MinecraftServer server) {
        Ambience.all(server, ModSounds.EVENT_LOST.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
    }

    private static void tell(MinecraftServer server, String text, ChatFormatting color) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(Component.literal(text).withStyle(color));
    }

    // ------------------------------------------------------------------ every second: choose and run

    public static void everySecond(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        if (state.corePos == null) return;
        boolean night = lateHours(level);
        if (!night && state.nightShrink > 0) {
            state.targetRadius = state.nightShrink;
            state.nightShrink = 0;
            state.setDirty();
            tell(server, "Рассвет вернул Ядру прежний свет.", ChatFormatting.GOLD);
        }
        if (server.getPlayerList().getPlayers().isEmpty() && !Crowd.pretending()) return;
        if (active != Kind.NONE) {
            secondOfEvent(server, state, level, night);
            return;
        }
        if (!night || !state.phase.calm() || state.stage < 1 || !Config.NIGHT_EVENTS.get()) return;
        long day = level.getDayTime() / 24000;
        if (state.lastNightDay == day || Tale.holdsNight(state)) return;
        state.lastNightDay = day;
        state.setDirty();
        keepers = Crowd.online(server);
        switch (draw(state)) {
            case ROOT -> startRoot(server, state, level);
            case SIEGE -> {
                startSiege(server, state, Crowd.siegeAge(state));
                state.sieges++;
                state.setDirty();
            }
            case SPLIT -> startSplit(server, state, level);
            case COUNTER -> {
                if (Citadels.startCounterattack(server, state)) active = Kind.COUNTER;
            }
            default -> { }
        }
    }

    /** A shuffled deck instead of dice: every kind comes round, and there is a quiet night after each of them. */
    private static Kind draw(WorldState state) {
        if (DECK.isEmpty()) {
            List<Kind> all = new ArrayList<>(List.of(Kind.SPLIT, Kind.ROOT));
            all.add(Kind.SIEGE);
            if (Citadels.anyTaken(state)) all.add(Kind.COUNTER);
            java.util.Collections.shuffle(all, RANDOM);
            for (Kind k : all) {
                DECK.add(k);
                DECK.add(Kind.NONE);
            }
        }
        return DECK.remove(0);
    }

    private static void secondOfEvent(MinecraftServer server, WorldState state, ServerLevel level, boolean night) {
        keepers = Crowd.online(server);
        switch (active) {
            case ROOT -> {
                if (!night && buffer < 0) {
                    say(server, "narrator", "Корень уходит с рассветом. Ему не хватило ночи.");
                    end(server, state);
                    return;
                }
                if (heart != null) {
                    guards(level, state);
                    for (ServerPlayer p : level.players()) {
                        for (int i = 0; i < 8; i++) {
                            level.sendParticles(p, ParticleTypes.SCULK_SOUL, true, heart.getX() + 0.5, heart.getY() + 2 + i * 4 + RANDOM.nextDouble() * 4, heart.getZ() + 0.5, 1, 0.1, 1, 0.1, 0);
                        }
                    }
                }
                if (bar != null) {
                    int left = PATH.size() - 1 - Math.max(0, PLACED.size() - 1);
                    bar.setName(Component.literal(buffer >= 0 ? "Корень у самого Ядра! · скорее уничтожь его сердце · " + CoreManager.time(buffer / 20)
                            : "Корень ползёт к Ядру · " + (pause > 0 ? "отброшен, " : "руби его или уничтожь сердце, ") + "до Ядра " + left + " бл."));
                    bar.setProgress(Math.max(0, Math.min(1, 1 - left / (float) Math.max(1, PATH.size()))));
                }
            }
            case SIEGE -> siegeSecond(server, state, level);
            case SPLIT -> splitSecond(server, state, level);
            case COUNTER -> {
                if (!Citadels.counterSecond(server, state)) active = Kind.NONE;
            }
            default -> { }
        }
    }

    /** Every tick (only the Root moves per tick). */
    public static void tick(MinecraftServer server) {
        if (active != Kind.ROOT || server.getPlayerList().getPlayers().isEmpty()) return;
        WorldState state = WorldState.get(server);
        ServerLevel level = server.overworld();
        if (buffer >= 0) {
            buffer--;
            if (buffer % 40 == 0) {
                BlockPos c = state.corePos;
                level.sendParticles(ParticleTypes.SQUID_INK, c.getX() + 0.5, c.getY() + 0.8, c.getZ() + 0.5, 15, 0.4, 0.4, 0.4, 0.02);
            }
            if (buffer == 0) {
                coreBitten(server, state);
                end(server, state);
            }
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        if (annoyed > 0 && annoyed-- % 4 == 0) return;
        if (++stepTimer < Crowd.rootStep(Crowd.age(state), keepers)) return;
        stepTimer = 0;
        int next = PLACED.size();
        if (next >= PATH.size()) {
            buffer = 20 * Crowd.pick(keepers, 90, 80, 75, 70);
            CoreManager.setGlow(level, state, 0);
            Ambience.all(server, ModSounds.CORE_HURT.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            Ambience.fx(level, FxPacket.Kind.HURT, state.corePos, 1, 0);
            say(server, "core", "Он здесь... Он во мне. Найдите сердце, пока я ещё держусь!");
            return;
        }
        int[] xz = PATH.get(next);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xz[0], xz[1]);
        BlockPos p = new BlockPos(xz[0], y, xz[1]);
        BlockState here = level.getBlockState(p);
        if (here.isAir() || here.canBeReplaced()) {
            level.setBlock(p, ModBlocks.DARK_ROOT.get().defaultBlockState(), 3);
            state.eventBlocks.add(p.asLong());
        }
        PLACED.add(p);
        if (next % 4 == 0) level.playSound(null, p, ModSounds.ROOT_CREEP.get(), SoundSource.HOSTILE, 1.0F, 0.9F + RANDOM.nextFloat() * 0.2F);
        // A Light Warden holds the Root for two minutes, then burns out.
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -2, -3), p.offset(3, 2, 3))) {
            if (level.getBlockState(q).is(ModBlocks.LIGHT_WARDEN.get())) {
                level.setBlock(q, ModBlocks.LIGHT_BLOCK.get().defaultBlockState(), 3);
                pause = 20 * 120;
                level.sendParticles(ModParticles.LIGHT_MOTE.get(), q.getX() + 0.5, q.getY() + 1, q.getZ() + 0.5, 40, 0.4, 0.6, 0.4, 0.06);
                level.playSound(null, q, ModSounds.ITEM_BEACON.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
                Ambience.fx(level, FxPacket.Kind.LIGHT_RING, q, 6, 64);
                tell(server, "Страж света держит Корень. Две минуты.", ChatFormatting.GOLD);
                break;
            }
        }
    }

    // ------------------------------------------------------------------ Root

    private static void startRoot(MinecraftServer server, WorldState state, ServerLevel level) {
        double a = RANDOM.nextDouble() * Math.PI * 2;
        double dist = state.radius + (keepers <= 1 ? 30 + RANDOM.nextInt(31) : 60 + RANDOM.nextInt(61));
        int hx = (int) Math.floor(state.corePos.getX() + Math.cos(a) * dist);
        int hz = (int) Math.floor(state.corePos.getZ() + Math.sin(a) * dist);
        if (!level.hasChunkAt(new BlockPos(hx, 64, hz))) {
            level.getChunk(hx >> 4, hz >> 4);
        }
        int hy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hx, hz);
        heart = new BlockPos(hx, hy, hz);
        var shaded = ModBlocks.SHADED_STONE.get().defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz <= 5) level.setBlock(heart.offset(dx, -1, dz), shaded, 3);
        }
        level.setBlock(heart, ModBlocks.ROOT_HEART.get().defaultBlockState(), 3);
        state.eventBlocks.add(heart.asLong());
        PATH.clear();
        PLACED.clear();
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double len = Math.hypot(cx - hx, cz - hz);
        int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
        for (int i = 1; i < len - 3; i++) {
            int x = (int) Math.floor(hx + 0.5 + (cx - hx - 0.5) * i / len);
            int z = (int) Math.floor(hz + 0.5 + (cz - hz - 0.5) * i / len);
            if (x == lastX && z == lastZ) continue;
            PATH.add(new int[]{x, z});
            lastX = x;
            lastZ = z;
        }
        stepTimer = 0;
        guarded = false;
        MOBS.clear();
        pause = 0;
        buffer = -1;
        active = Kind.ROOT;
        state.setDirty();
        startBar(server, "Корень Тьмы", BossEvent.BossBarColor.PURPLE);
        Ambience.all(server, ModSounds.EVENT_START.get(), SoundSource.HOSTILE, 0.9F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.DARK_WAVE, heart, (float) dist, 0);
        Cinema.attack(state, level);
        say(server, "darkness", "Я пущу корни прямо в ваше тепло.");
        String dir = dir(state.corePos, heart);
        tell(server, "Корень Тьмы ползёт к Ядру с " + dir + ". Рубите корень, чтобы отбросить его, или уничтожьте сердце "
                + "(~" + (int) dist + " бл. от Ядра, столб душ). Вдоль корня Стена Тьмы пропускает. Страж света задержит его.", ChatFormatting.DARK_PURPLE);
        if (Config.DISCORD_IGNITION.get()) Discord.send("🌑 Ночь: Корень Тьмы ползёт к Ядру.");
    }

    /** For a company the heart has guards; they rise when the first Keeper comes near. Alone there is only the heart. */
    private static void guards(ServerLevel level, WorldState state) {
        if (guarded || keepers <= 1 || level.players().stream().noneMatch(p -> !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(heart)) < 24 * 24)) return;
        guarded = true;
        List<EntityType<? extends DarkMonster>> band = Horde.band(state, Crowd.mobs(Crowd.age(state), keepers, 0, 3, 4, 6), keepers >= 3 && state.stage >= 2);
        for (int i = 0; i < band.size(); i++) {
            double a = i * Math.PI * 2 / band.size();
            DarkMonster m = spawnAtPos(level, state, band.get(i), (int) Math.floor(heart.getX() + 0.5 + Math.cos(a) * 5), (int) Math.floor(heart.getZ() + 0.5 + Math.sin(a) * 5));
            if (m == null) continue;
            MOBS.add(m);
            FightBar.add("root", "Стража Корня", m, heart);
        }
        level.playSound(null, heart, ModSounds.AMBUSH_BURST.get(), SoundSource.HOSTILE, 1.0F, 0.8F);
    }

    static String dir(BlockPos from, BlockPos to) {
        String[] d = {"севера", "северо-востока", "востока", "юго-востока", "юга", "юго-запада", "запада", "северо-запада"};
        double deg = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        return d[Math.floorMod((int) Math.round(deg / 45.0), 8)];
    }

    public static void onRootBroken(ServerLevel level, BlockPos pos) {
        if (suppress || active != Kind.ROOT) return;
        int k = PLACED.indexOf(pos);
        if (k < 0) return;
        WorldState state = WorldState.get(level.getServer());
        suppress = true;
        for (int i = PLACED.size() - 1; i > k; i--) removeEventBlock(level, state, PLACED.get(i));
        suppress = false;
        while (PLACED.size() > k) PLACED.remove(PLACED.size() - 1);
        state.eventBlocks.remove(pos.asLong());
        pause = 20 * Crowd.pick(keepers, 20, 12, 10, 8);
        if (buffer >= 0) {
            buffer = -1;
            CoreManager.setGlow(level, state, Math.max(1, Math.min(4, 1 + state.stage)));
        }
        level.playSound(null, pos, ModSounds.ROOT_CUT.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    static void removeEventBlock(ServerLevel level, WorldState state, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.is(ModBlocks.DARK_ROOT.get()) || s.is(ModBlocks.RIFT.get()) || s.is(ModBlocks.ROOT_HEART.get())) {
            boolean old = suppress;
            suppress = true;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            suppress = old;
        }
        state.eventBlocks.remove(p.asLong());
    }

    public static void onHeartDestroyed(ServerLevel level, BlockPos pos) {
        if (suppress || active != Kind.ROOT || !pos.equals(heart)) return;
        MinecraftServer server = level.getServer();
        WorldState state = WorldState.get(server);
        state.eventBlocks.remove(pos.asLong());
        heart = null;
        level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 60, 0.6, 0.6, 0.6, 0.1);
        net.minecraft.world.level.block.Block.popResource(level, pos, new ItemStack(ModItems.SMOLDERING_EMBER.get(), 4 + RANDOM.nextInt(3)));
        net.minecraft.world.level.block.Block.popResource(level, pos, new ItemStack(ModItems.DARK_SHARD.get(), 2 + RANDOM.nextInt(2)));
        level.playSound(null, pos, ModSounds.WEEPER_DEATH.get(), SoundSource.HOSTILE, 1.5F, 0.6F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, pos, 24, 96);
        won(server);
        say(server, "core", "Он отпустил. Спасибо. Я снова дышу.");
        for (PlayerRecord r : CoreManager.activePlayers(server, state)) Rays.give(server, r, 1, "сердце Корня");
        if (Config.DISCORD_IGNITION.get()) Discord.send("✨ Сердце Корня уничтожено.");
        end(server, state);
    }

    private static void wither(ServerLevel level, WorldState state) {
        suppress = true;
        for (BlockPos p : PLACED) {
            if (level.getBlockState(p).is(ModBlocks.DARK_ROOT.get())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                if (RANDOM.nextInt(6) == 0) level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0.01);
            }
            state.eventBlocks.remove(p.asLong());
        }
        if (heart != null && level.getBlockState(heart).is(ModBlocks.ROOT_HEART.get())) level.setBlock(heart, Blocks.AIR.defaultBlockState(), 3);
        if (heart != null) state.eventBlocks.remove(heart.asLong());
        suppress = false;
        PLACED.clear();
        PATH.clear();
        heart = null;
        state.setDirty();
    }

    /** The Root reached the Core and the buffer ran out: progress loss and a smaller light until morning. */
    private static void coreBitten(MinecraftServer server, WorldState state) {
        double cost = CoreManager.stageCost(server, state);
        state.stagePoints = Math.max(0, state.stagePoints - cost * 0.1);
        dim(state, 0.8);
        Ambience.fx(server.overworld(), FxPacket.Kind.HURT, state.corePos, 1, 0);
        lost(server);
        say(server, "core", "Больно... Я сжимаюсь. До утра мой свет будет меньше.");
        tell(server, "Корень ранил Ядро: −10% искр этого разжигания, свет меньше до рассвета.", ChatFormatting.RED);
        if (Config.DISCORD_IGNITION.get()) Discord.send("⚠ Корень Тьмы добрался до Ядра.");
    }

    /** The Core shines less until morning. */
    static void dim(WorldState state, double part) {
        if (state.nightShrink <= 0) state.nightShrink = state.targetRadius;
        state.targetRadius = Math.max(CoreManager.radii().get(0), state.targetRadius * part);
        state.setDirty();
    }

    /** During a Root the Wall lets Keepers through along the root line. */
    public static boolean allowsPassage(WorldState state, Vec3 p) {
        if (active != Kind.ROOT || heart == null || state.corePos == null) return false;
        double ax = state.corePos.getX() + 0.5, az = state.corePos.getZ() + 0.5;
        double bx = heart.getX() + 0.5, bz = heart.getZ() + 0.5;
        // Room to fight around the heart, not only on the root itself.
        if ((p.x - bx) * (p.x - bx) + (p.z - bz) * (p.z - bz) < 12 * 12) return true;
        double vx = bx - ax, vz = bz - az;
        double t = ((p.x - ax) * vx + (p.z - az) * vz) / (vx * vx + vz * vz);
        if (t < 0 || t > 1.05) return false;
        double cx = ax + vx * t, cz = az + vz * t;
        double dx = p.x - cx, dz = p.z - cz;
        return dx * dx + dz * dz < 7 * 7;
    }

    // ------------------------------------------------------------------ Siege

    private static void startSiege(MinecraftServer server, WorldState state, int age) {
        siegeAge = age;
        waves = Crowd.siegeWaves(siegeAge, keepers);
        wave = 0;
        waveTimer = 15;
        afterLast = 0;
        MOBS.clear();
        active = Kind.SIEGE;
        startBar(server, "Осада Ядра", BossEvent.BossBarColor.RED);
        Ambience.all(server, ModSounds.EVENT_SIEGE.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
        Ambience.fx(server.overworld(), FxPacket.Kind.DARK_WAVE, state.corePos, (float) state.radius, 0);
        Cinema.attack(state, server.overworld());
        say(server, "darkness", "Сегодня мы придём к вашему огню. Все.");
        tell(server, "Осада! Тени пойдут к Ядру волнами. Каждая, что дотронется до Ядра, отнимет немного искр.", ChatFormatting.RED);
        if (Config.DISCORD_IGNITION.get()) Discord.send("🌑 Ночь: Осада Ядра.");
    }

    private static void siegeSecond(MinecraftServer server, WorldState state, ServerLevel level) {
        BlockPos c = state.corePos;
        MOBS.removeIf(m -> !m.isAlive());
        for (DarkMonster m : new ArrayList<>(MOBS)) {
            if (m.getTarget() == null) m.getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 1.1);
            if (m.distanceToSqr(Vec3.atCenterOf(c)) < 3 * 3) {
                state.stagePoints = Math.max(0, state.stagePoints - CoreManager.stageCost(server, state) * (keepers <= 1 ? 0.03 : 0.025));
                state.setDirty();
                level.sendParticles(ParticleTypes.SQUID_INK, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.6, 0.3, 0.03);
                level.playSound(null, c, ModSounds.CORE_HURT.get(), SoundSource.BLOCKS, 0.8F, 1.1F);
                Ambience.fx(level, FxPacket.Kind.HURT, c, 1, 48);
                m.discard();
                MOBS.remove(m);
            }
        }
        if (wave < waves) {
            if (--waveTimer <= 0) {
                wave++;
                waveTimer = 35;
                double a = RANDOM.nextDouble() * Math.PI * 2;
                // Whoever has not been killed yet leaves less room for the next ones.
                int n = Math.min(Crowd.siegeBand(siegeAge, keepers, wave), Crowd.pick(keepers, 12, 20, 26, 32) - MOBS.size());
                int sides = Crowd.siegeSides(siegeAge, keepers, wave), i = 0, came = 0;
                boolean heavy = Crowd.siegeHeavy(siegeAge, keepers, wave, waves);
                for (EntityType<? extends DarkMonster> type : Horde.band(state, n, heavy)) {
                    DarkMonster m = spawnAt(level, state, type, a + i++ % sides * Math.PI * 2 / sides + (RANDOM.nextDouble() - 0.5) * 0.6, state.radius + 3);
                    if (m == null) continue;
                    came++;
                    MOBS.add(m);
                    FightBar.add("siege", "Осада Ядра", m, state.corePos);
                }
                FadedWorld.LOGGER.info("Siege wave {} of {} for {}: {} sent, {} came, sides {}", wave, waves, keepers, n, came, sides);
                if (wave > 1) Ambience.all(server, ModSounds.EVENT_SIEGE.get(), SoundSource.HOSTILE, 0.45F, 1.0F + wave * 0.03F);
                tell(server, "Волна " + wave + "/" + waves + " идёт к Ядру" + (sides > 2 ? " с трёх сторон." : sides > 1 ? " с двух сторон." : "."), ChatFormatting.RED);
            }
        } else {
            afterLast++;
            if (MOBS.isEmpty() || afterLast > Crowd.pick(keepers, 120, 150, 165, 180)) {
                won(server);
                say(server, "core", "Они отступили. Вы удержали меня.");
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    ItemStack reward = new ItemStack(ModItems.SMOLDERING_EMBER.get(), 3);
                    if (!p.getInventory().add(reward)) p.drop(reward, false);
                }
                for (PlayerRecord r : CoreManager.activePlayers(server, state)) Rays.give(server, r, 1, "осада отбита");
                end(server, state);
                return;
            }
        }
        if (bar != null) {
            bar.setName(Component.literal("Тени идут на Ядро · не подпускай их к нему · волна " + wave + " из " + waves + ", теней: " + MOBS.size()));
            bar.setProgress(Math.min(1F, wave / (float) waves));
        }
    }

    static <T extends DarkMonster> T spawnAt(ServerLevel level, WorldState state, EntityType<T> type, double angle, double dist) {
        // At the Wall means behind it: they come out of it, not out of the air in front.
        boolean wall = dist > state.radius && dist < state.radius + 14;
        if (wall) dist = Math.max(dist, state.radius + Shades.BEHIND);
        int x = (int) Math.floor(state.corePos.getX() + 0.5 + Math.cos(angle) * dist);
        int z = (int) Math.floor(state.corePos.getZ() + 0.5 + Math.sin(angle) * dist);
        T m = spawnAtPos(level, state, type, x, z);
        if (m != null && wall) Shades.fromWall(level, state, m);
        return m;
    }

    static <T extends DarkMonster> T spawnAtPos(ServerLevel level, WorldState state, EntityType<T> type, int x, int z) {
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        T m = type.create(level);
        if (m == null) return null;
        BlockPos pos = new BlockPos(x, y, z);
        m.moveTo(x + 0.5, y, z + 0.5, RANDOM.nextFloat() * 360, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
        m.applyDarknessStage(DarknessGrowth.stage(state));
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x + 0.5, y + 1, z + 0.5, 15, 0.3, 0.8, 0.3, 0.02);
        return m;
    }

    // ------------------------------------------------------------------ Split

    private static void startSplit(MinecraftServer server, WorldState state, ServerLevel level) {
        RIFTS.clear();
        RIFT_PROGRESS.clear();
        double a = RANDOM.nextDouble() * Math.PI * 2;
        int count = Crowd.pick(keepers, 1, 2, 2, Crowd.age(state) <= 1 ? 2 : 3);
        for (int i = 0; i < count; i++) {
            double ang = a + i * Math.PI * 2 / count;
            double d = Math.max(6, state.radius * 0.75);
            int x = (int) Math.floor(state.corePos.getX() + 0.5 + Math.cos(ang) * d);
            int z = (int) Math.floor(state.corePos.getZ() + 0.5 + Math.sin(ang) * d);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            // the ground tears, not the top of a tree: step off the trunk
            for (int k = 0; k < 24 && level.getBlockState(new BlockPos(x, y - 1, z)).is(BlockTags.LOGS); k++) {
                x += k % 2 == 0 ? 1 : 0;
                z += k % 2 == 0 ? 0 : 1;
                y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            }
            BlockPos p = new BlockPos(x, y, z);
            level.setBlock(p, ModBlocks.RIFT.get().defaultBlockState(), 3);
            state.eventBlocks.add(p.asLong());
            RIFTS.add(p);
            RIFT_PROGRESS.add(0);
            FadedWorld.LOGGER.info("Split at {} {} {}", x, y, z);
        }
        splitLeft = splitTime = Crowd.pick(keepers, 40, 18, 16, 16) * 60;
        splitAge = 0;
        active = Kind.SPLIT;
        state.setDirty();
        startBar(server, "Раскол", BossEvent.BossBarColor.BLUE);
        Ambience.all(server, ModSounds.EVENT_SPLIT.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
        for (BlockPos r : RIFTS) Ambience.fx(level, FxPacket.Kind.DARK_WAVE, r, 12, 0);
        if (count == 2) say(server, "narrator", "Земля треснула в двух местах сразу. Как будто нарочно, чтобы вы разошлись.");
        StringBuilder where = new StringBuilder();
        for (BlockPos r : RIFTS) where.append(where.isEmpty() ? "" : " и ").append(dir(state.corePos, r));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal("Раскол: " + (count == 1 ? "трещина" : count == 2 ? "две трещины" : "три трещины") + " у края света (с " + where + "). "
                    + "Ищите столб фиолетового света и идите на гул. Постойте рядом " + (count == 1 ? "" : "с каждой ") + "30 секунд, пока не закроется. Время: " + splitTime / 60 + " мин. ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal("[Отказаться]").setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core decline")))));
        }
        if (Config.DISCORD_IGNITION.get()) Discord.send("🌑 Ночь: Раскол.");
    }

    public static void decline(ServerPlayer p) {
        MinecraftServer server = p.server;
        WorldState state = WorldState.get(server);
        if (active != Kind.SPLIT) {
            p.sendSystemMessage(Component.literal("Сейчас не от чего отказываться.").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (splitAge > 120) {
            p.sendSystemMessage(Component.literal("Поздно: трещины уже расходятся.").withStyle(ChatFormatting.GRAY));
            return;
        }
        state.darkSeconds += 600;
        state.setDirty();
        say(server, "darkness", "Не пошли. Мудро. Или трусливо.");
        tell(server, "Раскол отклонён. Тьма стала чуть сильнее.", ChatFormatting.GRAY);
        end(server, state);
    }

    private static void splitSecond(MinecraftServer server, WorldState state, ServerLevel level) {
        splitAge++;
        splitLeft--;
        boolean allSealed = true;
        int closing = 0;
        for (int i = 0; i < RIFTS.size(); i++) {
            BlockPos r = RIFTS.get(i);
            int prog = RIFT_PROGRESS.get(i);
            if (prog >= 30) continue;
            allSealed = false;
            boolean someone = false;
            List<ServerPlayer> there = new java.util.ArrayList<>();
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator()) continue;
                if (beside(p, r)) {
                    someone = true;
                    there.add(p);
                    p.displayClientMessage(Component.literal("Трещина закрывается: " + Math.min(30, prog + 1) + "/30").withStyle(ChatFormatting.AQUA), true);
                } else pull(level, p, r);
            }
            if (someone) {
                prog = Math.min(30, prog + 1);
                // Never past the marks where something happens.
                if (prog < 30 && prog % 8 != 0) prog += Callings.quicker(there);
                RIFT_PROGRESS.set(i, prog);
                if (prog < 30) closing = Math.max(closing, prog);
                EventBlocks.Rift.seal(level, r, prog, 30);
                level.sendParticles(ModParticles.LIGHT_MOTE.get(), r.getX() + 0.5, r.getY() + 1, r.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02);
                if (prog % 8 == 0) {
                    double a = Math.atan2(r.getZ() - state.corePos.getZ(), r.getX() - state.corePos.getX());
                    FightBar.add("split" + i, "Трещина", spawnAt(level, state, ModEntities.WHISPERER.get(), a + (RANDOM.nextDouble() - 0.5) * 0.3, state.radius + 2), r);
                    // A company does not only have to stand there.
                    if (prog % 16 == 8 && keepers > 1) for (EntityType<? extends DarkMonster> type : Horde.band(state, Crowd.mobs(Crowd.age(state), keepers, 0, 1, 2, 2), false)) {
                        DarkMonster m = spawnAt(level, state, type, a + (RANDOM.nextDouble() - 0.5) * 0.5, state.radius + 2);
                        if (m != null) FightBar.add("split" + i, "Трещина", m, r);
                    }
                }
                if (prog >= 30) {
                    removeEventBlock(level, state, r);
                    level.playSound(null, r, ModSounds.EVENT_RIFT_CLOSE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                    Ambience.fx(level, FxPacket.Kind.LIGHT_RING, r, 9, 64);
                    tell(server, "Трещина закрыта.", ChatFormatting.AQUA);
                }
            }
        }
        if (allSealed) {
            FadedWorld.LOGGER.info("Split sealed");
            won(server);
            say(server, "core", "Вы были далеко друг от друга. И всё равно успели.");
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                ItemStack reward = new ItemStack(ModItems.LIGHT_SHARD.get(), 2);
                if (!p.getInventory().add(reward)) p.drop(reward, false);
            }
            for (PlayerRecord r : CoreManager.activePlayers(server, state)) Rays.give(server, r, 1, "Раскол закрыт");
            end(server, state);
            return;
        }
        if (splitLeft <= 0) {
            state.stagePoints = Math.max(0, state.stagePoints - CoreManager.stageCost(server, state) * 0.05);
            state.darkSeconds += 1800;
            state.setDirty();
            lost(server);
            say(server, "darkness", "Не успели. Трещины теперь мои.");
            tell(server, "Раскол не закрыт: −5% искр этого разжигания, Тьма стала сильнее.", ChatFormatting.RED);
            end(server, state);
            return;
        }
        if (bar != null) {
            StringBuilder where = new StringBuilder();
            int open = 0;
            for (int i = 0; i < RIFTS.size(); i++) {
                if (RIFT_PROGRESS.get(i) >= 30) continue;
                where.append(open++ == 0 ? "" : " и ").append(side(state.corePos, RIFTS.get(i)));
            }
            bar.setName(Component.literal(closing > 0 ? "Трещина закрывается · стой рядом: " + closing + " из 30 · " + CoreManager.time(splitLeft)
                    : (open > 1 ? "Трещины к " : "Трещина к ") + where + " от Ядра · " + (open > 1 ? "закрой их: встань у каждой · " : "закрой её: встань рядом · ") + CoreManager.time(splitLeft)));
            bar.setProgress(Math.max(0F, splitLeft / (float) Math.max(1, splitTime)));
        }
    }

    private static String side(BlockPos from, BlockPos to) {
        String[] d = {"северу", "северо-востоку", "востоку", "юго-востоку", "югу", "юго-западу", "западу", "северо-западу"};
        double deg = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        return d[Math.floorMod((int) Math.round(deg / 45.0), 8)];
    }

    /** On a slope a player a few blocks lower still stands beside it. */
    private static boolean beside(ServerPlayer p, BlockPos r) {
        double x = p.getX() - r.getX() - 0.5, z = p.getZ() - r.getZ() - 0.5;
        return x * x + z * z < 3.5 * 3.5 && Math.abs(p.getY() - r.getY()) < 5;
    }

    /** The tear draws in dust from everywhere: whoever looks where it flies knows the way. */
    private static void pull(ServerLevel level, ServerPlayer p, BlockPos r) {
        Vec3 way = Vec3.atCenterOf(r).subtract(p.position()).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 4; i++) {
            level.sendParticles(p, ModParticles.DARK_WISP.get(), false, p.getX() + way.x * 2 + (RANDOM.nextDouble() - 0.5) * 7, p.getY() + 0.3 + RANDOM.nextDouble() * 2,
                    p.getZ() + way.z * 2 + (RANDOM.nextDouble() - 0.5) * 7, 0, way.x, 0.03, way.z, 0.16);
        }
    }

    /** Admin/test: start an event now. */
    public static boolean forceStart(MinecraftServer server, String kind) {
        WorldState state = WorldState.get(server);
        if (active != Kind.NONE || state.corePos == null) return false;
        keepers = Crowd.online(server);
        switch (kind) {
            case "root" -> startRoot(server, state, server.overworld());
            case "siege" -> startSiege(server, state, Crowd.siegeAge(state));
            case "siege1", "siege2", "siege3" -> startSiege(server, state, kind.charAt(5) - '0');
            case "split" -> startSplit(server, state, server.overworld());
            case "counter" -> {
                if (Citadels.startCounterattack(server, state)) active = Kind.COUNTER;
            }
            default -> {
                return false;
            }
        }
        return active != Kind.NONE;
    }

    public static void forceEnd(MinecraftServer server) {
        if (active != Kind.NONE) end(server, WorldState.get(server));
    }

    private NightEvents() {}
}
