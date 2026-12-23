package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.List;

/** A base building: can only be placed once the Core is strong enough (ignitions done, Keys inserted). */
public class BuildingItem extends BlockItem {
    private final int needStage;
    private final int needKeys;

    public BuildingItem(Block block, int needStage, int needKeys, Properties p) {
        super(block, p);
        this.needStage = needStage;
        this.needKeys = needKeys;
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        if (ctx.getLevel() instanceof ServerLevel sl && (ctx.getPlayer() == null || !ctx.getPlayer().isCreative())) {
            WorldState state = WorldState.get(sl.getServer());
            if (state.stage < needStage || state.keysInserted < needKeys) {
                if (ctx.getPlayer() != null) {
                    ctx.getPlayer().displayClientMessage(Component.literal("Ядро ещё слишком слабо для этой постройки: " + need())
                            .withStyle(ChatFormatting.GRAY), true);
                }
                return InteractionResult.FAIL;
            }
        }
        return super.place(ctx);
    }

    private String need() {
        if (needKeys > 0) return "нужен Ключ Ядра (" + needKeys + ").";
        return "нужно разжиганий: " + needStage + ".";
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Постройка · откроется: " + need()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
