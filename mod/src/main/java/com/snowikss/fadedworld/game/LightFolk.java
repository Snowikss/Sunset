package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.CandlerEntity;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.GuideEntity;
import com.snowikss.fadedworld.entity.LightDweller;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** SPOILERS. Two rare guests that carry light: when they come, what they give, and the light one may walk in. */
public final class LightFolk {
    private static final Random RANDOM = new Random();
    private static final int FIRST_GUIDE = 20 * 60, NEXT_GUIDE = 55 * 60, FIRST_CANDLER = 12 * 60, NEXT_CANDLER = 45 * 60;
    private static GuideEntity guide;
    private static CandlerEntity candler;
    /** Seconds for which somebody has been holding a candle while the Candler is not there. */
    private static int missed;

    /** The one who is here now, or null. */
    static CandlerEntity candler() {
        return candler == null || candler.isRemoved() ? null : candler;
    }

    static GuideEntity guide() {
        return guide == null || guide.isRemoved() ? null : guide;
    }

    static void clear() {
        missed = 0;
        guide = null;
        candler = null;
    }

    /** Before the world is saved: they are not saved, so the light they stand in must not be either. */
    public static void stopping() {
        if (guide != null) guide.discard();
        if (candler != null) candler.discard();
        clear();
    }

    public static Component quiet(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GOLD);
    }

    // ------------------------------------------------------------------ when they come

    static void everySecond(MinecraftServer server, WorldState state) {
        if (guide != null && guide.isRemoved()) guide = null;
        if (candler != null && candler.isRemoved()) candler = null;
        boolean owed = owed(server);
        missed = owed && candler == null ? missed + 1 : 0;
        if (!state.phase.calm() || server.getPlayerList().getPlayers().isEmpty()) return;
        ServerLevel level = server.overworld();
        long t = level.getDayTime() % 24000;
        int g = state.lights.contains("guide") ? state.lights.getInt("guide") : FIRST_GUIDE;
        int c = state.lights.contains("candler") ? state.lights.getInt("candler") : FIRST_CANDLER;
        if (g > 0) state.lights.putInt("guide", --g);
        if (c > 0) state.lights.putInt("candler", --c);
        if (NightEvents.isActive()) return;
        if (missed >= 15) {
            back(level, state);
            return;
        }
        if (guide != null || candler != null) return;
        if (g <= 0 && state.stage >= 1 && t > 500 && t < 9000) {
            ServerPlayer p = someone(level, state);
            if (p != null && (guide = come(level, state, p, ModEntities.GUIDE.get())) != null) state.lights.putInt("guide", later(NEXT_GUIDE));
        } else if (c <= 0 && t > 12300 && t < 15000) {
            ServerPlayer p = someone(level, state);
            if (p != null && (candler = come(level, state, p, ModEntities.CANDLER.get())) != null) {
                state.lights.remove("given");
                settled(state);
                state.lights.putInt("candler", later(NEXT_CANDLER));
            }
        }
    }

    // ------------------------------------------------------------------ whoever has a candle finds the Candler

    /** Somebody in the game carries a candle of his. */
    public static boolean owed(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().anyMatch(StrangeCandleItem::has);
    }

    /** He comes back by himself, at any hour, to the side of the light where he sat. */
    private static void back(ServerLevel level, WorldState state) {
        missed = 0;
        ServerPlayer holder = level.getServer().getPlayerList().getPlayers().stream().filter(StrangeCandleItem::has).findFirst().orElse(null);
        if (holder == null) return;
        double angle = state.lights.contains("seat") ? state.lights.getDouble("seat")
                : Math.atan2(holder.getZ() - state.corePos.getZ() - 0.5, holder.getX() - state.corePos.getX() - 0.5);
        candler = come(level, state, angle, 0.1, ModEntities.CANDLER.get(), "У Стены показались огоньки.");
        if (candler != null) settled(state);
    }

    private static void settled(WorldState state) {
        candler.setCandles(3 + state.lights.getInt("kept") % 7);
        state.lights.putDouble("seat", Math.atan2(candler.getZ() - state.corePos.getZ() - 0.5, candler.getX() - state.corePos.getX() - 0.5));
        state.setDirty();
    }

    public static boolean isThere() {
        return candler != null && !candler.isRemoved();
    }

    /** Where he sits, or will sit when he is back; null before his first visit. */
    public static Vec3 seat(ServerLevel level) {
        WorldState state = WorldState.get(level.getServer());
        if (candler != null && !candler.isRemoved()) return candler.position();
        if (state.corePos == null || !state.lights.contains("seat")) return null;
        double a = state.lights.getDouble("seat"), d = Math.max(2, state.radius - 6);
        int x = (int) Math.floor(state.corePos.getX() + 0.5 + Math.cos(a) * d), z = (int) Math.floor(state.corePos.getZ() + 0.5 + Math.sin(a) * d);
        int y = level.hasChunkAt(new BlockPos(x, 64, z)) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : state.corePos.getY();
        return new Vec3(x + 0.5, y, z + 0.5);
    }

    /** One candle for everybody each time he comes on his own. False if this player already had it. */
    public static boolean give(ServerPlayer p, boolean really) {
        WorldState state = WorldState.get(p.server);
        CompoundTag given = state.lights.getCompound("given");
        if (given.contains(p.getStringUUID())) return false;
        if (really) {
            given.putBoolean(p.getStringUUID(), true);
            state.lights.put("given", given);
            state.setDirty();
        }
        return true;
    }

    private static int later(int seconds) {
        return (int) (seconds * (0.8 + RANDOM.nextDouble() * 0.5));
    }

    static ServerPlayer someone(ServerLevel level, WorldState state) {
        List<ServerPlayer> in = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || Border.distToCenter(state, p.position()) > state.radius) continue;
            if (p.getY() > level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) - 8) in.add(p);
        }
        return in.isEmpty() ? null : in.get(RANDOM.nextInt(in.size()));
    }

    /** Out of the Wall, on the side of the player; a clear ringing tells where. */
    private static <T extends LightDweller> T come(ServerLevel level, WorldState state, ServerPlayer p, EntityType<T> type) {
        return come(level, state, p, type, type == ModEntities.GUIDE.get() ? "Где-то у Стены звенит стекло." : "У Стены показались огоньки.");
    }

    static <T extends LightDweller> T come(ServerLevel level, WorldState state, ServerPlayer p, EntityType<T> type, String said) {
        return come(level, state, Math.atan2(p.getZ() - state.corePos.getZ() - 0.5, p.getX() - state.corePos.getX() - 0.5), 0.8, type, said);
    }

    private static <T extends LightDweller> T come(ServerLevel level, WorldState state, double base, double spread, EntityType<T> type, String said) {
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        for (int i = 0; i < 10; i++) {
            double a = base + (RANDOM.nextDouble() - 0.5) * (spread + i * 0.3), d = state.radius + Shades.BEHIND;
            int x = (int) Math.floor(cx + Math.cos(a) * d), z = (int) Math.floor(cz + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) continue;
            T m = type.create(level);
            if (m == null) return null;
            m.moveTo(x + 0.5, y, z + 0.5, (float) Math.toDegrees(a) + 90, 0);
            level.addFreshEntity(m);
            BlockPos at = BlockPos.containing(cx + Math.cos(a) * state.radius, y, cz + Math.sin(a) * state.radius);
            Ambience.fx(level, FxPacket.Kind.WALL_STIR, at, 6, 96);
            for (ServerPlayer o : level.players()) {
                if (o.distanceToSqr(m) < 96 * 96) o.displayClientMessage(quiet(said), true);
            }
            level.playSound(null, at, ModSounds.GUIDE_CHIME.get(), SoundSource.NEUTRAL, 3, 1);
            return m;
        }
        return null;
    }

    public static String call(ServerPlayer p, boolean big) {
        WorldState state = WorldState.get(p.server);
        stopping();
        if (big) guide = come(p.serverLevel(), state, p, ModEntities.GUIDE.get());
        else if ((candler = come(p.serverLevel(), state, p, ModEntities.CANDLER.get())) != null) {
            state.lights.remove("given");
            settled(state);
        }
        return "Призвано за границей света.";
    }

    // ------------------------------------------------------------------ the light one walks in

    /** Beyond the Wall, but in the light of the Guide. */
    static boolean allows(Vec3 at) {
        return guide != null && guide.covers(at);
    }

    /** Fell behind the Guide: pulled after it, not hurt. False when it is not about them. */
    static boolean hold(WorldState state, ServerPlayer p) {
        if (guide == null || !guide.travelling() || Border.distToCenter(state, p.position()) <= state.radius) return false;
        Vec3 to = guide.position().subtract(p.position()).multiply(1, 0, 1);
        double d = to.length();
        if (d <= guide.reach() || d > guide.reach() + 14 || guide.lit() == 0) return false;
        Vec3 v = p.getDeltaMovement(), pull = to.scale(0.16 / d);
        // A step or a stone in the way: up and over it.
        boolean step = p.onGround() && !p.level().noCollision(p, p.getBoundingBox().move(to.scale(0.5 / d)));
        p.setDeltaMovement(v.x * 0.5 + pull.x, step ? 0.45 : v.y, v.z * 0.5 + pull.z);
        p.hurtMarked = true;
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false));
        p.displayClientMessage(quiet("Ты вышел из света. Держись рядом с ним."), true);
        return true;
    }

    /** Where the Guide goes: straight out from the Core, on the side with the most solid and even ground. */
    public static Vec3 goal(ServerLevel level, WorldState state, GuideEntity g, double beyond) {
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5, base = Math.atan2(g.getZ() - cz, g.getX() - cx);
        Vec3 best = null;
        double bestCost = 1e9;
        for (int i = 0; i < 7; i++) {
            double a = base + (i - 3) * 0.3, cost = Math.abs(i - 3) * 2, far = 0;
            int last = Integer.MIN_VALUE;
            for (double d = state.radius; d <= state.radius + beyond; d += 4) {
                int x = (int) Math.floor(cx + Math.cos(a) * d), z = (int) Math.floor(cz + Math.sin(a) * d);
                if (!level.hasChunkAt(new BlockPos(x, 64, z))) break;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) cost += 8;
                if (last != Integer.MIN_VALUE) cost += Math.max(0, Math.abs(y - last) - 2);
                last = y;
                far = d;
            }
            if (far < state.radius + 12) continue;
            cost += (state.radius + beyond - far) * 0.5;
            if (cost < bestCost) {
                bestCost = cost;
                best = new Vec3(cx + Math.cos(a) * far, g.getY(), cz + Math.sin(a) * far);
            }
        }
        return best != null ? best : new Vec3(cx + Math.cos(base) * (state.radius + 12), g.getY(), cz + Math.sin(base) * (state.radius + 12));
    }

    /** Light ore rises under its feet. Only wild ground is changed, also under trees, bamboo and shallow water. */
    public static int unearth(ServerLevel level, BlockPos at, int n) {
        int done = 0;
        for (int i = 0; i < n * 14 && done < n; i++) {
            int r = 3 + i / (n * 5);       // a wider search where there is little ground
            BlockPos top = earth(level, at.getX() + RANDOM.nextInt(2 * r + 1) - r, at.getY(), at.getZ() + RANDOM.nextInt(2 * r + 1) - r);
            if (top == null) continue;
            BlockPos p = top.below(done < 2 ? 0 : RANDOM.nextInt(3));
            if (!wild(level, p)) continue;
            level.setBlock(p, ModBlocks.LIGHT_ORE.get().defaultBlockState(), 3);
            done++;
        }
        return done;
    }

    /** The upper block of the ground near this height; what grows on it is looked through. */
    private static BlockPos earth(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Math.min(y + 5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z)), z);
        for (int low = Math.max(level.getMinBuildHeight(), y - 40); p.getY() > low; p.move(0, -1, 0)) {
            if (wild(level, p)) return p.immutable();
            BlockState s = level.getBlockState(p);
            if (s.blocksMotion() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.is(Blocks.BAMBOO) && !s.is(Blocks.CACTUS) && !s.is(Blocks.MUSHROOM_STEM)
                    && !s.is(Blocks.RED_MUSHROOM_BLOCK) && !s.is(Blocks.BROWN_MUSHROOM_BLOCK) && !s.is(Blocks.ICE)) return null;       // somebody's floor or roof
        }
        return null;
    }

    static boolean wild(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(ModBlocks.SHADED_STONE.get()) || s.getBlock() instanceof DarknessBlock
                || s.getBlock() instanceof BlightBlocks.Ground<?> || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SANDSTONE) || s.is(Blocks.TERRACOTTA)
                || s.is(BlockTags.TERRACOTTA);
    }

    /** High in the air: ground under a wood and under bamboo gives ore, a plank floor gives none. */
    private static String unearthTest(ServerLevel level, BlockPos near) {
        BlockPos b = new BlockPos(near.getX(), 240, near.getZ());
        int[] found = new int[2];
        for (int k = 0; k < 2; k++) {
            for (BlockPos q : BlockPos.betweenClosed(b.offset(-6, 0, -6), b.offset(6, 7, 6))) {
                boolean stem = (q.getX() + q.getZ()) % 2 == 0;
                level.setBlock(q, (k == 1 ? q.getY() == b.getY() ? Blocks.OAK_PLANKS : Blocks.AIR : q.getY() < b.getY() + 3 ? Blocks.DIRT : stem ? Blocks.JUNGLE_LOG : Blocks.BAMBOO).defaultBlockState(), 18);
            }
            found[k] = unearth(level, b.above(k == 0 ? 8 : 1), 12);
        }
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-6, 0, -6), b.offset(6, 7, 6))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 18);
        return "under trees " + found[0] + ", in a floor " + found[1];
    }

    /** A shadow some way off to the side of the Guide. */
    public static DarkMonster ambush(ServerLevel level, WorldState state, GuideEntity g, int i) {
        double a = Math.toRadians(g.getYRot()) + (i % 2 == 0 ? 0.6 : 2.5) + RANDOM.nextDouble() * 0.6;
        EntityType<? extends DarkMonster> type = state.stage >= 2 && RANDOM.nextBoolean() ? Horde.one(state) : ModEntities.WHISPERER.get();
        int x = (int) Math.floor(g.getX() + Math.cos(a) * 15), z = (int) Math.floor(g.getZ() + Math.sin(a) * 15);
        return NightEvents.spawnAtPos(level, state, type, x, z);
    }

    // ------------------------------------------------------------------ gifts

    /** Everybody gets their own; nobody else can pick it up. */
    public static void gift(ServerPlayer p, String table, Vec3 at) {
        ServerLevel level = p.serverLevel();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.GIFT);
        for (ItemStack s : p.server.getLootData().getLootTable(FadedWorld.id("gifts/" + table)).getRandomItems(params)) {
            ItemEntity e = new ItemEntity(level, at.x, at.y, at.z, s);
            Vec3 to = p.position().subtract(at).multiply(1, 0, 1);
            e.setDeltaMovement(to.scale(0.09 / Math.max(1, to.length())).add(0, 0.25, 0));
            e.setTarget(p.getUUID());
            e.setDefaultPickUpDelay();
            level.addFreshEntity(e);
        }
    }

    public static void ray(ServerPlayer p, String why) {
        Rays.give(p.server, WorldState.get(p.server).player(p.getUUID()), 1, why);
    }

    /** A candle carried to the end: it goes on the Candler's back. */
    public static void kept(ServerPlayer p, CandlerEntity c) {
        WorldState state = WorldState.get(p.server);
        int kept = state.lights.getInt("kept") + 1;
        state.lights.putInt("kept", kept);
        state.setDirty();
        c.setCandles(3 + (kept - 1) % 7 + 1);
        Quests.done(p.server, "candle", "Свечник");
        gift(p, "candler", c.position().add(0, 1.2, 0));
        ray(p, "чужая свеча догорела");
        p.displayClientMessage(quiet("Он ставит огарок себе на спину, к остальным. Им больше не страшно."), true);
        if (kept % 7 == 0) ray(p, "на его спине больше нет места");
    }

    /** Somebody has seen the small flame. */
    static void visit(ServerPlayer p, WorldState state) {
        if (Border.distToCenter(state, p.position()) > state.radius) return;
        EntityType<? extends DarkMonster> type = RANDOM.nextInt(3) == 0 ? ModEntities.FOLDED.get() : ModEntities.WHISPERER.get();
        DarkMonster m = FearDirector.spawnNear(p.serverLevel(), state, p, type, 0, 0.4);
        if (m == null) return;
        m.setWary(true);
        m.setTarget(p);
    }

    // ------------------------------------------------------------------ tests

    /** Server test without players: the Guide goes out, digs and comes back alone, then the Candler comes and leaves. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        stopping();
        GuideEntity g = ModEntities.GUIDE.get().create(level);
        double a = 0.7, d = state.radius - 6;
        int x = (int) Math.floor(state.corePos.getX() + Math.cos(a) * d), z = (int) Math.floor(state.corePos.getZ() + Math.sin(a) * d);
        g.moveTo(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 0, 0);
        level.addFreshEntity(g);
        g.unattended = true;
        g.rush();
        guide = g;
        watch(state, g, 0, 0, 0);
        return "Lights: test started, " + unearthTest(level, state.corePos);
    }

    private static void watch(WorldState state, GuideEntity g, int t, double far, int digAt) {
        Scheduler.later(10, () -> {
            double d = Border.distToCenter(state, g.position()) - state.radius;
            double f = Math.max(far, d);
            int dig = digAt == 0 && g.step() == GuideEntity.Step.DIG ? t : digAt;
            boolean over = g.isRemoved() || g.step() == GuideEntity.Step.LEAVE;
            if (!over && t < 20 * 240) {
                watch(state, g, t + 10, f, dig);
                return;
            }
            FadedWorld.LOGGER.info("Lights: guide went {} blocks beyond the Wall, there after {} s, found {}, back {} after {} s, light left behind {}", Math.round(f), dig / 20, g.found,
                    g.step() == GuideEntity.Step.LEAVE && d < 0, t / 20, leftover(g));
        });
    }

    private static boolean leftover(GuideEntity g) {
        BlockPos at = g.blockPosition();
        ServerLevel level = (ServerLevel) g.level();
        g.discard();
        return com.snowikss.fadedworld.entity.LightDweller.leftover(level, at);     // the Surveyor may stand near with a light of its own
    }

    /** For tests: this one is the Guide whose light counts. */
    public static void use(GuideEntity g) {
        guide = g;
    }

    private LightFolk() {}
}
