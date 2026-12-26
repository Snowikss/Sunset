package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    /** For the model (tools/models/candle.py): tall from 0, half burnt from 0.5, each with a high flame, a low one (+0.125) and none (+0.25); 1 is burnt down. */
    public static float look(ItemStack s) {
        return left(s) <= 0 ? 1 : (left(s) > SECONDS / 2 ? 0 : 0.5F) + (flame(s) <= 0 ? 0.25F : flame(s) < 45 ? 0.125F : 0);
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
        WorldState state = WorldState.get(p.server);
        boolean held = p.getOffhandItem() == s || p.getMainHandItem() == s;
        if (held && p.tickCount % 40 == 0 && (f <= 0 || l <= 0 || p.isShiftKeyDown())) lean(p);
        if (f <= 0 || l <= 0) return;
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
            p.displayClientMessage(LightFolk.quiet("Огонёк погас, рядом стало пусто. Возьми свечу в руку: искры тянутся к нему."), true);
        } else if (l == 0) {
            play(p, ModSounds.GUIDE_LAMP.get(), 1.4F);
            Vec3 at = beside(p);
            p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), at.x, at.y + 1, at.z, 50, 0.2, 0.5, 0.2, 0.03);
            p.level().playSound(null, BlockPos.containing(at), ModSounds.GUIDE_CHIME.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
            p.displayClientMessage(LightFolk.quiet("Догорела до конца. Шаги рядом стихли: дошли. Отнеси ему, что осталось."), true);
        } else if (f >= 45 && now < 45) p.displayClientMessage(LightFolk.quiet("Огонёк дрожит. Постой спокойно."), true);
        else if (held && near && p.tickCount % 400 == 0) p.displayClientMessage(LightFolk.quiet("Рядом с Ядром она не тает. Тому, кто рядом, нужно дальше."), true);
        if (held && !near && now > 0 && l > 0) company(p, l);
        if (held && !near && (l == 140 || l == 60)) LightFolk.visit(p, state);
    }

    /** Whose candle it is: somebody walks beside whoever carries it. Seen are only the footprints. */
    private static void company(ServerPlayer p, int left) {
        String line = switch (left) {
            case 175 -> "Рядом с тобой кто-то идёт. Обернёшься, и никого.";
            case 120 -> "Шаги держатся света. Одному ему было не дойти.";
            case 85 -> "Кто-то тихо спрашивает, далеко ли ещё.";
            case 35 -> "Он узнал дорогу.";
            default -> null;
        };
        if (line != null) p.displayClientMessage(LightFolk.quiet(line), true);
        Vec3 now = p.position(), was = LAST.put(p.getUUID(), now);
        if (was == null || was.distanceToSqr(now) < 0.6 || was.distanceToSqr(now) > 100 || !p.onGround()) return;
        Vec3 at = beside(p);
        p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), at.x, at.y + 0.08, at.z, 5, 0.09, 0.01, 0.09, 0.001);
        p.level().playSound(null, BlockPos.containing(at), SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.35F, 1.3F);
    }

    private static final Map<UUID, Vec3> LAST = new HashMap<>();

    private static Vec3 beside(ServerPlayer p) {
        Vec3 ahead = Vec3.directionFromRotation(0, p.getYRot());
        return p.position().add(-ahead.z * 1.1 - ahead.x * 0.5, 0, ahead.x * 1.1 - ahead.z * 0.5);
    }

    /** The sparks lean towards the one who gave it. */
    private static void lean(ServerPlayer p) {
        if (p.level() != p.server.overworld()) return;
        Vec3 to = LightFolk.seat(p.serverLevel());
        if (to == null) return;
        Vec3 d = to.subtract(p.position()).multiply(1, 0, 1);
        if (d.length() < 5) return;
        d = d.normalize();
        for (int i = 0; i < 8; i++) {
            double v = 0.05 + i * 0.018;
            p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX() + d.x * 0.7, p.getY() + 1.15, p.getZ() + d.z * 0.7, 0, d.x * v, 0.004, d.z * v, 1);
        }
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
        String[] t = left(s) <= 0 ? new String[]{"Догорела до конца", "Отнеси огарок тому, кто её дал"}
                : flame(s) <= 0 ? new String[]{"Погасла", "Он зажжёт её снова. Искры в руке тянутся к нему"}
                : new String[]{"Держи в руке, пока не догорит, вдали от Ядра", String.format("Осталось %d:%02d", left(s) / 60, left(s) % 60), "Гаснет от бега, воды и ударов, крепнет в покое"};
        for (String line : t) tip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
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
