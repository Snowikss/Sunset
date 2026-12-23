package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A little thing for the small light to wear. Only for looks. Right-click the light to put it on; its tree screen takes it off. */
public class WispWearItem extends Item {
    /** The shapes are in client/model/WispWear, under the same numbers. */
    public static final int SCARF = 1, CROWN = 2, GOGGLES = 3, SNUFFER = 4;
    public final int kind;
    private final String story;

    public WispWearItem(int kind, String story, Properties p) {
        super(p.stacksTo(1));
        this.kind = kind;
        this.story = story;
    }

    /** The thing itself, to give it back. */
    public static ItemStack stack(int kind) {
        return switch (kind) {
            case SCARF -> new ItemStack(ModItems.WISP_SCARF.get());
            case CROWN -> new ItemStack(ModItems.WISP_CROWN.get());
            case GOGGLES -> new ItemStack(ModItems.WISP_GOGGLES.get());
            case SNUFFER -> new ItemStack(ModItems.WISP_SNUFFER.get());
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(story).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("ПКМ по Огоньку: надеть. Снять: древо Огонька (U)").withStyle(ChatFormatting.DARK_GRAY));
    }
}
