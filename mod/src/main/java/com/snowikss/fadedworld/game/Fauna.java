package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.FaunaEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Where the ordinary animals come from: pairs that wander into the light, and small herds that a Keeper meets in the Darkness. */
public final class Fauna {
    /** The first pairs come soon, so that the light is not empty; later ones slowly, it is no farm. */
    private static final int FIRST = 60, FIRST_PAIRS = 3, NEXT = 7 * 60, HERD = 4;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Map<UUID, Integer> DARK = new HashMap<>();
    private static int wait = FIRST;

    public static void clear() {
        DARK.clear();
        wait = FIRST;
    }

    static void everySecond(MinecraftServer server, WorldState s) {
        if (s.prelude || s.corePos == null || s.phase.ordinal() < Phase.GATHERING.ordinal()) return;
        ServerLevel level = server.overworld();
        if (level.players().isEmpty()) return;
        if (--wait <= 0) wait = light(level, s) ? s.lights.getInt("herds") < FIRST_PAIRS ? FIRST : NEXT : 30;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
            if (Border.distToCenter(s, p.position()) < s.radius + 10) DARK.compute(p.getUUID(), (k, v) -> v == null ? 20 : Math.max(v, 12));
            else if (DARK.merge(p.getUUID(), -1, Integer::sum) <= 0) DARK.put(p.getUUID(), dark(level, s, p) ? 70 + RANDOM.nextInt(70) : 12);
        }
    }

    private static List<FaunaEntity> inLight(ServerLevel level, WorldState s) {
        return level.getEntitiesOfClass(FaunaEntity.class, new AABB(s.corePos).inflate(s.radius, 40, s.radius), f -> f.isAlive() && !f.dark() && Border.distToCenter(s, f.position()) < s.radius);
    }

    /** A pair of the kind there is least of. */
    private static boolean light(ServerLevel level, WorldState s) {
        List<FaunaEntity> here = inLight(level, s);
        if (here.size() >= 4 + Math.min(4, s.stage)) return false;
        BlockPos ground = StarterGrove.meadow(level, s);
        if (ground == null) return false;
        int[] n = new int[3];
        for (FaunaEntity f : here) n[f.kind()]++;
        int kind = RANDOM.nextInt(3);
        for (int k = 0; k < 3; k++) if (n[k] < n[kind]) kind = k;
        int made = 0;
        for (int i = 0; i < 2; i++) if (ModEntities.FAUNA.get(kind).get().spawn(level, ground.above().offset(i, 0, 0), MobSpawnType.NATURAL) != null) made++;
        if (made == 0) return false;
        s.lights.putInt("herds", s.lights.getInt("herds") + 1);
        s.setDirty();
        FadedWorld.LOGGER.info("Fauna: {} x {} came into the light at {}", made, FaunaEntity.NAME[kind], ground);
        return true;
    }

    /** Somewhere off in the dark, never on top of anybody or in a place that belongs to somebody else. */
    private static boolean dark(ServerLevel level, WorldState s, ServerPlayer p) {
        if (!level.canSeeSky(p.blockPosition()) || NightEvents.isActive() || Quiet.calm(s, p) || Citadels.inOutpost(s, p.position()) || Holds.holding(p)) return false;
        if (level.getEntitiesOfClass(FaunaEntity.class, p.getBoundingBox().inflate(48, 32, 48), FaunaEntity::dark).size() >= HERD) return false;
        int kind = RANDOM.nextInt(5) < 3 ? FaunaEntity.PALEHORN : FaunaEntity.BURROWER, want = kind == FaunaEntity.PALEHORN ? 2 + RANDOM.nextInt(2) : 1 + RANDOM.nextInt(2);
        var type = ModEntities.FAUNA.get(kind).get();
        for (int tries = 0; tries < 20; tries++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, d = 18 + RANDOM.nextInt(14);
            int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d), made = 0;
            for (int i = 0; i < want * 3 && made < want; i++) {
                BlockPos at = Horde.foot(level, x + RANDOM.nextInt(7) - 3, p.getBlockY(), z + RANDOM.nextInt(7) - 3, type, false);
                if (at == null || Math.abs(at.getY() - p.getBlockY()) > 16) continue;
                Vec3 v = Vec3.atBottomCenterOf(at);
                if (Border.distToCenter(s, v) < s.radius + 9 || Quiet.allows(s, v) || Citadels.inOutpost(s, v) || Holds.near(level, at, 5)) continue;
                if (type.spawn(level, at, MobSpawnType.EVENT) != null) made++;
            }
            if (made > 0) {
                FadedWorld.LOGGER.debug("Fauna: {} x {} in the Darkness near {}", made, FaunaEntity.NAME[kind], p.getGameProfile().getName());
                return true;
            }
        }
        return false;
    }

    /** What the burrower has dug up. */
    public static void find(FaunaEntity f) {
        if (!(f.level() instanceof ServerLevel level)) return;
        for (ItemStack s : level.getServer().getLootData().getLootTable(FadedWorld.id("gifts/burrower")).getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY))) f.spawnAtLocation(s);
    }

    // ------------------------------------------------------------------ CI

    /** One of each on open ground: do they live by themselves, does everybody leave meat, does a pair find its way into the light. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        if (s.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        BlockPos c = s.corePos.above(60);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 1, 9))) {
            boolean floor = q.getY() < c.getY(), rim = Math.abs(q.getX() - c.getX()) == 9 || Math.abs(q.getZ() - c.getZ()) == 9;
            if (floor || rim) level.setBlock(q, (floor ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.GLASS).defaultBlockState(), 18);
        }
        List<FaunaEntity> all = new ArrayList<>();
        List<Vec3> from = new ArrayList<>();
        for (int k = 0; k < FaunaEntity.NAME.length; k++) {
            FaunaEntity f = ModEntities.FAUNA.get(k).get().create(level);
            f.moveTo(c.getX() - 5.5 + k * 3, c.getY(), c.getZ() + 0.5, 0, 0);
            f.setPersistenceRequired();
            level.addFreshEntity(f);
            all.add(f);
            from.add(f.position());
        }
        BlockPos meadow = StarterGrove.meadow(level, s);
        for (int k = 60; k < 600; k += 60) Scheduler.later(k, () -> all.forEach(f -> f.setNoActionTime(0)));       // with no player near an animal soon stops walking about
        Scheduler.later(20 * 30, () -> {
            int alive = 0, moved = 0, meat = 0;
            for (int k = 0; k < all.size(); k++) {
                FaunaEntity f = all.get(k);
                if (f.isAlive()) alive++;
                if (f.position().distanceTo(from.get(k)) > 0.5) moved++;
                f.hurt(level.damageSources().generic(), 500);
            }
            AABB box = new AABB(c).inflate(12, 6, 12);
            for (var i : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                if (i.getItem().is(ModItems.WILD_MEAT.get()) || i.getItem().is(ModItems.GLOOM_MEAT.get())) meat++;
                i.discard();
            }
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 1, 9))) level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
            FadedWorld.LOGGER.info("Fauna: alive {}, moved {}, left meat {}, meadow {}", alive, moved, meat, meadow != null);
        });
        return "Fauna: test started";
    }

    private Fauna() {}
}
