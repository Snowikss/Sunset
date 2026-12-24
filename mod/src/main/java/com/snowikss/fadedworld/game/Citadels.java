package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Citadels of Darkness: fortified ruins far beyond the light. A Siege Beacon on the heart starts waves and then a
 * guardian. A retaken Citadel becomes an outpost: the Wall lets Keepers stand there, the Darkness around is cleansed.
 * The first time each Citadel falls it gives one Sphere of Oblivion. The Darkness may come back for it at night.
 */
public final class Citadels {
    private static final Random RANDOM = new Random();
    private static final double[] DIST = {150, 190, 240};
    private static final UUID GUARD_HP = UUID.fromString("9a3e1f52-6c1b-4d0b-8f3e-1b2c3d4e5f60");

    // A running siege (one at a time).
    private static int siegeIndex = -1;
    private static int wave, waves, waveTimer, emptyTimer;
    private static boolean guardianOut;
    private static DarkMonster guardian;
    private static final List<DarkMonster> MOBS = new ArrayList<>();
    private static ServerBossEvent bar;
    // A running counterattack.
    private static int counterIndex = -1, counterLeft;

    public static void clear() {
        siegeIndex = -1;
        counterIndex = -1;
        MOBS.clear();
        guardian = null;
        bar = null;
    }

    private static CompoundTag data(WorldState s, int i) {
        String k = String.valueOf(i);
        if (!s.citadels.contains(k)) s.citadels.put(k, new CompoundTag());
        return s.citadels.getCompound(k);
    }

    public static BlockPos position(ServerLevel level, WorldState state, int i) {
        double base = DarknessWorldgen.hash(level.getSeed(), state.anchor().getX(), 23, state.anchor().getZ()) * Math.PI * 2;
        double a = base + i * Math.PI * 2 / 3 + 0.4;
        return new BlockPos((int) Math.floor(state.anchor().getX() + Math.cos(a) * DIST[i]), 0, (int) Math.floor(state.anchor().getZ() + Math.sin(a) * DIST[i]));
    }

    /** Is this player inside a running siege of a Citadel (for music)? */
    static boolean siegeNear(ServerPlayer p) {
        return siegeIndex >= 0 && bar != null && bar.getPlayers().contains(p);
    }

