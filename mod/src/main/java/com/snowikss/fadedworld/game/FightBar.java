package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import com.snowikss.fadedworld.network.FightPacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * "Shadows left" bar for every fight (sieges, Citadels, counterattacks, rifts, ambushes): it appears as soon as
 * the first mob of a fight shows up, counts down as they fall, and when only a few are left out of a big wave
 * they start to glow through walls so nobody has to hunt the last one in the dark.
 */
public final class FightBar {
    /** The last few start to glow... */
    public static final int GLOW_LEFT = 4;
    /** ...but only if the wave was big. */
    public static final int GLOW_MIN_WAVE = 10;
    private static final double SHOW_RADIUS = 96;

    private static final class Fight {
        final String key;
        final String title;
        final List<Entity> mobs = new ArrayList<>();
        BlockPos center;
        int total;
        int emptySeconds;

        Fight(String key, String title, BlockPos center) {
            this.key = key;
            this.title = title;
            this.center = center;
        }

        boolean glow() {
            return !mobs.isEmpty() && mobs.size() <= GLOW_LEFT && total >= GLOW_MIN_WAVE;
        }

        String status() {
            if (mobs.isEmpty()) return title + " · чисто";
            return title + " · осталось " + mobs.size() + " из " + total + (glow() ? " · видны сквозь стены" : "");
        }
    }

    private static final Map<String, Fight> FIGHTS = new HashMap<>();
    private static final java.util.Set<java.util.UUID> SHOWN = new java.util.HashSet<>();

    /** A mob joins a fight. key groups mobs of one fight, title is what the panel says. */
    public static void add(String key, String title, Entity mob, BlockPos center) {
        if (mob == null) return;
        Fight f = FIGHTS.computeIfAbsent(key, k -> new Fight(k, title, center));
        f.mobs.removeIf(m -> !m.isAlive());
        if (f.mobs.isEmpty()) f.total = 0; // a new wave after the previous one was cleared
        f.mobs.add(mob);
        f.total++;
        f.center = center;
        f.emptySeconds = 0;
    }

    public static void end(String key) {
        FIGHTS.remove(key);
    }

    public static void clear() {
        FIGHTS.clear();
        SHOWN.clear();
    }

    public static void everySecond(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (Iterator<Map.Entry<String, Fight>> it = FIGHTS.entrySet().iterator(); it.hasNext(); ) {
            Fight f = it.next().getValue();
            for (Entity m : f.mobs) if (!m.isAlive() || m.isRemoved()) unglow(level, m);
            f.mobs.removeIf(m -> !m.isAlive() || m.isRemoved());
            if (f.mobs.isEmpty() && ++f.emptySeconds > 3) {
                it.remove();
                continue;
            }
            if (f.glow()) {
                for (Entity m : f.mobs) {
                    if (m instanceof net.minecraft.world.entity.LivingEntity le) le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
                    level.getScoreboard().addPlayerToTeam(m.getScoreboardName(), glowTeam(level));
                }
            }
        }
        for (ServerPlayer p : level.players()) {
            List<FightPacket.Entry> near = new ArrayList<>();
            for (Fight f : FIGHTS.values()) {
                boolean close = p.position().distanceToSqr(Vec3.atCenterOf(f.center)) < SHOW_RADIUS * SHOW_RADIUS;
                if (!close) for (Entity m : f.mobs) if (m.distanceToSqr(p) < 48 * 48) close = true;
                if (close) near.add(new FightPacket.Entry(f.key, f.title, f.mobs.size(), f.total, f.glow()));
            }
            if (!near.isEmpty() || SHOWN.remove(p.getUUID())) Net.to(p, new FightPacket(near));
            if (!near.isEmpty()) SHOWN.add(p.getUUID());
        }
    }

    /** The last shadows glow gold, not white: the outline takes the colour of their team. */
    private static net.minecraft.world.scores.PlayerTeam glowTeam(ServerLevel level) {
        var sb = level.getScoreboard();
        var team = sb.getPlayerTeam("fw_last_shadows");
        if (team == null) {
            team = sb.addPlayerTeam("fw_last_shadows");
            team.setColor(net.minecraft.ChatFormatting.GOLD);
        }
        return team;
    }

    private static void unglow(ServerLevel level, Entity m) {
        var sb = level.getScoreboard();
        var team = sb.getPlayersTeam(m.getScoreboardName());
        if (team != null && team.getName().equals("fw_last_shadows")) sb.removePlayerFromTeam(m.getScoreboardName(), team);
    }

    public static void onLogout(ServerPlayer p) {
        SHOWN.remove(p.getUUID());
    }

    /** Admin/test: a wave of n shadows at the Wall, kill all but 3, report what the bar says. */
    public static String testWave(MinecraftServer server, int n) {
        var state = com.snowikss.fadedworld.data.WorldState.get(server);
        if (state.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        for (int i = 0; i < n; i++) {
            add("test", "Проверка", NightEvents.spawnAt(level, state, com.snowikss.fadedworld.registry.ModEntities.WHISPERER.get(),
                    i * Math.PI * 2 / n, state.radius + 4), state.corePos);
        }
        Fight f = FIGHTS.get("test");
        if (f == null) return "Fight test: no fight";
        int spawned = f.mobs.size();
        for (int i = 0; i < spawned - 3; i++) f.mobs.get(i).kill();
        everySecond(server);
        String name = f.status();
        boolean glowing = !f.mobs.isEmpty() && f.mobs.get(0) instanceof net.minecraft.world.entity.LivingEntity le && le.hasEffect(MobEffects.GLOWING);
        for (Entity m : f.mobs) {
            unglow(level, m);
            m.discard();
        }
        end("test");
        return "Fight test: spawned " + spawned + ", bar '" + name + "', glowing " + glowing;
    }

    private FightBar() {}
}
