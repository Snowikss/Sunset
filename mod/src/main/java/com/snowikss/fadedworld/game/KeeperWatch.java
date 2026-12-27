package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.KeeperBody;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Keeper looks through the Core at somebody far away and sends them a beam of its strength.
 * The game's own spectator view is used, so the land around the watched one loads at any distance; a body is left standing
 * by the Core, and whoever strikes it throws the Keeper out of the view. Where they stood is also kept in their own
 * saved data, so that neither a crash nor a lost connection can leave anybody a ghost.
 */
public final class KeeperWatch {
    private static final String TAG = "fw_watch";

    private static final class View {
        Vec3 home;
        float yaw, pitch;
        GameType mode;
        UUID on;
        KeeperBody body;
        int age;
    }

    private static final Map<UUID, View> VIEWS = new HashMap<>();
    /** Server ticks when the next beam may go; kept over the end of a view. */
    private static final Map<UUID, Integer> BEAM = new HashMap<>();
    private static int ticks;

    public static boolean watching(Player p) {
        return VIEWS.containsKey(p.getUUID());
    }

    private static List<ServerPlayer> seen(ServerPlayer p) {
        List<ServerPlayer> out = new ArrayList<>();
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null) return out;
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o != p && good(o) && Border.distToCenter(s, o.position()) > Callings.HOME) out.add(o);
        }
        return out;
    }

    private static boolean good(ServerPlayer o) {
        return o.isAlive() && !o.isSpectator() && !o.hasDisconnected() && o.level().dimension() == Level.OVERWORLD;
    }

    /** An empty hand on the Core. @return whether the view began */
    public static boolean begin(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (!Callings.is(p, Rays.Branch.KEEPER) || watching(p) || s.phase.ordinal() < Phase.GATHERING.ordinal() || p.isPassenger() || Rescue.isFallen(p.getUUID())
                || p.level().dimension() != Level.OVERWORLD || p.isSpectator()) return false;
        List<ServerPlayer> who = seen(p);
        if (who.isEmpty()) return false;
        View v = new View();
        v.home = p.position();
        v.yaw = p.getYRot();
        v.pitch = p.getXRot();
        v.mode = p.gameMode.getGameModeForPlayer();
        ServerLevel level = p.serverLevel();
        v.body = ModEntities.KEEPER_BODY.get().create(level);
        if (v.body == null) return false;
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", v.home.x);
        tag.putDouble("y", v.home.y);
        tag.putDouble("z", v.home.z);
        tag.putInt("mode", v.mode.getId());
        p.getPersistentData().put(TAG, tag);
        v.body.stand(p, s.corePos);
        level.addFreshEntity(v.body);
        VIEWS.put(p.getUUID(), v);
        p.stopUsingItem();
        p.setGameMode(GameType.SPECTATOR);
        look(p, v, who.get(0));
        level.playSound(null, s.corePos, ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 1, 1.3F);
        Callings.syncAll(p.server);
        return true;
    }

    private static void look(ServerPlayer p, View v, ServerPlayer at) {
        v.on = at.getUUID();
        v.age = 0;
        p.setCamera(at);
        p.displayClientMessage(Component.literal("Ты видишь: " + at.getGameProfile().getName() + ". R луч · ПКМ другой · Shift назад").withStyle(ChatFormatting.AQUA), true);
    }

    /** The other button: the next of those who are away. */
    public static void next(ServerPlayer p) {
        View v = VIEWS.get(p.getUUID());
        if (v == null) return;
        List<ServerPlayer> who = seen(p);
        if (who.isEmpty()) return;
        int i = 0;
        for (int k = 0; k < who.size(); k++) if (who.get(k).getUUID().equals(v.on)) i = k + 1;
        look(p, v, who.get(i % who.size()));
    }

    static void tick(MinecraftServer server) {
        ticks++;
        for (UUID id : new ArrayList<>(VIEWS.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            View v = VIEWS.get(id);
            if (p == null) {
                if (v.body != null) v.body.discard();
                VIEWS.remove(id);
                continue;
            }
            v.age++;
            ServerPlayer on = server.getPlayerList().getPlayer(v.on);
            if (v.body == null || v.body.isRemoved()) end(p, "Кто-то коснулся тебя у Ядра. Взгляд оборвался.");
            else if (on == null || !good(on)) {
                List<ServerPlayer> who = seen(p);
                if (who.isEmpty()) end(p, "Больше не на кого смотреть.");
                else look(p, v, who.get(0));
            } else if (p.getCamera() == p) {
                if (v.age > 5) end(p, "");
            } else if (ticks % 6 == 0) {
                // A cold light stands over whoever is watched.
                on.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, on.getX(), on.getY() + 2.5, on.getZ(), 2, 0.12, 0.08, 0.12, 0.003);
            }
        }
    }

    /** Back into the body. Does nothing for those who do not watch. */
    public static void end(ServerPlayer p, String why) {
        View v = VIEWS.remove(p.getUUID());
        if (v == null) return;
        if (v.body != null) v.body.discard();
        p.setCamera(p);
        restore(p, v.home, v.yaw, v.pitch, v.mode);
        if (!why.isEmpty()) p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.AQUA), true);
        Callings.syncAll(p.server);
    }

    private static void restore(ServerPlayer p, Vec3 home, float yaw, float pitch, GameType mode) {
        p.teleportTo(p.server.overworld(), home.x, home.y, home.z, yaw, pitch);
        p.setGameMode(mode);
        p.fallDistance = 0;
        p.getPersistentData().remove(TAG);
        Border.forget(p);
    }

    /** The body by the Core was struck. */
    public static void struck(UUID owner, MinecraftServer server) {
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        if (p == null) return;
        end(p, "Тебя ударили у Ядра. Взгляд оборвался.");
        p.playNotifySound(ModSounds.CORE_HURT.get(), SoundSource.PLAYERS, 0.8F, 1);
        p.hurt(p.damageSources().magic(), 2);
    }

    static void onLogin(ServerPlayer p) {
        CompoundTag tag = p.getPersistentData().getCompound(TAG);
        if (tag.isEmpty()) return;
        restore(p, new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")), p.getYRot(), 0, GameType.byId(tag.getInt("mode")));
    }

    // ------------------------------------------------------------------ the beam

    private static int rest(ServerPlayer p) {
        return (int) (90 * 20 * (1 - Math.min(50, Rays.stat(p, "beam")) / 100.0));
    }

    static int beamLeft(ServerPlayer p) {
        return watching(p) ? Math.max(0, BEAM.getOrDefault(p.getUUID(), 0) - ticks) : 0;
    }

    /** How badly the picture suffers, percent: only what is in the dark is hard to see. */
    static int noise(ServerPlayer p) {
        View v = VIEWS.get(p.getUUID());
        ServerPlayer on = v == null ? null : p.server.getPlayerList().getPlayer(v.on);
        WorldState s = WorldState.get(p.server);
        if (on == null || s.corePos == null || Border.distToCenter(s, on.position()) <= s.radius || Rays.has(p, "k4")) return 0;
        return Rays.has(p, "kb") ? 30 : 75;
    }

    static void beam(ServerPlayer p) {
        View v = VIEWS.get(p.getUUID());
        ServerPlayer on = v == null ? null : p.server.getPlayerList().getPlayer(v.on);
        if (on == null || !good(on)) return;
        int left = beamLeft(p);
        if (left > 0) {
            p.displayClientMessage(Component.literal("Луч соберётся через " + (left / 20 + 1) + " с.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        BEAM.put(p.getUUID(), ticks + rest(p));
        double k = 1 + Rays.stat(p, "beam") / 100.0;
        List<ServerPlayer> all = new ArrayList<>(List.of(on));
        if (Rays.has(p, "k7")) for (ServerPlayer o : on.serverLevel().players()) if (o != on && o != p && good(o) && o.distanceToSqr(on) < 64) all.add(o);
        ServerLevel level = on.serverLevel();
        for (ServerPlayer o : all) {
            if (!Rescue.isFallen(o.getUUID())) {
                o.heal((float) (6 * k));
                Callings.effect(o, MobEffects.DAMAGE_BOOST, (int) (160 * k), 0);
            }
            Callings.effect(o, MobEffects.DAMAGE_RESISTANCE, (int) (160 * k), 0);
            Callings.line(level, o.position().add(0, 24, 0), o.position().add(0, 0.2, 0), ParticleTypes.END_ROD, 0.5);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), o.getX(), o.getY() + 1, o.getZ(), 40, 0.5, 0.8, 0.5, 0.05);
            level.playSound(null, o.blockPosition(), ModSounds.ITEM_BEAM.get(), SoundSource.PLAYERS, 1, 1.2F);
            if (o == on || !o.getUUID().equals(p.getUUID())) o.displayClientMessage(Component.literal(p.getGameProfile().getName() + " смотрит на тебя через Ядро. Стало теплее.").withStyle(ChatFormatting.AQUA), true);
        }
        p.playNotifySound(ModSounds.ITEM_BEAM.get(), SoundSource.PLAYERS, 0.8F, 1);
        Callings.syncAll(p.server);
    }

    static void clear() {
        VIEWS.clear();
        BEAM.clear();
        ticks = 0;
    }

    private KeeperWatch() {}
}
