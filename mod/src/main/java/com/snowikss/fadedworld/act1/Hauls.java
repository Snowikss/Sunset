package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A chest can be carried off whole, lock and all: slowly alone, almost lightly with somebody at the other end. Running with it is heard. */
final class Hauls {
    private static final UUID HEAVY = UUID.fromString("7f0e1c52-91a4-4f0b-8a35-5b1d2f6c9e10");

    /** What is in each: pieces of the night, sparks, keepsakes. */
    private static final Map<HaulChest, int[]> ALL = new HashMap<>();
    private static final Map<UUID, HaulChest> HELD = new HashMap<>();
    private static final Map<UUID, Long> BUSY = new HashMap<>();

    static void clear() {
        for (HaulChest c : ALL.keySet()) c.discard();
        ALL.clear();
        HELD.clear();
        BUSY.clear();
    }

    static boolean holds(ServerPlayer p) {
        return HELD.containsKey(p.getUUID());
    }

    /** Takes the chest from its place. */
    static void tear(ServerPlayer p, BlockPos at, int[] inside) {
        ServerLevel level = p.serverLevel();
        HaulChest c = ModEntities.HAUL_CHEST.get().create(level);
        c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 0);
        level.addFreshEntity(c);
        ALL.put(c, inside);
        level.playSound(null, at, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.7F, 0.6F);
        lift(p, c);
        Act1.say(p, "Сундук твой, целиком. Вдвоём нести легче. ПКМ: поставить.", ChatFormatting.LIGHT_PURPLE);
    }

    static void lift(ServerPlayer p, HaulChest c) {
        long now = p.level().getGameTime();
        if (p.isSpectator() || holds(p) || !ALL.containsKey(c) || HELD.containsValue(c) || BUSY.getOrDefault(p.getUUID(), 0L) > now) return;
        BUSY.put(p.getUUID(), now + 10);
        HELD.put(p.getUUID(), c);
        c.who(p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    /** A click while the hands are full: it is set down. True if they were. */
    static boolean put(ServerPlayer p) {
        HaulChest c = HELD.get(p.getUUID());
        if (c == null) return false;
        long now = p.level().getGameTime();
        if (BUSY.getOrDefault(p.getUUID(), 0L) > now) return true;
        BUSY.put(p.getUUID(), now + 10);
        down(p, c);
        return true;
    }

    private static void down(ServerPlayer p, HaulChest c) {
        HELD.remove(p.getUUID());
        weigh(p, 0);
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot()).scale(0.9), to = p.position().add(f);
        ServerLevel level = p.serverLevel();
        if (!level.getBlockState(BlockPos.containing(to.add(0, 0.3, 0))).getCollisionShape(level, BlockPos.containing(to.add(0, 0.3, 0))).isEmpty()) to = p.position();
        c.who(null);
        c.moveTo(to.x, to.y, to.z, p.getYRot(), 0);
        level.playSound(null, p.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.6F);
    }

    private static void weigh(ServerPlayer p, double much) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        var now = speed.getModifier(HEAVY);
        if (now != null && now.getAmount() == -much) return;
        speed.removeModifier(HEAVY);
        if (much > 0) speed.addTransientModifier(new AttributeModifier(HEAVY, "fadedworld act1 chest", -much, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    /** Whoever is caught or goes away leaves it where it fell. */
    static void lose(ServerPlayer p) {
        HaulChest c = HELD.get(p.getUUID());
        if (c != null) down(p, c);
        else weigh(p, 0);
    }

    static void tick(ServerLevel level) {
        for (var e : new HashMap<>(HELD).entrySet()) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            HaulChest c = e.getValue();
            if (p == null || p.level() != level || !p.isAlive()) {
                HELD.remove(e.getKey());
                c.who(null);
                continue;
            }
            boolean two = level.players().stream().anyMatch(o -> o != p && !o.isSpectator() && !holds(o) && o.distanceToSqr(p) < 3.5 * 3.5);
            weigh(p, two ? 0.1 : 0.42);
            c.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            // what is inside rattles when one runs
            if (p.isSprinting() && level.getGameTime() % 32 < 4) {
                level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 1, 0.8F);
                Act1.lure(p.position());
            }
        }
    }

    /** At the tear: what was in the chest, or null. */
    static int[] home(ServerPlayer p) {
        HaulChest c = HELD.remove(p.getUUID());
        if (c == null) return null;
        weigh(p, 0);
        int[] inside = ALL.remove(c);
        c.discard();
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.act1("give"), SoundSource.PLAYERS, 1, 0.7F);
        return inside;
    }

    private Hauls() {}
}
