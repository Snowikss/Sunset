package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Star of crossroads: lets its Keeper open one more path of the Rays tree in full. The path is picked on the tree screen. */
public class CrossroadsStarItem extends Item {
    public CrossroadsStarItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            WorldState st = WorldState.get(sp.server);
            PlayerRecord r = st.player(sp.getUUID());
            String no = r.rayClass.isEmpty() ? "Сначала выбери свой путь: древо Лучей (K)." : !Rays.needsStar(r) ? "Все пути уже открыты." : null;
            if (no != null) {
                sp.displayClientMessage(Component.literal(no).withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(s);
            }
            r.raySpare++;
            st.setDirty();
            if (!sp.getAbilities().instabuild) s.shrink(1);
            sp.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), sp.getX(), sp.getY() + 1, sp.getZ(), 40, 0.4, 0.7, 0.4, 0.06);
            sp.playNotifySound(ModSounds.UI_RAYS_OPEN.get(), SoundSource.PLAYERS, 1.0F, 1.2F);
            Rays.sync(sp, true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("ПКМ: открыть ещё одну ветку Лучей целиком.").withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("Твой путь и открытые узлы останутся.").withStyle(ChatFormatting.GRAY));
    }
}
