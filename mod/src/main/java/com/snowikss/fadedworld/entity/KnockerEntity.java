package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.Voices;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * SPOILERS. The Knocker: a miner's lamp far down the tunnel. Look at it, and it goes out; then something knocks behind you.
 * Then somebody nobody has heard before tells you to turn round, and it gets dark. Turn round, and it stands there, the nearer
 * the longer you waited; it looks at you and goes. Do not, and it comes by itself. The fright costs half a heart, never the last one.
 * Either way it leaves a little of what it has dug.
 */
public class KnockerEntity extends DarkMonster {
    private static final EntityDataAccessor<Boolean> LAMP = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AWAY = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LEAN = SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int FAR = 0, GONE = 1, LULL = 2, FACE = 3, WARN = 4, MET = 5;
    /** Ticks from the first word of the warning until it is too late; {@link com.snowikss.fadedworld.client.fx.FrightFx} darkens the screen in the same time. */
    public static final int WARNING = 130;
    /** How many different warnings there are. */
    public static final int WARNINGS = 4;

    private float lean, leanOld;        // client
    /** How its face comes: straight at the prey, upside down from above, or out of the block that is being dug. */
    public static final int FRONT = 0, CEILING = 1, HOLE = 2;
    /** From the feet to the face. */
    private static final double FACE_AT = 1.65;
    /** How many warnings a player has heard, kept with the player. */
    public static final String HEARD = "fadedworld_warnings";
    /** Ticks after {@link FxPacket.Kind#FRIGHT} at which the face is there, and at which one can breathe again; the client counts the same. */
    public static final int HIT = 6, BREATHE = 34;

    private ServerPlayer prey;
    private int plan;
    private int act = FAR, time, watched, wait;
    private boolean warned;
    private Vec3 ahead = Vec3.ZERO;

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

    public boolean isFacing() {
        return act == FACE;
    }

    public boolean isWarning() {
        return act == WARN;
    }

