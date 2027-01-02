package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.KnockerEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * SPOILERS. Who comes: mixed bands for every event, shadows that find those who walk beyond the Wall,
 * and the one who meets people deep underground.
 */
public final class Horde {
    private static final Random RANDOM = new Random();
    private static final Map<UUID, Double> WILD = new HashMap<>(), DEEP = new HashMap<>();

    static void clear() {
        WILD.clear();
        DEEP.clear();
    }

    // ------------------------------------------------------------------ who

    /** Everybody who really fights and may come at this time of the game, in a random order. The Glutton is asked for separately. */
    private static List<EntityType<? extends DarkMonster>> kinds(WorldState state) {
        List<EntityType<? extends DarkMonster>> all = new ArrayList<>(List.of(ModEntities.WEEPER.get(), ModEntities.SKULKER.get(), ModEntities.DUSTLING.get()));
        if (state.stage >= 1) all.add(ModEntities.SOOTER.get());
        Collections.shuffle(all, RANDOM);
        return all;
    }

    /** A band of n: no kind comes a second time before all the others have come. With heavy, one of them is a Glutton. */
    public static List<EntityType<? extends DarkMonster>> band(WorldState state, int n, boolean heavy) {
        List<EntityType<? extends DarkMonster>> out = new ArrayList<>(), left = new ArrayList<>();
        if (heavy && n > 0) out.add(ModEntities.GLUTTON.get());
        while (out.size() < n) {
            if (left.isEmpty()) left.addAll(kinds(state));
            out.add(left.remove(0));
        }
        return out;
    }

    public static EntityType<? extends DarkMonster> one(WorldState state) {
        return kinds(state).get(0);
    }

    /** For a fight that sends them one at a time: rather somebody who is not there yet. */
    static EntityType<? extends DarkMonster> other(WorldState state, List<? extends DarkMonster> there) {
        List<EntityType<? extends DarkMonster>> all = kinds(state);
        for (EntityType<? extends DarkMonster> t : all) if (there.stream().noneMatch(m -> m.getType() == t)) return t;
        return all.get(0);
    }

