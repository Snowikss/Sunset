package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import com.snowikss.fadedworld.game.WispWearItem;
import com.snowikss.fadedworld.game.DarkLanternItem;
import com.snowikss.fadedworld.game.LightLanternItem;
import com.snowikss.fadedworld.game.BuildingItem;
import com.snowikss.fadedworld.game.RelicItem;
import com.snowikss.fadedworld.game.Relics;
import com.snowikss.fadedworld.game.ShardArmorItem;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FadedWorld.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FadedWorld.MODID);

    public static final RegistryObject<Item> CORE = ITEMS.register("core",
            () -> new BlockItem(ModBlocks.CORE.get(), new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
    public static final RegistryObject<Item> SHADED_STONE = ITEMS.register("shaded_stone",
            () -> new BlockItem(ModBlocks.SHADED_STONE.get(), new Item.Properties()));
    public static final RegistryObject<Item> ASH_SOIL = ITEMS.register("ash_soil",
            () -> new BlockItem(ModBlocks.ASH_SOIL.get(), new Item.Properties()));
    public static final RegistryObject<Item> GLOOM_GRASS = ITEMS.register("gloom_grass",
            () -> new BlockItem(ModBlocks.GLOOM_GRASS.get(), new Item.Properties()));

    public static final RegistryObject<Item> SMOLDERING_EMBER = ITEMS.register("smoldering_ember",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.EMBER, new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> DARK_ORE = ITEMS.register("dark_ore",
            () -> new BlockItem(ModBlocks.DARK_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Item> LIGHT_ORE = ITEMS.register("light_ore",
            () -> new BlockItem(ModBlocks.LIGHT_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Item> LIGHT_BLOCK = ITEMS.register("light_block",
            () -> new BlockItem(ModBlocks.LIGHT_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> LIGHT_BEACON = ITEMS.register("light_beacon",
            () -> new BlockItem(ModBlocks.LIGHT_BEACON.get(), new Item.Properties()));
    public static final RegistryObject<Item> SHADOW_TRAP = ITEMS.register("shadow_trap",
            () -> new BlockItem(ModBlocks.SHADOW_TRAP.get(), new Item.Properties()));
    public static final RegistryObject<Item> DISTILLER = ITEMS.register("distiller",
            () -> new BlockItem(ModBlocks.DISTILLER.get(), new Item.Properties()));
    public static final RegistryObject<Item> HEARTH = ITEMS.register("hearth",
            () -> new BlockItem(ModBlocks.HEARTH.get(), new Item.Properties()));
    public static final RegistryObject<Item> EMBER_FORGE = ITEMS.register("ember_forge",
            () -> new BuildingItem(ModBlocks.EMBER_FORGE.get(), 1, 0, new Item.Properties()));
    public static final RegistryObject<Item> WATCHTOWER = ITEMS.register("watchtower",
            () -> new BuildingItem(ModBlocks.WATCHTOWER.get(), 0, 1, new Item.Properties()));
    public static final RegistryObject<Item> CLEANSING_WORKSHOP = ITEMS.register("cleansing_workshop",
            () -> new BuildingItem(ModBlocks.CLEANSING_WORKSHOP.get(), 2, 0, new Item.Properties()));
    public static final RegistryObject<Item> GREENHOUSE = ITEMS.register("greenhouse",
            () -> new BuildingItem(ModBlocks.GREENHOUSE.get(), 2, 0, new Item.Properties()));
    public static final RegistryObject<Item> OBSERVATORY = ITEMS.register("observatory",
            () -> new BuildingItem(ModBlocks.OBSERVATORY.get(), 3, 0, new Item.Properties()));
    public static final RegistryObject<Item> WARM_NEST = ITEMS.register("warm_nest",
            () -> new BlockItem(ModBlocks.WARM_NEST.get(), new Item.Properties()));
    public static final RegistryObject<Item> VILLAGE_STAKE = ITEMS.register("village_stake",
            () -> new BlockItem(ModBlocks.VILLAGE_STAKE.get(), new Item.Properties()));
    static {
        ModBlocks.VILLAGE.forEach((name, block) -> ITEMS.register("village_" + name, () -> new BlockItem(block.get(), new Item.Properties())));
        ModBlocks.GUEST.forEach((name, block) -> ITEMS.register("guest_" + name, () -> new BlockItem(block.get(), new Item.Properties())));
    }

    public static final RegistryObject<Item> SILENT_WOOD = ITEMS.register("silent_wood",
            () -> new BlockItem(ModBlocks.SILENT_WOOD.get(), new Item.Properties()));
    public static final RegistryObject<Item> SILENT_CROWN = ITEMS.register("silent_crown",
            () -> new BlockItem(ModBlocks.SILENT_CROWN.get(), new Item.Properties()));
    public static final RegistryObject<Item> SILENT_VEIL = ITEMS.register("silent_veil",
            () -> new BlockItem(ModBlocks.SILENT_VEIL.get(), new Item.Properties()));
    public static final RegistryObject<Item> QUIET_SPROUT = ITEMS.register("quiet_sprout",
            () -> new BlockItem(ModBlocks.QUIET_SPROUT.get(), new Item.Properties()));
    public static final RegistryObject<Item> HUSH_PETAL = ITEMS.register("hush_petal",
            () -> new com.snowikss.fadedworld.game.QuietBlocks.Petal(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> LIGHT_WARDEN = ITEMS.register("light_warden",
            () -> new BlockItem(ModBlocks.LIGHT_WARDEN.get(), new Item.Properties()));
    public static final RegistryObject<Item> SIEGE_BEACON = ITEMS.register("siege_beacon",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).stacksTo(4)));
    public static final RegistryObject<Item> SPHERE = ITEMS.register("sphere",
            () -> new com.snowikss.fadedworld.game.EventBlocks.Sphere(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> CROSSROADS_STAR = ITEMS.register("crossroads_star",
            () -> new com.snowikss.fadedworld.game.CrossroadsStarItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(4).fireResistant()));
    public static final RegistryObject<Item> CORE_EMBER = ITEMS.register("core_ember",
            () -> new com.snowikss.fadedworld.game.CoreEmbers.EmberItem(ModBlocks.CORE_EMBER.get(), new Item.Properties().rarity(Rarity.RARE).stacksTo(4).fireResistant()));
    /** Act 1: what the house gives to whoever steals for it. They do not leave that world. */
    public static final RegistryObject<Item> DUSK_BLADE = ITEMS.register("dusk_blade", () -> new Item(new Item.Properties().stacksTo(1))),
            DUSK_BOW = ITEMS.register("dusk_bow", () -> new com.snowikss.fadedworld.act1.DuskBow(new Item.Properties().stacksTo(1)));

    /** Only a look: the bow in the hands of the Keeper who hangs over the ground by the Core. Nobody ever has it in a bag. */
    public static final RegistryObject<Item> CORE_BOW = ITEMS.register("core_bow",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
    public static final RegistryObject<Item> DUSK_DUST = ITEMS.register("dusk_dust",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.DUST, new Item.Properties()));
    public static final RegistryObject<Item> LUMEN_RESIN = ITEMS.register("lumen_resin",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.RESIN, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ASH_THREAD = ITEMS.register("ash_thread",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.THREAD, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> STAR_GLASS = ITEMS.register("star_glass",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.GLASS, new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> ECHO_CRYSTAL = ITEMS.register("echo_crystal",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.ECHO, new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> CORE_LENS = ITEMS.register("core_lens",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.LENS, new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(16)));
    public static final RegistryObject<Item> DAWN_PRISM = ITEMS.register("dawn_prism",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.PRISM, new Item.Properties().rarity(Rarity.EPIC).stacksTo(4)));
    public static final RegistryObject<Item> PACK = ITEMS.register("pack",
            () -> new com.snowikss.fadedworld.game.PackItem(new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(1)));
    public static final RegistryObject<Item> LIGHT_DRILL = ITEMS.register("light_drill",
            () -> new com.snowikss.fadedworld.game.MachineBlock.MachineItem(ModBlocks.LIGHT_DRILL.get(), 2, new Item.Properties()));
    public static final RegistryObject<Item> SHADOW_MILL = ITEMS.register("shadow_mill",
            () -> new com.snowikss.fadedworld.game.MachineBlock.MachineItem(ModBlocks.SHADOW_MILL.get(), 3, new Item.Properties()));
    public static final RegistryObject<Item> DUSK_CRUCIBLE = ITEMS.register("dusk_crucible",
            () -> new com.snowikss.fadedworld.game.MachineBlock.MachineItem(ModBlocks.DUSK_CRUCIBLE.get(), 3, new Item.Properties()));
    public static final RegistryObject<Item> STAR_COLLECTOR = ITEMS.register("star_collector",
            () -> new com.snowikss.fadedworld.game.MachineBlock.MachineItem(ModBlocks.STAR_COLLECTOR.get(), 5, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ECHO_RESONATOR = ITEMS.register("echo_resonator",
            () -> new com.snowikss.fadedworld.game.MachineBlock.MachineItem(ModBlocks.ECHO_RESONATOR.get(), 6, new Item.Properties().rarity(Rarity.RARE)));
    /** Food of this world, bartered at the Core: as filling as ordinary food, no effects. */
    public static final RegistryObject<Item> ASH_LOAF = food("ash_loaf", 5, 0.6F, false);
    public static final RegistryObject<Item> EMBER_FRUIT = food("ember_fruit", 4, 0.3F, false);
    public static final RegistryObject<Item> BAKED_ROOTS = food("baked_roots", 5, 0.6F, false);
    public static final RegistryObject<Item> HEARTH_STEW = food("hearth_stew", 8, 0.6F, false);
    public static final RegistryObject<Item> SMOKED_MEAT = food("smoked_meat", 8, 0.8F, true);
    public static final RegistryObject<Item> WILD_MEAT = food("wild_meat", 3, 0.3F, true);
    public static final RegistryObject<Item> ROAST_WILD_MEAT = food("roast_wild_meat", 7, 0.8F, true);
    public static final RegistryObject<Item> GLOOM_MEAT = food("gloom_meat", 2, 0.2F, true);
    public static final RegistryObject<Item> ROAST_GLOOM_MEAT = food("roast_gloom_meat", 8, 0.7F, true);
    public static final RegistryObject<Item> SUN_COMB = food("sun_comb", 6, 1.2F, false);

    public static final RegistryObject<Item> CORE_KEY = ITEMS.register("core_key",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> RELIC_WARM_HEART = ITEMS.register("relic_warm_heart",
            () -> new RelicItem(Relics.Kind.WARM_HEART, new Item.Properties().rarity(Rarity.RARE).stacksTo(1)));
    public static final RegistryObject<Item> RELIC_DUSK_EYE = ITEMS.register("relic_dusk_eye",
            () -> new RelicItem(Relics.Kind.DUSK_EYE, new Item.Properties().rarity(Rarity.RARE).stacksTo(1)));
    public static final RegistryObject<Item> RELIC_DAWN_SHARD = ITEMS.register("relic_dawn_shard",
            () -> new RelicItem(Relics.Kind.DAWN_SHARD, new Item.Properties().rarity(Rarity.RARE).stacksTo(1)));
    public static final RegistryObject<Item> WISP_SCARF = ITEMS.register("wisp_scarf",
            () -> new WispWearItem(WispWearItem.SCARF, "Связан из пепельной нити. Концы ещё тлеют.", new Item.Properties()));
    public static final RegistryObject<Item> WISP_GOGGLES = ITEMS.register("wisp_goggles",
            () -> new WispWearItem(WispWearItem.GOGGLES, "Сквозь звёздное стекло всё чуть серьёзнее.", new Item.Properties()));
    public static final RegistryObject<Item> WISP_CROWN = ITEMS.register("wisp_crown",
            () -> new WispWearItem(WispWearItem.CROWN, "Кому-то он был мал. А тут в самый раз.", new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> WISP_SNUFFER = ITEMS.register("wisp_snuffer",
            () -> new WispWearItem(WispWearItem.SNUFFER, "Им гасили свечи. Этого не погасишь.", new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> EMBER_MITT = ITEMS.register("ember_mitt", () -> new Item(new Item.Properties().stacksTo(1).fireResistant()) {
        @Override
        public void appendHoverText(net.minecraft.world.item.ItemStack s, @javax.annotation.Nullable net.minecraft.world.level.Level l, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag f) {
            tip.add(net.minecraft.network.chat.Component.literal("Толстая, прокопчённая. Огонь через неё только греет.").withStyle(net.minecraft.ChatFormatting.GRAY));
            tip.add(net.minecraft.network.chat.Component.literal("Возьми в руку и погладь Огонька").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
    });
    public static final RegistryObject<Item> RELIC_ASH_FEATHER = ITEMS.register("relic_ash_feather",
            () -> new RelicItem(Relics.Kind.ASH_FEATHER, new Item.Properties().rarity(Rarity.RARE).stacksTo(1)));
    public static final RegistryObject<Item> DARK_SHARD = ITEMS.register("dark_shard",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.DARK, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> LIGHT_SHARD = ITEMS.register("light_shard",
            () -> new com.snowikss.fadedworld.game.MaterialItem(com.snowikss.fadedworld.game.MaterialItem.Kind.LIGHT, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> LIGHT_LANTERN = ITEMS.register("light_lantern",
            () -> new LightLanternItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> DARK_LANTERN = ITEMS.register("dark_lantern",
            () -> new DarkLanternItem(new Item.Properties().rarity(Rarity.RARE)));

    public static final Tier DARK_TIER = new Tier() {
        public int getUses() { return 420; }
        public float getSpeed() { return 7.0F; }
        public float getAttackDamageBonus() { return 3.0F; }
        public int getLevel() { return 2; }
        public int getEnchantmentValue() { return 12; }
        public Ingredient getRepairIngredient() { return Ingredient.of(DARK_SHARD.get()); }
    };
    public static final RegistryObject<Item> DARK_BLADE = ITEMS.register("dark_blade",
            () -> new com.snowikss.fadedworld.game.DarkBladeItem(DARK_TIER, false, new Item.Properties().rarity(Rarity.RARE)));
    /** As good as diamond and a little more: what matters is how these weapons are used. */
    private static Tier shardTier(int uses, java.util.function.Supplier<Item> repair) {
        return new net.minecraftforge.common.ForgeTier(3, uses, 8.0F, 3.0F, 14, net.minecraft.tags.BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(repair.get()));
    }
    public static final RegistryObject<Item> BELL_BLADE = ITEMS.register("bell_blade",
            () -> new com.snowikss.fadedworld.game.DarkBladeItem(shardTier(1100, () -> DARK_SHARD.get()), true, new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> DAWN_GLAIVE = ITEMS.register("dawn_glaive",
            () -> new com.snowikss.fadedworld.game.DawnGlaiveItem(shardTier(1400, () -> LIGHT_SHARD.get()), false, new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> MOTH_GLAIVE = ITEMS.register("moth_glaive",
            () -> new com.snowikss.fadedworld.game.DawnGlaiveItem(shardTier(1800, () -> LIGHT_SHARD.get()), true, new Item.Properties().rarity(Rarity.EPIC)));
    /** Helmet, chestplate, leggings, boots of each side. */
    public static final java.util.Map<ShardArmorItem.Side, java.util.List<RegistryObject<Item>>> ARMOR = new java.util.EnumMap<>(ShardArmorItem.Side.class);
    static {
        for (var side : ShardArmorItem.Side.values()) {
            java.util.List<RegistryObject<Item>> set = new java.util.ArrayList<>();
            for (var type : net.minecraft.world.item.ArmorItem.Type.values()) {
                set.add(ITEMS.register(side.id + "_" + type.getName(), () -> new ShardArmorItem(side, type, new Item.Properties().rarity(Rarity.RARE))));
            }
            ARMOR.put(side, set);
        }
    }

    public static Item armor(ShardArmorItem.Side side, net.minecraft.world.item.ArmorItem.Type type) {
        return ARMOR.get(side).get(type.ordinal()).get();
    }

    public static final RegistryObject<Item> WHISPERER_SPAWN_EGG = ITEMS.register("whisperer_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.WHISPERER, 0x0b0b10, 0x4a3f63, new Item.Properties()));
    public static final RegistryObject<Item> WEEPER_SPAWN_EGG = ITEMS.register("weeper_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.WEEPER, 0x2a2622, 0xb9b2a4, new Item.Properties()));

    public static final RegistryObject<Item> GLUTTON_SPAWN_EGG = ITEMS.register("glutton_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GLUTTON, 0x5a4e5c, 0x9c1c28, new Item.Properties()));
    public static final RegistryObject<Item> FOLDED_SPAWN_EGG = ITEMS.register("folded_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.FOLDED, 0x16131a, 0xc6beb2, new Item.Properties()));

    public static final RegistryObject<Item> DUSTLING_SPAWN_EGG = ITEMS.register("dustling_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.DUSTLING, 0x8c8078, 0xc88a3c, new Item.Properties()));
    public static final RegistryObject<Item> SKULKER_SPAWN_EGG = ITEMS.register("skulker_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SKULKER, 0x1c161a, 0x8a1f22, new Item.Properties()));
    public static final RegistryObject<Item> SOOTER_SPAWN_EGG = ITEMS.register("sooter_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SOOTER, 0x5a3c2e, 0xff8a30, new Item.Properties()));
    public static final RegistryObject<Item> KNOCKER_SPAWN_EGG = ITEMS.register("knocker_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.KNOCKER, 0x5c5b5e, 0xffe0a0, new Item.Properties()));

    public static final RegistryObject<Item> GUIDE_SPAWN_EGG = ITEMS.register("guide_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GUIDE, 0xb6a992, 0x70241c, new Item.Properties()));
    public static final RegistryObject<Item> CANDLER_SPAWN_EGG = ITEMS.register("candler_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CANDLER, 0xd4c29c, 0xffb45c, new Item.Properties()));
    public static final RegistryObject<Item> MENDER_SPAWN_EGG = ITEMS.register("mender_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.MENDER, 0x34406a, 0xf0c070, new Item.Properties()));
    public static final RegistryObject<Item> HILLOCK_SPAWN_EGG = ITEMS.register("hillock_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.HILLOCK, 0x5a7a38, 0x6a5040, new Item.Properties()));
    public static final RegistryObject<Item> SKY_RAY_SPAWN_EGG = ITEMS.register("sky_ray_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SKY_RAY, 0x1c2850, 0xd8e4ff, new Item.Properties()));
    /** By FaunaEntity kind. */
    public static final java.util.List<RegistryObject<Item>> FAUNA_EGGS = java.util.List.of(faunaEgg(0, 0xa8a8a8, 0x2c282c), faunaEgg(1, 0x6a3f24, 0xb08078),
            faunaEgg(2, 0x4a5268, 0xd09a3c), faunaEgg(3, 0x3c4450, 0x7ce8ff), faunaEgg(4, 0x241e28, 0xd08890));

    private static RegistryObject<Item> faunaEgg(int kind, int back, int spots) {
        return ITEMS.register(com.snowikss.fadedworld.entity.FaunaEntity.NAME[kind] + "_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.FAUNA.get(kind), back, spots, new Item.Properties()));
    }

    public static final RegistryObject<Item> MOTHER_MOTH_SPAWN_EGG = ITEMS.register("mother_moth_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.MOTHER_MOTH, 0xd4cbbc, 0x7a3422, new Item.Properties()));
    public static final RegistryObject<Item> DEAF_RINGER_SPAWN_EGG = ITEMS.register("deaf_ringer_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.DEAF_RINGER, 0x2c2028, 0x7a6432, new Item.Properties()));
    /** Unique parts of the rare beasts: the Forge makes special gear of them. */
    public static final RegistryObject<Item> MOTH_WING = ITEMS.register("moth_wing",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).stacksTo(16).fireResistant()));
    public static final RegistryObject<Item> BELL_TONGUE = ITEMS.register("bell_tongue",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).stacksTo(16).fireResistant()));
    public static final RegistryObject<Item> LURE_BOWL = ITEMS.register("lure_bowl",
            () -> new BlockItem(ModBlocks.LURE_BOWL.get(), new Item.Properties()));
    public static final RegistryObject<Item> TROPHY_MOTH = ITEMS.register("trophy_moth",
            () -> new BlockItem(ModBlocks.TROPHY_MOTH.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> TROPHY_BELL = ITEMS.register("trophy_bell",
            () -> new BlockItem(ModBlocks.TROPHY_BELL.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> TROPHY_SUN = ITEMS.register("trophy_sun",
            () -> new BlockItem(ModBlocks.TROPHY_SUN.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> STRANGE_CANDLE = ITEMS.register("strange_candle",
            () -> new com.snowikss.fadedworld.game.StrangeCandleItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** The Surveyor's plumb and what is found with it beyond the Wall. */
    public static final RegistryObject<Item> PLUMB = ITEMS.register("plumb",
            () -> new com.snowikss.fadedworld.game.PlumbItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final java.util.Map<com.snowikss.fadedworld.game.FindItem.Kind, RegistryObject<Item>> FINDS = new java.util.EnumMap<>(com.snowikss.fadedworld.game.FindItem.Kind.class);
    static {
        for (var k : com.snowikss.fadedworld.game.FindItem.Kind.values()) FINDS.put(k, ITEMS.register(k.id, () -> new com.snowikss.fadedworld.game.FindItem(k)));
    }
    public static final RegistryObject<Item> SURVEYOR_SPAWN_EGG = ITEMS.register("surveyor_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SURVEYOR, 0xb8a888, 0x2c2a34, new Item.Properties()));

    /** What the Darkness pays with; it exists only beyond the Wall. */
    public static final RegistryObject<Item> MIDNIGHT = ITEMS.register("midnight",
            () -> new com.snowikss.fadedworld.game.NightBoundItem(new Item.Properties().rarity(Rarity.UNCOMMON), "Кусочек самого тёмного часа."));
    public static final RegistryObject<Item> HUSH_SILK = ITEMS.register("hush_silk",
            () -> new com.snowikss.fadedworld.game.NightBoundItem(new Item.Properties().rarity(Rarity.UNCOMMON), "Ткань, которая не шуршит."));
    public static final RegistryObject<Item> NIGHT_NOOK = ITEMS.register("night_nook",
            () -> new com.snowikss.fadedworld.game.NightBlocks.Placed(ModBlocks.NIGHT_NOOK.get(), new Item.Properties().rarity(Rarity.UNCOMMON), "Хранит твои вещи: каждый видит только свои.", "Shift+ПКМ пустой рукой: позвать ту, что её дала."));
    public static final RegistryObject<Item> NIGHT_POOL = ITEMS.register("night_pool",
            () -> new com.snowikss.fadedworld.game.NightBlocks.Placed(ModBlocks.NIGHT_POOL.get(), new Item.Properties().rarity(Rarity.UNCOMMON), "Опусти простой материал и осколок полночи.", "Через несколько минут загляни снова."));
    public static final RegistryObject<Item> NIGHT_CURTAIN = ITEMS.register("night_curtain",
            () -> new com.snowikss.fadedworld.game.NightBlocks.Placed(ModBlocks.NIGHT_CURTAIN.get(), new Item.Properties(), "Для игроков ткань. Для остальных стена."));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.fadedworld"))
            .icon(() -> new ItemStack(SMOLDERING_EMBER.get()))
            .displayItems((params, out) -> {
                out.accept(CORE.get());
                out.accept(SHADED_STONE.get());
                out.accept(ASH_SOIL.get());
                out.accept(GLOOM_GRASS.get());
                out.accept(SMOLDERING_EMBER.get());
                out.accept(DARK_ORE.get());
                out.accept(DARK_SHARD.get());
                out.accept(DARK_BLADE.get());
                out.accept(BELL_BLADE.get());
                out.accept(DAWN_GLAIVE.get());
                out.accept(MOTH_GLAIVE.get());
                ARMOR.values().forEach(set -> set.forEach(a -> out.accept(a.get())));
                out.accept(DARK_LANTERN.get());
                out.accept(LIGHT_ORE.get());
                out.accept(LIGHT_SHARD.get());
                out.accept(LIGHT_BLOCK.get());
                out.accept(LIGHT_LANTERN.get());
                out.accept(LIGHT_BEACON.get());
                out.accept(SHADOW_TRAP.get());
                out.accept(DISTILLER.get());
                out.accept(HEARTH.get());
                ModBlocks.GUEST.values().forEach(b -> out.accept(b.get()));
                out.accept(EMBER_FORGE.get());
                out.accept(WATCHTOWER.get());
                out.accept(CLEANSING_WORKSHOP.get());
                out.accept(GREENHOUSE.get());
                out.accept(OBSERVATORY.get());
                out.accept(LIGHT_DRILL.get());
                out.accept(DUSK_DUST.get());
                out.accept(LUMEN_RESIN.get());
                out.accept(ASH_THREAD.get());
                out.accept(STAR_GLASS.get());
                out.accept(ECHO_CRYSTAL.get());
                out.accept(CORE_LENS.get());
                out.accept(DAWN_PRISM.get());
                out.accept(SHADOW_MILL.get());
                out.accept(DUSK_CRUCIBLE.get());
                out.accept(STAR_COLLECTOR.get());
                out.accept(ECHO_RESONATOR.get());
                out.accept(ASH_LOAF.get());
                out.accept(EMBER_FRUIT.get());
                out.accept(BAKED_ROOTS.get());
                out.accept(HEARTH_STEW.get());
                for (var i : java.util.List.of(WILD_MEAT, ROAST_WILD_MEAT, GLOOM_MEAT, ROAST_GLOOM_MEAT)) out.accept(i.get());
                out.accept(SMOKED_MEAT.get());
                out.accept(SUN_COMB.get());
                out.accept(LIGHT_WARDEN.get());
                out.accept(SIEGE_BEACON.get());
                out.accept(SPHERE.get());
                out.accept(CROSSROADS_STAR.get());
                out.accept(CORE_EMBER.get());
                out.accept(CORE_KEY.get());
                out.accept(PACK.get());
                out.accept(RELIC_WARM_HEART.get());
                out.accept(RELIC_DUSK_EYE.get());
                out.accept(RELIC_DAWN_SHARD.get());
                out.accept(RELIC_ASH_FEATHER.get());
                out.accept(EMBER_MITT.get());
                out.accept(WISP_SCARF.get());
                out.accept(WISP_GOGGLES.get());
                out.accept(WISP_CROWN.get());
                out.accept(WISP_SNUFFER.get());
                out.accept(WHISPERER_SPAWN_EGG.get());
                out.accept(WEEPER_SPAWN_EGG.get());
                out.accept(GLUTTON_SPAWN_EGG.get());
                out.accept(FOLDED_SPAWN_EGG.get());
                out.accept(DUSTLING_SPAWN_EGG.get());
                out.accept(SKULKER_SPAWN_EGG.get());
                out.accept(SOOTER_SPAWN_EGG.get());
                out.accept(GUIDE_SPAWN_EGG.get());
                out.accept(CANDLER_SPAWN_EGG.get());
                FAUNA_EGGS.forEach(i -> out.accept(i.get()));
                out.accept(MENDER_SPAWN_EGG.get());
                out.accept(HILLOCK_SPAWN_EGG.get());
                out.accept(SKY_RAY_SPAWN_EGG.get());
                out.accept(MOTHER_MOTH_SPAWN_EGG.get());
                out.accept(DEAF_RINGER_SPAWN_EGG.get());
                out.accept(MOTH_WING.get());
                out.accept(BELL_TONGUE.get());
                out.accept(TROPHY_MOTH.get());
                out.accept(TROPHY_BELL.get());
                out.accept(TROPHY_SUN.get());
                out.accept(LURE_BOWL.get());
                out.accept(PLUMB.get());
                FINDS.values().forEach(f -> out.accept(f.get()));
                out.accept(SURVEYOR_SPAWN_EGG.get());
                for (var i : java.util.List.of(MIDNIGHT, HUSH_SILK, NIGHT_NOOK, NIGHT_POOL, NIGHT_CURTAIN)) out.accept(i.get());
            })
            .build());

    private static RegistryObject<Item> food(String name, int nutrition, float saturation, boolean meat) {
        var f = new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition).saturationMod(saturation);
        return ITEMS.register(name, () -> new Item(new Item.Properties().food((meat ? f.meat() : f).build())));
    }

    private ModItems() {}
}
