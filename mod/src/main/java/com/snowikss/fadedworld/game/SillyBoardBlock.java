package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.BoardPacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The board on which the neighbours keep a record of how everybody came to grief. A touch reads it. */
public class SillyBoardBlock extends VillagePieceBlock {
    public SillyBoardBlock(Properties p, int width, int height) {
        super(p, width, height, true, false, 0);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || p.isSecondaryUseActive()) return InteractionResult.PASS;
        if (p instanceof ServerPlayer sp) {
            WorldState w = WorldState.get(sp.server);
            Net.to(sp, new BoardPacket(Capers.ends(w), Capers.endsTotal(w)));
            Capers.read(sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
