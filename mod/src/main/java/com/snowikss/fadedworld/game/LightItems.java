package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.BeastEntity;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.WhispererEntity;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Shared rules for the Light and Darkness items. */
public final class LightItems {

    public static boolean isHandLight(ItemStack s) {
        return s.is(Items.TORCH) || s.is(Items.SOUL_TORCH) || s.is(Items.LANTERN) || s.is(Items.SOUL_LANTERN)
                || (s.getItem() instanceof LightLanternItem && LightLanternItem.charge(s) > 0);
    }

    public static boolean holdsLight(Player p) {
        return isHandLight(p.getMainHandItem()) || isHandLight(p.getOffhandItem());
    }

    public static boolean holdingDarkLantern(Player p) {
        return p.getMainHandItem().is(ModItems.DARK_LANTERN.get()) || p.getOffhandItem().is(ModItems.DARK_LANTERN.get());
    }

    public static boolean holdingDarkBlade(Player p) {
        return p.getMainHandItem().getItem() instanceof DarkBladeItem;
    }

    /** Points for special resources that the Core takes outside the cap. 0 = not special. */
    public static double specialValue(ItemStack s) {
        if (s.is(ModItems.SMOLDERING_EMBER.get()) || s.is(ModItems.DUSK_DUST.get())) return Config.SPECIAL_EMBER_VALUE.get();
        if (s.is(ModItems.DARK_SHARD.get())) return Config.SPECIAL_EMBER_VALUE.get() * 5 / 3;
        if (s.is(ModItems.LUMEN_RESIN.get()) || s.is(ModItems.ASH_THREAD.get())) return Config.SPECIAL_EMBER_VALUE.get() * 2;
        if (s.is(ModItems.STAR_GLASS.get())) return Config.SPECIAL_EMBER_VALUE.get() * 12;
        if (s.is(ModItems.ECHO_CRYSTAL.get())) return Config.SPECIAL_EMBER_VALUE.get() * 18;
        return 0;
    }

    /** Light lantern at the Core: with Light shards in the other hand it is upgraded, otherwise recharged. */
    public static boolean tryRecharge(ServerPlayer p, ItemStack stack) {
        if (!(stack.getItem() instanceof LightLanternItem)) return false;
        ItemStack off = p.getOffhandItem();
        int tier = LightLanternItem.tier(stack);
        if (tier < 3 && off.is(ModItems.LIGHT_SHARD.get())) {
            int need = 4 * tier;
            if (off.getCount() < need) {
                p.displayClientMessage(Component.literal("Для улучшения нужно " + need + " осколков Света во второй руке.").withStyle(ChatFormatting.GOLD), true);
                return true;
            }
            off.shrink(need);
            LightLanternItem.setTier(stack, tier + 1);
            LightLanternItem.setCharge(stack, LightLanternItem.maxCharge(stack));
            p.serverLevel().playSound(null, p.blockPosition(), ModSounds.CORE_SPECIAL.get(), SoundSource.PLAYERS, 1.0F, 1.1F);
            p.displayClientMessage(Component.literal("Фонарь Света усилен: уровень " + (tier + 1)).withStyle(ChatFormatting.YELLOW), true);
            return true;
        }
        LightLanternItem.setCharge(stack, LightLanternItem.maxCharge(stack));
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.ITEM_RECHARGE.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        p.displayClientMessage(Component.literal("Ядро наполняет фонарь светом.").withStyle(ChatFormatting.YELLOW), true);
        return true;
    }

    /** Dark lantern lets you stand beyond the Wall while it has charge; it burns while you are outside. */
    private static boolean skipLanternWear(ServerPlayer p) {
        int l = Rays.stat(p, "lantern");
        if (l > 0 && p.getRandom().nextFloat() < l / (100F + l)) return true;
        return Companions.sparesLantern(p);
    }

    /**
     * A Dark lantern with fuel left, in either hand or anywhere on the hotbar (hands first). It lets you through the
     * Wall from any of these places; hiding from shadows still needs it in hand.
     */
    public static ItemStack burningDarkLantern(ServerPlayer p) {
        java.util.List<ItemStack> look = new java.util.ArrayList<>();
        look.add(p.getMainHandItem());
        look.add(p.getOffhandItem());
        for (int i = 0; i < 9; i++) look.add(p.getInventory().items.get(i));
        for (ItemStack s : look) {
            if (s.is(ModItems.DARK_LANTERN.get()) && s.getDamageValue() < s.getMaxDamage() - 1) return s;
        }
        return ItemStack.EMPTY;
    }

    public static boolean darkLanternPass(ServerPlayer p, boolean outside) {
        ItemStack s = burningDarkLantern(p);
        if (s.isEmpty()) return false;
        if (outside && p.tickCount % 20 < 4 && !skipLanternWear(p)) {
            s.setDamageValue(s.getDamageValue() + 1);
            if (s.getDamageValue() >= s.getMaxDamage() - 1) {
                p.displayClientMessage(Component.literal("Фонарь Тьмы выдохся.").withStyle(ChatFormatting.DARK_PURPLE), true);
            }
        }
        return true;
    }

