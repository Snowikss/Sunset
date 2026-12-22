package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.network.GesturePacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * SPOILERS. Two of the neighbours cannot walk past a ripe field. Every few days one pulls out a single ripe thing (it grows again) and runs.
 * Only from beds, never from chests. Caught, it gives the thing back and is very sorry; the Keeper may scold it, or stroke it.
 */
public final class Mischief {
    private static final int SNEAK = 1, RUN = 2, CAUGHT = 3;
    private static final Random RANDOM = new Random();
    private static final Map<UUID, Long> WARMED = new HashMap<>();
    static Warmling thief;
    private static int phase, left;
    private static BlockPos crop;
    private static boolean told;

    static void clear() {
        thief = null;
        phase = 0;
        WARMED.clear();
    }

    private static Item harvest(BlockState b) {
        if (!(b.getBlock() instanceof CropBlock c) || !c.isMaxAge(b)) return null;
        Block k = b.getBlock();
        return k == Blocks.CARROTS ? Items.CARROT : k == Blocks.POTATOES ? Items.POTATO : k == Blocks.BEETROOTS ? Items.BEETROOT : k == Blocks.WHEAT ? Items.WHEAT : null;
    }

    static void everySecond(ServerLevel level, WorldState s, long t, boolean calm) {
        if (thief != null) {
            step(level, s, calm);
            return;
        }
        if (!calm || !Config.LIFE_MISCHIEF.get() || t < 2600 || t > 9800 || RANDOM.nextInt(90) != 0) return;
        long day = level.getDayTime() / 24000;
        if (day < s.settlers.getLong("theftDay")) return;
        Warmling w = Settlers.ALIVE[RANDOM.nextBoolean() ? Settlers.PLAY : Settlers.RAIN];
        if (w == null || w.isRemoved() || w.sulk > 0 || w.errand > 0 || w.tagLeft > 0 || w.homeward > 0 || w.isArmed() || !w.icon().isEmpty() || Friends.busy(w)) return;
        // Somebody must have a chance to notice, otherwise it is no fun.
        ServerPlayer p = Settlers.nearestTo(level, w.blockPosition(), 40);
        if (p == null) return;
        BlockPos at = ripe(level, s, p.blockPosition());
        if (at == null) return;
        s.settlers.putLong("theftDay", day + 3);
        s.setDirty();
        begin(w, at);
    }

    private static void begin(Warmling w, BlockPos at) {
        thief = w;
        crop = at;
        phase = SNEAK;
        left = 40;
        told = false;
    }

