package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * The Surveyor's plumb. Beyond the Wall it does not hang straight: the cord pulls towards something buried, above the place
 * it turns round and round. The place is kept in the item (X, Y, Z), so the client can draw the cord by itself.
 */
public class PlumbItem extends Item {
    /** From here on it turns instead of pulling. */
    public static final double THERE = 2.2;
    private static final int DIG = 40;
    private static final java.util.UUID PUSH = java.util.UUID.fromString("7d0c1c52-6a3e-4f7b-9a0e-2b5f3c9e7a11"), REACH = java.util.UUID.fromString("7d0c1c52-6a3e-4f7b-9a0e-2b5f3c9e7a12");

    public PlumbItem(Properties p) {
        super(p);
    }

    /** The place it pulls to, null when it hangs straight. */
    @Nullable
    public static Vec3 target(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null || !t.contains("X") ? null : new Vec3(t.getInt("X") + 0.5, t.getInt("Y"), t.getInt("Z") + 0.5);
    }

    public static void aim(ItemStack s, @Nullable Vec3 at) {
        if (at == null) {
            if (s.hasTag()) for (String k : new String[]{"X", "Y", "Z"}) s.getTag().remove(k);
            return;
        }
        CompoundTag t = s.getOrCreateTag();
        t.putInt("X", (int) Math.floor(at.x));
        t.putInt("Y", (int) Math.floor(at.y));
        t.putInt("Z", (int) Math.floor(at.z));
    }

    public static double away(Player p, Vec3 at) {
        double dx = at.x - p.getX(), dz = at.z - p.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (!(holder instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        if (p.getMainHandItem() != s && p.getOffhandItem() != s) return;
        WorldState state = WorldState.get(p.server);
        boolean out = state.corePos != null && level == p.server.overworld() && Border.distToCenter(state, p.position()) > state.radius + 2;
        Vec3 at = target(s);
        if (at != null && (!out || away(p, at) > 56 || Border.distToCenter(state, at) < state.radius + 2)) {
            aim(s, null);
            at = null;
        }
        if (!out) return;
        if (at == null) {
            if (p.tickCount % 40 != 0 || Outside.resting(p)) return;
            if (Outside.left(p) <= 0) {
                if (p.tickCount % 200 == 0) p.displayClientMessage(LightFolk.quiet("Отвес висит ровно. На сегодня земля всё отдала."), true);
                return;
            }
            at = Outside.buried(p);
            if (at == null) return;
            aim(s, at);
            level.playSound(null, p.blockPosition(), ModSounds.PLUMB_PULL.get(), SoundSource.PLAYERS, 0.9F, 0.8F);
            p.displayClientMessage(LightFolk.quiet("Отвес потянуло в сторону."), true);
            return;
        }
        // The nearer, the more often the cord is heard.
        double d = away(p, at);
        int every = d < THERE ? 10 : d < 8 ? 20 : d < 16 ? 40 : 60;
        if (p.tickCount % every == 0 && !p.isUsingItem()) level.playSound(null, p.blockPosition(), ModSounds.PLUMB_PULL.get(), SoundSource.PLAYERS, 0.45F, d < THERE ? 1.5F : 1.25F - (float) d * 0.012F);
        if (d < THERE && p.tickCount % 60 == 0 && !p.isUsingItem()) p.displayClientMessage(LightFolk.quiet("Кружит на месте. Это здесь: зажми ПКМ."), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        Vec3 at = target(s);
        if (at != null && away(p, at) < THERE) {
            p.startUsingItem(hand);
            return InteractionResultHolder.consume(s);
        }
        if (p instanceof ServerPlayer sp) {
            sp.displayClientMessage(LightFolk.quiet(at != null ? away(p, at) < 10 ? "Тянет сильно. Совсем рядом." : "Тянет вон туда." : "Висит ровно."), true);
        }
        return InteractionResultHolder.pass(s);
    }

    @Override
    public void onUseTick(Level level, LivingEntity who, ItemStack s, int left) {
        Vec3 at = target(s);
        if (!(who instanceof ServerPlayer p)) return;
        if (at == null || away(p, at) > THERE + 0.6) {
            p.stopUsingItem();
            return;
        }
        if (left % 5 != 0) return;
        var ground = p.serverLevel().getBlockState(net.minecraft.core.BlockPos.containing(at).below());
        p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, 8, 0.25, 0.05, 0.25, 0.05);
        level.playSound(null, at.x, at.y, at.z, ground.getSoundType().getHitSound(), SoundSource.PLAYERS, 0.6F, 0.7F);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level level, LivingEntity who) {
        Vec3 at = target(s);
        if (who instanceof ServerPlayer p && at != null && away(p, at) < THERE + 0.6) {
            aim(s, null);
            Outside.dug(p, at);
        }
        return s;
    }

    /** A weight on a long cord: slow, reaches far and throws back. */
    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot slot, ItemStack s) {
        if (slot != net.minecraft.world.entity.EquipmentSlot.MAINHAND) return super.getAttributeModifiers(slot, s);
        var add = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION;
        return com.google.common.collect.ImmutableMultimap.<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>builder()
                .put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Plumb", 7, add))
                .put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_UUID, "Plumb", -3.0, add))
                .put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_KNOCKBACK, new net.minecraft.world.entity.ai.attributes.AttributeModifier(PUSH, "Plumb", 1.5, add))
                .put(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get(), new net.minecraft.world.entity.ai.attributes.AttributeModifier(REACH, "Plumb", 1, add))
                .build();
    }

    @Override
    public int getUseDuration(ItemStack s) {
        return DIG;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return UseAnim.NONE;
    }

    /** Its data changes: that must not replay the raise animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack was, ItemStack now, boolean slotChanged) {
        return slotChanged || !now.is(was.getItem());
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> out) {
        out.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.snowikss.fadedworld.client.model.PlumbRenderer.get();
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Возьми в руку за Стеной и иди, куда тянет нить.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Тяжёлый: им можно бить, достаёт далеко и отбрасывает.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Закружит на месте: зажми ПКМ. Дал Межевик.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