    /** Called every second: a lit Light lantern in hand burns Darkness around for a while and scares shadows. */
    public static void everySecond(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        for (ServerPlayer p : level.players()) {
            ItemStack s = p.getMainHandItem().getItem() instanceof LightLanternItem ? p.getMainHandItem()
                    : p.getOffhandItem().getItem() instanceof LightLanternItem ? p.getOffhandItem() : ItemStack.EMPTY;
            if (s.isEmpty() || LightLanternItem.charge(s) <= 0) continue;
            int tier = LightLanternItem.tier(s);
            int burned = burnAround(level, p.blockPosition(), 2 + tier, 3 + tier * 2, 120);
            if (burned > 0) LightLanternItem.useCharge(s, Math.max(1, burned / 4));
            for (WhispererEntity w : level.getEntitiesOfClass(WhispererEntity.class, new AABB(p.blockPosition()).inflate(4 + tier * 2))) {
                if (DarknessMind.knows(state, "light") && p.getRandom().nextBoolean()) continue;
                w.vanish();
            }
        }
    }

    private static int burnAround(ServerLevel level, BlockPos center, int r, int limit, int seconds) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 1, r))) {
            if (n >= limit) break;
            BlockState s = level.getBlockState(pos);
            if (s.getBlock() instanceof DarknessBlock db && pos.distSqr(center) <= r * r) {
                // The fire runs outward from the lantern instead of taking everything at once.
                BlockPos at = pos.immutable();
                boolean loud = n % 3 == 0;
                Scheduler.later(1 + (int) (Math.sqrt(at.distSqr(center)) * 2.5), () -> {
                    if (level.getBlockState(at) != s) return;
                    DarknessGrowth.burnTemporarily(level, at, s, db.cleanState(), seconds);
                    burnFx(level, at, s, loud);
                });
                n++;
            }
        }
        return n;
    }

    /** The dark skin of the ground tears off in flakes, embers run over it, and what lived in it leaves as smoke. */
    static void burnFx(ServerLevel level, BlockPos pos, BlockState dark, boolean loud) {
        var r = level.random;
        double x = pos.getX() + 0.5, y = pos.getY() + 1.05, z = pos.getZ() + 0.5;
        if (loud) level.playSound(null, pos, ModSounds.DARK_BURN.get(), SoundSource.BLOCKS, 0.45F, 0.85F + r.nextFloat() * 0.4F);
        if (level.getBlockState(pos.above()).isSolidRender(level, pos.above())) return;      // nobody sees it under the ground
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, dark), x, y, z, 7, 0.3, 0.05, 0.3, 0.12);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, x, y, z, 6, 0.32, 0.03, 0.32, 0.012);
        for (int i = 0; i < 3; i++) {
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), x + r.nextDouble() - 0.5, y, z + r.nextDouble() - 0.5, 0, (r.nextDouble() - 0.5) * 0.03, 0.05 + r.nextDouble() * 0.05, (r.nextDouble() - 0.5) * 0.03, 1);
        }
        for (int i = 0; i < 2; i++) {
            level.sendParticles(ModParticles.DARK_WISP.get(), x + (r.nextDouble() - 0.5) * 0.6, y, z + (r.nextDouble() - 0.5) * 0.6, 0, 0, 0.05 + r.nextDouble() * 0.04, 0, 1);
        }
        if (r.nextInt(4) == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.LAVA, x, y, z, 1, 0, 0, 0, 0);
    }

    /** Permanent cleanse of an area (Light beacon). */
    public static int cleanseArea(ServerLevel level, BlockPos center, int r, int limit, boolean embers) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -4, -r), center.offset(r, 3, r))) {
            if (n >= limit) break;
            BlockState s = level.getBlockState(pos);
            if (s.getBlock() instanceof DarknessBlock db && pos.distSqr(center) <= r * r) {
                db.cleanse(level, pos.immutable(), s, embers);
                n++;
            } else if (Blight.is(s) && pos.distSqr(center) <= r * r) {
                Blight.heal(level, pos.immutable(), s);
            }
        }
        return n;
    }

    /** Whom the lantern hurts: everything hostile, not only the shadows. */
    static boolean burnsInLight(Entity e) {
        return (e instanceof DarkMonster || e instanceof Enemy) && e.isAlive() && !e.isSpectator();
    }

    /** Light in the eyes: it is seen by everybody and stumbles. The great ones only blink. */
    static void blind(LivingEntity e, int ticks) {
        if (!e.isAlive() || e instanceof BeastEntity) return;
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1, false, false));
        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
    }

    /** What a lantern in the main hand adds to a blow: fire of Light burns, fire of Darkness bites from hiding. */
    static float toolBlow(Player p) {
        ItemStack s = p.getMainHandItem();
        if (s.getItem() instanceof LightLanternItem) return LightLanternItem.charge(s) > 0 ? 1.25F : 0.8F;
        return s.is(ModItems.DARK_LANTERN.get()) && p.hasEffect(MobEffects.INVISIBILITY) ? 1.6F : 1;
    }

    /** Flash: hurts and pushes back all foes around. */
    public static void flash(ServerLevel level, ServerPlayer p, int tier) {
        double r = 6 + tier * 2;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), LightItems::burnsInLight)) {
            if (e instanceof DarkMonster m) m.onLightFlash(p, 4 + tier * 2);
            else {
                e.hurt(p.damageSources().playerAttack(p), 4 + tier * 2);
                e.knockback(0.9, p.getX() - e.getX(), p.getZ() - e.getZ());
            }
            blind(e, 50);
        }
        burnAround(level, p.blockPosition(), 3 + tier, 40, 180);
        level.playSound(null, p.blockPosition(), ModSounds.ITEM_FLASH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, p.blockPosition(), (float) r, 48);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1, p.getZ(), 60, r / 3, 1, r / 3, 0.15);
    }

    public static InteractionHand handOf(Player p, ItemStack s) {
        return p.getMainHandItem() == s ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    private LightItems() {}
}
