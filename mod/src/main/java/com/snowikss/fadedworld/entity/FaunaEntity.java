package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.CoreManager;
import com.snowikss.fadedworld.game.Fauna;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.IForgeShearable;

import java.util.EnumSet;
import java.util.List;

/** The ordinary animals: three that graze in the light and two that live in the Darkness and want nothing from anybody. */
public class FaunaEntity extends Animal implements IForgeShearable {
    public static final String[] NAME = {"woolback", "stout", "strider", "palehorn", "burrower"};
    public static final int WOOLBACK = 0, STOUT = 1, STRIDER = 2, PALEHORN = 3, BURROWER = 4;
    private static final float[] HEALTH = {10, 18, 7, 12, 22}, SPEED = {0.23F, 0.19F, 0.27F, 0.26F, 0.21F};
    private static final int FLEECE = 6 * 60 * 20, ANGER = 200;
    private static final EntityDataAccessor<Boolean> GRAZING = SynchedEntityData.defineId(FaunaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHORN = SynchedEntityData.defineId(FaunaEntity.class, EntityDataSerializers.BOOLEAN);

    private final int kind;
    /** How far the head is down, for the model: 0 up, 1 at the ground. */
    private float bow, bowBefore;
    private int fleece, egg, finds;

    public FaunaEntity(EntityType<? extends Animal> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
        egg = 6000 + random.nextInt(6000);
        refreshDimensions();        // the height of the eyes was asked for before the kind was known
        if (!level.isClientSide) goals();       // registerGoals() runs before the kind is known
    }

    public static AttributeSupplier.Builder createAttributes(int kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH[kind]).add(Attributes.MOVEMENT_SPEED, SPEED[kind])
                .add(Attributes.FOLLOW_RANGE, 20).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.KNOCKBACK_RESISTANCE, kind == STOUT || kind == BURROWER ? 0.5 : 0);
    }

    public int kind() {
        return kind;
    }

    public boolean dark() {
        return kind >= PALEHORN;
    }

    private void goals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (kind == BURROWER) {
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.35, false));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
        } else goalSelector.addGoal(1, new PanicGoal(this, kind == STOUT ? 1.5 : 1.7));
        if (kind == PALEHORN) goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 5.5F, 1.1, 1.6, p -> !p.isDiscrete() && !p.isSpectator()));
        if (!dark()) {
            goalSelector.addGoal(2, new BreedGoal(this, 1));
            goalSelector.addGoal(3, new TemptGoal(this, 1.15, food(), false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.15));
        }
        goalSelector.addGoal(5, new Graze());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    private Ingredient food() {
        return switch (kind) {
            case WOOLBACK -> Ingredient.of(Items.WHEAT);
            case STOUT -> Ingredient.of(Items.CARROT, Items.POTATO, Items.BEETROOT, Items.WHEAT);
            case STRIDER -> Ingredient.of(Items.WHEAT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS);
            default -> Ingredient.EMPTY;
        };
    }

    @Override
    public boolean isFood(ItemStack s) {
        return !dark() && food().test(s);
    }

    @Override
    public boolean canMate(Animal other) {
        return other.getType() == getType() && super.canMate(other);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return (AgeableMob) getType().create(level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(GRAZING, false);
        entityData.define(SHORN, false);
    }

    // ------------------------------------------------------------------ what it does all day

    /** Stands with the mouth at the ground for a few seconds. */
    private final class Graze extends Goal {
        private int left;

        Graze() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return onGround() && getTarget() == null && random.nextInt(reducedTickDelay(260)) == 0 && soft(getBlockStateOn());
        }

        private boolean soft(BlockState s) {
            return s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.SAND) || com.snowikss.fadedworld.game.Blight.is(s);
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && getLastHurtByMob() == null && onGround();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            left = 70 + random.nextInt(90);
            getNavigation().stop();
            setGrazing(true);
        }

        @Override
        public void tick() {
            left--;
            if (left % 9 == 0 && level() instanceof ServerLevel l) {
                Vec3 mouth = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.5 + 0.35));
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), mouth.x, mouth.y + 0.1, mouth.z, kind == BURROWER ? 5 : 2, 0.1, 0.03, 0.1, 0.02);
            }
            if (left == 0 && kind == BURROWER && finds < 2 && random.nextInt(3) == 0 && level().getNearestPlayer(FaunaEntity.this, 20) != null) {
                finds++;
                Fauna.find(FaunaEntity.this);
            }
        }

        @Override
        public void stop() {
            setGrazing(false);
        }
    }

    public void setGrazing(boolean g) {
        entityData.set(GRAZING, g);
    }

    public boolean isGrazing() {
        return entityData.get(GRAZING);
    }

    public float grazeAmount(float partial) {
        float g = Mth.lerp(partial, bowBefore, bow);
        return g * g * (3 - 2 * g);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            bowBefore = bow;
            bow = Mth.clamp(bow + (isGrazing() ? 0.07F : -0.1F), 0, 1);
            return;
        }
        if (!isAlive()) return;
        if (kind == STRIDER) {
            Vec3 v = getDeltaMovement();
            if (!onGround() && v.y < 0) setDeltaMovement(v.multiply(1, 0.6, 1));
            if (!isBaby() && --egg <= 0) {
                egg = 6000 + random.nextInt(6000);
                spawnAtLocation(Items.EGG);
                playSound(SoundEvents.CHICKEN_EGG, 0.8F, 0.9F);
            }
        }
        if (fleece > 0 && --fleece == 0) entityData.set(SHORN, false);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() != null && tickCount - getLastHurtByMobTimestamp() > ANGER) {       // it only wanted to be left alone
            setTarget(null);
            setLastHurtByMob(null);
        }
        if ((tickCount + getId()) % 40 != 0 || isLeashed() || isPassenger() || getTarget() != null) return;
        WorldState s = WorldState.get(level().getServer());
        if (s.corePos == null || level() != level().getServer().overworld()) return;
        double d = Border.distToCenter(s, position());
        if (dark()) {
            boolean wild = !isPersistenceRequired() && !hasCustomName();
            if (wild && (level().getNearestPlayer(this, 72) == null || d < s.radius - 10 && level().getNearestPlayer(this, 24) == null)) discard();
            else if (d < s.radius + 4) walkTo(s, d + 10);
        } else {
            double edge = CoreManager.safeRadius(s, s.radius);
            if (d > edge - 1 && d < edge + 24) walkTo(s, Math.max(4, Math.min(edge - 5, d - 3)));
        }
    }

    /** Along the line from the Core to a given distance from it. */
    private void walkTo(WorldState s, double dist) {
        double dx = getX() - s.corePos.getX() - 0.5, dz = getZ() - s.corePos.getZ() - 0.5, n = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        int x = Mth.floor(s.corePos.getX() + 0.5 + dx / n * dist), z = Mth.floor(s.corePos.getZ() + 0.5 + dz / n * dist);
        if (level().hasChunkAt(new BlockPos(x, 64, z))) getNavigation().moveTo(x + 0.5, level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 1.1);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        // one cry and the whole herd is gone
        if (hit && kind == PALEHORN && source.getEntity() instanceof LivingEntity by)
            for (FaunaEntity f : level().getEntitiesOfClass(FaunaEntity.class, getBoundingBox().inflate(16), f -> f.kind == PALEHORN && f != this)) f.setLastHurtByMob(by);
        return hit;
    }

    // ------------------------------------------------------------------ what it gives

    @Override
    public InteractionResult mobInteract(Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (kind == STOUT && s.is(Items.BUCKET) && !isBaby()) {
            p.playSound(SoundEvents.COW_MILK, 1, 0.8F);
            p.setItemInHand(hand, ItemUtils.createFilledResult(s, p, Items.MILK_BUCKET.getDefaultInstance()));
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(p, hand);
    }

    public boolean isShorn() {
        return entityData.get(SHORN);
    }

    @Override
    public boolean isShearable(ItemStack item, Level level, BlockPos pos) {
        return kind == WOOLBACK && isAlive() && !isBaby() && !isShorn();
    }

    @Override
    public List<ItemStack> onSheared(Player player, ItemStack item, Level level, BlockPos pos, int fortune) {
        level.playSound(null, this, SoundEvents.SHEEP_SHEAR, player == null ? SoundSource.BLOCKS : SoundSource.PLAYERS, 1, 1);
        fleece = FLEECE;
        entityData.set(SHORN, true);
        return List.of(new ItemStack(random.nextInt(3) == 0 ? Items.GRAY_WOOL : Items.LIGHT_GRAY_WOOL, 1 + random.nextInt(3)));
    }

    // ------------------------------------------------------------------ small things

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;       // the ones of the Darkness go by themselves, see customServerAiStep
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return kind != STRIDER && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return size.height * (kind == PALEHORN || kind == STRIDER ? 0.9F : 0.75F);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.FAUNA_VOICE.get(kind).get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return kind == PALEHORN ? 400 : 260;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.FAUNA_HURT.get(kind).get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.FAUNA_HURT.get(kind).get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(kind == STRIDER ? SoundEvents.CHICKEN_STEP : kind == STOUT ? SoundEvents.COW_STEP : SoundEvents.SHEEP_STEP, 0.13F, 0.9F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fleece", fleece);
        tag.putInt("Egg", egg);
        tag.putInt("Finds", finds);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fleece = tag.getInt("Fleece");
        entityData.set(SHORN, fleece > 0);
        if (tag.contains("Egg")) egg = tag.getInt("Egg");
        finds = tag.getInt("Finds");
    }
}
