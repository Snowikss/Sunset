package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.BeastEntity;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.GluttonEntity;
import com.snowikss.fadedworld.entity.SkulkerEntity;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.Locale;

/**
 * The scales of every fight. Armour takes a share of a blow that can be felt from the first pieces on, whatever the blow is;
 * the foes hit harder as the Epoch goes on, so that good armour helps and never makes them harmless.
 */
public final class Might {
    /** However well somebody is protected, this part of a blow of a foe gets through. */
    private static final float LEAST = 0.15F;
    /** At full distortion armour loses this part of what it holds: never worse than no armour at all. */
    private static final float WARPED = 0.4F;

    /** How much harder the foes hit after the first, the second and the third ignition. */
    static float foes(int age, boolean shadow) {
        return shadow ? age <= 1 ? 1 : age == 2 ? 1.35F : 1.8F : age <= 1 ? 1 : age == 2 ? 1.15F : 1.35F;
    }

    /** How much more life the shadows have. */
    public static double life(WorldState state) {
        return (Crowd.age(state) - 1) * 0.25;
    }

    /** The part of a blow that armour holds: leather about a third, iron almost two thirds, diamond three quarters. */
    static float share(float armour, float toughness) {
        double bare = 1 - Math.max(0, Math.min(20, armour)) / 20;
        return armour <= 0 ? 0 : (float) (0.72 * (1 - Math.pow(bare, 1.6)) + Math.min(0.06, toughness * 0.005));
    }

    /** What is left of a blow after armour and enchantments. others: everything else that makes it weaker or stronger. */
    static float left(float raw, float others, float armour, float toughness, float warped, int enchanted) {
        float ench = 1 - Math.max(0, Math.min(20, enchanted)) / 25F;
        return Math.max(raw * (1 - share(armour, toughness) * (1 - WARPED * warped)) * others * ench, raw * LEAST);
    }

    /** The game takes its own armour off afterwards: the blow that becomes the wanted one then. */
    private static float before(float wanted, float armour, float toughness) {
        float low = wanted, high = wanted * 5 + 1;
        for (int i = 0; i < 24; i++) {
            float mid = (low + high) / 2;
            if (CombatRules.getDamageAfterAbsorb(mid, armour, toughness) < wanted) low = mid;
            else high = mid;
        }
        return high;
    }

    /** The damage of a blow a Keeper takes, before the game's own armour. */
    static float suffer(ServerPlayer p, DamageSource source, float raw, float others) {
        if (raw <= 0 || others <= 0) return 0;
        if (!(source.getEntity() instanceof Enemy) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.BYPASSES_ARMOR)) return raw * others * Distortion.armorFactor(p);
        if (source.getEntity() instanceof GluttonEntity) raw *= (1 + foes(Crowd.age(WorldState.get(p.server)), true)) / 2;       // slow and thick, not deadly
        else if (!(source.getEntity() instanceof BeastEntity)) raw *= foes(Crowd.age(WorldState.get(p.server)), source.getEntity() instanceof DarkMonster);
        raw *= Config.FOE_DAMAGE.get().floatValue();
        float armour = p.getArmorValue(), tough = (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS), warped = (Distortion.armorFactor(p) - 1) / 0.4F;
        int enchanted = EnchantmentHelper.getDamageProtection(p.getArmorSlots(), source);
        float ench = 1 - Math.max(0, Math.min(20, enchanted)) / 25F;
        return before(left(raw, others, armour, tough, warped, enchanted) / ench, armour, tough);
    }

    /** A very strong blow is worth less against a great one: nobody falls in three strokes. */
    public static float tame(float blow) {
        return blow <= 12 ? blow : blow <= 24 ? 12 + (blow - 12) * 0.5F : 18 + (blow - 24) * 0.25F;
    }

    /** The last word on a wound, after everything that made the blow stronger. */
    static float wound(LivingEntity who, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        if (who instanceof BeastEntity b) return b.limit(amount);
        return who instanceof WeeperEntity w && w.isGuardian() ? tame(amount) : amount;
    }

    // ------------------------------------------------------------------ admin and tests

    /** One line: what a Weeper's blow leaves of itself in every armour at the three times of the Epoch; what a beam does to each foe; the relic; a great one. */
    public static String selfTest(MinecraftServer server) {
        StringBuilder out = new StringBuilder("Might:");
        String[] names = {"bare", "leather", "iron", "diamond", "warped", "best"};
        float[][] worn = {{0, 0, 0, 0}, {7, 0, 0, 0}, {15, 0, 0, 0}, {20, 8, 0, 0}, {20, 8, 1, 0}, {20, 12, 0, 20}};
        for (int i = 0; i < names.length; i++) {
            float[] w = worn[i];
            out.append(' ').append(names[i]);
            for (int age = 1; age <= 3; age++) {
                float raw = 5 * foes(age, true), ench = 1 - w[3] / 25;
                float through = CombatRules.getDamageAfterAbsorb(before(left(raw, 1, w[0], w[1], w[2], (int) w[3]) / ench, w[0], w[1]), w[0], w[1]) * ench;
                out.append(String.format(Locale.ROOT, age == 1 ? " %.1f" : "/%.1f", through));
            }
        }
        ServerLevel level = server.overworld();
        ServerPlayer p = FakePlayerFactory.getMinecraft(level);
        BlockPos core = WorldState.get(server).corePos, g = (core != null ? core : level.getSharedSpawnPos()).atY(210);
        ItemStack kept = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIGHT_LANTERN.get()));
        p.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 0, 0);
        out.append("; beam");
        for (EntityType<? extends Mob> type : java.util.List.<EntityType<? extends Mob>>of(EntityType.HUSK, ModEntities.WEEPER.get(), ModEntities.DUSTLING.get(), ModEntities.SKULKER.get(), ModEntities.SOOTER.get(), ModEntities.GLUTTON.get())) {
            Mob m = type.create(level);
            if (m == null) continue;
            m.setNoAi(true);
            m.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 9.5, 180, 0);
            level.addFreshEntity(m);
            float before = m.getHealth();
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, m.position().add(0, m.getBbHeight() * 0.6, 0));
            LightLanternItem.beam(level, p, 2);
            out.append(String.format(Locale.ROOT, " %s %.1f", EntityType.getKey(type).getPath(), before - m.getHealth()));
            m.discard();
        }
        // the relic: a better one takes the place of the worn one, and the blow grows with it
        int was = Relics.level(p, Relics.Kind.DAWN_SHARD);
        ItemStack relic = new ItemStack(ModItems.RELIC_DAWN_SHARD.get());
        if (was == 0) Relics.attach(p, relic, Relics.Kind.DAWN_SHARD);
        relic = new ItemStack(ModItems.RELIC_DAWN_SHARD.get());
        Relics.setLevel(relic, 3);
        Relics.attach(p, relic, Relics.Kind.DAWN_SHARD);
        out.append(String.format(Locale.ROOT, "; relic %d %.2f", Relics.level(p, Relics.Kind.DAWN_SHARD), Relics.damageBonus(p)));
        for (int i = Relics.SLOTS - 1; i >= 0; i--) Relics.take(p, i, false);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, kept);
        out.append(String.format(Locale.ROOT, "; blow 10 %.0f, 24 %.0f, 60 %.0f", tame(10), tame(24), tame(60)));
        return out.toString();
    }

    private Might() {}
}
