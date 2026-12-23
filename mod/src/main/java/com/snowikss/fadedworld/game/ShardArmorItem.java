package com.snowikss.fadedworld.game;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Armour of Light (heavy, for those who stand) and of Darkness (thin and quick). What a set does: {@link ShardArts}. */
public class ShardArmorItem extends ArmorItem {
    public enum Side implements ArmorMaterial {
        DAWN("dawn", new int[]{3, 6, 8, 3}, 35, 2.5F, 0.05F, 0),
        DUSK("dusk", new int[]{2, 5, 6, 2}, 30, 1.0F, 0, 0.025);

        private static final int[] BASE = {13, 15, 16, 11};
        public final String id;
        private final int[] defense;
        private final int uses;
        private final float toughness, steady;
        private final double speed;

        /** defense: boots, leggings, chestplate, helmet. */
        Side(String id, int[] defense, int uses, float toughness, float steady, double speed) {
            this.id = id;
            this.defense = defense;
            this.uses = uses;
            this.toughness = toughness;
            this.steady = steady;
            this.speed = speed;
        }

        @Override
        public int getDurabilityForType(Type t) {
            return BASE[t.getSlot().getIndex()] * uses;
        }

        @Override
        public int getDefenseForType(Type t) {
            return defense[t.getSlot().getIndex()];
        }

        @Override
        public int getEnchantmentValue() {
            return 14;
        }

        @Override
        public SoundEvent getEquipSound() {
            return this == DAWN ? SoundEvents.ARMOR_EQUIP_GOLD : SoundEvents.ARMOR_EQUIP_LEATHER;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(this == DAWN ? ModItems.LIGHT_SHARD.get() : ModItems.DARK_SHARD.get());
        }

        @Override
        public String getName() {
            return "fadedworld:" + id;
        }

        @Override
        public float getToughness() {
            return toughness;
        }

        @Override
        public float getKnockbackResistance() {
            return steady;
        }
    }

    private static final UUID[] SPEED = {UUID.fromString("3f1d7a10-52c4-4e0b-9d5e-1a7c3b90e101"), UUID.fromString("3f1d7a10-52c4-4e0b-9d5e-1a7c3b90e102"),
            UUID.fromString("3f1d7a10-52c4-4e0b-9d5e-1a7c3b90e103"), UUID.fromString("3f1d7a10-52c4-4e0b-9d5e-1a7c3b90e104")};

    public final Side side;
    private Multimap<Attribute, AttributeModifier> withSpeed;

    public ShardArmorItem(Side side, Type type, Properties p) {
        super(side, type, p);
        this.side = side;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        var base = super.getDefaultAttributeModifiers(slot);
        if (side.speed == 0 || slot != getEquipmentSlot()) return base;
        if (withSpeed == null) {
            withSpeed = ImmutableMultimap.<Attribute, AttributeModifier>builder().putAll(base)
                    .put(Attributes.MOVEMENT_SPEED, new AttributeModifier(SPEED[slot.getIndex()], "Dusk armour", side.speed, AttributeModifier.Operation.MULTIPLY_BASE)).build();
        }
        return withSpeed;
    }

    /** How many pieces of this side are worn. */
    public static int worn(LivingEntity who, Side side) {
        int n = 0;
        for (ItemStack s : who.getArmorSlots()) if (s.getItem() instanceof ShardArmorItem a && a.side == side) n++;
        return n;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "fadedworld:textures/entity/" + side.id + "_armor.png";
    }

    @Override
    public void initializeClient(Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(com.snowikss.fadedworld.client.model.ShardArmorRenderer.extension(side));
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (side == Side.DAWN) {
            tip.add(Component.literal("2 части: удары по тебе копят свет в лампе.").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("  Полная лампа отвечает вспышкой").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("4 части: вспышка прикрывает и тех, кто рядом,").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("  а присев, ты держишь удар крепче").withStyle(ChatFormatting.GRAY));
        } else {
            tip.add(Component.literal("2 части: удар в спину сильнее").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("4 части: убив врага, ненадолго исчезаешь").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("  для теней и бежишь быстрее").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("За Стеной не искажается").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
