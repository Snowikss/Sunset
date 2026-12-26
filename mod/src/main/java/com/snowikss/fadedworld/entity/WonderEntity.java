package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.LightFolk;
import com.snowikss.fadedworld.game.Outside;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * SPOILERS. A thing that stands beyond the Wall for a while and answers whoever touches it. Changes no blocks and is not
 * saved. The cast wants to be worn: stand in it the way it stands and look where it looks. Behind the door somebody knocks
 * and waits for the same number of knocks. What is thrown into the well comes back, not quite the same.
 */
public class WonderEntity extends LightDweller {
    public static final int CAST = 0, DOOR = 1, WELL = 2, KINDS = 3;
    public static final int LOOKS = 0, POINTS = 1, KNEELS = 2;
    public static final String[] NAME = {"cast", "lone_door", "well"};
    private static final int FILL = 60, ROUNDS = 3, THROWS = 3;
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(WonderEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(WonderEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHAKE = SynchedEntityData.defineId(WonderEntity.class, EntityDataSerializers.BOOLEAN);

    public final int kind;
    private float open, openOld, shake, shakeOld;       // client
    private float yaw = Float.NaN;
    private int alone, busy, shaking;
    /** Set when it has given what it had: it stays for that many ticks more. */
    private int ends = -1;
    // cast
    private int filled;
    // door
    private int wanted, toKnock, heard, silence, round, fails;
    // well
    private int throwsLeft = THROWS;
    private ItemStack deep = ItemStack.EMPTY;
    private ServerPlayer thrower;

    public WonderEntity(EntityType<? extends PathfinderMob> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, (byte) 0);
        entityData.define(OPEN, false);
        entityData.define(SHAKE, false);
    }

    public int pose() {
        return entityData.get(POSE);
    }

    public void setPose(int p) {
        entityData.set(POSE, (byte) p);
    }

    public boolean isOpen() {
        return entityData.get(OPEN);
    }

    public void setOpen(boolean on) {
        entityData.set(OPEN, on);
    }

    public float openAmount(float partial) {
        return Mth.lerp(partial, openOld, open);
    }

    public float shakeAmount(float partial) {
        return Mth.lerp(partial, shakeOld, shake);
    }

    public int wanted() {
        return wanted;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        openOld = open;
        open = Mth.clamp(open + (isOpen() ? 0.045F : -0.045F), 0, 1);
        shakeOld = shake;
        shake = Mth.clamp(shake + (entityData.get(SHAKE) ? 0.12F : -0.08F), 0, 1);
    }

    @Override
    protected int brightness() {
        return kind == DOOR ? ends > 0 ? 13 : 5 : 0;
    }

    /** The door and the well are solid, one steps into the cast. */
    @Override
    public boolean canBeCollidedWith() {
        return kind != CAST;
    }

    @Override
    public boolean isPickable() {
        return kind != CAST;
    }

    @Override
    public boolean skipAttackInteraction(Entity by) {
        return true;
    }

    private void shakeFor(int ticks) {
        shaking = ticks;
        entityData.set(SHAKE, true);
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        // It never turns by itself.
        if (Float.isNaN(yaw)) yaw = getYRot();
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
        if (shaking > 0 && --shaking == 0) entityData.set(SHAKE, false);
        if (tickCount % 20 == 0) {
            alone = nearest(72) == null ? alone + 1 : 0;
            // The light has come here, or nobody has for a minute.
            if (alone > 300 && nobody() || alone > 60 && !nobody() || Border.distToCenter(state, position()) < state.radius + 1) {
                crumble(level);
                return;
            }
        }
        if (ends >= 0) {
            if (kind == DOOR && ends == 30) setOpen(false);
            if (ends-- == 0) crumble(level);
            return;
        }
        if (busy > 0) busy--;
        switch (kind) {
            case CAST -> cast(level);
            case DOOR -> door();
            default -> well(level);
        }
    }

    /** An empty server: only the test looks on, it cleans up by itself. */
    private boolean nobody() {
        return ((ServerLevel) level()).players().isEmpty();
    }

    private void crumble(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRAY_CONCRETE_POWDER.defaultBlockState()), getX(), getY() + getBbHeight() / 2, getZ(), 60, getBbWidth() / 3, getBbHeight() / 3, getBbWidth() / 3, 0.05);
        play(ModSounds.CAST_BREAK.get(), 0.6F, 0.9F);
        if (!deep.isEmpty()) spawnAtLocation(deep);
        discard();
    }

    // ------------------------------------------------------------------ the cast

    /** Whether this player stands in it as it stands. */
    public boolean worn(ServerPlayer p) {
        double dx = p.getX() - getX(), dz = p.getZ() - getZ();
        return dx * dx + dz * dz < 0.55 * 0.55 && Math.abs(p.getY() - getY()) < 0.8 && p.isCrouching() == (pose() == KNEELS)
                && Math.abs(Mth.wrapDegrees(p.getYRot() - yaw)) < 28 && Math.abs(p.getXRot()) < 40;
    }

    private void cast(ServerLevel level) {
        if (tickCount % 110 == 40) play(ModSounds.CAST_HUM.get(), 1.6F, 1);
        ServerPlayer p = nearest(3);
        if (p == null || !worn(p)) {
            filled = Math.max(0, filled - 2);
            if (filled == 0 && entityData.get(SHAKE)) shaking = 1;
            if (p != null && p.distanceToSqr(this) < 0.6 && busy == 0) {
                busy = 100;
                p.displayClientMessage(LightFolk.quiet(p.isCrouching() == (pose() == KNEELS) ? "Почти впору. Он смотрел не туда." : "Почти впору. Он стоял не так."), true);
            }
            return;
        }
        shakeFor(6);
        if (filled % 8 == 0) level.sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 1, getZ(), 3, 0.4, 0.6, 0.4, 0.01);
        if (++filled < FILL) return;
        setOpen(true);
        play(ModSounds.CAST_BREAK.get(), 1, 1);
        ends = 12;
        Outside.castGives(level, this, p, Vec3.directionFromRotation(0, yaw));
    }

    // ------------------------------------------------------------------ the door

    private void door() {
        ServerPlayer p = nearest(7);
        if (toKnock > 0) {
            if (busy == 0) {
                play(ModSounds.DOOR_KNOCK.get(), 1.2F, 1);
                shakeFor(4);
                busy = 11;
                if (--toKnock == 0) {
                    heard = 0;
                    silence = 0;
                }
            }
            return;
        }
        if (wanted == 0) {
            // Nobody near: a single knock now and then, to be found by.
            if (p == null) {
                if (tickCount % 120 == 50) play(ModSounds.DOOR_KNOCK.get(), 1.8F, 0.95F);
                return;
            }
            ask();
            return;
        }
        silence++;
        if (heard > 0 && silence > 24) judge(p);
        else if (heard == 0 && silence > 160 && p != null) again();
        else if (p == null && silence > 160) wanted = 0;
    }

    private void ask() {
        int was = wanted;
        do wanted = 2 + random.nextInt(round == 0 ? 2 : 4);
        while (wanted == was);
        again();
    }

    private void again() {
        toKnock = wanted;
        busy = 14;
        heard = 0;
    }

    private void judge(ServerPlayer p) {
        if (heard == wanted) {
            if (++round >= ROUNDS) {
                setOpen(true);
                play(ModSounds.DOOR_OPEN.get(), 1.2F, 1);
                ends = 130;
                if (p != null) Outside.doorGives(this, p);
                return;
            }
            play(ModSounds.GUIDE_LAMP.get(), 0.5F, 1 + round * 0.12F);
            ask();
            return;
        }
        play(ModSounds.DOOR_RATTLE.get(), 1, 1);
        shakeFor(16);
        if (++fails >= 5) {
            if (p != null) p.displayClientMessage(LightFolk.quiet("За дверью вздохнули и ушли."), true);
            ends = 20;
            return;
        }
        again();
        busy = 40;
    }

    private void knocked() {
        if (toKnock > 0 || ends >= 0) return;
        if (wanted == 0) ask();
        else {
            heard++;
            silence = 0;
            play(ModSounds.DOOR_KNOCK.get(), 0.8F, 1.25F);
        }
    }

    // ------------------------------------------------------------------ the well

    private void well(ServerLevel level) {
        if (deep.isEmpty()) {
            if (tickCount % 160 == 60) play(ModSounds.WELL_DROP.get(), 1.4F, 1);
            if (throwsLeft == 0) ends = 60;
            return;
        }
        if (busy == 22) {
            play(ModSounds.WELL_BACK.get(), 1, 1);
            shakeFor(24);
        }
        if (busy > 0) {
            if (busy < 22) level.sendParticles(ModParticles.DARK_WISP.get(), getX(), getY() + 0.6, getZ(), 2, 0.3, 0.1, 0.3, 0.02);
            return;
        }
        ItemStack in = deep;
        deep = ItemStack.EMPTY;
        Outside.wellGives(level, this, thrower, in);
    }

    private void thrown(ServerPlayer p) {
        ItemStack hand = p.getMainHandItem();
        if (!deep.isEmpty() || throwsLeft == 0) return;
        if (hand.isEmpty()) {
            p.displayClientMessage(LightFolk.quiet("Дна не видно. Туда хочется что-нибудь бросить."), true);
            return;
        }
        deep = hand.split(1);
        thrower = p;
        throwsLeft--;
        busy = 80;
        play(ModSounds.WELL_DROP.get(), 1, 1);
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (kind == CAST) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (kind == DOOR) knocked();
        else thrown(p);
        return InteractionResult.CONSUME;
    }

    /** For the test: as if a player had done it. */
    public void pretend(int knocks, ItemStack thing) {
        for (int i = 0; i < knocks; i++) knocked();
        if (!thing.isEmpty() && deep.isEmpty() && throwsLeft > 0) {
            deep = thing;
            throwsLeft--;
            busy = 30;
        }
    }

    public boolean listens() {
        return wanted > 0 && toKnock == 0 && heard == 0;
    }
}
