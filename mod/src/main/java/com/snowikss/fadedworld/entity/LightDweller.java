package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Border;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Whoever carries a fire and is no shadow: comes out of the Wall, cannot be hurt, shines for real, leaves again. */
public abstract class LightDweller extends PathfinderMob {
    private BlockPos shine;
    private int stuck;
    private Vec3 before = Vec3.ZERO;

    protected LightDweller(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setMaxUpStep(1.6F);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    /** How brightly it lights the place it stands in, 0 to 15. */
    protected abstract int brightness();

    protected abstract void live(ServerLevel level, WorldState state);

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        WorldState state = WorldState.get(level.getServer());
        if (state.corePos == null || level != level.getServer().overworld()) return;
        live(level, state);
        if (tickCount % 5 == 0) shine();
    }

    /** One invisible light block goes along with it. */
    private void shine() {
        BlockPos at = BlockPos.containing(getX(), getY() + 1.5, getZ());
        int k = brightness();
        BlockState there = level().getBlockState(at);
        boolean mine = at.equals(shine) && there.is(Blocks.LIGHT);
        if (mine && k > 0 && there.getValue(LightBlock.LEVEL) == k) return;
        if (!mine) dark();
        else if (k == 0) {
            dark();
            return;
        }
        if (k > 0 && (mine || there.isAir())) {
            level().setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, k), 2);
            shine = at;
        }
    }

    /** For tests: a light block near a place that nobody alive carries. */
    public static boolean leftover(ServerLevel level, BlockPos at) {
        java.util.Set<BlockPos> carried = new java.util.HashSet<>();
        for (LightDweller d : level.getEntitiesOfClass(LightDweller.class, new net.minecraft.world.phys.AABB(at).inflate(24))) if (d.isAlive() && d.shine != null) carried.add(d.shine);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, -4, -6), at.offset(6, 6, 6))) if (level.getBlockState(p).is(Blocks.LIGHT) && !carried.contains(p)) return true;
        return false;
    }

    private void dark() {
        if (shine != null && level().hasChunkAt(shine) && level().getBlockState(shine).is(Blocks.LIGHT)) level().setBlock(shine, Blocks.AIR.defaultBlockState(), 2);
        shine = null;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide) dark();
        super.remove(reason);
    }

    /** Walks towards a column of the world; true when it is there. Whatever stands in the way for long is stepped over. */
    protected boolean go(double x, double z, double speed) {
        double dx = x - getX(), dz = z - getZ();
        if (dx * dx + dz * dz < 2.2 * 2.2) {
            stuck = 0;
            return true;
        }
        if (tickCount % 10 != 0) return false;
        ServerLevel level = (ServerLevel) level();
        if (!level.hasChunkAt(BlockPos.containing(x, 64, z))) return false;
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        if (getNavigation().isDone() || tickCount % 40 == 0) getNavigation().moveTo(x, y, z, speed);
        stuck = position().distanceToSqr(before) < 0.12 ? stuck + 1 : 0;
        before = position();
        if (stuck > 10) {
            stuck = 0;
            double d = Math.sqrt(dx * dx + dz * dz), k = Math.min(1, 4 / d);
            double nx = getX() + dx * k, nz = getZ() + dz * k;
            moveTo(nx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(nx), (int) Math.floor(nz)), nz, getYRot(), 0);
            getNavigation().stop();
        }
        return false;
    }

    /** Away from the Core, through the Wall. True once it is behind the curtain. */
    protected boolean goOut(WorldState state, double speed) {
        double d = Math.max(0.1, Border.distToCenter(state, position()));
        if (d > state.radius + 8) return true;
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5, k = (d + 8) / d;
        go(cx + (getX() - cx) * k, cz + (getZ() - cz) * k, speed);
        return false;
    }

    protected ServerPlayer nearest(double dist) {
        ServerPlayer best = null;
        double b = dist * dist;
        for (ServerPlayer p : ((ServerLevel) level()).players()) {
            double d = p.distanceToSqr(this);
            if (p.isSpectator() || !p.isAlive() || d > b) continue;
            b = d;
            best = p;
        }
        return best;
    }

    protected void play(SoundEvent s, float volume, float pitch) {
        level().playSound(null, blockPosition(), s, SoundSource.NEUTRAL, volume, pitch * (0.96F + random.nextFloat() * 0.08F));
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float a, float b, DamageSource s) {
        return false;
    }

    @Override
    public boolean canBeLeashed(net.minecraft.world.entity.player.Player p) {
        return false;
    }
}
