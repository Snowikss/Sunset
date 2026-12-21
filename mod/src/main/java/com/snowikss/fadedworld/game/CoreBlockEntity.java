package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Holds nothing on the server; on the client it only remembers how the round Core looks right now, between stages. */
public class CoreBlockEntity extends BlockEntity {
    private float glow = -1, rush, last;

    public CoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CORE.get(), pos, state);
    }

    /** Moves the look toward the target: one stage takes about four seconds. Called once per frame. */
    public void animate(float target, float targetRush, float time) {
        float dt = Math.max(0, Math.min(5, time - last));
        last = time;
        if (glow < 0) glow = target;
        glow += Math.max(-dt / 80F, Math.min(dt / 80F, target - glow));
        rush += Math.max(-dt / 40F, Math.min(dt / 40F, targetRush - rush));
    }

    public float glow() {
        return glow;
    }

    public float rush() {
        return rush;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(5, 0, 5).expandTowards(0, 9, 0);
    }
}