    static int around(ServerLevel level, ServerPlayer p, double r) {
        return level.getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(r, 24, r), m -> m.isAlive() && !m.isHarmless()).size();
    }

    // ------------------------------------------------------------------ beyond the Wall and underground

    /** Something is going on already: nobody else joins in. */
    static boolean busy(WorldState state, ServerPlayer p) {
        return NightEvents.isActive() || !Happenings.idle() || Holds.holding(p) || Quiet.calm(state, p) || LightFolk.allows(p.position()) || Citadels.inOutpost(state, p.position());
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.phase.ordinal() < Phase.GATHERING.ordinal()) return;
        ServerLevel level = server.overworld();
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || Rescue.isFallen(p.getUUID()) || Memory.isMemory(p.level())) continue;
            if (Config.MINE_GUEST.get() > 0) deep(level, state, p);
            if (Config.WILD_SHADOWS.get()) wild(level, state, p);
        }
    }

    private static void wild(ServerLevel level, WorldState state, ServerPlayer p) {
        if (Border.distToCenter(state, p.position()) < state.radius + 8) {
            WILD.compute(p.getUUID(), (k, v) -> v == null ? 25.0 : Math.max(v, 25));     // some peace at first
            return;
        }
        double left = WILD.merge(p.getUUID(), -1.0, Double::sum);
        if (left > 0) return;
        long company = level.players().stream().filter(o -> !o.isSpectator() && o.distanceToSqr(p) < 32 * 32).count();
        // Alone on the server nothing changes; with friends online the dark is dangerous also for the one who walks there without them.
        int keepers = Crowd.online(level.getServer()), beside = Crowd.of((int) company), age = Crowd.age(state);
        int cap = keepers <= 1 ? 3 : Crowd.mobs(age, Math.max(2, beside), 3, beside <= 1 ? 4 : 7, 9, 11);
        int there = around(level, p, 40);
        if (busy(state, p) || there >= cap) {
            WILD.put(p.getUUID(), 15.0);
            return;
        }
        int n = Math.min(cap - there, 1 + (RANDOM.nextInt(level.isNight() ? 2 : 3) == 0 ? 1 : 0) + Math.min(age <= 1 ? 1 : 2, beside - 1));
        boolean heavy = level.isNight() && state.stage >= 1 && RANDOM.nextInt(keepers <= 1 || age < 3 ? 7 : 5) == 0 && level.getEntities(ModEntities.GLUTTON.get(), p.getBoundingBox().inflate(64), DarkMonster::isAlive).isEmpty();
        int came = 0;
        for (EntityType<? extends DarkMonster> t : band(state, n, heavy)) if (stalk(level, state, p, t) != null) came++;
        double wait = (level.isNight() ? Config.WILD_SHADOWS_NIGHT.get() : Config.WILD_SHADOWS_DAY.get()) * (0.7 + RANDOM.nextDouble() * 0.6);
        WILD.put(p.getUUID(), came == 0 ? 10.0 : wait * (age <= 1 ? Crowd.pick(keepers, 125, 90, 82, 75) : age == 2 ? Crowd.pick(keepers, 125, 75, 68, 62) : Crowd.pick(keepers, 125, 60, 55, 50)) / 100);
        if (came > 0) FadedWorld.LOGGER.debug("Horde: {} after {}", came, p.getGameProfile().getName());
    }

    /** A shadow rises some way off, where the player is not looking, and comes. */
    static DarkMonster stalk(ServerLevel level, WorldState state, ServerPlayer p, EntityType<? extends DarkMonster> type) {
        for (int i = 0; i < 30; i++) {
            double a = Math.toRadians(p.getYRot() + 90 + 180) + RANDOM.nextGaussian() * (0.7 + i * 0.06), d = 18 + RANDOM.nextInt(12);
            BlockPos at = foot(level, floor(p.getX() + Math.cos(a) * d), p.getBlockY(), floor(p.getZ() + Math.sin(a) * d), type, !level.canSeeSky(p.blockPosition()));
            if (at == null) continue;
            Vec3 v = Vec3.atBottomCenterOf(at);
            if (Border.distToCenter(state, v) < state.radius + 6 || Quiet.allows(state, v) || Citadels.inOutpost(state, v) || Holds.near(level, at, 3)) continue;
            if (level.players().stream().anyMatch(o -> !o.isSpectator() && o.distanceToSqr(v) < 14 * 14)) continue;
            DarkMonster m = type.create(level);
            if (m == null) return null;
            m.moveTo(v.x, v.y, v.z, RANDOM.nextFloat() * 360, 0);
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            m.applyDarknessStage(DarknessGrowth.stage(state));
            if (m instanceof com.snowikss.fadedworld.entity.GluttonEntity g && RANDOM.nextInt(5) == 0) g.setCoward();
            level.addFreshEntity(m);
            level.sendParticles(ModParticles.DARK_WISP.get(), v.x, v.y + 0.8, v.z, 25, 0.4, 0.7, 0.4, 0.02);
            if (m.canAttack(p)) m.setTarget(p);
            else m.getNavigation().moveTo(p, 0.8);      // it does not see who carries the Dark lantern, but it comes to have a look
            return m;
        }
        return null;
    }

    private static int floor(double v) {
        return net.minecraft.util.Mth.floor(v);
    }

    /** Solid ground with room above it: the surface, or in a cave about as deep as y. */
    static BlockPos foot(ServerLevel level, int x, int y, int z, EntityType<?> type, boolean cave) {
        if (!level.hasChunkAt(new BlockPos(x, y, z))) return null;
        int from = cave ? y + 5 : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        for (int k = from; k >= (cave ? y - 6 : from); k--) {
            BlockPos at = new BlockPos(x, k, z), under = at.below();
            if (!level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP) || !level.getFluidState(at).isEmpty()) continue;
            if (level.noCollision(type.getAABB(x + 0.5, k, z + 0.5))) return at;
        }
        return null;
    }

    static boolean underground(ServerLevel level, ServerPlayer p) {
        BlockPos at = p.blockPosition();
        return level.getBrightness(LightLayer.SKY, at) == 0 && at.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 8;
    }

    private static void deep(ServerLevel level, WorldState state, ServerPlayer p) {
        double every = Config.MINE_GUEST.get() * 60;
        double left = DEEP.computeIfAbsent(p.getUUID(), k -> every * (0.35 + RANDOM.nextDouble() * 0.4));
        if (!underground(level, p)) return;
        DEEP.put(p.getUUID(), --left);
        if (left > 0) return;
        if (busy(state, p) || around(level, p, 24) > 0 || knock(level, p) == null) {
            DEEP.put(p.getUUID(), 20.0);
            return;
        }
        DEEP.put(p.getUUID(), every * (0.7 + RANDOM.nextDouble() * 0.6));
    }

    /** The lamp at the far end: where the player can see it if there is such a place, or else only near enough to be heard. */
    public static KnockerEntity knock(ServerLevel level, ServerPlayer p) {
        return knock(level, p, RANDOM.nextInt(3));
    }

    /** Somebody has dug out a block: the guest of the mines may have waited behind it. */
    public static void dug(ServerPlayer p, BlockPos hole) {
        if (p.level() == p.server.overworld()) Scheduler.later(2, () -> p.serverLevel().getEntitiesOfClass(KnockerEntity.class, p.getBoundingBox().inflate(4)).forEach(k -> k.dug(p, hole)));
    }

    public static KnockerEntity knock(ServerLevel level, ServerPlayer p, int way) {
        BlockPos best = null;
        for (int i = 0; i < 60; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, d = 10 + RANDOM.nextInt(17);
            BlockPos at = foot(level, floor(p.getX() + Math.cos(a) * d), p.getBlockY(), floor(p.getZ() + Math.sin(a) * d), ModEntities.KNOCKER.get(), true);
            if (at == null) continue;
            Vec3 lamp = Vec3.atBottomCenterOf(at).add(0, 1.7, 0);
            boolean seen = level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), lamp, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
            if (best == null || seen) best = at;
            if (seen) break;
        }
        KnockerEntity m = ModEntities.KNOCKER.get().create(level);
        if (m == null) return null;
        // In a tunnel with no caves about it is only heard: it starts from where the player is, and shows itself later.
        if (best == null) m.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
        else m.moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 0, 0);
        m.haunt(p, best == null, way);
        level.addFreshEntity(m);
        return m;
    }

    // ------------------------------------------------------------------ admin / CI

    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "Horde: no core";
        ServerLevel level = server.overworld();
        List<EntityType<? extends DarkMonster>> band = band(state, 5, true);
        List<DarkMonster> all = new ArrayList<>();
        double out = state.radius + 20;
        BlockPos g = new BlockPos(floor(state.corePos.getX() + out), 0, state.corePos.getZ());
        level.getChunk(g);
        List<EntityType<? extends DarkMonster>> types = List.of(ModEntities.DUSTLING.get(), ModEntities.SKULKER.get(), ModEntities.SOOTER.get(), ModEntities.WEEPER.get());
        for (int i = 0; i < types.size(); i++) {
            DarkMonster m = NightEvents.spawnAt(level, state, types.get(i), i * Math.PI / 2 + 0.3, state.radius + 2);
            if (m == null) continue;
            m.march(state.corePos);
            all.add(m);
        }
        int sent = all.size();
        Scheduler.later(400, () -> {
            int inside = 0;
            for (DarkMonster m : all) if (!m.isAlive() || Border.distToCenter(state, m.position()) < state.radius) inside++;
            // Whoever is inside and has somebody to fight does not leave through the Wall.
            DarkMonster in = all.stream().filter(m -> m.isAlive() && Border.distToCenter(state, m.position()) < state.radius - 2).findFirst().orElse(null);
            boolean[] kept = {in == null};
            if (in != null) {
                Vec3 d = in.position().subtract(Vec3.atCenterOf(state.corePos)).multiply(1, 0, 1).normalize();
                in.setPos(state.corePos.getX() + 0.5 + d.x * (state.radius + 0.5), in.getY() + 1, state.corePos.getZ() + 0.5 + d.z * (state.radius + 0.5));
            }
            int came = inside;
            Scheduler.later(30, () -> {
                if (in != null) kept[0] = Border.distToCenter(state, in.position()) < state.radius + 0.3;
                FadedWorld.LOGGER.info("Horde: {} sent, {} came in, kept in {}, kinds {}", sent, came, kept[0], new java.util.HashSet<>(band).size());
                for (DarkMonster m : all) FadedWorld.LOGGER.info("Horde at the end: {} {} from the light, alive {}, in water {}, at {}", m.getType().toShortString(),
                        Math.round(Border.distToCenter(state, m.position()) - state.radius), m.isAlive(), m.isInWater(), m.blockPosition().toShortString());
                all.forEach(LivingEntity::discard);
            });
        });
        return "Horde: test started";
    }

    private Horde() {}
}
