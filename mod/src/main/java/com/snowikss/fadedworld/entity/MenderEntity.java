package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.Distortion;
import com.snowikss.fadedworld.game.KindGuests;
import com.snowikss.fadedworld.game.LightFolk;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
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

/**
 * SPOILERS. The Mender: comes by day, sits down near the edge of the light and mends whatever is shown to her. The thing stays in its
 * owner's hand all the while, so nothing can be lost with her. For each one she sews a patch to the cloth she drags along.
 */
public class MenderEntity extends LightDweller {
    private static final EntityDataAccessor<Byte> PATCHES = SynchedEntityData.defineId(MenderEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> WORKS = SynchedEntityData.defineId(MenderEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ticks for one thing. */
    public static final int LONG = 140;

    private float work, workOld;      // client
    private int time, done;
    private boolean sits, leaves;
    private ServerPlayer guest;
    private ItemStack thing = ItemStack.EMPTY;

    public MenderEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PATCHES, (byte) 0);
        entityData.define(WORKS, false);
    }

    public int patches() {
        return entityData.get(PATCHES);
    }

    public void setPatches(int n) {
        entityData.set(PATCHES, (byte) Mth.clamp(n, 0, KindGuests.PATCHES));
    }

    public void setWorks(boolean on) {
        entityData.set(WORKS, on);
    }

    public float workAmount(float partial) {
        float k = Mth.lerp(partial, workOld, work);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            workOld = work;
            work = Mth.clamp(work + (entityData.get(WORKS) ? 0.06F : -0.06F), 0, 1);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2);
    }

    @Override
    protected int brightness() {
        return 9;
    }

    public boolean waits() {
        return isAlive() && sits && !leaves;
    }

    public void leave() {
        if (leaves) return;
        leaves = true;
        time = 0;
        stop();
    }

    private void stop() {
        guest = null;
        thing = ItemStack.EMPTY;
        done = 0;
        setWorks(false);
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        time++;
        if (random.nextInt(420) == 0) play(ModSounds.MENDER_HUM.get(), 0.6F, 1);
        if (leaves) {
            if (goOut(state, 1) || time > 1800) discard();
            return;
        }
        if (!sits) {
            double d = Border.distToCenter(state, position()), in = Math.max(2, state.radius - 7), k = in / Math.max(1, d);
            double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
            if (d < in + 1 || go(cx + (getX() - cx) * k, cz + (getZ() - cz) * k, 1) || time > 1200) {
                sits = true;
                time = 0;
                getNavigation().stop();
            }
            return;
        }
        ServerPlayer near = guest != null ? guest : nearest(10);
        if (near != null) {
            getLookControl().setLookAt(near, 6, 10);
            float yaw = (float) (Mth.atan2(near.getZ() - getZ(), near.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 2));
            yBodyRot = getYRot();
        }
        if (guest != null) sew(level, state);
        else if (level.getDayTime() % 24000 >= 12200) leave();
    }

    private void sew(ServerLevel level, WorldState state) {
        ServerPlayer p = guest;
        if (p.isRemoved() || !p.isAlive() || p.distanceToSqr(this) > 6 * 6 || p.getMainHandItem() != thing) {
            if (!p.isRemoved()) p.displayClientMessage(LightFolk.quiet("Нитка выскользнула. Она терпеливо ждёт, пока ты покажешь вещь снова."), true);
            stop();
            return;
        }
        done++;
        // the thread between her needle and the thing in the hand
        if (done % 3 == 0) {
            Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
            Vec3 a = position().add(ahead.scale(0.9)).add(0, 1.15, 0), b = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(0.45)).add(0, 1.05, 0);
            double sag = 0.25 + 0.15 * Math.sin(done * 0.2);
            for (int i = 0; i <= 6; i++) {
                double k = i / 6.0;
                Vec3 q = a.lerp(b, k).add(0, -sag * 4 * k * (1 - k), 0);
                level.sendParticles(ModParticles.LIGHT_MOTE.get(), q.x, q.y, q.z, 1, 0.01, 0.01, 0.01, 0);
            }
        }
        if (done % 28 == 1) play(ModSounds.MENDER_STITCH.get(), 0.7F, 1);
        if (done < LONG) return;
        ItemStack s = thing;
        stop();
        Distortion.set(s, 0);
        if (s.isDamaged()) s.setDamageValue(Math.max(0, s.getDamageValue() - s.getMaxDamage() * 2 / 5));
        if (Distortion.warpable(s)) s.getOrCreateTag().putFloat(Distortion.STITCH, KindGuests.STITCH);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1.1, p.getZ(), 14, 0.3, 0.3, 0.3, 0.02);
        play(ModSounds.MENDER_HUM.get(), 1, 1.1F);
        KindGuests.mended(p, this);
    }

    private static boolean needsHer(ItemStack s) {
        return !s.isEmpty() && s.isDamageableItem() && (Distortion.get(s) > 0 || s.isDamaged());
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (guest != null) {
            if (guest != p) p.displayClientMessage(LightFolk.quiet("Она занята. Свободная рука просит подождать."), true);
            return InteractionResult.CONSUME;
        }
        if (leaves) return InteractionResult.CONSUME;
        ItemStack s = p.getMainHandItem();
        if (s.is(Items.STRING) || s.is(ModItems.ASH_THREAD.get())) {
            if (KindGuests.thread(p)) {
                if (!p.getAbilities().instabuild) s.shrink(1);
                play(ModSounds.MENDER_HUM.get(), 0.8F, 1.2F);
                p.displayClientMessage(LightFolk.quiet("Она наматывает нитку на катушку. Хватит ещё на одну вещь."), true);
            } else p.displayClientMessage(LightFolk.quiet("Она показывает на катушки: сегодня ниток достаточно."), true);
        } else if (!needsHer(s)) {
            p.displayClientMessage(LightFolk.quiet("Она смотрит на твои руки. Возьми вещь, которой досталось, и покажи ей."), true);
        } else if (KindGuests.turns(p) <= 0) {
            p.displayClientMessage(LightFolk.quiet("Её нитка кончилась. Может, у тебя найдётся своя?"), true);
        } else {
            sits = true;
            getNavigation().stop();
            guest = p;
            thing = s;
            done = 0;
            setWorks(true);
            p.displayClientMessage(LightFolk.quiet("Держи вещь в руке и не отходи."), true);
        }
        return InteractionResult.CONSUME;
    }
}
