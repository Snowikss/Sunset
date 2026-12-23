package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Ambience;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.LightFolk;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. The Guide: a blind beast with six dead lamps. Lit by the Keepers, it walks out through the Wall, and whoever
 * stays in its light may walk with it. Far out it digs something up, then brings them back. Shadows try to blow the lamps out.
 */
public class GuideEntity extends LightDweller {
    public static final int LAMPS = 6, ENOUGH = 3;
    private static final EntityDataAccessor<Byte> LIT = SynchedEntityData.defineId(GuideEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> BOW = SynchedEntityData.defineId(GuideEntity.class, EntityDataSerializers.BOOLEAN);

    public enum Step { COME, WAIT, OUT, DIG, BACK, LEAVE }

    private float bow, bowOld;      // client

    private Step step = Step.COME;
    private int time, started, alone, blow, dim;
    private Vec3 from, to;
    private double along;
    private final Set<UUID> party = new HashSet<>();
    private final List<DarkMonster> shadows = new ArrayList<>();
    private int waves, halt;
    /** Tests: goes on without anybody following. */
    public boolean unattended;
    public int found;

    public GuideEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LIT, (byte) 0);
        entityData.define(BOW, false);
    }

    public int lit() {
        return entityData.get(LIT);
    }

    public Step step() {
        return step;
    }

    public float bowAmount(float partial) {
        float k = Mth.lerp(partial, bowOld, bow);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            bowOld = bow;
            bow = Mth.clamp(bow + (entityData.get(BOW) ? 0.04F : -0.04F), 0, 1);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5, 2.5, 2.5);
    }

    @Override
    protected int brightness() {
        return lit() == 0 ? 0 : 8 + lit();
    }

    // ------------------------------------------------------------------ the light people walk in

    /** On the way: its light holds the Darkness off. */
    public boolean travelling() {
        return isAlive() && (step == Step.OUT || step == Step.DIG || step == Step.BACK);
    }

    public double reach() {
        return 6 + Math.max(lit(), dim > 0 ? 1 : 0);
    }

    public boolean covers(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ(), r = reach();
        return travelling() && (lit() > 0 || dim > 0) && dx * dx + dz * dz <= r * r;
    }

    // ------------------------------------------------------------------ life

    private void next(Step s) {
        step = s;
        time = 0;
        entityData.set(BOW, s == Step.DIG);
        getNavigation().stop();
        if (s == Step.LEAVE) shadows.forEach(m -> m.setWary(true));       // they go home as well
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        time++;
        if (random.nextInt(170) == 0) play(ModSounds.GUIDE_CHIME.get(), 0.7F, 1);
        if (random.nextInt(260) == 0) play(ModSounds.GUIDE_BREATH.get(), 0.6F, 1);
        if (dim > 0) dim--;
        double d = Border.distToCenter(state, position()), cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        switch (step) {
            case COME -> {
                double k = (state.radius - 7) / Math.max(1, d);
                if (d < state.radius - 5 || go(cx + (getX() - cx) * k, cz + (getZ() - cz) * k, 1) || time > 1200) next(Step.WAIT);
            }
            case WAIT -> waiting(level, state);
            case OUT -> {
                if (travel(level, to)) next(Step.DIG);
                else if (waves == 0 && along > from.distanceTo(to) * 0.55) wave(level, state);
            }
            case DIG -> dig(level, state);
            case BACK -> {
                if (waves == 2 && along > from.distanceTo(to) * 0.3) wave(level, state);
                if (travel(level, from)) arrived(level, state);
            }
            case LEAVE -> {
                if (goOut(state, 1) || time > 1800) discard();
            }
        }
        if (travelling()) guard(level);
    }

    private void waiting(ServerLevel level, WorldState state) {
        ServerPlayer near = nearest(14);
        if (near != null) getLookControl().setLookAt(near, 10, 10);
        if (lit() >= ENOUGH) {
            // A little time to put more fire in, or to fetch the others.
            if (started == 0) {
                started = 200;
                play(ModSounds.GUIDE_BREATH.get(), 1, 1.1F);
                tell(level, 24, "Он поднимает голову. Сейчас пойдёт за Стену. Пока ты в его свете, Тьма тебя не тронет.");
            } else if (--started == 1) setOut(level, state);
            return;
        }
        if (near != null && time % 200 == 40) near.displayClientMessage(LightFolk.quiet("Фонари на его рогах погасли. Может, у тебя найдётся огонь?"), true);
        if (time > 20 * 60 * 5) next(Step.LEAVE);
    }

    private void setOut(ServerLevel level, WorldState state) {
        from = position();
        to = LightFolk.goal(level, state, this, 26 + 6 * lit());
        along = 0;
        waves = 0;
        alone = 0;
        next(Step.OUT);
    }

    /** From one point to another along a straight line, but only as long as somebody comes along. */
    private boolean travel(ServerLevel level, Vec3 goal) {
        if (time % 20 == 0) {
            boolean lagging = false, any = false;
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || !p.isAlive()) continue;
                double d = p.position().subtract(position()).horizontalDistance();
                if (d < reach() + 1) {
                    party.add(p.getUUID());
                    any = true;
                } else if (party.contains(p.getUUID()) && d < 24) lagging = true;
            }
            alone = any || unattended ? 0 : alone + 1;
            if (alone > 60) next(Step.LEAVE);
            if (alone > 0 || lagging || lit() == 0) {
                getNavigation().stop();
                halt = 20;
            }
        }
        if (halt > 0) {
            halt--;
            ServerPlayer p = nearest(24);
            if (p != null) getLookControl().setLookAt(p, 10, 10);
            return false;
        }
        Vec3 start = goal == to ? from : to, line = goal.subtract(start).multiply(1, 0, 1);
        double total = line.length();
        if (total < 1) return true;
        Vec3 dir = line.scale(1 / total);
        along = Math.max(along, position().subtract(start).dot(dir));
        if (along >= total - 2.5) return true;
        Vec3 way = start.add(dir.scale(Math.min(total, along + 8)));
        go(way.x, way.z, 1);
        return false;
    }

    private void dig(ServerLevel level, WorldState state) {
        if (time % 40 == 20 && time < 260) {
            play(ModSounds.GUIDE_STAMP.get(), 1, 1);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 0.2, getZ(), 12, 1.2, 0.1, 1.2, 0.03);
        }
        if (time == 140) wave(level, state);
        if (time == 240) {
            found = LightFolk.unearth(level, blockPosition(), 6 + lit() * 2);
            play(ModSounds.CORE_SPECIAL.get(), 0.8F, 0.8F);
            Ambience.fx(level, FxPacket.Kind.LIGHT_RING, blockPosition(), 8, 48);
            for (ServerPlayer p : followers(level)) LightFolk.gift(p, "guide", position().add(0, 1, 0));
            tell(level, 24, "Под копытом что-то светится. Он подождёт, пока ты копаешь.");
            entityData.set(BOW, false);
        }
        if (time == 240 + 20 * 40) tell(level, 24, "Он поворачивает назад.");
        if (time > 240 + 20 * 45) {
            along = 0;
            next(Step.BACK);
        }
    }

    private void arrived(ServerLevel level, WorldState state) {
        if (lit() >= ENOUGH) {
            for (ServerPlayer p : followers(level)) LightFolk.ray(p, "огонь донесён обратно");
        }
        play(ModSounds.GUIDE_CHIME.get(), 1, 0.9F);
        next(Step.LEAVE);
    }

    public List<ServerPlayer> followers(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.isAlive() && p.distanceToSqr(this) < 20 * 20) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------ trouble

    private void wave(ServerLevel level, WorldState state) {
        waves++;
        List<ServerPlayer> who = followers(level);
        for (int i = 0; i < Math.min(3, who.size()); i++) {
            DarkMonster m = LightFolk.ambush(level, state, this, i);
            if (m == null) continue;
            m.setTarget(who.get(i));
            shadows.add(m);
        }
    }

    /** Shadows close to it blow its lamps out one by one. */
    private void guard(ServerLevel level) {
        shadows.removeIf(m -> !m.isAlive());
        if (tickCount % 10 != 0) return;
        for (DarkMonster m : shadows) if (m.getTarget() == null) m.getNavigation().moveTo(this, 1);
        boolean close = lit() > 0 && !level.getEntitiesOfClass(DarkMonster.class, getBoundingBox().inflate(3), DarkMonster::isAlive).isEmpty();
        blow = close ? blow + 10 : Math.max(0, blow - 5);
        if (blow < 60) return;
        blow = 0;
        entityData.set(LIT, (byte) (lit() - 1));
        play(ModSounds.CANDLE_OUT.get(), 1, 0.8F);
        if (lit() == 0) {
            dim = 20 * 15;
            tell(level, 24, "Последний фонарь погас. Скорее, дай ему огня!");
        } else tell(level, 24, "Тень задула фонарь.");
    }

    private void tell(ServerLevel level, double dist, String text) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(this) < dist * dist) p.displayClientMessage(LightFolk.quiet(text), true);
    }

    // ------------------------------------------------------------------ hands

    private static boolean isFire(ItemStack s) {
        return s.is(Items.TORCH) || s.is(Items.SOUL_TORCH) || s.is(Items.LANTERN) || s.is(Items.COAL) || s.is(Items.CHARCOAL) || s.is(Items.FLINT_AND_STEEL)
                || s.is(Items.FIRE_CHARGE) || s.is(ModItems.SMOLDERING_EMBER.get()) || s.is(ModItems.LIGHT_SHARD.get());
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!isFire(s) || lit() >= LAMPS || step == Step.LEAVE) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        light();
        if (s.is(Items.FLINT_AND_STEEL)) s.hurtAndBreak(1, p, q -> q.broadcastBreakEvent(hand));
        else if (!p.getAbilities().instabuild) s.shrink(1);
        return InteractionResult.CONSUME;
    }

    public void light() {
        entityData.set(LIT, (byte) Math.min(LAMPS, lit() + 1));
        dim = 0;
        play(ModSounds.GUIDE_LAMP.get(), 1, 0.85F + 0.07F * lit());
        ((ServerLevel) level()).sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 4, getZ(), 14, 0.8, 0.4, 0.8, 0.02);
    }

    /** Tests: skips the greeting. */
    public void rush() {
        next(Step.WAIT);
        while (lit() < ENOUGH) light();
        started = 5;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState s) {
        play(ModSounds.GUIDE_STEP.get(), 0.5F, 1);
    }

    @Override
    public int getMaxHeadYRot() {
        return 60;
    }
}
