package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.DarknessBlock;
import com.snowikss.fadedworld.game.LightBeaconBlock;
import com.snowikss.fadedworld.game.ShadowTrapBlock;
import com.snowikss.fadedworld.game.DistillerBlock;
import com.snowikss.fadedworld.game.HearthBlock;
import com.snowikss.fadedworld.game.EmberForgeBlock;
import com.snowikss.fadedworld.game.WatchtowerBlock;
import com.snowikss.fadedworld.game.CleansingWorkshopBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, FadedWorld.MODID);

    /** Act 1: the houses and lamps of the Light's village, drawn whole; the blocks are what one bumps into. */
    public static final RegistryObject<com.snowikss.fadedworld.act1.CandleHouseBlock> CANDLE_HOUSE = BLOCKS.register("candle_house", () -> new com.snowikss.fadedworld.act1.CandleHouseBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.CANDLE).lightLevel(s -> s.getValue(com.snowikss.fadedworld.act1.CandleHouseBlock.LIT) ? 15 : 0)));
    public static final RegistryObject<Block> CANDLE_WALL = BLOCKS.register("candle_wall", () -> new com.snowikss.fadedworld.act1.CandleWallBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.CANDLE), false));
    public static final RegistryObject<Block> CANDLE_POST = BLOCKS.register("candle_post", () -> new com.snowikss.fadedworld.act1.CandleWallBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.WOOD), true));

    public static final RegistryObject<CoreBlock> CORE = BLOCKS.register("core", () -> new CoreBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> CoreBlock.lightFor(state.getValue(CoreBlock.GLOW)))));

    public static final RegistryObject<DarknessBlock> SHADED_STONE = BLOCKS.register("shaded_stone", () -> new DarknessBlock(
            BlockBehaviour.Properties.copy(Blocks.STONE).mapColor(MapColor.COLOR_BLACK), () -> Blocks.STONE));

    /** What grows on the beds of act 1: looks like a crop, but needs no field and no light and never falls out. */
    public static final RegistryObject<Block> BED_WHEAT = BLOCKS.register("bed_wheat", () -> new Block(BlockBehaviour.Properties.copy(Blocks.DANDELION).noCollission().noOcclusion().noLootTable().sound(SoundType.CROP)));
    public static final RegistryObject<Block> BED_CARROTS = BLOCKS.register("bed_carrots", () -> new Block(BlockBehaviour.Properties.copy(Blocks.DANDELION).noCollission().noOcclusion().noLootTable().sound(SoundType.CROP)));
    public static final RegistryObject<Block> BED_BEETS = BLOCKS.register("bed_beets", () -> new Block(BlockBehaviour.Properties.copy(Blocks.DANDELION).noCollission().noOcclusion().noLootTable().sound(SoundType.CROP)));

    public static final RegistryObject<DarknessBlock> ASH_SOIL = BLOCKS.register("ash_soil", () -> new DarknessBlock(
            BlockBehaviour.Properties.copy(Blocks.DIRT).mapColor(MapColor.COLOR_GRAY), () -> Blocks.DIRT));

    public static final RegistryObject<DarknessBlock> GLOOM_GRASS = BLOCKS.register("gloom_grass", () -> new DarknessBlock(
            BlockBehaviour.Properties.copy(Blocks.GRASS_BLOCK).mapColor(MapColor.TERRACOTTA_BLACK), () -> Blocks.GRASS_BLOCK));

    public static final RegistryObject<Block> DARK_ORE = BLOCKS.register("dark_ore", () -> new DropExperienceBlock(
            BlockBehaviour.Properties.copy(Blocks.IRON_ORE).mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops(), UniformInt.of(1, 3)));

    public static final RegistryObject<Block> LIGHT_ORE = BLOCKS.register("light_ore", () -> new DropExperienceBlock(
            BlockBehaviour.Properties.copy(Blocks.IRON_ORE).mapColor(MapColor.GOLD).lightLevel(s -> 5).requiresCorrectToolForDrops(), UniformInt.of(2, 4)));

    public static final RegistryObject<Block> LIGHT_BLOCK = BLOCKS.register("light_block", () -> new Block(
            BlockBehaviour.Properties.copy(Blocks.GLOWSTONE).mapColor(MapColor.GOLD).strength(1.5F).lightLevel(s -> 15)));

    public static final RegistryObject<LightBeaconBlock> LIGHT_BEACON = BLOCKS.register("light_beacon", () -> new LightBeaconBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.0F).noOcclusion().sound(SoundType.LANTERN).lightLevel(s -> 15)));

    /** Not to be taken back: it is either burning or used up. */
    public static final RegistryObject<com.snowikss.fadedworld.game.CoreEmbers.EmberBlock> CORE_EMBER = BLOCKS.register("core_ember", () -> new com.snowikss.fadedworld.game.CoreEmbers.EmberBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5F).noLootTable().noOcclusion().sound(SoundType.LANTERN)
                    .lightLevel(s -> s.getValue(com.snowikss.fadedworld.game.CoreEmbers.EmberBlock.FIRE) > 0 ? 15 : 0)));

    public static final RegistryObject<ShadowTrapBlock> SHADOW_TRAP = BLOCKS.register("shadow_trap", () -> new ShadowTrapBlock(
            BlockBehaviour.Properties.copy(Blocks.IRON_BARS).mapColor(MapColor.COLOR_BLACK).strength(3.0F).noOcclusion()));

    public static final RegistryObject<DistillerBlock> DISTILLER = BLOCKS.register("distiller", () -> new DistillerBlock(
            BlockBehaviour.Properties.copy(Blocks.FURNACE).mapColor(MapColor.COLOR_PURPLE).noOcclusion().lightLevel(s -> 6)));

    public static final RegistryObject<com.snowikss.fadedworld.game.LureBowlBlock> LURE_BOWL = BLOCKS.register("lure_bowl", () -> new com.snowikss.fadedworld.game.LureBowlBlock(
            BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.STONE).strength(-1, 3600000).noLootTable().noOcclusion()
                    .lightLevel(s -> s.getValue(com.snowikss.fadedworld.game.LureBowlBlock.LIT) ? 14 : 0)));
    public static final RegistryObject<com.snowikss.fadedworld.game.TrophyBlock> TROPHY_MOTH = BLOCKS.register("trophy_moth", () -> new com.snowikss.fadedworld.game.TrophyBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion(), () -> ModSounds.MOTH_FLUTTER.get(), () -> net.minecraft.core.particles.ParticleTypes.WHITE_ASH));
    public static final RegistryObject<com.snowikss.fadedworld.game.TrophyBlock> TROPHY_BELL = BLOCKS.register("trophy_bell", () -> new com.snowikss.fadedworld.game.TrophyBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.METAL).noOcclusion(), () -> ModSounds.RINGER_TOLL.get(), () -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK));

    public static final RegistryObject<com.snowikss.fadedworld.game.TrophyBlock> TROPHY_SUN = BLOCKS.register("trophy_sun", () -> new com.snowikss.fadedworld.game.TrophyBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 5), () -> ModSounds.EXTINCT_KNEEL.get(), () -> net.minecraft.core.particles.ParticleTypes.END_ROD));

    public static final RegistryObject<HearthBlock> HEARTH = BLOCKS.register("hearth", () -> new HearthBlock(
            BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_ORANGE).lightLevel(s -> 15).noOcclusion()));

    public static final RegistryObject<EmberForgeBlock> EMBER_FORGE = BLOCKS.register("ember_forge", () -> new EmberForgeBlock(
            BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE).mapColor(MapColor.COLOR_RED).lightLevel(s -> 10).noOcclusion()));

    public static final RegistryObject<WatchtowerBlock> WATCHTOWER = BLOCKS.register("watchtower", () -> new WatchtowerBlock(
            BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.STONE).lightLevel(s -> 12).noOcclusion()));

    public static final RegistryObject<CleansingWorkshopBlock> CLEANSING_WORKSHOP = BLOCKS.register("cleansing_workshop", () -> new CleansingWorkshopBlock(
            BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.QUARTZ).lightLevel(s -> 9).noOcclusion()));

    public static final RegistryObject<com.snowikss.fadedworld.game.GreenhouseBlock> GREENHOUSE = BLOCKS.register("greenhouse", () -> new com.snowikss.fadedworld.game.GreenhouseBlock(
            BlockBehaviour.Properties.copy(Blocks.GLASS).mapColor(MapColor.PLANT).strength(1.0F).lightLevel(s -> 14).noOcclusion()));

    public static final RegistryObject<com.snowikss.fadedworld.game.ObservatoryBlock> OBSERVATORY = BLOCKS.register("observatory", () -> new com.snowikss.fadedworld.game.ObservatoryBlock(
            BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.COLOR_BLUE).lightLevel(s -> 7).noOcclusion()));

    public static final RegistryObject<com.snowikss.fadedworld.game.EventBlocks.Root> DARK_ROOT = BLOCKS.register("dark_root", () -> new com.snowikss.fadedworld.game.EventBlocks.Root(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.8F).noOcclusion().noLootTable().sound(SoundType.ROOTS)));

    public static final RegistryObject<com.snowikss.fadedworld.game.EventBlocks.RootHeart> ROOT_HEART = BLOCKS.register("root_heart", () -> new com.snowikss.fadedworld.game.EventBlocks.RootHeart(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(6.0F).sound(SoundType.SCULK).lightLevel(s -> 3)));

    public static final RegistryObject<com.snowikss.fadedworld.game.EventBlocks.LightWarden> LIGHT_WARDEN = BLOCKS.register("light_warden", () -> new com.snowikss.fadedworld.game.EventBlocks.LightWarden(
            BlockBehaviour.Properties.copy(Blocks.GLOWSTONE).mapColor(MapColor.GOLD).strength(1.5F).lightLevel(s -> 15).noOcclusion()));

    public static final RegistryObject<com.snowikss.fadedworld.game.HoldFireBlock> HOLD_FIRE = BLOCKS.register("hold_fire", () -> new com.snowikss.fadedworld.game.HoldFireBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.LANTERN).lightLevel(s -> s.getValue(com.snowikss.fadedworld.game.HoldFireBlock.LIT) ? 15 : 0)));

    public static final RegistryObject<com.snowikss.fadedworld.game.EventBlocks.Rift> RIFT = BLOCKS.register("rift", () -> new com.snowikss.fadedworld.game.EventBlocks.Rift(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().noCollission().lightLevel(s -> 9)));

    public static final RegistryObject<com.snowikss.fadedworld.game.EventBlocks.CitadelHeart> CITADEL_HEART = BLOCKS.register("citadel_heart", () -> new com.snowikss.fadedworld.game.EventBlocks.CitadelHeart(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noLootTable().lightLevel(s -> 5)));

    public static final RegistryObject<com.snowikss.fadedworld.game.MachineBlock> LIGHT_DRILL = BLOCKS.register("light_drill", () -> new com.snowikss.fadedworld.game.MachineBlock(
            com.snowikss.fadedworld.game.Machines.LIGHT, BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).mapColor(MapColor.GOLD).strength(3.0F).noOcclusion().lightLevel(s -> 10)));

    public static final RegistryObject<com.snowikss.fadedworld.game.MachineBlock> SHADOW_MILL = BLOCKS.register("shadow_mill", () -> new com.snowikss.fadedworld.game.MachineBlock(
            com.snowikss.fadedworld.game.Machines.SHADOW, BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE).mapColor(MapColor.COLOR_PURPLE).strength(3.0F).noOcclusion().lightLevel(s -> 3)));

    public static final RegistryObject<com.snowikss.fadedworld.game.MachineBlock> DUSK_CRUCIBLE = BLOCKS.register("dusk_crucible", () -> new com.snowikss.fadedworld.game.MachineBlock(
            com.snowikss.fadedworld.game.Machines.DUSK, BlockBehaviour.Properties.copy(Blocks.CAULDRON).mapColor(MapColor.COLOR_PURPLE).strength(3.0F).noOcclusion().lightLevel(s -> 6)));

    public static final RegistryObject<com.snowikss.fadedworld.game.MachineBlock> STAR_COLLECTOR = BLOCKS.register("star_collector", () -> new com.snowikss.fadedworld.game.MachineBlock(
            com.snowikss.fadedworld.game.Machines.STAR, BlockBehaviour.Properties.copy(Blocks.GOLD_BLOCK).mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0F).noOcclusion().lightLevel(s -> 8)));

    public static final RegistryObject<com.snowikss.fadedworld.game.MachineBlock> ECHO_RESONATOR = BLOCKS.register("echo_resonator", () -> new com.snowikss.fadedworld.game.MachineBlock(
            com.snowikss.fadedworld.game.Machines.ECHO, BlockBehaviour.Properties.of().sound(SoundType.SCULK_SENSOR).mapColor(MapColor.COLOR_CYAN).strength(3.0F).noOcclusion().lightLevel(s -> 4)));

    public static final RegistryObject<com.snowikss.fadedworld.game.WarmNestBlock> WARM_NEST = BLOCKS.register("warm_nest", () -> new com.snowikss.fadedworld.game.WarmNestBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.6F).sound(SoundType.WOOD).noOcclusion()
                    .lightLevel(s -> s.getValue(com.snowikss.fadedworld.game.WarmNestBlock.LIT) ? 9 : 0)));

    public static final RegistryObject<com.snowikss.fadedworld.game.StakeBlock> VILLAGE_STAKE = BLOCKS.register("village_stake", () -> new com.snowikss.fadedworld.game.StakeBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.3F).sound(SoundType.WOOD).noOcclusion().noCollission()));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Wood> SILENT_WOOD = BLOCKS.register("silent_wood", () -> new com.snowikss.fadedworld.game.QuietBlocks.Wood(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0F).sound(SoundType.CHERRY_WOOD)));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Crown> SILENT_CROWN = BLOCKS.register("silent_crown", () -> new com.snowikss.fadedworld.game.QuietBlocks.Crown(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.2F).noOcclusion().sound(SoundType.CHERRY_LEAVES).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false)));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Veil> SILENT_VEIL = BLOCKS.register("silent_veil", () -> new com.snowikss.fadedworld.game.QuietBlocks.Veil(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instabreak().noCollission().noOcclusion().sound(SoundType.CHERRY_LEAVES).pushReaction(PushReaction.DESTROY)));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Bloom> HUSH_BLOOM = BLOCKS.register("hush_bloom", () -> new com.snowikss.fadedworld.game.QuietBlocks.Bloom(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instabreak().noCollission().noOcclusion().sound(SoundType.CHERRY_LEAVES).pushReaction(PushReaction.DESTROY).lightLevel(s -> s.getValue(com.snowikss.fadedworld.game.QuietBlocks.Bloom.STAGE) == 2 ? 5 : 0)));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Fruit> QUIET_FRUIT = BLOCKS.register("quiet_fruit", () -> new com.snowikss.fadedworld.game.QuietBlocks.Fruit(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noLootTable().noCollission().noOcclusion().sound(SoundType.SLIME_BLOCK).lightLevel(s -> 7)));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Hollow> QUIET_HOLLOW = BLOCKS.register("quiet_hollow", () -> new com.snowikss.fadedworld.game.QuietBlocks.Hollow(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.CHERRY_WOOD)));

    public static final RegistryObject<com.snowikss.fadedworld.game.QuietBlocks.Sprout> QUIET_SPROUT = BLOCKS.register("quiet_sprout", () -> new com.snowikss.fadedworld.game.QuietBlocks.Sprout(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instabreak().noCollission().noOcclusion().sound(SoundType.CHERRY_LEAVES).pushReaction(PushReaction.DESTROY).lightLevel(s -> 4)));

    /** Sick land beyond the Wall; none of it is an item, it drops what it was (see game/Blight). */
    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickSoil> SICK_SOIL = BLOCKS.register("sick_soil", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickSoil(
            BlockBehaviour.Properties.copy(Blocks.DIRT).mapColor(MapColor.COLOR_GRAY).sound(SoundType.SOUL_SOIL)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickSand> SICK_SAND = BLOCKS.register("sick_sand", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickSand(
            BlockBehaviour.Properties.copy(Blocks.SAND).mapColor(MapColor.TERRACOTTA_GRAY).sound(SoundType.SOUL_SAND)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickStone> SICK_STONE = BLOCKS.register("sick_stone", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickStone(
            BlockBehaviour.Properties.copy(Blocks.STONE).mapColor(MapColor.COLOR_GRAY)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickLog> SICK_LOG = BLOCKS.register("sick_log", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickLog(
            BlockBehaviour.Properties.copy(Blocks.OAK_LOG).mapColor(MapColor.COLOR_BLACK)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickLeaves> SICK_LEAVES = BLOCKS.register("sick_leaves", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickLeaves(
            BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_GRAY)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickVine> SICK_VINE = BLOCKS.register("sick_vine", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickVine(
            BlockBehaviour.Properties.copy(Blocks.VINE).mapColor(MapColor.COLOR_GRAY)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickHerb> SICK_HERB = BLOCKS.register("sick_herb", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickHerb(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).replaceable().noCollission().instabreak().sound(SoundType.ROOTS).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY)));

    public static final RegistryObject<com.snowikss.fadedworld.game.BlightBlocks.SickTallHerb> SICK_TALL_HERB = BLOCKS.register("sick_tall_herb", () -> new com.snowikss.fadedworld.game.BlightBlocks.SickTallHerb(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).replaceable().noCollission().instabreak().sound(SoundType.ROOTS).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY)));

    /** The things of the small village, by name (see game/Village). */
    public static final java.util.Map<String, RegistryObject<com.snowikss.fadedworld.game.VillagePieceBlock>> VILLAGE = new java.util.LinkedHashMap<>();

    private static void piece(String name, int width, int height, boolean solid, boolean seat, double fire, int light) {
        VILLAGE.put(name, BLOCKS.register("village_" + name, () -> new com.snowikss.fadedworld.game.VillagePieceBlock(
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.6F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> light), width, height, solid, seat, fire)));
    }

    static {
        piece("fire_pit", 14, 6, true, false, 0.7, 13);
        piece("stump", 10, 5, true, true, 0, 0);
        piece("bench", 15, 5, true, true, 0, 0);
        piece("table", 16, 8, true, false, 0, 0);
        piece("well", 14, 14, true, false, 0, 0);
        piece("steps", 15, 1, false, false, 0, 0);
        piece("lamp", 5, 16, true, false, 0, 11);
        piece("forge", 16, 16, true, false, 1.75, 10);
        piece("anvil", 12, 9, true, false, 0, 0);
        piece("rack", 14, 13, true, false, 0, 0);
        piece("woodpile", 15, 10, true, false, 0, 0);
        piece("stall", 15, 16, true, false, 0, 0);
        piece("garden", 15, 3, false, false, 0, 0);
        piece("birdhouse", 9, 16, true, false, 0, 0);
        piece("clothesline", 15, 14, false, false, 0, 0);
        piece("signpost", 6, 16, true, false, 0, 0);
        piece("oven", 14, 14, true, false, 1.4, 8);
        piece("counter", 15, 12, true, false, 0, 0);
        piece("barrel", 9, 10, true, false, 0, 0);
        piece("statue", 13, 16, true, false, 0, 7);
    }

    /** What stands only beyond the Wall (see game/NightBlocks). */
    public static final RegistryObject<com.snowikss.fadedworld.game.NightBlocks.Nook> NIGHT_NOOK = BLOCKS.register("night_nook", () -> new com.snowikss.fadedworld.game.NightBlocks.Nook(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F, 1200).sound(SoundType.DEEPSLATE).noOcclusion().randomTicks().lightLevel(s -> 3)));
    public static final RegistryObject<com.snowikss.fadedworld.game.NightBlocks.Pool> NIGHT_POOL = BLOCKS.register("night_pool", () -> new com.snowikss.fadedworld.game.NightBlocks.Pool(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F, 1200).sound(SoundType.DEEPSLATE).noOcclusion().randomTicks()
                    .lightLevel(s -> s.getValue(com.snowikss.fadedworld.game.NightBlocks.Pool.FILL) == 2 ? 6 : 1)));
    public static final RegistryObject<com.snowikss.fadedworld.game.NightBlocks.Curtain> NIGHT_CURTAIN = BLOCKS.register("night_curtain", () -> new com.snowikss.fadedworld.game.NightBlocks.Curtain(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.4F, 1200).sound(SoundType.WOOL).noOcclusion().randomTicks()));

    /** Furniture that the Keeper makes for small guests (see game/Guests). */
    public static final java.util.Map<String, RegistryObject<com.snowikss.fadedworld.game.GuestFurnitureBlock>> GUEST = new java.util.LinkedHashMap<>();

    private static void guest(String name, int width, int height, boolean solid, int seat, int light) {
        GUEST.put(name, BLOCKS.register("guest_" + name, () -> new com.snowikss.fadedworld.game.GuestFurnitureBlock(
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.6F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> light), width, height, solid, seat)));
    }

    static {
        guest("stool", 9, 5, true, 5, 0);
        guest("armchair", 13, 5, true, 5, 0);
        guest("sofa", 16, 5, true, 5, 0);
        guest("tea_table", 14, 6, true, 0, 0);
        guest("daybed", 14, 4, true, 4, 0);
        guest("floor_lamp", 9, 16, true, 0, 12);
        guest("shelf", 14, 15, true, 0, 3);
        guest("rug", 16, 1, false, 0, 0);
        guest("rocking_horse", 8, 8, true, 8, 0);
    }

    private ModBlocks() {}
}
