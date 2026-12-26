package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Somebody's things that lay beyond the Wall. Each has a use of its own there, or goes to the Surveyor in exchange. */
public class FindItem extends Item {
    public enum Kind {
        BELL("mute_bell", "ПКМ: тени рядом забывают о тебе. Хватает на три раза."),
        DROP("still_drop", "ПКМ: возвращает Фонарю Тьмы 150 с огня, а без него заряжает Фонарь Света."),
        CLEW("road_clew", "ПКМ за Стеной: тянет нить к Ядру и прибавляет шагу на минуту."),
        EYE("lost_eye", "ПКМ за Стеной: показывает, где рядом есть что-то странное.");

        public final String id;
        public final String use;

        Kind(String id, String use) {
            this.id = id;
            this.use = use;
        }
    }

    public final Kind kind;

    public FindItem(Kind kind) {
        super(kind == Kind.BELL ? new Properties().rarity(Rarity.UNCOMMON).durability(3) : new Properties().rarity(Rarity.UNCOMMON).stacksTo(16));
        this.kind = kind;
    }

    @Override
    public boolean isEnchantable(ItemStack s) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player who, InteractionHand hand) {
        ItemStack s = who.getItemInHand(hand);
        if (!(who instanceof ServerPlayer p)) return InteractionResultHolder.consume(s);
        String no = act(p, s, hand);
        if (no != null) {
            p.displayClientMessage(LightFolk.quiet(no), true);
            return InteractionResultHolder.fail(s);
        }
        p.getCooldowns().addCooldown(this, 40);
        return InteractionResultHolder.consume(s);
    }

    /** Null when it worked, otherwise why it did not. */
    String act(ServerPlayer p, ItemStack s, InteractionHand hand) {
        ServerLevel level = p.serverLevel();
        WorldState state = WorldState.get(p.server);
        boolean out = state.corePos != null && level == p.server.overworld() && Border.distToCenter(state, p.position()) > state.radius;
        switch (kind) {
            case BELL -> {
                level.playSound(null, p.blockPosition(), ModSounds.MUTE_BELL.get(), SoundSource.PLAYERS, 1, 1);
                for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(18), LivingEntity::isAlive)) {
                    // A deaf ringer and its like do not hear it either way.
                    if (m.getMaxHealth() > 100) continue;
                    m.setTarget(null);
                    m.setLastHurtByMob(null);
                    m.getNavigation().stop();
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 5, false, false));
                    level.sendParticles(ModParticles.DARK_WISP.get(), m.getX(), m.getEyeY() + 0.4, m.getZ(), 8, 0.3, 0.2, 0.3, 0.01);
                }
                hush(p);
                s.hurtAndBreak(1, p, q -> q.broadcastBreakEvent(hand));
            }
            case DROP -> {
                ItemStack lamp = find(p, ModItems.DARK_LANTERN.get());
                if (!lamp.isEmpty() && lamp.getDamageValue() > 0) lamp.setDamageValue(Math.max(0, lamp.getDamageValue() - 150));
                else {
                    lamp = find(p, ModItems.LIGHT_LANTERN.get());
                    if (lamp.isEmpty() || LightLanternItem.charge(lamp) >= LightLanternItem.maxCharge(lamp)) return "Некуда: фонари полны.";
                    LightLanternItem.setCharge(lamp, Math.min(LightLanternItem.maxCharge(lamp), LightLanternItem.charge(lamp) + 150));
                }
                level.playSound(null, p.blockPosition(), ModSounds.ITEM_RECHARGE.get(), SoundSource.PLAYERS, 0.8F, 1.1F);
                s.shrink(1);
            }
            case CLEW -> {
                if (!out) return "Ты и так дома.";
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 1, false, false));
                level.playSound(null, p.blockPosition(), ModSounds.PLUMB_FOUND.get(), SoundSource.PLAYERS, 0.7F, 1.2F);
                thread(p, 60);
                s.shrink(1);
            }
            case EYE -> {
                if (!out) return "Здесь ему не на что смотреть.";
                Vec3 at = Outside.strange(p);
                if (at == null) return "Он крутится и ничего не находит. Отойди подальше.";
                double d = Math.sqrt(p.distanceToSqr(at.x, p.getY(), at.z));
                Vec3 to = at.subtract(p.position()).multiply(1, 0, 1).normalize();
                for (int i = 2; i < 14; i++) level.sendParticles(p, ModParticles.LIGHT_MOTE.get(), true, p.getX() + to.x * i, p.getEyeY() - 0.4, p.getZ() + to.z * i, 3, 0.08, 0.08, 0.08, 0);
                level.playSound(null, p.blockPosition(), ModSounds.CAST_HUM.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
                p.displayClientMessage(LightFolk.quiet("Глаз повернулся и замер. Шагов " + Math.round(d) + "."), true);
                s.shrink(1);
            }
        }
        return null;
    }

    /** Whoever rang is not noticed for a few seconds. */
    private static void hush(ServerPlayer p) {
        FearDirector.quiet(p.getUUID());
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 100, 0, false, false));
    }

    /** A line of light that shows the way to the Core, drawn anew every second. */
    private static void thread(ServerPlayer p, int seconds) {
        WorldState state = WorldState.get(p.server);
        if (seconds <= 0 || p.isRemoved() || !p.isAlive() || state.corePos == null || p.level() != p.server.overworld() || Border.distToCenter(state, p.position()) < state.radius) return;
        Vec3 to = Vec3.atCenterOf(state.corePos).subtract(p.position()).multiply(1, 0, 1).normalize();
        for (int i = 2; i < 12; i++) {
            double x = p.getX() + to.x * i, z = p.getZ() + to.z * i;
            double y = Mth.clamp(p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)), p.getY() - 4, p.getY() + 4);
            p.serverLevel().sendParticles(p, ModParticles.LIGHT_MOTE.get(), true, x, y + 0.4, z, 2, 0.1, 0.05, 0.1, 0);
        }
        Scheduler.later(20, () -> thread(p, seconds - 1));
    }

    private static ItemStack find(Player p, Item what) {
        if (p.getOffhandItem().is(what)) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (s.is(what)) return s;
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(kind.use).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Или отдай Межевику у Стены: он меняет находки.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
