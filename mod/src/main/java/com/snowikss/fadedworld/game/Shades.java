package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Shadows that come by themselves: the Wall stirs, somebody steps out of it. Few of them, and never into the safe zone. */
public final class Shades {
    /** The solid curtain hangs about six blocks behind the edge of the light (client WorldRenderer.curtain); whoever starts here is not seen yet. */
    public static final double BEHIND = 7;
    private static final Random RANDOM = new Random();
    private static double left = 90;

    static void clear() {
        left = 90;
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (!Config.WALL_SHADOWS.get() || !state.phase.calm() || NightEvents.isActive() || !Happenings.idle()) return;
        ServerLevel level = server.overworld();
        List<ServerPlayer> near = new ArrayList<>();
        int inside = 0;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
            inside++;
            double edge = state.radius - Border.distToCenter(state, p.position());
            if (edge > 0 && edge < 48 && !Horde.busy(state, p)) near.add(p);
        }
        if (near.isEmpty() || --left > 0) return;
        ServerPlayer p = near.get(RANDOM.nextInt(near.size()));
        // Everybody counts, also those sent by the fear director and by events.
        if (Horde.around(level, p, 48) >= Config.WALL_SHADOWS_CAP.get()) {
            left = 20;
            return;
        }
        boolean night = level.isNight();
        double wait = (night ? Config.WALL_SHADOWS_NIGHT.get() : Config.WALL_SHADOWS_DAY.get()) * (0.7 + RANDOM.nextDouble() * 0.6);
        left = inside <= 1 ? wait * 1.25 : wait;
        boolean fights = night && RANDOM.nextDouble() < (state.stage == 0 ? 0.45 : 0.65);
        EntityType<? extends DarkMonster> type = fights ? Horde.one(state) : ModEntities.WHISPERER.get();
        // The heavy one waits until the Core has grown once, and there is never a second one about.
        if (fights && state.stage >= 1 && RANDOM.nextInt(6) == 0 && none(level, p, ModEntities.GLUTTON.get())) type = ModEntities.GLUTTON.get();
        else if (!fights && RANDOM.nextInt(3) == 0 && none(level, p, ModEntities.FOLDED.get())) type = ModEntities.FOLDED.get();
        DarkMonster m = FearDirector.spawnNear(level, state, p, type, 0, fights ? 0.9 : 0.7);
        if (m != null) m.setWary(true);
        if (m instanceof com.snowikss.fadedworld.entity.GluttonEntity g && RANDOM.nextInt(4) == 0) g.setCoward();
        // Skulkers do not come alone.
        if (m != null && type == ModEntities.SKULKER.get() && state.stage >= 1) {
            DarkMonster second = FearDirector.spawnNear(level, state, p, type, 0, 0.9);
            if (second != null) second.setWary(true);
        }
    }

    private static boolean none(ServerLevel level, ServerPlayer p, EntityType<? extends DarkMonster> type) {
        return level.getEntities(type, p.getBoundingBox().inflate(64), DarkMonster::isAlive).isEmpty();
    }

    /** The Wall stirs where the shadow stands behind it, then the shadow walks in. For those already added to the world. */
    static void fromWall(ServerLevel level, WorldState state, DarkMonster m) {
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double a = Math.atan2(m.getZ() - cz, m.getX() - cx);
        float yaw = (float) Math.toDegrees(a) + 90;
        m.setYRot(yaw);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        BlockPos at = BlockPos.containing(cx + Math.cos(a) * state.radius, m.getY(), cz + Math.sin(a) * state.radius);
        Ambience.fx(level, FxPacket.Kind.WALL_STIR, at, 6, 96);
        // It can look for a way only when it stands on the ground, a few ticks later.
        for (int t : new int[]{5, 45, 85, 140, 200, 280}) Scheduler.later(t, () -> {
            if (!m.isAlive() || m.getTarget() != null || Border.distToCenter(state, m.position()) < state.radius - 2) return;
            walkTo(m, state, state.radius - 4, 0.95);
        });
    }

    /** Along the line from the Core to a given distance from it. */
    public static void walkTo(DarkMonster m, WorldState state, double dist, double speed) {
        Vec3 d = m.position().subtract(Vec3.atCenterOf(state.corePos)).multiply(1, 0, 1);
        d = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize();
        int x = Mth.floor(state.corePos.getX() + 0.5 + d.x * dist), z = Mth.floor(state.corePos.getZ() + 0.5 + d.z * dist);
        if (!m.level().hasChunkAt(new BlockPos(x, 64, z))) return;
        m.getNavigation().moveTo(x + 0.5, m.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, speed);
    }

    /** Admin/test: shadows all around the Wall; how many started behind it, stepped into the light and kept out of the safe zone. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        List<DarkMonster> all = new ArrayList<>();
        int hidden = 0;
        for (int i = 0; i < 10; i++) {
            EntityType<? extends DarkMonster> type = switch (i % 4) {
                case 0 -> ModEntities.WEEPER.get();
                case 1 -> ModEntities.WHISPERER.get();
                case 2 -> ModEntities.GLUTTON.get();
                default -> ModEntities.FOLDED.get();
            };
            DarkMonster m = NightEvents.spawnAt(level, state, type, i * Math.PI / 5, state.radius + 2);
            if (m == null) continue;
            m.setWary(true);
            all.add(m);
            if (Border.distToCenter(state, m.position()) > state.radius + 6) hidden++;
        }
        int behind = hidden;
        int[] deep = {0};
        for (int t = 10; t < 300; t += 10) Scheduler.later(t, () -> {
            for (DarkMonster m : all) if (Border.distToCenter(state, m.position()) < CoreManager.safeRadius(state, state.radius) - 1) deep[0]++;
        });
        Scheduler.later(300, () -> {
            int came = 0;
            StringBuilder who = new StringBuilder();
            for (DarkMonster m : all) {
                if (Border.distToCenter(state, m.position()) < state.radius) {
                    came++;
                    who.append(' ').append(m.getType().toShortString());
                }
                m.discard();
            }
            FadedWorld.LOGGER.info("Shades: {} sent, {} behind the Wall, {} came, {} too deep; came:{}", all.size(), behind, came, deep[0], who);
        });
        return "Shades: test started";
    }

    private Shades() {}
}
