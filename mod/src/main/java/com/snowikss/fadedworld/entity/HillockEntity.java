package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.KindGuests;
import com.snowikss.fadedworld.game.LightFolk;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * SPOILERS. The Hillock: walks in of a morning, lies down in the light and sleeps like a piece of the land. What grows near it grows
 * faster, whoever sits by it calms down, and in the beds on its back there is room for what the players plant.
 */
public class HillockEntity extends LightDweller {
    private static final EntityDataAccessor<Byte> GARDEN = SynchedEntityData.defineId(HillockEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> RESTS = SynchedEntityData.defineId(HillockEntity.class, EntityDataSerializers.BOOLEAN);

    private float rest, restOld;      // client
    private int time, flowers;
    private boolean leaves;

    public HillockEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.MOVEMENT_SPEED, 0.15).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(GARDEN, (byte) 0);
        entityData.define(RESTS, false);
    }

    /** One bit for each bed with something in it. */
    public int garden() {
        return entityData.get(GARDEN);
    }

    public void setGarden(int beds) {
        entityData.set(GARDEN, (byte) Math.min(beds, (1 << KindGuests.BEDS) - 1));
    }

    public boolean rests() {
        return entityData.get(RESTS);
    }

    public void setRests(boolean on) {
        entityData.set(RESTS, on);
    }

    public float restAmount(float partial) {
        float k = Mth.lerp(partial, restOld, rest);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            restOld = rest;
            rest = Mth.clamp(rest + (rests() ? 0.02F : -0.02F), 0, 1);
        }
    }

    /** Asleep it is ground like any other: one can stand and sit on it. */
    @Override
    public boolean canBeCollidedWith() {
        return isAlive() && rests();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 2.5, 1.5);
    }

    @Override
    protected int brightness() {
        return 10;
    }

    public void leave() {
        if (leaves) return;
        leaves = true;
        time = 0;
        setRests(false);
        play(ModSounds.HILLOCK_WAKE.get(), 1, 1);
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        time++;
        if (leaves) {
            if (time < 60) return;             // it takes its time to get up
            if (time % 24 == 0) {
                play(ModSounds.HILLOCK_STEP.get(), 0.6F, 1);
                bloom(level);
            }
            if (goOut(state, 1) || time > 3000) discard();
            return;
        }
        if (!rests()) {
            if (time % 24 == 0) play(ModSounds.HILLOCK_STEP.get(), 0.6F, 1);
            double d = Border.distToCenter(state, position()), in = Math.max(5, state.radius - 10), k = in / Math.max(1, d);
            double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
            if (d < in + 1 || go(cx + (getX() - cx) * k, cz + (getZ() - cz) * k, 1) || time > 1800) {
                getNavigation().stop();
                setRests(true);
                time = 0;
                play(ModSounds.HILLOCK_BREATH.get(), 1, 1);
            }
            return;
        }
        getNavigation().stop();
        if (random.nextInt(220) == 0) play(ModSounds.HILLOCK_BREATH.get(), 0.7F, 1);
        if (time % 60 == 0) KindGuests.grow(level, blockPosition(), random);
        if (time % 20 == 0) for (ServerPlayer p : level.players()) if (p.distanceToSqr(this) < 5 * 5) KindGuests.calm(state, p, 0.5);
        if (time > 20 * 90 && level.getDayTime() % 24000 >= 11500 || time > 20 * 60 * 8) {
            KindGuests.woke(level, this);
            leave();
        }
    }

    /** Flowers where it has trodden, a handful on the whole way. */
    private void bloom(ServerLevel level) {
        if (flowers >= 8 || random.nextInt(2) == 0) return;
        BlockPos p = blockPosition().offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
        if (KindGuests.flower(level, p, random)) flowers++;
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!rests()) p.displayClientMessage(LightFolk.quiet(leaves ? "Ему пора. Придёт ещё." : "Он ищет, где прилечь."), true);
        else if (KindGuests.plant(p, this, p.getMainHandItem())) {
            play(ModSounds.HILLOCK_BREATH.get(), 0.8F, 1.15F);
            ((ServerLevel) level()).sendParticles(ModParticles.GROW_MOTE.get(), getX(), getY() + 2.2, getZ(), 12, 0.9, 0.2, 0.9, 0.01);
        }
        return InteractionResult.CONSUME;
    }
}
