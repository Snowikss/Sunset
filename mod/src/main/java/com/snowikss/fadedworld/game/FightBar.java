package com.snowikss.fadedworld.game;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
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
        final String title;
        final ServerBossEvent bar;
        final List<Entity> mobs = new ArrayList<>();
        BlockPos center;
        int total;
        int emptySeconds;

        Fight(String title, BlockPos center) {
            this.title = title;
            this.center = center;
            this.bar = new ServerBossEvent(Component.literal(title), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        }
    }

    private static final Map<String, Fight> FIGHTS = new HashMap<>();

    /** A mob joins a fight. key groups mobs of one fight, title is what the bar says. */
    public static void add(String key, String title, Entity mob, BlockPos center) {
        if (mob == null) return;
        Fight f = FIGHTS.computeIfAbsent(key, k -> new Fight(title, center));
        f.mobs.removeIf(m -> !m.isAlive());
        if (f.mobs.isEmpty()) f.total = 0; // a new wave after the previous one was cleared
        f.mobs.add(mob);
        f.total++;
        f.center = center;
        f.emptySeconds = 0;
    }

    public static void end(String key) {
        Fight f = FIGHTS.remove(key);
        if (f != null) f.bar.removeAllPlayers();
    }

    public static void clear() {
        for (Fight f : FIGHTS.values()) f.bar.removeAllPlayers();
        FIGHTS.clear();
    }

    public static void everySecond(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (Iterator<Map.Entry<String, Fight>> it = FIGHTS.entrySet().iterator(); it.hasNext(); ) {
            Fight f = it.next().getValue();
            f.mobs.removeIf(m -> !m.isAlive() || m.isRemoved());
            int left = f.mobs.size();
            if (left == 0) {
                f.bar.setName(Component.literal(f.title + " · чисто").withStyle(ChatFormatting.GRAY));
                f.bar.setProgress(0);
                if (++f.emptySeconds >= 4) {
                    f.bar.removeAllPlayers();
                    it.remove();
                    continue;
                }
            } else {
                boolean glow = left <= GLOW_LEFT && f.total >= GLOW_MIN_WAVE;
                f.bar.setName(Component.literal(f.title + " · осталось " + left + " из " + f.total + (glow ? " · видны сквозь стены" : "")));
                f.bar.setProgress(Math.max(0F, Math.min(1F, left / (float) Math.max(1, f.total))));
                f.bar.setColor(glow ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PURPLE);
                if (glow) {
                    for (Entity m : f.mobs) {
                        if (m instanceof net.minecraft.world.entity.LivingEntity le) {
                            le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
                        }
                    }
                }
            }
            Vec3 c = Vec3.atCenterOf(f.center);
            for (ServerPlayer p : level.players()) {
                boolean near = p.position().distanceToSqr(c) < SHOW_RADIUS * SHOW_RADIUS;
                if (!near) {
                    for (Entity m : f.mobs) if (m.distanceToSqr(p) < 48 * 48) near = true;
                }
                if (near) f.bar.addPlayer(p);
                else f.bar.removePlayer(p);
            }
        }
    }

    public static void onLogout(ServerPlayer p) {
        for (Fight f : FIGHTS.values()) f.bar.removePlayer(p);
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
        String name = f.bar.getName().getString();
        boolean glowing = !f.mobs.isEmpty() && f.mobs.get(0) instanceof net.minecraft.world.entity.LivingEntity le && le.hasEffect(MobEffects.GLOWING);
        for (Entity m : f.mobs) m.discard();
        end("test");
        return "Fight test: spawned " + spawned + ", bar '" + name + "', glowing " + glowing;
    }

    private FightBar() {}
}