    /** Everyone taking part in the siege hears it at full volume. */
    private static void playNear(ServerLevel level, BlockPos at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(Vec3.atCenterOf(at)) < 64 * 64) p.playNotifySound(sound, SoundSource.HOSTILE, volume, pitch);
        }
    }

    public static boolean anyTaken(WorldState s) {
        for (int i = 0; i < DIST.length; i++) if (data(s, i).getBoolean("taken")) return true;
        return false;
    }

    static boolean taken(WorldState s, int i) {
        return data(s, i).getBoolean("taken");
    }

    /** Taken at least once: a later loss to a counterattack does not undo what the Keepers did. */
    static boolean everTaken(WorldState s, int i) {
        return data(s, i).getBoolean("sphere") || taken(s, i);
    }

    static int everTaken(WorldState s) {
        int n = 0;
        for (int i = 0; i < DIST.length; i++) if (everTaken(s, i)) n++;
        return n;
    }

    /** The heart, or the place where the Citadel will stand when somebody comes near. */
    static BlockPos whereIs(ServerLevel level, WorldState s, int i) {
        return data(s, i).contains("pos") ? BlockPos.of(data(s, i).getLong("pos")) : position(level, s, i).atY(s.corePos.getY());
    }

    /** While a siege runs its Beacon holds the Wall open around the heart: the fight outlasts a lantern. */
    static boolean beaconLight(WorldState s, Vec3 p) {
        if (siegeIndex < 0) return false;
        BlockPos h = BlockPos.of(data(s, siegeIndex).getLong("pos"));
        double dx = p.x - h.getX() - 0.5, dz = p.z - h.getZ() - 0.5;
        return dx * dx + dz * dz < 24 * 24;
    }

    public static int count() {
        return DIST.length;
    }

    // ------------------------------------------------------------------ building

    public static void tryBuild(ServerLevel level, WorldState state) {
        if (!Config.CITADELS.get()) return;
        for (int i = 0; i < DIST.length; i++) {
            CompoundTag d = data(state, i);
            if (d.getBoolean("built")) continue;
            BlockPos p = position(level, state, i);
            if (!level.hasChunkAt(p.offset(-10, 0, -10)) || !level.hasChunkAt(p.offset(10, 0, 10))
                    || !level.hasChunkAt(p.offset(-10, 0, 10)) || !level.hasChunkAt(p.offset(10, 0, -10))) continue;
            build(level, state, i, p);
        }
    }

    /** Admin/test: build all Citadels whose chunks are loaded, or force-load and build index i. */
    public static BlockPos forceBuild(ServerLevel level, WorldState state, int i) {
        if (data(state, i).getBoolean("built")) return BlockPos.of(data(state, i).getLong("pos"));
        BlockPos p = position(level, state, i);
        level.getChunk(p.getX() >> 4, p.getZ() >> 4);
        build(level, state, i, p);
        return BlockPos.of(data(state, i).getLong("pos"));
    }

    private static void build(ServerLevel l, WorldState state, int i, BlockPos p) {
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        BlockPos o = new BlockPos(p.getX(), y, p.getZ());
        Random rnd = new Random(l.getSeed() ^ (i * 104729L));
        BlockState floor = ModBlocks.SHADED_STONE.get().defaultBlockState();
        BlockState wall = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState cracked = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        try {
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    l.setBlock(o.offset(dx, -1, dz), floor, 2);
                    for (int dd = 2; dd <= 5; dd++) {
                        BlockPos u = o.offset(dx, -dd, dz);
                        if (l.getBlockState(u).isAir() || !l.getFluidState(u).isEmpty()) l.setBlock(u, floor, 2);
                    }
                    for (int dy = 0; dy <= 9; dy++) l.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                    boolean edge = Math.abs(dx) == 7 || Math.abs(dz) == 7;
                    boolean corner = Math.abs(dx) >= 6 && Math.abs(dz) >= 6;
                    if (corner) {
                        int h = 6 + rnd.nextInt(3);
                        for (int dy = 0; dy < h; dy++) l.setBlock(o.offset(dx, dy, dz), rnd.nextFloat() < 0.25 ? cracked : wall, 2);
                    } else if (edge && !(Math.abs(dx) <= 1 || Math.abs(dz) <= 1)) {
                        int h = 2 + rnd.nextInt(3);
                        for (int dy = 0; dy < h; dy++) l.setBlock(o.offset(dx, dy, dz), rnd.nextFloat() < 0.3 ? cracked : wall, 2);
                    }
                }
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) l.setBlock(o.offset(dx, 0, dz), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), 2);
            BlockPos heart = o.above();
            l.setBlock(heart, ModBlocks.CITADEL_HEART.get().defaultBlockState(), 2);
            int[][] lanterns = {{-6, -6}, {6, -6}, {-6, 6}, {6, 6}};
            for (int[] c : lanterns) {
                BlockPos top = o.offset(c[0], 0, c[1]);
                while (!l.getBlockState(top).isAir() && top.getY() < o.getY() + 10) top = top.above();
                l.setBlock(top, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 2);
            }
            for (int k = 0; k < 6; k++) l.setBlock(o.offset(rnd.nextInt(11) - 5, 0, rnd.nextInt(11) - 5), Blocks.COBWEB.defaultBlockState(), 2);
            CompoundTag d = data(state, i);
            d.putBoolean("built", true);
            d.putLong("pos", heart.asLong());
            state.setDirty();
            FadedWorld.LOGGER.info("Built Citadel {} at {}", i, heart);
        } catch (Exception e) {
            FadedWorld.LOGGER.error("Citadel {} failed", i, e);
            data(state, i).putBoolean("built", true);
        }
    }

    private static int indexAt(WorldState state, BlockPos heart) {
        for (int i = 0; i < DIST.length; i++) {
            CompoundTag d = data(state, i);
            if (d.contains("pos") && d.getLong("pos") == heart.asLong()) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ siege

    public static boolean startSiege(ServerPlayer p, BlockPos heart) {
        MinecraftServer server = p.server;
        WorldState state = WorldState.get(server);
        int i = indexAt(state, heart);
        if (i < 0) return false;
        if (siegeIndex >= 0) {
            p.displayClientMessage(Component.literal("Одна осада уже идёт.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        boolean solo = CoreManager.activePlayers(server, state).size() <= 1;
        siegeIndex = i;
        waves = solo ? 3 : 5;
        wave = 0;
        waveTimer = 5;
        emptyTimer = 0;
        guardianOut = false;
        guardian = null;
        MOBS.clear();
        bar = new ServerBossEvent(Component.literal("Осада Цитадели"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        ServerLevel level = p.serverLevel();
        for (ServerPlayer o : level.players()) if (o.distanceToSqr(Vec3.atCenterOf(heart)) < 64 * 64) bar.addPlayer(o);
        playNear(level, heart, ModSounds.EVENT_SIEGE.get(), 1.0F, 0.95F);
        Ambience.fx(level, FxPacket.Kind.DARK_WAVE, heart, 24, 64);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), heart.getX() + 0.5, heart.getY() + 1, heart.getZ() + 0.5, 80, 0.3, 3, 0.3, 0.05);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) Voices.sayTo(o, "darkness", "Вы пришли в мой дом со светом. Тогда держите его крепче.", 120);
        if (Config.DISCORD_IGNITION.get()) Discord.send("⚔ " + p.getGameProfile().getName() + " начал осаду Цитадели Тьмы.");
        return true;
    }

    // ------------------------------------------------------------------ garrison

    /** Shadows that keep each untaken Citadel; they are there whenever a Keeper comes near. */
    private static final java.util.Map<Integer, List<DarkMonster>> GARRISON = new java.util.HashMap<>();
    private static final int NEAR = 44, GONE = 100, REFILL_TICKS = 10 * 60 * 20;

    private static void garrisons(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        for (int i = 0; i < DIST.length; i++) {
            CompoundTag d = data(state, i);
            if (!d.contains("pos")) continue;
            List<DarkMonster> g = GARRISON.computeIfAbsent(i, k -> new ArrayList<>());
            g.removeIf(m -> !m.isAlive());
            if (d.getBoolean("taken")) {
                g.forEach(DarkMonster::discard);
                g.clear();
                continue;
            }
            BlockPos heart = BlockPos.of(d.getLong("pos"));
            double nearest = Double.MAX_VALUE;
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator()) nearest = Math.min(nearest, Math.sqrt(p.distanceToSqr(Vec3.atCenterOf(heart))));
            }
            if (nearest > GONE) {
                // Nobody around: the keep goes quiet. Untouched guards come back next time without a wait.
                if (!g.isEmpty()) {
                    boolean whole = g.stream().allMatch(m -> m.getHealth() >= m.getMaxHealth());
                    g.forEach(DarkMonster::discard);
                    g.clear();
                    if (whole) d.putLong("garrisonAt", 0);
                    state.setDirty();
                }
                continue;
            }
            if (siegeIndex != i && nearest <= NEAR) {
                // The first of them is looked at for longer than the rest.
                for (ServerPlayer p : level.players()) {
                    if (p.isSpectator() || p.distanceToSqr(Vec3.atCenterOf(heart)) > NEAR * NEAR) continue;
                    var seen = state.player(p.getUUID()).seenScenes;
                    if (Cinema.safe(p) || !seen.add("citadel" + i)) continue;
                    Cinema.once(state, List.of(p), "citadel", heart, 170, 100);
                    state.setDirty();
                }
            }
            if (nearest > NEAR || !g.isEmpty() || siegeIndex == i) continue;
            long at = d.getLong("garrisonAt");
            if (at != 0 && now - at < REFILL_TICKS) continue;
            int made = garrison(level, state, i, heart);
            if (made > 0) {
                d.putLong("garrisonAt", now);
                state.setDirty();
            }
        }
    }

    /** Puts the guards around a Citadel's heart: 2 for one Keeper, one more for each other (at most 5). */
    private static int garrison(ServerLevel level, WorldState state, int i, BlockPos heart) {
        int players = Math.max(1, CoreManager.activePlayers(level.getServer(), state).size());
        int n = Math.min(5, 1 + players);
        List<DarkMonster> g = GARRISON.computeIfAbsent(i, k -> new ArrayList<>());
        for (int k = 0; k < n; k++) {
            double a = k * Math.PI * 2 / n + RANDOM.nextDouble() * 0.5;
            int x = (int) Math.floor(heart.getX() + 0.5 + Math.cos(a) * (5 + RANDOM.nextInt(4)));
            int z = (int) Math.floor(heart.getZ() + 0.5 + Math.sin(a) * (5 + RANDOM.nextInt(4)));
            DarkMonster m = k == n - 1 && n >= 3 ? NightEvents.spawnAtPos(level, state, ModEntities.WHISPERER.get(), x, z)
                    : k == 0 && n >= 3 ? NightEvents.spawnAtPos(level, state, ModEntities.GLUTTON.get(), x, z)
                    : NightEvents.spawnAtPos(level, state, ModEntities.WEEPER.get(), x, z);
            if (m != null) g.add(m);
        }
        com.snowikss.fadedworld.FadedWorld.LOGGER.info("Citadel {} garrison: {} guards", i, g.size());
        return g.size();
    }

    /** Server self test: guards for Citadel i as if a Keeper came near. */
    public static String garrisonTest(MinecraftServer server, int i) {
        WorldState state = WorldState.get(server);
        CompoundTag d = data(state, i);
        if (!d.contains("pos")) return "Citadel garrison: citadel " + i + " not built";
        List<DarkMonster> g = GARRISON.computeIfAbsent(i, k -> new ArrayList<>());
        g.forEach(DarkMonster::discard);
        g.clear();
        BlockPos heart = BlockPos.of(d.getLong("pos"));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) server.overworld().getChunk((heart.getX() >> 4) + dx, (heart.getZ() >> 4) + dz);
        int made = garrison(server.overworld(), state, i, heart);
        int alive = (int) g.stream().filter(DarkMonster::isAlive).count();
        g.forEach(DarkMonster::discard);
        g.clear();
        return "Citadel garrison: " + made + " placed, " + alive + " alive";
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (server.overworld().getGameTime() % 40 < 20) garrisons(server, state);
        if (siegeIndex < 0) return;
        ServerLevel level = server.overworld();
        CompoundTag d = data(state, siegeIndex);
        BlockPos heart = BlockPos.of(d.getLong("pos"));
        boolean anyone = false;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (p.distanceToSqr(Vec3.atCenterOf(heart)) < 48 * 48) {
                anyone = true;
                if (bar != null && !bar.getPlayers().contains(p)) bar.addPlayer(p);
            }
        }
        if (!anyone) {
            if (++emptyTimer > 60) {
                failSiege(server, state, level, heart);
                return;
            }
        } else {
            emptyTimer = 0;
        }
        MOBS.removeIf(m -> !m.isAlive());
        if (!guardianOut) {
            if (MOBS.isEmpty() || --waveTimer <= 0) {
                if (wave < waves) {
                    wave++;
                    waveTimer = 90;
                    int n = 2 + wave;
                    for (int k = 0; k < n; k++) {
                        double a = RANDOM.nextDouble() * Math.PI * 2;
                        int x = (int) Math.floor(heart.getX() + Math.cos(a) * (8 + RANDOM.nextInt(4)));
                        int z = (int) Math.floor(heart.getZ() + Math.sin(a) * (8 + RANDOM.nextInt(4)));
                        DarkMonster m = k % 3 == 2 ? NightEvents.spawnAtPos(level, state, ModEntities.WHISPERER.get(), x, z)
                                : NightEvents.spawnAtPos(level, state, ModEntities.WEEPER.get(), x, z);
                        if (m != null) MOBS.add(m);
                        FightBar.add("citadel", "Осада Цитадели", m, heart);
                    }
                } else if (MOBS.isEmpty()) {
                    guardianOut = true;
                    guardian = NightEvents.spawnAtPos(level, state, ModEntities.WEEPER.get(), heart.getX() + 4, heart.getZ());
                    if (guardian != null) {
                        var hp = guardian.getAttribute(Attributes.MAX_HEALTH);
                        if (hp != null) {
                            hp.addPermanentModifier(new AttributeModifier(GUARD_HP, "citadel guardian", 3.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
                            guardian.setHealth(guardian.getMaxHealth());
                        }
                        if (guardian instanceof com.snowikss.fadedworld.entity.WeeperEntity w) w.setGuardian(true);
                        guardian.setCustomName(Component.literal("Страж Цитадели").withStyle(ChatFormatting.DARK_PURPLE));
                        guardian.setCustomNameVisible(true);
                        guardian.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60 * 30, 0, false, false));
                        playNear(level, heart, ModSounds.AMBUSH_BURST.get(), 1.0F, 0.7F);
                        Ambience.fx(level, FxPacket.Kind.RUMBLE, heart, 1.2F, 64);
                    }
                }
            }
            if (bar != null) {
                bar.setName(Component.literal("Осада Цитадели · перебей теней · волна " + wave + " из " + waves + ", осталось: " + MOBS.size()));
                bar.setProgress(Math.min(1F, (wave - (MOBS.isEmpty() ? 0 : 0.5F)) / (waves + 1F)));
            }
        } else {
            if (guardian == null || !guardian.isAlive()) {
                capture(server, state, level, heart);
                return;
            }
            if (bar != null) {
                bar.setName(Component.literal("Страж Цитадели · победи его"));
                bar.setProgress(guardian.getHealth() / guardian.getMaxHealth());
            }
        }
    }

    private static void failSiege(MinecraftServer server, WorldState state, ServerLevel level, BlockPos heart) {
        for (DarkMonster m : MOBS) m.discard();
        if (guardian != null) guardian.discard();
        Block.popResource(level, heart.above(), new ItemStack(ModItems.SIEGE_BEACON.get()));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal("Осада Цитадели сорвана: рядом никого не осталось. Маяк остался у сердца.").withStyle(ChatFormatting.GRAY));
        }
        stopSiege();
    }

    private static void stopSiege() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        siegeIndex = -1;
        MOBS.clear();
        guardian = null;
    }

    private static void capture(MinecraftServer server, WorldState state, ServerLevel level, BlockPos heart) {
        CompoundTag d = data(state, siegeIndex);
        d.putBoolean("taken", true);
        level.setBlock(heart, ModBlocks.LIGHT_BEACON.get().defaultBlockState().setValue(LightBeaconBlock.TIER, 3), 3);
        cleanse(level, heart, 18);
        Ambience.all(server, ModSounds.EVENT_CITADEL_TAKEN.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, heart, 36, 128);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), heart.getX() + 0.5, heart.getY() + 1, heart.getZ() + 0.5, 200, 2, 4, 2, 0.1);
        boolean first = !d.getBoolean("sphere");
        d.putBoolean("sphere", true);
        Quests.done(server, "goal_citadel" + siegeIndex, "Цитадель Тьмы");
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(heart)) < 64 * 64) here.add(p);
        // Everyone who was there gets a full reward, not one heap for the quickest.
        for (int i = 0; i < Math.max(1, here.size()); i++) {
            List<ItemStack> reward = new ArrayList<>(List.of(new ItemStack(ModItems.LIGHT_SHARD.get(), 6), new ItemStack(ModItems.STAR_GLASS.get(), 1 + RANDOM.nextInt(2)), Relics.randomRelic(RANDOM)));
            if (first) reward.addAll(List.of(new ItemStack(ModItems.SPHERE.get()), new ItemStack(ModItems.WISP_CROWN.get())));
            for (ItemStack it : reward) {
                if (here.isEmpty()) Block.popResource(level, heart.above(), it);
                else LootChests.give(here.get(i), it);
            }
        }
        for (PlayerRecord r : CoreManager.activePlayers(server, state)) {
            ServerPlayer p = server.getPlayerList().getPlayer(r.id);
            if (p != null && p.distanceToSqr(Vec3.atCenterOf(heart)) < 64 * 64) Rays.give(server, r, 2, "Цитадель отбита");
        }
        state.addJournal("Цитадель Тьмы №" + (siegeIndex + 1) + " отбита.");
        state.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Voices.sayTo(p, "narrator", "Ещё одна крепость пала. Свет поселился там, где его не ждали.", 120);
        if (first && state.phase == com.snowikss.fadedworld.data.Phase.GATHERING) CoreManager.afterChange(server, state);
        if (first && Path.complete(state)) Scheduler.later(200, () -> Path.milestone(server, state));
        if (Config.DISCORD_IGNITION.get()) Discord.send("🏰 Цитадель Тьмы отбита! Теперь это аванпост света.");
        stopSiege();
    }

    private static void cleanse(ServerLevel level, BlockPos c, int r) {
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -4, -r), c.offset(r, 4, r))) {
            if (q.distSqr(c) > r * r) continue;
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof DarknessBlock db) level.setBlock(q, db.cleanState(), 2);
            else if (Blight.is(s)) Blight.heal(level, q.immutable(), s);
        }
    }

    /** Retaken Citadels are outposts: the Wall lets Keepers stand there. */
    public static boolean inOutpost(WorldState state, Vec3 p) {
        for (int i = 0; i < DIST.length; i++) {
            CompoundTag d = data(state, i);
            if (!d.getBoolean("taken") || !d.contains("pos")) continue;
            BlockPos h = BlockPos.of(d.getLong("pos"));
            double dx = p.x - h.getX() - 0.5, dz = p.z - h.getZ() - 0.5;
            if (dx * dx + dz * dz < 24 * 24) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ counterattack

    public static boolean startCounterattack(MinecraftServer server, WorldState state) {
        List<Integer> taken = new ArrayList<>();
        for (int i = 0; i < DIST.length; i++) if (data(state, i).getBoolean("taken")) taken.add(i);
        if (taken.isEmpty()) return false;
        counterIndex = taken.get(RANDOM.nextInt(taken.size()));
        counterLeft = 180;
        Ambience.all(server, ModSounds.EVENT_START.get(), SoundSource.HOSTILE, 0.9F, 1.0F);
        String dir = "";
        BlockPos h = BlockPos.of(data(state, counterIndex).getLong("pos"));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Voices.sayTo(p, "darkness", "Вы думали, я забыла свой дом?", 100);
            p.sendSystemMessage(Component.literal("Тьма идёт отбивать аванпост (" + h.getX() + ", " + h.getZ() + "). Будьте рядом через 3 минуты, или он снова станет Цитаделью.")
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }
        if (Config.DISCORD_IGNITION.get()) Discord.send("🌑 Ночь: Тьма контратакует аванпост.");
        return true;
    }

    /** Returns false when the counterattack is over. */
    public static boolean counterSecond(MinecraftServer server, WorldState state) {
        if (counterIndex < 0) return false;
        ServerLevel level = server.overworld();
        CompoundTag d = data(state, counterIndex);
        BlockPos h = BlockPos.of(d.getLong("pos"));
        counterLeft--;
        if (counterLeft % 30 == 0 && counterLeft > 0) {
            for (int k = 0; k < 3; k++) {
                double a = RANDOM.nextDouble() * Math.PI * 2;
                FightBar.add("counter", "Контратака Тьмы", NightEvents.spawnAtPos(level, state, ModEntities.WEEPER.get(), (int) (h.getX() + Math.cos(a) * 12), (int) (h.getZ() + Math.sin(a) * 12)), h);
            }
        }
        if (counterLeft > 0) return true;
        boolean defended = false;
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(Vec3.atCenterOf(h)) < 32 * 32) defended = true;
        Ambience.all(server, defended ? ModSounds.EVENT_WON.get() : ModSounds.EVENT_LOST.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
        if (defended) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.literal("Аванпост удержан.").withStyle(ChatFormatting.GOLD));
                ItemStack reward = new ItemStack(ModItems.SMOLDERING_EMBER.get(), 4);
                if (!p.getInventory().add(reward)) p.drop(reward, false);
            }
        } else {
            d.putBoolean("taken", false);
            if (level.isLoaded(h)) level.setBlock(h, ModBlocks.CITADEL_HEART.get().defaultBlockState(), 3);
            state.setDirty();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.literal("Аванпост пал. Цитадель снова принадлежит Тьме (Сферы там больше нет).").withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
        counterIndex = -1;
        return false;
    }

    private Citadels() {}
}
