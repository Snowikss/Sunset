package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.entity.SkyRayEntity;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The old Sky Ray of act 1: circles over our land and the barrier, and comes down to the stone by the hut when somebody waits there. */
public class OldRay extends SkyRayEntity {
    private boolean wanted;
    private double angle;

    public OldRay(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    void wanted(boolean on) {
        wanted = on;
    }

    /** Low enough to be talked to. */
    public boolean low() {
        return wanted && distanceToSqr(rest()) < 4;
    }

    private static Vec3 rest() {
        return Act1.feet(Talk.PERCH).add(0, 1.5, -3.5);
    }

    @Override
    protected void customServerAiStep() {
        if (random.nextInt(500) == 0) play(ModSounds.RAY_SONG.get(), 4, 0.8F);
        if (wanted) {
            Vec3 to = rest();
            // he comes in from above and stays there on slow wings
            double far = Math.hypot(to.x - getX(), to.z - getZ());
            fly(far > 10 ? to.add(0, Math.min(14, far * 0.5), 0) : to.add(0, Math.sin(tickCount * 0.05) * 0.15, 0), 0.55, 4);
            if (far < 2 && level().getNearestPlayer(this, 12) instanceof ServerPlayer p) {
                float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - getX()), p.getZ() - getZ()));
                setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), yaw, 3));
                yBodyRot = yHeadRot = getYRot();
                setXRot(0);
            }
            return;
        }
        angle += 0.0075;
        fly(new Vec3(Math.cos(angle) * 44, 64 + 36 + Math.sin(angle * 2.3) * 3, Math.sin(angle) * 44), 0.42, 3);
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (who instanceof ServerPlayer p) Talk.click(p, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
