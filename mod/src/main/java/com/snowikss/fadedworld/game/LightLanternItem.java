package com.snowikss.fadedworld.game;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Light lantern: the main tool against Darkness.
 * In hand it burns Darkness around you for a few minutes. Right-click uses the current mode:
 * Beam (hurts and stops one foe far away), Flash (hits all foes around), Beacon (places a Light beacon
 * that cleanses for good). Sneak + right-click switches the mode. Upgrade: at the Core with Light shards in the other hand.
 */
public class LightLanternItem extends Item {
    public static final String[] MODES = {"Луч", "Вспышка", "Маяк"};

    public LightLanternItem(Properties p) {
        super(p.stacksTo(1));
    }

    public static int tier(ItemStack s) {
        return Mth.clamp(s.getOrCreateTag().getInt("Tier"), 1, 3);
    }

    public static void setTier(ItemStack s, int t) {
        s.getOrCreateTag().putInt("Tier", Mth.clamp(t, 1, 3));
    }

    public static int maxCharge(ItemStack s) {
        return maxCharge(tier(s));
    }

    private static int maxCharge(int tier) {
        return switch (tier) {
            case 1 -> 300;
            case 2 -> 480;
            default -> 720;
        };
    }

    public static int charge(ItemStack s) {
        var tag = s.getOrCreateTag();
        if (!tag.contains("Charge")) tag.putInt("Charge", maxCharge(s));
        return tag.getInt("Charge");
    }

    public static void setCharge(ItemStack s, int c) {
        s.getOrCreateTag().putInt("Charge", Mth.clamp(c, 0, maxCharge(s)));
    }

    public static boolean useCharge(ItemStack s, int c) {
        int have = charge(s);
        if (have < c) return false;
        setCharge(s, have - c);
        return true;
    }

    /** 0 burns, 0.5 runs low, 1 is out. Only looks: a lantern that has never been used has no charge written and is full. */
    public static float drained(ItemStack s) {
        var tag = s.getTag();
        if (tag == null || !tag.contains("Charge")) return 0;
        int max = maxCharge(Mth.clamp(tag.getInt("Tier"), 1, 3));
        int c = tag.getInt("Charge");
        return c <= 0 ? 1 : c <= max * 0.3F ? 0.5F : 0;
    }

    public static int mode(ItemStack s) {
        return Mth.clamp(s.getOrCreateTag().getInt("Mode"), 0, MODES.length - 1);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown()) {
            int m = (mode(s) + 1) % MODES.length;
            s.getOrCreateTag().putInt("Mode", m);
            sp.displayClientMessage(Component.literal("Режим фонаря: " + MODES[m]).withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.success(s);
        }
        int tier = tier(s);
        switch (mode(s)) {
            case 0 -> {
                if (!useCharge(s, 5)) return fail(sp, s);
                beam((ServerLevel) level, sp, tier);
                player.getCooldowns().addCooldown(this, 14);
            }
            case 1 -> {
                if (!useCharge(s, 25)) return fail(sp, s);
                LightItems.flash((ServerLevel) level, sp, tier);
                player.getCooldowns().addCooldown(this, 200 - tier * 40);
            }
            default -> sp.displayClientMessage(Component.literal("Маяк ставится на землю: ПКМ по блоку.").withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResultHolder.success(s);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        ItemStack s = ctx.getItemInHand();
        Player player = ctx.getPlayer();
        if (player == null || player.isShiftKeyDown() || mode(s) != 2) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!level.getBlockState(pos).canBeReplaced()) return InteractionResult.FAIL;
        if (!useCharge(s, 90)) {
            fail((ServerPlayer) player, s);
            return InteractionResult.FAIL;
        }
        BlockState beacon = ModBlocks.LIGHT_BEACON.get().defaultBlockState().setValue(LightBeaconBlock.TIER, tier(s));
        level.setBlock(pos, beacon, 3);
        level.playSound(null, pos, ModSounds.ITEM_BEACON.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.CONSUME;
    }

    private static InteractionResultHolder<ItemStack> fail(ServerPlayer p, ItemStack s) {
        p.displayClientMessage(Component.literal("Фонарю не хватает света. Подзаряди его у Ядра или Светлой смолой.").withStyle(ChatFormatting.GRAY), true);
        return InteractionResultHolder.fail(s);
    }

    static void beam(ServerLevel level, ServerPlayer p, int tier) {
        double range = 16 + tier * 8;
        Vec3 eye = p.getEyePosition();
        Vec3 end = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, p, eye, end, new AABB(eye, end).inflate(1.5), LightItems::burnsInLight, 0.4F);
        Vec3 to = hit != null ? hit.getEntity().position().add(0, hit.getEntity().getBbHeight() * 0.6, 0) : end;
        Vec3 step = to.subtract(eye).normalize().scale(0.6);
        Vec3 cur = eye;
        for (int i = 0; i < to.distanceTo(eye) / 0.6; i++) {
            cur = cur.add(step);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), cur.x, cur.y, cur.z, 2, 0.03, 0.03, 0.03, 0.004);
        }
        level.playSound(null, p.blockPosition(), ModSounds.ITEM_BEAM.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        if (hit == null) return;
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), to.x, to.y, to.z, 16, 0.25, 0.35, 0.25, 0.06);
        LivingEntity foe = (LivingEntity) hit.getEntity();
        if (foe instanceof DarkMonster m) m.onLightBeam(p, 3 + tier * 2);
        else foe.hurt(p.damageSources().playerAttack(p), 3 + tier * 2);
        LightItems.blind(foe, 30);
    }

    /** Heavy and hot: in the main hand it is a weapon too. */
    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack s) {
        if (slot != EquipmentSlot.MAINHAND) return super.getAttributeModifiers(slot, s);
        int tier = s.hasTag() ? Mth.clamp(s.getTag().getInt("Tier"), 1, 3) : 1;
        return ImmutableMultimap.of(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Lantern", 4 + tier, AttributeModifier.Operation.ADDITION),
                Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Lantern", -2.6, AttributeModifier.Operation.ADDITION));
    }

    @Override
    public boolean hurtEnemy(ItemStack s, LivingEntity foe, LivingEntity by) {
        if (!(by instanceof ServerPlayer p) || !LightItems.burnsInLight(foe) || !useCharge(s, 2)) return false;
        LightItems.blind(foe, 25);
        p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), foe.getX(), foe.getY(0.6), foe.getZ(), 14, 0.25, 0.3, 0.25, 0.08);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack s) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack s) {
        return Math.round(13.0F * charge(s) / maxCharge(s));
    }

    @Override
    public int getBarColor(ItemStack s) {
        return 0xFFD36B;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return tier(s) >= 3;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Уровень " + tier(s) + " · свет " + charge(s) + "/" + maxCharge(s)).withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("Режим: " + MODES[mode(s)] + " (Shift+ПКМ — сменить)").withStyle(ChatFormatting.YELLOW));
        tip.add(Component.literal("В руке выжигает Тьму: в безопасной зоне навсегда, дальше на время").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Луч и вспышка бьют любых врагов. Можно бить и самим фонарём").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Подзарядка: у Ядра или Светлой смолой. Улучшение: у Ядра").withStyle(ChatFormatting.GRAY));
    }

    /** Burning down changes its data every second: that must not restart digging or replay the raise animation. */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return !newStack.is(oldStack.getItem());
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }
}
