package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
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
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * SPOILERS. The Sky Ray: on clear nights the big one swims in circles over the light and calls. Its young one has fallen down somewhere
 * near the edge; whoever picks it up is followed by it, and under the mother the two find each other again.
 */
public class SkyRayEntity extends LightDweller {
    private static final EntityDataAccessor<Boolean> YOUNG = SynchedEntityData.defineId(SkyRayEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TIRED = SynchedEntityData.defineId(SkyRayEntity.class, EntityDataSerializers.BOOLEAN);

    /** The big one: ROAM, STOOP to its young, LEAVE. The young one: LOST on the ground, CARRIED behind somebody, HOME beside its mother, LEAVE. */
    public enum Step { ROAM, STOOP, LOST, CARRIED, HOME, LEAVE }

    private static final double ROOF = 14;

    private float bank, bankOld, tired, tiredOld;      // client
    private Step step = Step.ROAM;
    private int time;
    private double angle;
    private ServerPlayer friend;
    public SkyRayEntity other;

    public SkyRayEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(YOUNG, false);
        entityData.define(TIRED, false);
    }

    public boolean young() {
        return entityData.get(YOUNG);
    }

    public Step step() {
        return step;
    }

    /** Makes it the little one, lying where it has fallen. */
    public void fallen() {
        entityData.set(YOUNG, true);
        entityData.set(TIRED, true);
        step = Step.LOST;
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (YOUNG.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions d = super.getDimensions(pose);
        return young() ? EntityDimensions.scalable(0.9F, 0.7F) : d;
    }

    public float bankAmount(float partial) {
        return Mth.lerp(partial, bankOld, bank);
    }

    public float tiredAmount(float partial) {
        float k = Mth.lerp(partial, tiredOld, tired);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        bankOld = bank;
        bank += (Mth.clamp(Mth.wrapDegrees(getYRot() - yRotO) * 0.12F, -0.5F, 0.5F) - bank) * 0.08F;
        tiredOld = tired;
        tired = Mth.clamp(tired + (entityData.get(TIRED) ? 0.05F : -0.05F), 0, 1);
        if (!young() && random.nextInt(3) == 0)
            level().addParticle(ModParticles.LIGHT_MOTE.get(), getX() + (random.nextDouble() - 0.5) * 6, getY(), getZ() + (random.nextDouble() - 0.5) * 6, 0, -0.03, 0);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(young() ? 1.5 : 6);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 160 * 160;
    }

    @Override
    protected int brightness() {
        return young() ? 8 : 0;      // a light block high in the sky would only cost time
    }

    public void leave() {
        if (step == Step.LEAVE) return;
        step = Step.LEAVE;
        time = 0;
        friend = null;
        entityData.set(TIRED, false);
    }

    /** One step through the air towards a point; the body turns the way it flies. */
    protected void fly(Vec3 to, double speed, float turn) {
        Vec3 d = to.subtract(position());
        double l = d.length();
        Vec3 want = l < 0.05 ? Vec3.ZERO : d.scale(Math.min(speed, l * 0.2) / l);
        Vec3 v = getDeltaMovement().lerp(want, 0.12);
        setDeltaMovement(v);
        if (v.horizontalDistanceSqr() > 0.0009) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, turn));
        }
        setXRot(Mth.clamp((float) (-Math.atan2(v.y, Math.max(0.05, v.horizontalDistance())) * Mth.RAD_TO_DEG), -35, 35));
        yBodyRot = yHeadRot = getYRot();
    }

    private double ground(double x, double z) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        time++;
        if (young()) small(level, state);
        else big(level, state);
    }

    private void big(ServerLevel level, WorldState state) {
        if (step != Step.LEAVE && random.nextInt(320) == 0) play(ModSounds.RAY_SONG.get(), 4, 1);
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        switch (step) {
            case STOOP -> {
                if (other == null || other.isRemoved() || other.step == Step.LOST) {
                    step = Step.ROAM;
                    return;
                }
                Vec3 to = other.position();
                // a tree or a roof overhead is no hindrance, the little one comes up to it; only from deep under the ground it cannot be fetched
                double over = ground(to.x, to.z) - to.y;
                fly(new Vec3(to.x, to.y + Math.max(4.5, over + 4), to.z), 0.35, 4);
                if (over < ROOF && Math.hypot(to.x - getX(), to.z - getZ()) < 5 && getY() - to.y < Math.max(7, over + 7)) {
                    play(ModSounds.RAY_SONG.get(), 4, 1.12F);
                    level.sendParticles(ModParticles.LIGHT_MOTE.get(), to.x, to.y + 1, to.z, 40, 1.2, 0.8, 1.2, 0.03);
                    KindGuests.together(level, this, other, other.friend);
                    other.step = Step.HOME;
                    other.friend = null;
                    step = Step.ROAM;
                    time = 0;
                }
            }
            case LEAVE -> {
                double d = Math.max(1, Math.hypot(getX() - cx, getZ() - cz));
                fly(new Vec3(getX() + (getX() - cx) / d * 20, getY() + 9, getZ() + (getZ() - cz) / d * 20), 0.5, 3);
                if (time > 260) discard();
            }
            default -> {
                if (time == 1) angle = Math.atan2(getZ() - cz, getX() - cx);
                double r = Mth.clamp(state.radius * 0.6, 12, 40);
                angle += 0.26 / r;
                double x = cx + Math.cos(angle) * r, z = cz + Math.sin(angle) * r;
                double y = Math.max(ground(x, z), state.corePos.getY()) + 15;
                fly(new Vec3(x, y, z), 0.42, 3);
                boolean home = other != null && !other.isRemoved() && other.step == Step.HOME;
                if (other != null && !other.isRemoved() && other.step == Step.CARRIED) {
                    double dx = other.getX() - getX(), dz = other.getZ() - getZ();
                    if (dx * dx + dz * dz < 22 * 22) step = Step.STOOP;
                } else if (home && time > 20 * 60) {
                    leave();
                    other.leave();
                }
            }
        }
    }

    private void small(ServerLevel level, WorldState state) {
        noPhysics = step != Step.LOST;
        setNoGravity(step != Step.LOST);
        switch (step) {
            case LOST -> {
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (time % 90 == 0) play(ModSounds.RAY_SQUEAK.get(), 1.4F, 1);
                if (time % 10 == 0) level.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 0.6, getZ(), 1, 0.2, 0.3, 0.2, 0.02);
            }
            case CARRIED -> {
                if (friend == null || friend.isRemoved() || !friend.isAlive() || friend.level() != level || friend.distanceToSqr(this) > 48 * 48) {
                    friend = null;
                    step = Step.LOST;
                    entityData.set(TIRED, true);
                    return;
                }
                double a = friend.tickCount * 0.05;
                Vec3 back = Vec3.directionFromRotation(0, friend.getYRot()).scale(-0.9);
                fly(friend.position().add(back.x + Math.cos(a) * 0.7, 2.3 + Math.sin(a * 1.7) * 0.2, back.z + Math.sin(a) * 0.7), 0.7, 12);
                if (random.nextInt(200) == 0) play(ModSounds.RAY_SQUEAK.get(), 0.5F, 1.15F);
            }
            case HOME -> {
                if (other == null || other.isRemoved()) {
                    leave();
                    return;
                }
                Vec3 side = Vec3.directionFromRotation(0, other.getYRot() + 115).scale(3.6);
                fly(other.position().add(side.x, 1.3, side.z), 0.75, 10);
            }
            default -> {
                fly(position().add(getDeltaMovement().x * 40, 9, getDeltaMovement().z * 40), 0.5, 5);
                if (time > 240) discard();
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!young() || step != Step.LOST) return InteractionResult.PASS;
        friend = p;
        step = Step.CARRIED;
        entityData.set(TIRED, false);
        play(ModSounds.RAY_SQUEAK.get(), 1, 1.2F);
        p.displayClientMessage(LightFolk.quiet("Он держится за тебя. Наверху кто-то ищет его."), true);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void checkFallDamage(double y, boolean ground, net.minecraft.world.level.block.state.BlockState s, BlockPos at) {
    }
}
