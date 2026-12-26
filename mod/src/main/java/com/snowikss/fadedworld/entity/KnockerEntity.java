package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * SPOILERS. The Knocker: a miner's lamp far down the tunnel. Look at it, and it goes out; then something knocks behind you,
 * and then the lamp is lit again, very close. The fright costs half a heart, never the last one, and it leaves a little of what it has dug.
 */
public class KnockerEntity extends DarkMonster {
    private static final EntityDataAccessor<Boolean> LAMP = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AWAY = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LEAN = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int FAR = 0, GONE = 1, BEHIND = 2, FACE = 3;

    private float lean, leanOld;        // client
    /** How it shows itself: in front (or behind the back), upside down out of the ceiling, or in the hole where a block has just been dug out. */
    public static final int FRONT = 0, CEILING = 1, HOLE = 2;
    private static final EntityDataAccessor<Byte> WAY = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BYTE);
    /** From the feet to the face when it leans out. */
    private static final double FACE_AT = 1.65;

    private ServerPlayer prey;
    private int plan;
    private int act = FAR, time, watched;

    public KnockerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LAMP, true);
        entityData.define(AWAY, false);
        entityData.define(LEAN, false);
        entityData.define(WAY, (byte) FRONT);
    }

    /** hidden: there was no place to show itself from afar, so it begins with the knocking. */
    public void haunt(ServerPlayer p, boolean hidden, int way) {
        prey = p;
        plan = way;
        if (hidden) act(GONE);
        face(p);
    }

    public boolean lampLit() {
        return entityData.get(LAMP);
    }

    /** Neither here nor there: nothing of it is drawn. */
    public boolean isAway() {
        return entityData.get(AWAY);
    }

    public boolean isUpsideDown() {
        return entityData.get(WAY) == CEILING;
    }

    /** Most of it is inside the rock then: it is lit like its face. */
    @Override
    public Vec3 getLightProbePosition(float partial) {
        byte way = entityData.get(WAY);
        return way == FRONT ? super.getLightProbePosition(partial) : getPosition(partial).add(0, way == CEILING ? 0.35 : FACE_AT, 0);
    }

    public boolean isFacing() {
        return act == FACE;
    }

    /** It only frightens: nobody has to be defended from it. */
    @Override
    public boolean isHarmless() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        leanOld = lean;
        lean = Mth.clamp(lean + (entityData.get(LEAN) ? 0.34F : -0.2F), 0, 1);
    }

    public float leanAmount(float partial) {
        float k = Mth.lerp(partial, leanOld, lean);
        return k * k * (3 - 2 * k);
    }

    public float knockAmount(float partial) {
        return attackAnim == 0 && oAttackAnim == 0 ? 0 : Mth.sin(getAttackAnim(partial) * Mth.PI);
    }

    @Override
    protected void registerGoals() {
    }

    private void act(int what) {
        act = what;
        time = 0;
        watched = 0;
        entityData.set(AWAY, what == GONE);
        entityData.set(LAMP, what == FAR || what == FACE);
        entityData.set(LEAN, what == FACE);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        time++;
        if (prey == null || prey.isRemoved() || !prey.isAlive() || prey.level() != level() || distanceToSqr(prey) > 70 * 70 || tickCount > 20 * 120) {
            discard();
            return;
        }
        setDeltaMovement(0, noPhysics ? 0 : Math.min(0, getDeltaMovement().y), 0);
        switch (act) {
            case FAR -> {
                face(prey);
                if (time % 170 == 25) knock();
                if (isLookedAtBy(prey, 48, 0.93)) watched++;
                if (watched > 24 || distanceToSqr(prey) < 7 * 7 || time > 20 * 45) {
                    puff(8);
                    act(GONE);
                }
            }
            case GONE -> {
                setPos(prey.getX(), prey.getY(), prey.getZ());      // so that it stays loaded and near
                if (time == 45) Net.to(prey, new FxPacket(FxPacket.Kind.HUSH, blockPosition(), 10));       // first of all it gets quiet
                if (time == 70 || time == 150) {
                    Vec3 back = prey.position().subtract(flatLook(prey).scale(time == 70 ? 9 : 4));
                    level().playSound(null, back.x, back.y + 1, back.z, ModSounds.KNOCKER_KNOCK.get(), SoundSource.HOSTILE, time == 70 ? 0.8F : 1.1F, time == 70 ? 0.95F : 0.85F);
                }
                if (time >= 172 && (time - 172) % 260 == 0) {
                    Vec3 back = prey.position().subtract(flatLook(prey).scale(1.6));
                    level().playSound(null, back.x, prey.getEyeY(), back.z, ModSounds.KNOCKER_BREATH.get(), SoundSource.HOSTILE, 0.7F, 1);
                }
                if (time > 205 && time % 10 == 0) {
                    if (plan == FRONT || time > 20 * 25) comeClose();
                    else if (plan == CEILING) hang();
                }
                if (time > 20 * 45) discard();
            }
            case BEHIND -> {
                face(prey);
                double d = distanceToSqr(prey);
                if (d > 5 * 5 || time > 20 * 14) {
                    act(GONE);
                    time = 173;
                } else if (isLookedAtBy(prey, 6, 0.6)) show();
            }
            default -> {
                face(prey);
                if (time == 5) sting();
                if (time == 24) fright();
                if (time >= 34) leave();
            }
        }
    }

    private static Vec3 flatLook(Player p) {
        return Vec3.directionFromRotation(0, p.getYRot());
    }

    /** In front of the prey if there is room, or beside, or behind its back: in a narrow tunnel there is nowhere else. */
    private void comeClose() {
        for (double far : new double[]{1.7, 1.3}) for (float turn : new float[]{0, 0.6F, -0.6F, 3.14F, 2.5F, -2.5F}) {
            Vec3 at = prey.position().add(flatLook(prey).yRot(turn).scale(far));
            for (double up : new double[]{0, 1, -1}) {
                Vec3 on = new Vec3(at.x, Math.floor(at.y + 0.01) + up, at.z);
                BlockPos floor = BlockPos.containing(on).below();
                if (level().getBlockState(floor).getCollisionShape(level(), floor).isEmpty()) continue;
                if (!level().noCollision(this, getDimensions(getPose()).makeBoundingBox(on))) continue;
                moveTo(on.x, on.y, on.z, getYRot(), 0);
                face(prey);
                if (Math.abs(turn) < 1) show();
                else act(BEHIND);
                return;
            }
        }
    }

    /** Half a heart, and never the last one: a fright does not kill. */
    private void sting() {
        if (prey.getAbilities().invulnerable || prey.getHealth() <= 1) return;
        prey.setHealth(Math.max(1, prey.getHealth() - 1));
        level().broadcastDamageEvent(prey, damageSources().mobAttack(this));
    }

    /** It goes dark before the eyes, and then one has to catch one's breath. Whoever stands near hears that too. */
    private void fright() {
        Net.to(prey, new FxPacket(FxPacket.Kind.FRIGHT, prey.blockPosition(), 1));
        level().playSound(null, prey, ModSounds.PLAYER_PANT.get(), SoundSource.PLAYERS, 0.8F, 1);
    }

    /** Out of the ceiling right before the eyes, head down. */
    private void hang() {
        double eyes = prey.getEyeY();
        for (double far : new double[]{1.5, 1.2}) for (float turn : new float[]{0, 0.4F, -0.4F}) {
            Vec3 at = prey.position().add(flatLook(prey).yRot(turn).scale(far));
            BlockPos head = BlockPos.containing(at.x, eyes, at.z);
            if (!open(head)) continue;
            for (int up = 1; up <= 2; up++) {
                if (open(head.above(up))) continue;
                stick(CEILING, new Vec3(at.x, eyes, at.z));
                return;
            }
        }
    }

    /** The prey has dug out a block: perhaps there was somebody behind it. */
    public void dug(ServerPlayer who, BlockPos hole) {
        if (who != prey || act != GONE || plan != HOLE || time < 160) return;
        Vec3 c = Vec3.atCenterOf(hole), way = c.subtract(who.getEyePosition());
        double flat = way.horizontalDistance();
        if (Math.abs(way.y) > 1.3 || flat < 0.9 || flat > 4 || !open(hole)) return;
        Vec3 back = way.multiply(1, 0, 1).normalize();
        if (open(BlockPos.containing(c.add(back))) || open(hole.below())) return;      // it needs rock to stand in
        stick(HOLE, new Vec3(c.x + back.x * 0.35, c.y - FACE_AT, c.z + back.z * 0.35));
    }

    private boolean open(BlockPos p) {
        return level().getBlockState(p).getCollisionShape(level(), p).isEmpty();
    }

    /** Stays there although there is rock around it. */
    private void stick(int way, Vec3 at) {
        noPhysics = true;
        setNoGravity(true);
        entityData.set(WAY, (byte) way);
        moveTo(at.x, at.y, at.z, getYRot(), 0);
        face(prey);
        show();
    }

    private void show() {
        act(FACE);
        prey.playNotifySound(ModSounds.KNOCKER_FACE.get(), SoundSource.HOSTILE, 1, 0.95F + random.nextFloat() * 0.1F);
        Net.to(prey, new FxPacket(FxPacket.Kind.HUSH, blockPosition(), 4));
    }

    private void knock() {
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        level().playSound(null, blockPosition(), ModSounds.KNOCKER_KNOCK.get(), SoundSource.HOSTILE, 1.4F, 0.95F + random.nextFloat() * 0.1F);
    }

    private void face(Player p) {
        Vec3 d = p.position().subtract(position());
        setYRot((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    private void puff(int n) {
        ((ServerLevel) level()).sendParticles(ModParticles.DARK_WISP.get(), getX(), getY() + 1, getZ(), n, 0.2, 0.5, 0.2, 0.02);
    }

    private void leave() {
        puff(24);
        level().playSound(null, blockPosition(), ModSounds.WHISPERER_VANISH.get(), SoundSource.HOSTILE, 0.6F, 0.7F);
        ItemStack gift = switch (random.nextInt(6)) {
            case 0 -> new ItemStack(ModItems.SMOLDERING_EMBER.get(), 1 + random.nextInt(2));
            case 1 -> new ItemStack(Items.RAW_GOLD, 1 + random.nextInt(3));
            case 2, 3 -> new ItemStack(Items.COAL, 3 + random.nextInt(4));
            default -> new ItemStack(Items.RAW_IRON, 2 + random.nextInt(3));
        };
        spawnAtLocation(gift);
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || isAway()) return false;
        if (source.getEntity() instanceof Player) leave();
        return false;
    }

    @Override
    public void onLightBeam(ServerPlayer source, float damage) {
        onLightFlash(source, damage);
    }

    @Override
    public void onLightFlash(ServerPlayer source, float damage) {
        if (act == FAR) act(GONE);
        else if (act != GONE) leave();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && !isAway();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !(source.getEntity() instanceof Player) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
