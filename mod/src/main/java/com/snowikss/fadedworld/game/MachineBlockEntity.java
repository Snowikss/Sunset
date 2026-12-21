package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Holds nothing on the server (see Machines); on the client it remembers how far the wheels have turned. */
public class MachineBlockEntity extends BlockEntity {
    private float turn, power, last;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE.get(), pos, state);
        turn = Math.floorMod(pos.hashCode(), 1000);
    }

    /** Called once per frame: speeds up or slows down smoothly. */
    public void animate(boolean working, float time) {
        float dt = Math.max(0, Math.min(5, time - last));
        last = time;
        power = Math.max(0, Math.min(1, power + (working ? dt : -dt) / 50F));
        turn = (turn + dt * power) % 200000F;
    }

    public float turn() {
        return turn;
    }

    public float power() {
        return power;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(0.3, 0, 0.3).expandTowards(0, 1.2, 0);
    }
}
