package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Holds nothing on the server; on the client it lets the tear open and narrow smoothly. */
public class RiftBlockEntity extends BlockEntity {
    private float open, openBefore, sealed, sealedBefore;
    /** The hum of this tear, kept by the client. */
    public Object hum;

    public RiftBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RIFT.get(), pos, state);
    }

    public void clientTick() {
        openBefore = open;
        sealedBefore = sealed;
        open = Math.min(1, open + 1 / 45F);
        BlockState s = getBlockState();
        float target = s.hasProperty(EventBlocks.Rift.SEALED) ? s.getValue(EventBlocks.Rift.SEALED) / (float) EventBlocks.Rift.STEPS : 0;
        sealed += Math.max(-0.02F, Math.min(0.02F, target - sealed));
    }

    public float open(float partial) {
        float k = openBefore + (open - openBefore) * partial;
        return k * k * (3 - 2 * k);
    }

    public float sealed(float partial) {
        return sealedBefore + (sealed - sealedBefore) * partial;
    }

    /** The pillar of light is seen from the whole circle. */
    @Override
    public AABB getRenderBoundingBox() {
        return INFINITE_EXTENT_AABB;
    }
}
