package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.Umbra;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

/** SPOILERS. The Darkness herself. She does not walk: she is there, and then she is not. Everything she says and gives is in game/Umbra. */
public class UmbraEntity extends LightDweller implements Speaker {
    public static final int REST = 0, GIVE = 1, LISTEN = 2, ACTS = 3;
    private static final int COMING = 24, GOING = 24;
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(UmbraEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> CHOICE = SynchedEntityData.defineId(UmbraEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> LEAVES = SynchedEntityData.defineId(UmbraEntity.class, EntityDataSerializers.BOOLEAN);

    private final float[] now = new float[ACTS], before = new float[ACTS];     // client
    private float here, wasHere;                                               // client: 0 not there, 1 there
    private int actLeft, choiceLeft, gone, patience = 90 * 20;
    private UUID whose;

    public UmbraEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACT, (byte) REST);
        entityData.define(CHOICE, (byte) 0);
        entityData.define(LEAVES, false);
    }

    /** Whom she has come to. */
    public void comeTo(ServerPlayer p) {
        whose = p.getUUID();
    }

    public UUID whose() {
        return whose;
    }

    public void act(int a, int ticks) {
        entityData.set(ACT, (byte) a);
        actLeft = ticks;
    }

    public float amount(int a, float partial) {
        float k = Mth.lerp(partial, before[a], now[a]);
        return k * k * (3 - 2 * k);
    }

    /** 0 when she is there, 1 when nothing of her is left. */
    public float gone(float partial) {
        return 1 - Mth.lerp(partial, wasHere, here);
    }

    /** Her words are heard and written like the other voices, not over the head. */
    @Override
    public String speech() {
        return "";
    }

    @Override
    public int choice() {
        return entityData.get(CHOICE);
    }

    public void ask(int choice) {
        entityData.set(CHOICE, (byte) choice);
        choiceLeft = 30 * 20;
        patience = Math.max(patience, choiceLeft + 100);
    }

    @Override
    public void answer(ServerPlayer p, boolean first) {
        int asked = choice();
        if (asked == 0 || leaving() || !p.getUUID().equals(whose)) return;
        entityData.set(CHOICE, (byte) 0);
        Umbra.answered(p, this, asked, first);
    }

    public void leave() {
        entityData.set(CHOICE, (byte) 0);
        entityData.set(LEAVES, true);
    }

    /** She stays a little longer and then goes. */
    public void soon(int ticks) {
        patience = ticks;
    }

    public boolean leaving() {
        return entityData.get(LEAVES);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        for (int i = 0; i < ACTS; i++) {
            before[i] = now[i];
            now[i] = Mth.clamp(now[i] + (entityData.get(ACT) == i ? 0.06F : -0.06F), 0, 1);
        }
        wasHere = here;
        here = Mth.clamp(here + (leaving() ? -1F / GOING : 1F / COMING), 0, 1);
        if (random.nextFloat() < 0.25F + gone(1) * 2) {
            double a = random.nextDouble() * Math.PI * 2, d = 0.3 + random.nextDouble() * 0.5;
            level().addParticle(ModParticles.DARK_WISP.get(), getX() + Math.cos(a) * d, getY() + random.nextDouble() * (0.3 + gone(1) * 1.8), getZ() + Math.sin(a) * d, 0, 0.01, 0);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1);
    }

    @Override
    protected int brightness() {
        return 0;
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        if (leaving()) {
            if (++gone > GOING) discard();
            return;
        }
        if (actLeft > 0 && --actLeft == 0) entityData.set(ACT, (byte) REST);
        if (choiceLeft > 0 && --choiceLeft == 0) entityData.set(CHOICE, (byte) 0);
        ServerPlayer p = whose == null ? nearest(24) : level.getServer().getPlayerList().getPlayer(whose);
        // The light is not her place, not even to look into.
        if (Border.distToCenter(state, position()) < state.radius + 1 || --patience <= 0 || p == null || p.level() != level || p.distanceToSqr(this) > 28 * 28
                || Border.distToCenter(state, p.position()) < state.radius - 2) {
            leave();
            return;
        }
        float yaw = (float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        if (Math.abs(Mth.wrapDegrees(yaw - getYRot())) > 25) setYRot(Mth.approachDegrees(getYRot(), yaw, 2.5F));
        yBodyRot = getYRot();
        getLookControl().setLookAt(p, 8, 20);
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (who instanceof ServerPlayer p && !leaving()) Umbra.touched(p, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** A blow passes through. She does not mind, and she does not stay. */
    @Override
    public boolean skipAttackInteraction(Entity by) {
        if (by instanceof ServerPlayer p && !leaving()) Umbra.struck(p, this);
        return true;
    }
}
