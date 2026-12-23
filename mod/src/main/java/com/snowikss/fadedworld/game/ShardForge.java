package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Reforging in the Ember Forge: a diamond thing in the hand, shards of one side in the other. Enchantments and the name stay.
 * A part of a rare beast turns a finished weapon into the special one.
 */
public final class ShardForge {
    private static final int EMBERS = 2, WEAPON_SHARDS = 6, WEAPON_EMBERS = 4;
    /** Shards for boots, leggings, chestplate, helmet. */
    private static final int[] SHARDS = {3, 4, 5, 3};

    /** True when the thing in the hand is something the Forge works on. */
    public static boolean use(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack in) {
        if (in.is(ModItems.DAWN_GLAIVE.get())) return special(p, level, pos, in, "moth_wing", ModItems.MOTH_GLAIVE.get());
        if (in.is(ModItems.DARK_BLADE.get())) return special(p, level, pos, in, "bell_tongue", ModItems.BELL_BLADE.get());
        boolean sword = in.is(Items.DIAMOND_SWORD);
        ArmorItem armor = in.getItem() instanceof ArmorItem a && a.getMaterial() == ArmorMaterials.DIAMOND ? a : null;
        if (!sword && armor == null) return false;
        ItemStack off = p.getOffhandItem();
        boolean light = off.is(ModItems.LIGHT_SHARD.get()), dark = off.is(ModItems.DARK_SHARD.get());
        if (!light && !dark || sword && dark) {
            say(p, sword ? "Возьми во вторую руку осколки Света: меч станет глефой." : "Возьми во вторую руку осколки Света или Тьмы: Кузня перекуёт броню.", ChatFormatting.GRAY);
            return true;
        }
        int shards = sword ? WEAPON_SHARDS : SHARDS[armor.getEquipmentSlot().getIndex()], embers = sword ? WEAPON_EMBERS : EMBERS;
        Item shard = off.getItem(), ember = ModItems.SMOLDERING_EMBER.get();
        if (EmberForgeBlock.count(p, shard) + off.getCount() < shards || EmberForgeBlock.count(p, ember) < embers) {
            say(p, "Нужно: осколки " + (light ? "Света" : "Тьмы") + " ×" + shards + ", тлеющие угольки ×" + embers + ".", ChatFormatting.GRAY);
            return true;
        }
        int fromHand = Math.min(shards, off.getCount());
        off.shrink(fromHand);
        EmberForgeBlock.take(p, shard, shards - fromHand);
        EmberForgeBlock.take(p, ember, embers);
        Item to = sword ? ModItems.DAWN_GLAIVE.get() : ModItems.armor(light ? ShardArmorItem.Side.DAWN : ShardArmorItem.Side.DUSK, armor.getType());
        finish(p, level, pos, in, to, light);
        return true;
    }

    /** The part comes from another corner of the mod, so it is looked up by its name. */
    private static boolean special(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack in, String part, Item to) {
        Item need = ForgeRegistries.ITEMS.getValue(new ResourceLocation("fadedworld", part));
        if (need == null || need == Items.AIR) return false;
        boolean inOff = p.getOffhandItem().is(need);
        if (!inOff && EmberForgeBlock.count(p, need) < 1) {
            say(p, "Кузня молчит. Этому оружию нужно что-то особенное, чего не выкопать.", ChatFormatting.GRAY);
            return true;
        }
        if (inOff) p.getOffhandItem().shrink(1);
        else EmberForgeBlock.take(p, need, 1);
        finish(p, level, pos, in, to, to == ModItems.MOTH_GLAIVE.get());
        return true;
    }

    private static void finish(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack in, Item to, boolean light) {
        ItemStack out = new ItemStack(to);
        if (in.hasTag()) {
            var tag = in.getTag().copy();
            for (String k : new String[]{"Damage", "Trim", "Heat", "HeatAt", Distortion.TAG}) tag.remove(k);
            if (!tag.isEmpty()) out.setTag(tag);
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, out);
        level.playSound(null, pos, ModSounds.BUILD_FORGE_STRIKE.get(), SoundSource.BLOCKS, 1.0F, light ? 1.1F : 0.7F);
        level.playSound(null, pos, ModSounds.BUILD_FORGE_DONE.get(), SoundSource.BLOCKS, 1.1F, light ? 1.1F : 0.7F);
        level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 10, 0.2, 0.1, 0.2, 0);
        level.sendParticles(light ? ModParticles.LIGHT_MOTE.get() : ModParticles.DARK_WISP.get(), pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 30, 0.3, 0.4, 0.3, 0.04);
        Ambience.fx(level, light ? FxPacket.Kind.LIGHT_RING : FxPacket.Kind.RUMBLE, pos, light ? 4 : 0.4F, 24);
        say(p, "Готово: " + out.getHoverName().getString() + ".", light ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE);
    }

    private static void say(ServerPlayer p, String text, ChatFormatting colour) {
        p.displayClientMessage(Component.literal(text).withStyle(colour), true);
    }

    private ShardForge() {}
}
