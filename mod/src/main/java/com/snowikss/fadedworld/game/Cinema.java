package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.network.CinemaPacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Scenes with a flying camera, the server's half: who is watching what. While the camera is away from the player's eyes
 * nothing can hurt the player and no monster picks them; two more seconds are given to look around afterwards.
 * The flights themselves are in client/fx/Cinema.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID)
public final class Cinema {
    private static final int GRACE = 40;

    private static final class Watch {
        final String scene;
        int left;

        Watch(String scene, int left) {
            this.scene = scene;
            this.left = left;
        }
    }

    private static final Map<UUID, Watch> WATCHING = new HashMap<>();
    private static final Map<UUID, Integer> SAFE = new HashMap<>();
    /** What to do when the last one of those who watched a scene has skipped it. */
    private static final Map<String, Runnable> ALL_SKIPPED = new HashMap<>();

    public static void play(Collection<ServerPlayer> players, String scene, BlockPos center, int ticks) {
        play(players, scene, center, ticks, null);
    }

    /** @param allSkipped runs once if every watcher skips the scene, so that nobody waits for a show nobody sees; may be null */
    public static void play(Collection<ServerPlayer> players, String scene, BlockPos center, int ticks, Runnable allSkipped) {
        if (allSkipped == null) ALL_SKIPPED.remove(scene);
        else ALL_SKIPPED.put(scene, allSkipped);
        for (ServerPlayer p : players) {
            if (!p.isAlive() || p.isSleeping() || p.getCamera() != p || Rescue.isFallen(p.getUUID())) continue;
            WATCHING.put(p.getUUID(), new Watch(scene, ticks));
            Net.to(p, new CinemaPacket(scene, center, ticks));
        }
    }

    public static boolean watching(ServerPlayer p) {
        return WATCHING.containsKey(p.getUUID());
    }

    /** Nothing may hurt this player now. */
    public static boolean safe(ServerPlayer p) {
        return watching(p) || SAFE.containsKey(p.getUUID());
    }

    public static void skipped(ServerPlayer p, String scene) {
        Watch w = WATCHING.get(p.getUUID());
        if (w == null || !w.scene.equals(scene)) return;
        end(p.getUUID());
        for (Watch o : WATCHING.values()) if (o.scene.equals(scene)) return;
        Runnable then = ALL_SKIPPED.remove(scene);
        if (then != null) then.run();
    }

    private static void end(UUID id) {
        WATCHING.remove(id);
        SAFE.put(id, GRACE);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || WATCHING.isEmpty() && SAFE.isEmpty()) return;
        SAFE.replaceAll((id, left) -> left - 1);
        SAFE.values().removeIf(left -> left <= 0);
        for (UUID id : WATCHING.keySet().toArray(new UUID[0])) {
            if (--WATCHING.get(id).left <= 0) end(id);
        }
        if (e.getServer().getTickCount() % 5 != 0) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
            if (!safe(p)) continue;
            p.fallDistance = 0;
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m instanceof Enemy && m.getTarget() == p)) {
                m.setTarget(null);
                m.getNavigation().stop();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && safe(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer p && safe(p)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        WATCHING.remove(e.getEntity().getUUID());
        SAFE.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        WATCHING.clear();
        SAFE.clear();
        ALL_SKIPPED.clear();
    }

    private Cinema() {}
}