    private static BlockPos ripe(ServerLevel level, WorldState s, BlockPos near) {
        double r = Math.max(14, CoreManager.safeRadius(s, s.radius));
        BlockPos best = null;
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(near.offset(-24, -5, -24), near.offset(24, 5, 24))) {
            BlockState b = level.getBlockState(q);
            if (!(b.getBlock() instanceof CropBlock) || harvest(b) == null || Border.distToCenter(s, Vec3.atCenterOf(q)) > r) continue;
            if (RANDOM.nextInt(++n) == 0) best = q.immutable();
        }
        // One of many: the last carrot stays.
        return n >= 6 ? best : null;
    }

    private static void step(ServerLevel level, WorldState s, boolean calm) {
        Warmling w = thief;
        if (w.isRemoved() || w.isArmed() || (!calm && phase != CAUGHT)) {
            if (!w.isRemoved()) {
                w.setIcon(ItemStack.EMPTY);
                w.setChoice(Warmling.NOTHING);
            }
            thief = null;
            return;
        }
        w.errand = 3;
        left--;
        ServerPlayer p = Settlers.nearestTo(level, w.blockPosition(), 32);
        switch (phase) {
            case SNEAK -> {
                w.lookFor(Vec3.atCenterOf(crop), 30);
                Item loot = harvest(level.getBlockState(crop));
                if (loot == null || left <= 0) {
                    thief = null;
                } else if (w.distanceToSqr(Vec3.atCenterOf(crop)) > 3) Settlers.walk(w, Vec3.atBottomCenterOf(crop), 0.9);
                else {
                    BlockState b = level.getBlockState(crop);
                    level.setBlock(crop, ((CropBlock) b.getBlock()).getStateForAge(0), 2);
                    level.playSound(null, crop, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.9F, 1.1F);
                    level.sendParticles(ParticleTypes.POOF, crop.getX() + 0.5, crop.getY() + 0.3, crop.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
                    w.setIcon(new ItemStack(loot));
                    Settlers.say(w, "folk.t.grab", 2, p);
                    phase = RUN;
                    left = 45;
                }
            }
            case RUN -> {
                if (left <= 0) {
                    // Got away with it. This time.
                    w.setIcon(ItemStack.EMPTY);
                    w.getNavigation().stop();
                    w.setMood(Warmling.EAT, 120);
                    w.errand = 6;
                    Settlers.say(w, "folk.t.away", 2);
                    thief = null;
                } else if (p != null && p.distanceToSqr(w) < 12 * 12) Settlers.flee(level, s, w, p, 1.6);
                else if (left % 5 == 0) w.setMood(Warmling.JOY, 30);
            }
            default -> {
                w.getNavigation().stop();
                w.setMood(Warmling.SORRY, 40);
                if (p != null) w.lookFor(p.position(), 30);        // at the feet, not in the eyes
                if (left % 3 == 0) level.sendParticles(ParticleTypes.FALLING_WATER, w.getX(), w.getY() + 0.62, w.getZ(), 2, 0.12, 0.02, 0.12, 0);
                if (left % 7 == 0) level.playSound(null, w.blockPosition(), SettlerSounds.upset(), SoundSource.NEUTRAL, 0.35F, 1.7F);
                if (left <= 0) {
                    w.setChoice(Warmling.NOTHING);
                    w.setMood(Warmling.CALM, 0);
                    Settlers.say(w, "folk.t.never", 2, p);
                    thief = null;
                }
            }
        }
    }

    /** @return true if this touch was about the stolen thing. */
    static boolean onTouch(ServerPlayer p, Warmling w) {
        if (w != thief) return false;
        ServerLevel level = p.serverLevel();
        if (phase == RUN || phase == SNEAK) {
            ItemStack loot = w.icon();
            w.setIcon(ItemStack.EMPTY);
            if (!loot.isEmpty()) Settlers.give(level, w, p, loot.copy());
            phase = CAUGHT;
            left = 30;
            w.getNavigation().stop();
            w.setMood(Warmling.SORRY, 60);
            w.setChoice(Warmling.FORGIVE);
            w.lookFor(p.position(), 60);
            Settlers.say(w, "folk.t.caught", 2, p);
            return true;
        }
        answer(p, w, !p.isShiftKeyDown());
        return true;
    }

    static void answer(ServerPlayer p, Warmling w, boolean scold) {
        if (w != thief || phase != CAUGHT) return;
        w.setChoice(Warmling.NOTHING);
        if (!scold) {
            pet(p, w);
            thief = null;
            Settlers.say(w, "folk.t.forgiven", 2, p);
            return;
        }
        if (told) return;
        told = true;
        left = Math.max(left, 14);
        gesture(p, GesturePacket.SCOLD);
        p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.35F, 0.8F);
        Scheduler.later(30, () -> {
            if (!w.isRemoved()) Settlers.say(w, "folk.t.sorry", 2, p);
        });
    }

    /** A warm hand on a warm head. Heals any offence. */
    static void pet(ServerPlayer p, Warmling w) {
        ServerLevel level = p.serverLevel();
        gesture(p, GesturePacket.PET);
        w.getNavigation().stop();
        w.errand = 3;
        w.lookFor(p.getEyePosition(), 60);
        if (w.sulk > 0) w.sulk = 1;
        w.setMood(Warmling.PURR, 50);
        level.playSound(null, w.blockPosition(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, 0.5F, 1.5F);
        Scheduler.later(24, () -> {
            if (!w.isRemoved()) level.sendParticles(ParticleTypes.HEART, w.getX(), w.getY() + 1.1, w.getZ(), 2, 0.25, 0.15, 0.25, 0);
        });
        long now = level.getGameTime();
        if (now < WARMED.getOrDefault(p.getUUID(), 0L)) return;
        WARMED.put(p.getUUID(), now + 6000);
        Friends.warm(WorldState.get(p.server), p.getUUID(), 1);
        Settlers.say(w, "folk.p.pet", 1, p);
    }

    private static void gesture(ServerPlayer p, int kind) {
        Net.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new GesturePacket(p.getId(), kind));
    }

    // ------------------------------------------------------------------ CI

    /** A field in the sky; one of them is sent there. Ask later with testReport. */
    static String test(ServerLevel level, WorldState s) {
        Warmling w = Settlers.ALIVE[Settlers.PLAY];
        if (w == null || w.isRemoved()) return "Mischief: nobody";
        BlockPos c = s.corePos.above(56);
        for (int i = 0; i < 9; i++) {
            BlockPos q = c.offset(i % 3 - 1, 0, i / 3 - 1);
            level.setBlock(q.below(), Blocks.FARMLAND.defaultBlockState(), 2);
            level.setBlock(q, ((CropBlock) Blocks.CARROTS).getStateForAge(7), 2);
        }
        BlockPos found = ripe(level, s, c);
        Vec3 back = w.position();
        begin(w, c);
        w.setPos(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        step(level, s, true);
        boolean stolen = w.icon().is(Items.CARROT) && level.getBlockState(c).is(Blocks.CARROTS) && harvest(level.getBlockState(c)) == null;
        w.setIcon(ItemStack.EMPTY);
        w.setPos(back.x, back.y, back.z);
        thief = null;
        int ripe = 0;
        for (int i = 0; i < 9; i++) if (harvest(level.getBlockState(c.offset(i % 3 - 1, 0, i / 3 - 1))) != null) ripe++;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 0, 1))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        return "Mischief: found " + (found != null) + ", stolen " + stolen + ", left " + ripe;
    }

    private Mischief() {}
}
