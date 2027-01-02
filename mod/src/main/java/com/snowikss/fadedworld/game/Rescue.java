package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Falling instead of dying: the player lies as a shadow for 60 seconds, a column of light marks the spot,
 * and a partner who crouches next to them for 3 seconds pulls them back up. Nobody in time: they wake at the Core.
 * Items are never lost. Concern grows on a fall; after a rescue it fades by itself.
 */
public final class Rescue {
    public static final int FALL_TICKS = 60 * 20;
    public static final int RESCUE_TICKS = 3 * 20;

    private static final class Fallen {
        int ticksLeft = FALL_TICKS;
        int progress;
    }

    private static final Map<UUID, Fallen> FALLEN = new HashMap<>();
    private static final Map<UUID, Integer> DECAY = new HashMap<>();

    public static boolean isFallen(UUID id) {
        return FALLEN.containsKey(id);
    }

    /** @return true if the death was turned into a fall. */
    public static boolean onDeath(ServerPlayer p, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || isFallen(p.getUUID())) return false;
        MinecraftServer server = p.server;
        boolean partner = false;
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o != p && (!o.isSpectator() || KeeperWatch.watching(o)) && o.level() == p.level() && !isFallen(o.getUUID())) partner = true;
        }
        WorldState state = WorldState.get(server);
        PlayerRecord r = state.player(p.getUUID());
        r.concern = Math.min(100, r.concern + 15);
        state.setDirty();
        // Alone there may still be somebody who comes, now and then.
        boolean friends = !partner && Friends.willRescue(p);
        if (!partner && !friends) return false;
        fall(p, friends);
        return true;
    }

    /** Puts a player into the fallen state (also used by /core admin fall for testing). */
    public static void fall(ServerPlayer p) {
        fall(p, false);
    }

    private static void fall(ServerPlayer p, boolean friends) {
        MinecraftServer server = p.server;
        FALLEN.put(p.getUUID(), new Fallen());
        DarknessMind.add(WorldState.get(p.server), "fall", 40);
        p.setHealth(1.0F);
        p.removeAllEffects();
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FALL_TICKS + 40, 6, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FALL_TICKS + 40, 10, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, FALL_TICKS + 40, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.GLOWING, FALL_TICKS + 40, 0, false, false));
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.PLAYER_FALL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        p.displayClientMessage(Component.literal(friends ? "Ты падаешь во Тьму. Но от Ядра кто-то бежит." : "Ты падаешь во Тьму. Напарник может поднять тебя.").withStyle(ChatFormatting.DARK_PURPLE), false);
        if (com.snowikss.fadedworld.Config.DISCORD_FALLS.get()) {
            Discord.send("🕯️ " + p.getGameProfile().getName() + " упал(а) во Тьму и ждёт помощи (минута).");
        }
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o == p) continue;
            BlockPos at = p.blockPosition();
            o.sendSystemMessage(Component.literal(p.getGameProfile().getName() + " упал(а) в " + Math.round(o.distanceTo(p))
                    + " бл. (" + at.getX() + " " + at.getY() + " " + at.getZ() + "). Присядь рядом, чтобы поднять. Есть минута.").withStyle(ChatFormatting.GOLD));
        }
        sync(server);
    }

    /** Ends the fall at once, without a partner. */
    public static void release(ServerPlayer p) {
        FALLEN.remove(p.getUUID());
        clearFallEffects(p);
        p.setHealth(p.getMaxHealth());
        sync(p.server);
    }

    /** Tells every client who lies fallen (they draw the body on the ground), how long is left and the rescue progress. */
    public static void sync(MinecraftServer server) {
        java.util.List<com.snowikss.fadedworld.network.FallenPacket.Entry> list = new java.util.ArrayList<>();
        FALLEN.forEach((id, f) -> list.add(new com.snowikss.fadedworld.network.FallenPacket.Entry(id, f.ticksLeft, f.progress * 100 / RESCUE_TICKS)));
        com.snowikss.fadedworld.network.Net.toAll(new com.snowikss.fadedworld.network.FallenPacket(list));
        sentEmpty = list.isEmpty();
    }

    private static boolean sentEmpty = true;

    /**
     * A fallen body does not swim, climb or ride: off any mount, it floats face up at the surface of water or lava
     * (no drowning, no burning), slides down ladders and lies still otherwise. A partner can lift it right there.
     */
    private static void hold(ServerPlayer p) {
        if (p.isPassenger()) p.stopRiding();
        p.setAirSupply(p.getMaxAirSupply());
        p.clearFire();
        net.minecraft.world.phys.Vec3 v = p.getDeltaMovement();
        double vy;
        if (p.isInWater() || p.isInLava()) {
            boolean under = p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || p.isEyeInFluid(net.minecraft.tags.FluidTags.LAVA);
            vy = under ? 0.08 : 0.0;
        } else if (p.onClimbable()) {
            vy = Math.max(-0.15, Math.min(v.y, 0));
        } else {
            vy = Math.min(v.y, 0);
        }
        p.setDeltaMovement(0, vy, 0);
        p.hurtMarked = true;
    }

    /** Water, fire, lava, falling and walls do not hurt a fallen body: only the timer ends the fall. */
    public static boolean ignoresDamage(ServerPlayer p, DamageSource s) {
        return isFallen(p.getUUID()) && (s.is(DamageTypeTags.IS_FIRE) || s.is(DamageTypeTags.IS_DROWNING) || s.is(DamageTypeTags.IS_FALL)
                || s.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL));
    }

    public static void tick(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Fallen>> it = FALLEN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Fallen> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Fallen f = e.getValue();
            if (p == null) {
                it.remove();
                continue;
            }
            f.ticksLeft--;
            p.setHealth(Math.max(1.0F, p.getHealth()));
            hold(p);
            ServerLevel level = p.serverLevel();
            if (f.ticksLeft % 10 == 0) {
                for (ServerPlayer o : level.players()) {
                    for (int i = 0; i < 8; i++) {
                        level.sendParticles(o, ParticleTypes.END_ROD, true, p.getX(), p.getY() + 1 + i * 4, p.getZ(), 2, 0.1, 2, 0.1, 0.0);
                    }
                }
            }
            ServerPlayer helper = null;
            for (ServerPlayer o : level.players()) {
                if (o != p && o.isShiftKeyDown() && !isFallen(o.getUUID()) && o.distanceToSqr(p) < 2.5 * 2.5) helper = o;
            }
            if (helper != null) {
                f.progress += 1 + (helper.getRandom().nextInt(100) < Rays.stat(helper, "rescue") + Callings.rescue(helper) ? 1 : 0);
                if (f.progress % 10 == 0) {
                    helper.displayClientMessage(Component.literal("Поднимаешь... " + (f.progress * 100 / RESCUE_TICKS) + "%").withStyle(ChatFormatting.YELLOW), true);
                }
                if (f.progress >= RESCUE_TICKS) {
                    it.remove();
                    Friends.endRescue(p.getUUID());
                    standUp(p, helper);
                    continue;
                }
            } else {
                f.progress = Math.max(0, f.progress - 2);
            }
            if (Friends.pull(p)) {
                it.remove();
                lifted(p);
                continue;
            }
            if (f.ticksLeft <= 0) {
                it.remove();
                Friends.endRescue(p.getUUID());
                wakeAtCore(p);
            }
        }
        if (server.getTickCount() % 5 == 0 && (!FALLEN.isEmpty() || !sentEmpty)) sync(server);
        if (server.getTickCount() % 20 == 0 && !DECAY.isEmpty()) {
            WorldState state = WorldState.get(server);
            for (Iterator<Map.Entry<UUID, Integer>> it = DECAY.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Integer> e = it.next();
                PlayerRecord r = state.player(e.getKey());
                r.concern = Math.max(0, r.concern - 0.25);
                int left = e.getValue() - 1;
                if (left <= 0 || r.concern <= 0) it.remove();
                else e.setValue(left);
            }
            state.setDirty();
        }
    }

    private static void clearFallEffects(ServerPlayer p) {
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.removeEffect(MobEffects.WEAKNESS);
        p.removeEffect(MobEffects.DARKNESS);
        p.removeEffect(MobEffects.GLOWING);
    }

    private static void standUp(ServerPlayer p, ServerPlayer helper) {
        clearFallEffects(p);
        p.setHealth(8.0F);
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.PLAYER_RESCUE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        Ambience.fx(p.serverLevel(), FxPacket.Kind.LIGHT_RING, p.blockPosition(), 5, 48);
        p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
        DECAY.put(p.getUUID(), 10 * 60);
        p.displayClientMessage(Component.literal(helper.getGameProfile().getName() + " вытащил(а) тебя из Тьмы.").withStyle(ChatFormatting.GOLD), false);
        helper.displayClientMessage(Component.literal("Ты поднял(а) " + p.getGameProfile().getName() + ".").withStyle(ChatFormatting.GOLD), true);
    }

    /** Pulled out by small hands: weaker than after a partner's help, and the concern stays. */
    private static void lifted(ServerPlayer p) {
        clearFallEffects(p);
        p.setHealth(5.0F);
        p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 24, 0.4, 0.6, 0.4, 0.03);
        p.displayClientMessage(Component.literal("Тебя подняли. Руки были маленькие, но их хватило.").withStyle(ChatFormatting.GOLD), false);
    }

    /** To the place beside the Core, or right above it when somebody has built there. */
    static void toCore(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        BlockPos at = level.getSharedSpawnPos();
        for (int i = 0; i < 12 && !level.noCollision(p.getType().getAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5)); i++) at = at.above();
        p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 0);
    }

    private static void wakeAtCore(ServerPlayer p) {
        clearFallEffects(p);
        WorldState state = WorldState.get(p.server);
        boolean dark = state.corePos != null && Border.distToCenter(state, p) > state.radius;
        ServerLevel level = p.server.overworld();
        toCore(p);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(Math.max(p.getFoodData().getFoodLevel(), 14));
        p.displayClientMessage(Component.literal("Ты очнулся у Ядра. Тьма запомнила тебя.").withStyle(ChatFormatting.DARK_GRAY), false);
        Callings.woke(p, dark);
        Capers.returned(p);
        if (state.corePos != null) {
            level.playSound(null, state.corePos, ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
        }
    }

    public static void forget(UUID id) {
        FALLEN.remove(id);
    }

    public static void clear() {
        FALLEN.clear();
        DECAY.clear();
    }

    private Rescue() {}
}
