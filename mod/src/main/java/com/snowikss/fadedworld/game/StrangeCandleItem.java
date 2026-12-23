package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * SPOILERS. A candle that belongs to somebody else. It has a flame (0-100) that haste, water, blows and shadows bring down
 * and calm brings back, and a number of seconds left until it has burnt down.
 */
public class StrangeCandleItem extends Item {
    public static final int SECONDS = 200;

    public StrangeCandleItem(Properties p) {
        super(p);
    }

    public static int flame(ItemStack s) {
        return s.hasTag() && s.getTag().contains("Flame") ? s.getTag().getInt("Flame") : 100;
    }

    public static int left(ItemStack s) {
        return s.hasTag() && s.getTag().contains("Left") ? s.getTag().getInt("Left") : SECONDS;
    }

    public static void set(ItemStack s, int flame, int left) {
        s.getOrCreateTag().putInt("Flame", Mth.clamp(flame, 0, 100));
        s.getOrCreateTag().putInt("Left", Math.max(0, left));
    }

    /** For the model: 0 tall flame, 0.25 low flame, 0.5 out, 1 burnt down. */
    public static float look(ItemStack s) {
        return left(s) <= 0 ? 1 : flame(s) <= 0 ? 0.5F : flame(s) < 45 ? 0.25F : 0;
    }

    public static ItemStack find(Player p) {
        if (p.getOffhandItem().is(ModItems.STRANGE_CANDLE.get())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.STRANGE_CANDLE.get())) return s;
        return ItemStack.EMPTY;
    }

    public static boolean has(Player p) {
        return !find(p).isEmpty();
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (!(holder instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        int f = flame(s), l = left(s);
        if (f <= 0 || l <= 0) return;
        WorldState state = WorldState.get(p.server);
        boolean held = p.getOffhandItem() == s || p.getMainHandItem() == s;
        int d = 4;
        if (p.isShiftKeyDown()) d = 9;
        if (p.isSprinting()) d = -10;
        if (!held) d = -12;
        if (p.isInWaterOrBubble()) d = -45;
        if (p.tickCount - p.getLastHurtByMobTimestamp() < 20 && p.getLastHurtByMob() != null) d -= 22;
        if (!p.level().getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(6), DarkMonster::isAlive).isEmpty()) d -= 9;
        // The Core outshines it: near the Core it neither suffers nor burns down.
        boolean near = state.corePos != null && level == p.server.overworld() && Border.distToCenter(state, p.position()) < CoreManager.safeRadius(state, state.radius);
        if (held && !near) l--;
        int now = Mth.clamp(f + d, 0, 100);
        if (now != f || l != left(s)) set(s, now, l);
        if (now <= 0) {
            play(p, ModSounds.CANDLE_OUT.get(), 1);
            p.displayClientMessage(LightFolk.quiet("Огонёк погас. Вернись к нему."), true);
        } else if (l == 0) {
            play(p, ModSounds.GUIDE_LAMP.get(), 1.4F);
            p.displayClientMessage(LightFolk.quiet("Догорела до конца. Отнеси ему, что осталось."), true);
        } else if (f >= 45 && now < 45) p.displayClientMessage(LightFolk.quiet("Огонёк дрожит. Постой спокойно."), true);
        else if (held && near && p.tickCount % 400 == 0) p.displayClientMessage(LightFolk.quiet("Рядом с Ядром она не тает."), true);
        if (held && !near && (l == 140 || l == 60)) LightFolk.visit(p, state);
    }

    private static void play(ServerPlayer p, net.minecraft.sounds.SoundEvent e, float pitch) {
        p.level().playSound(null, p.blockPosition(), e, SoundSource.PLAYERS, 0.8F, pitch);
    }

    @Override
    public boolean isBarVisible(ItemStack s) {
        return left(s) > 0;
    }

    @Override
    public int getBarWidth(ItemStack s) {
        return Math.round(13F * left(s) / SECONDS);
    }

    @Override
    public int getBarColor(ItemStack s) {
        return flame(s) <= 0 ? 0x5A5A5A : flame(s) < 45 ? 0xE0672A : 0xFFC860;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String t = left(s) <= 0 ? "Догорела до конца" : flame(s) <= 0 ? "Погасла" : "Держи в руке, пока не догорит";
        tip.add(Component.literal(t).withStyle(ChatFormatting.GRAY));
    }

    /** Its data changes every second: that must not restart digging or replay the raise animation. */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack was, ItemStack now) {
        return !now.is(was.getItem());
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack was, ItemStack now, boolean slotChanged) {
        return slotChanged || !now.is(was.getItem());
    }
}
