package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.LightFolk;
import com.snowikss.fadedworld.game.NightEvents;
import com.snowikss.fadedworld.game.StrangeCandleItem;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * SPOILERS. The Candler: comes at dusk, sits near the edge of the light until morning and hands out candles that somebody
 * has to carry until they have burnt down. What is left of them it puts on its back. It does not say whose they are.
 */
public class CandlerEntity extends LightDweller {
    private static final EntityDataAccessor<Byte> CANDLES = SynchedEntityData.defineId(CandlerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> OFFER = SynchedEntityData.defineId(CandlerEntity.class, EntityDataSerializers.BOOLEAN);

    private float offer, offerOld;      // client
    private int time;
    private boolean sits, leaves;

    public CandlerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CANDLES, (byte) 3);
        entityData.define(OFFER, false);
    }

    public int candles() {
        return entityData.get(CANDLES);
    }

    public void setCandles(int n) {
        entityData.set(CANDLES, (byte) Mth.clamp(n, 0, 9));
    }

    public boolean hasGift() {
        return entityData.get(OFFER);
    }

    public float offerAmount(float partial) {
        float k = Mth.lerp(partial, offerOld, offer);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            offerOld = offer;
            offer = Mth.clamp(offer + (entityData.get(OFFER) ? 0.05F : -0.05F), 0, 1);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1);
    }

    @Override
    protected int brightness() {
        return Math.min(14, 7 + candles());
    }

    public void offer(boolean on) {
        entityData.set(OFFER, on);
    }

    /** Sits here and still has a candle for this one. */
    public boolean waitsFor(ServerPlayer p) {
        return isAlive() && !leaves && !given.contains(p.getUUID());
    }

    public void leave() {
        leaves = true;
        entityData.set(OFFER, false);
    }

    @Override
    protected void live(ServerLevel level, WorldState state) {
        time++;
        if (random.nextInt(150) == 0) play(ModSounds.CANDLER_DRIP.get(), 0.6F, 1);
        if (random.nextInt(400) == 0) play(ModSounds.CANDLER_HUM.get(), 0.6F, 1);
        if (leaves) {
            if (goOut(state, 1) || time > 1800) discard();
            return;
        }
        if (!sits) {
            double d = Border.distToCenter(state, position()), k = (state.radius - 6) / Math.max(1, d);
            double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
            if (d < state.radius - 5 || go(cx + (getX() - cx) * k, cz + (getZ() - cz) * k, 1) || time > 1200) {
                sits = true;
                getNavigation().stop();
            }
            return;
        }
        ServerPlayer near = nearest(10);
        if (near != null) {
            getLookControl().setLookAt(near, 6, 10);
            if (near.distanceToSqr(this) > 3 * 3) turnTo(near);
        }
        if (time % 10 != 0) return;
        boolean o = near != null && near.distanceToSqr(this) < 7 * 7 && LightFolk.give(near, false) && !StrangeCandleItem.has(near);
        if (o && !hasGift()) play(ModSounds.CANDLER_HUM.get(), 0.5F, 1.2F);
        entityData.set(OFFER, o);
        long t = level.getDayTime() % 24000;
        // He does not go while somebody still carries a candle of his.
        if (!LightFolk.owed(level.getServer()) && !NightEvents.isNight(level) && (t < 12000 || t >= 23000)) {
            time = 0;
            leave();
        }
    }

    private void turnTo(ServerPlayer p) {
        float yaw = (float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, 1.5F));
        yBodyRot = getYRot();
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack own = StrangeCandleItem.find(p);
        if (own.isEmpty()) {
            if (leaves || !LightFolk.give(p, true)) {
                p.displayClientMessage(LightFolk.quiet("Он качает головой. Сегодня свечей больше нет."), true);
                return InteractionResult.CONSUME;
            }
            ItemStack c = new ItemStack(ModItems.STRANGE_CANDLE.get());
            if (p.getOffhandItem().isEmpty()) p.setItemInHand(InteractionHand.OFF_HAND, c);
            else if (!p.getInventory().add(c)) p.drop(c, false);
            play(ModSounds.GUIDE_LAMP.get(), 0.7F, 1.3F);
            entityData.set(OFFER, false);
            p.displayClientMessage(LightFolk.quiet("Держи её в руке, пока не догорит, и уйди подальше от Ядра. Не беги: он не поспеет."), true);
        } else if (StrangeCandleItem.left(own) <= 0) {
            own.shrink(1);
            LightFolk.give(p, true);
            LightFolk.kept(p, this);
            play(ModSounds.CANDLER_HUM.get(), 1, 1);
            ((ServerLevel) level()).sendParticles(ModParticles.LIGHT_MOTE.get(), getX(), getY() + 1.8, getZ(), 20, 0.4, 0.4, 0.4, 0.02);
        } else if (StrangeCandleItem.flame(own) <= 0) {
            StrangeCandleItem.set(own, 100, StrangeCandleItem.left(own));
            play(ModSounds.GUIDE_LAMP.get(), 0.7F, 1.2F);
            p.displayClientMessage(LightFolk.quiet("Он молча зажигает её снова. Кто-то рядом перестал дрожать."), true);
        } else p.displayClientMessage(LightFolk.quiet("Она ещё не догорела. Он ждёт."), true);
        return InteractionResult.CONSUME;
    }
}