    /** The prey has turned round in time and looks at it, or is about to. */
    public boolean isMet() {
        return act == MET;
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
        entityData.set(AWAY, what != FAR && what != MET);
        entityData.set(LAMP, what == FAR || what == MET);
        entityData.set(LEAN, false);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        time++;
        if (prey == null || prey.isRemoved() || !prey.isAlive() || prey.level() != level() || distanceToSqr(prey) > 70 * 70 || tickCount > 20 * 120) {
            discard();
            return;
        }
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (isAway()) setPos(prey.getX(), prey.getY(), prey.getZ());      // so that it stays loaded and near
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
                if (time == 45) Net.to(prey, new FxPacket(FxPacket.Kind.HUSH, blockPosition(), 10));       // first of all it gets quiet
                if (time == 70 || time == 150) {
                    Vec3 back = prey.position().subtract(flatLook(prey).scale(time == 70 ? 9 : 4));
                    level().playSound(null, back.x, back.y + 1, back.z, ModSounds.KNOCKER_KNOCK.get(), SoundSource.HOSTILE, time == 70 ? 0.8F : 1.1F, time == 70 ? 0.95F : 0.85F);
                }
                if (time >= 172 && (time - 172) % 260 == 0) {
                    Vec3 back = prey.position().subtract(flatLook(prey).scale(1.6));
                    level().playSound(null, back.x, prey.getEyeY(), back.z, ModSounds.KNOCKER_BREATH.get(), SoundSource.HOSTILE, 0.7F, 1);
                }
                if (time > 205 && warned || time > 20 * 45) discard();
                else if (time > 205 && time % 5 == 0 && Voices.hold(prey, WARNING)) warn();
            }
            case WARN -> {
                if (time >= 8 && time < WARNING && flatLook(prey).dot(ahead) < 0.5) meet(Mth.clampedLerp(6.5, 2, (time - 15) / (WARNING - 15.0)));
                else if (time >= WARNING) tooLate();
            }
            case MET -> {
                face(prey);
                if (isLookedAtBy(prey, 14, 0.8)) watched++;
                if (watched == 1) level().playSound(null, getX(), getEyeY(), getZ(), ModSounds.KNOCKER_BREATH.get(), SoundSource.HOSTILE, 0.8F, 0.94F);
                if (watched == 10) entityData.set(LEAN, true);
                if (watched == 40) entityData.set(LAMP, false);
                if (watched >= 46 || distanceToSqr(prey) < 1.2) leave();
                else if (watched == 0 && time > 50) tooLate();
            }
            case LULL -> {
                if (time >= wait) strike(plan == HOLE ? FRONT : plan);
            }
            default -> {
                if (time == HIT + 2) sting();
                if (time == BREATHE) level().playSound(null, prey, ModSounds.PLAYER_PANT.get(), SoundSource.PLAYERS, 0.8F, 1);
                if (time >= BREATHE + 30) leave();
            }
        }
    }

    /** Everybody hears each warning once in order, the plainest first, and then any of them. */
    private int nextWords(Player p) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        int n = kept.getInt(HEARD);
        kept.putInt(HEARD, n + 1);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        return n < WARNINGS ? n : random.nextInt(WARNINGS);
    }

    private void warn() {
        warned = true;
        ahead = flatLook(prey);
        act(WARN);
        Net.to(prey, new FxPacket(FxPacket.Kind.WARN, prey.blockPosition(), nextWords(prey)));
        Net.to(prey, new FxPacket(FxPacket.Kind.HUSH, prey.blockPosition(), 12));
    }

    /** It stands behind where the prey was looking: as far as that, or less if there is no room. Out of sight still, so nobody sees it appear. */
    private void meet(double far) {
        Vec3 best = null;
        double most = 1.4;
        for (float turn : new float[]{0, 0.25F, -0.25F, 0.5F, -0.5F, 0.8F, -0.8F}) for (double d = far; d > most + 0.4; d -= 0.5) {
            Vec3 on = standing(prey.position().add(ahead.yRot(turn).scale(-d)), 2);
            if (on == null || level().clip(new ClipContext(prey.getEyePosition(), on.add(0, FACE_AT, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, prey)).getType() != HitResult.Type.MISS) continue;
            best = on;
            most = d;
            break;
        }
        if (best == null) return;
        moveTo(best.x, best.y, best.z, getYRot(), 0);
        face(prey);
        act(MET);
        Net.to(prey, new FxPacket(FxPacket.Kind.CALM, blockPosition(), 1));
    }

    /** Nobody turned round. It gets light again, and for a while it seems that nothing is going to happen. */
    private void tooLate() {
        act(LULL);
        wait = 45 + random.nextInt(50);
        Net.to(prey, new FxPacket(FxPacket.Kind.CALM, prey.blockPosition(), 0.8F));
    }

    /** The face, wherever the prey looks: the client shows it, see {@link com.snowikss.fadedworld.client.fx.ScareFace}. */
    private void strike(int way) {
        act(FACE);
        Net.to(prey, new FxPacket(FxPacket.Kind.FRIGHT, prey.blockPosition(), way));
    }

    /** Ground under this place with room for it, not more than so many blocks higher or lower. */
    private Vec3 standing(Vec3 at, int steps) {
        for (int k = 0; k <= steps * 2; k++) {
            Vec3 on = new Vec3(at.x, Math.floor(at.y + 0.01) + (k % 2 == 0 ? -k / 2 : k / 2 + 1), at.z);
            BlockPos floor = BlockPos.containing(on).below();
            if (!open(floor) && level().noCollision(this, getDimensions(getPose()).makeBoundingBox(on))) return on;
        }
        return null;
    }

    private static Vec3 flatLook(Player p) {
        return Vec3.directionFromRotation(0, p.getYRot());
    }

    /** Half a heart, and never the last one: a fright does not kill. */
    private void sting() {
        if (prey.getAbilities().invulnerable || prey.getHealth() <= 1) return;
        prey.setHealth(Math.max(1, prey.getHealth() - 1));
        level().broadcastDamageEvent(prey, damageSources().mobAttack(this));
    }

    /** The prey has dug out a block: perhaps there was somebody behind it. */
    public void dug(ServerPlayer who, BlockPos hole) {
        if (who == prey && plan == HOLE && (act == LULL || act == WARN && time > 60)) strike(HOLE);
    }

    private boolean open(BlockPos p) {
        return level().getBlockState(p).getCollisionShape(level(), p).isEmpty();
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
        else if (act == MET) leave();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return false;
    }

    /** It is always beside its prey, even when nobody sees it: it must not shove it about. */
    @Override
    protected void doPush(Entity other) {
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
