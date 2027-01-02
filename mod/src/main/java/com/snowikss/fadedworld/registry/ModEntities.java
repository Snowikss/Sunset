package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.entity.WhispererEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = FadedWorld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FadedWorld.MODID);

    public static final RegistryObject<EntityType<WhispererEntity>> WHISPERER = ENTITIES.register("whisperer",
            () -> EntityType.Builder.of(WhispererEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 2.8F)
                    .clientTrackingRange(10)
                    .build("whisperer"));

    public static final RegistryObject<EntityType<WeeperEntity>> WEEPER = ENTITIES.register("weeper",
            () -> EntityType.Builder.of(WeeperEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 3.0F)
                    .clientTrackingRange(10)
                    .build("weeper"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.GluttonEntity>> GLUTTON = ENTITIES.register("glutton",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.GluttonEntity::new, MobCategory.MONSTER)
                    .sized(1.5F, 2.8F)
                    .clientTrackingRange(10)
                    .build("glutton"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.FoldedEntity>> FOLDED = ENTITIES.register("folded",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.FoldedEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.1F)
                    .clientTrackingRange(10)
                    .build("folded"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.DustlingEntity>> DUSTLING = ENTITIES.register("dustling",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.DustlingEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 2.7F)
                    .clientTrackingRange(10)
                    .build("dustling"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.SkulkerEntity>> SKULKER = ENTITIES.register("skulker",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.SkulkerEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.15F)       // not 0.76-1: with such a width Forge never counts the first step of a path as done and the mob stands still
                    .clientTrackingRange(10)
                    .build("skulker"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.SooterEntity>> SOOTER = ENTITIES.register("sooter",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.SooterEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 2.4F)
                    .clientTrackingRange(10)
                    .build("sooter"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.KnockerEntity>> KNOCKER = ENTITIES.register("knocker",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.KnockerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.9F)
                    .clientTrackingRange(10)
                    .build("knocker"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.SootClot>> SOOT_CLOT = ENTITIES.register("soot_clot",
            () -> EntityType.Builder.<com.snowikss.fadedworld.entity.SootClot>of(com.snowikss.fadedworld.entity.SootClot::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build("soot_clot"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.StoolEntity>> STOOL = ENTITIES.register("stool",
            () -> EntityType.Builder.<com.snowikss.fadedworld.entity.StoolEntity>of(com.snowikss.fadedworld.entity.StoolEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.4F)
                    .clientTrackingRange(5)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .noSummon()
                    .build("stool"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.EmberWisp>> EMBER_WISP = ENTITIES.register("ember_wisp",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.EmberWisp::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("ember_wisp"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.EmberBolt>> EMBER_BOLT = ENTITIES.register("ember_bolt",
            () -> EntityType.Builder.<com.snowikss.fadedworld.entity.EmberBolt>of(com.snowikss.fadedworld.entity.EmberBolt::new, MobCategory.MISC)
                    .sized(0.2F, 0.2F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .fireImmune()
                    .build("ember_bolt"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.ShadowEcho>> SHADOW_ECHO = ENTITIES.register("shadow_echo",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.ShadowEcho::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("shadow_echo"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.Warmling>> WARMLING = ENTITIES.register("warmling",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.Warmling::new, MobCategory.MISC)
                    .sized(0.5F, 0.95F)
                    .clientTrackingRange(6)
                    .build("warmling"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.AshBird>> ASH_BIRD = ENTITIES.register("ash_bird",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.AshBird::new, MobCategory.MISC)
                    .sized(0.25F, 0.3F)
                    .clientTrackingRange(5)
                    .updateInterval(1)
                    .build("ash_bird"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.Stillkin>> STILLKIN = ENTITIES.register("stillkin",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.Stillkin::new, MobCategory.MISC)
                    .sized(0.6F, 2.1F)
                    .clientTrackingRange(6)
                    .build("stillkin"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.GuideEntity>> GUIDE = ENTITIES.register("guide",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.GuideEntity::new, MobCategory.MISC)
                    .sized(1.1F, 2.7F)
                    .clientTrackingRange(10)
                    .build("guide"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.CandlerEntity>> CANDLER = ENTITIES.register("candler",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.CandlerEntity::new, MobCategory.MISC)
                    .sized(0.9F, 1.9F)
                    .clientTrackingRange(10)
                    .build("candler"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.MenderEntity>> MENDER = ENTITIES.register("mender",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.MenderEntity::new, MobCategory.MISC)
                    .sized(0.9F, 2.6F)
                    .clientTrackingRange(10)
                    .build("mender"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.HillockEntity>> HILLOCK = ENTITIES.register("hillock",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.HillockEntity::new, MobCategory.MISC)
                    .sized(2.8F, 1.9F)
                    .clientTrackingRange(10)
                    .build("hillock"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.SkyRayEntity>> SKY_RAY = ENTITIES.register("sky_ray",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.SkyRayEntity::new, MobCategory.MISC)
                    .sized(3.0F, 1.0F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build("sky_ray"));

    /** By FaunaEntity kind: the ordinary animals. */
    public static final java.util.List<RegistryObject<EntityType<com.snowikss.fadedworld.entity.FaunaEntity>>> FAUNA = java.util.List.of(
            fauna(0, 0.95F, 1.25F), fauna(1, 1.3F, 1.45F), fauna(2, 0.6F, 1.45F), fauna(3, 0.9F, 1.9F), fauna(4, 1.1F, 0.95F));

    private static RegistryObject<EntityType<com.snowikss.fadedworld.entity.FaunaEntity>> fauna(int kind, float width, float height) {
        String name = com.snowikss.fadedworld.entity.FaunaEntity.NAME[kind];
        return ENTITIES.register(name, () -> EntityType.Builder.<com.snowikss.fadedworld.entity.FaunaEntity>of((t, l) -> new com.snowikss.fadedworld.entity.FaunaEntity(t, l, kind), MobCategory.MISC)
                .sized(width, height)
                .clientTrackingRange(8)
                .build(name));
    }

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.SurveyorEntity>> SURVEYOR = ENTITIES.register("surveyor",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.SurveyorEntity::new, MobCategory.MISC)
                    .sized(0.8F, 2.9F)
                    .clientTrackingRange(10)
                    .build("surveyor"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.UmbraEntity>> UMBRA = ENTITIES.register("umbra",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.UmbraEntity::new, MobCategory.MISC)
                    .sized(0.7F, 2.2F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("umbra"));

    /** By WonderEntity kind: a cast, a door, a well. */
    public static final java.util.List<RegistryObject<EntityType<com.snowikss.fadedworld.entity.WonderEntity>>> WONDERS = java.util.List.of(
            wonder(0, 0.8F, 1.9F), wonder(1, 1.2F, 2.35F), wonder(2, 1.4F, 0.7F));

    private static RegistryObject<EntityType<com.snowikss.fadedworld.entity.WonderEntity>> wonder(int kind, float width, float height) {
        String name = com.snowikss.fadedworld.entity.WonderEntity.NAME[kind];
        return ENTITIES.register(name, () -> EntityType.Builder.<com.snowikss.fadedworld.entity.WonderEntity>of((t, l) -> new com.snowikss.fadedworld.entity.WonderEntity(t, l, kind), MobCategory.MISC)
                .sized(width, height)
                .fireImmune()
                .clientTrackingRange(8)
                .build(name));
    }

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.MothEntity>> MOTHER_MOTH = ENTITIES.register("mother_moth",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.MothEntity::new, MobCategory.MONSTER)
                    .sized(1.8F, 2.6F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("mother_moth"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.RingerEntity>> DEAF_RINGER = ENTITIES.register("deaf_ringer",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.RingerEntity::new, MobCategory.MONSTER)
                    .sized(1.3F, 3.5F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("deaf_ringer"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.ExtinctEntity>> EXTINCT = ENTITIES.register("extinct",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.ExtinctEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 5.4F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("extinct"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.SlumbererEntity>> SLUMBERER = ENTITIES.register("slumberer",
            () -> EntityType.Builder.of(com.snowikss.fadedworld.entity.SlumbererEntity::new, MobCategory.MISC)
                    .sized(6.4F, 3.6F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("slumberer"));

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.entity.KeeperBody>> KEEPER_BODY = ENTITIES.register("keeper_body",
            () -> EntityType.Builder.<com.snowikss.fadedworld.entity.KeeperBody>of(com.snowikss.fadedworld.entity.KeeperBody::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .noSave()
                    .build("keeper_body"));

    /** Act 1, a placeholder. */
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.LightVillager>> LIGHT_VILLAGER = ENTITIES.register("light_villager",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.LightVillager>of(com.snowikss.fadedworld.act1.LightVillager::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .noSave()
                    .build("light_villager"));

    /** Act 1, the guards of the beacons, by FoePlan. */
    public static final java.util.List<RegistryObject<EntityType<com.snowikss.fadedworld.act1.LightFoe>>> LIGHT_FOES = java.util.List.of(
            foe("light_hound", 0, 1.1F, 1.3F), foe("light_lamplighter", 1, 0.7F, 2.3F), foe("light_bellringer", 2, 1.4F, 2.4F), foe("light_knight", 3, 1.1F, 2.5F), foe("light_lamp_cat", 4, 1.3F, 0.9F), foe("light_moth_deer", 5, 0.9F, 1.7F));

    private static RegistryObject<EntityType<com.snowikss.fadedworld.act1.LightFoe>> foe(String name, int kind, float wide, float high) {
        return ENTITIES.register(name, () -> EntityType.Builder.<com.snowikss.fadedworld.act1.LightFoe>of((t, l) -> new com.snowikss.fadedworld.act1.LightFoe(t, l, kind), MobCategory.MISC)
                .sized(wide, high).clientTrackingRange(10).noSave().build(name));
    }

    /** Act 1, the animals of the night, by Beasts. */
    public static final java.util.List<RegistryObject<EntityType<com.snowikss.fadedworld.act1.NightBeastEntity>>> NIGHT_BEASTS = java.util.List.of(
            beast("dusk_snail", 0, 1.1F, 1.6F), beast("dusk_heron", 1, 0.6F, 2), beast("dusk_toad", 2, 0.75F, 0.65F), beast("dusk_fox", 3, 0.6F, 1.1F), beast("dusk_puff", 4, 0.4F, 0.45F));

    private static RegistryObject<EntityType<com.snowikss.fadedworld.act1.NightBeastEntity>> beast(String name, int kind, float wide, float high) {
        return ENTITIES.register(name, () -> EntityType.Builder.<com.snowikss.fadedworld.act1.NightBeastEntity>of((t, l) -> new com.snowikss.fadedworld.act1.NightBeastEntity(t, l, kind), MobCategory.MISC)
                .sized(wide, high).clientTrackingRange(8).noSave().build(name));
    }

    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.LightGiantEntity>> LIGHT_GIANT = ENTITIES.register("light_giant",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.LightGiantEntity>of(com.snowikss.fadedworld.act1.LightGiantEntity::new, MobCategory.MISC).sized(4.4F, 13).clientTrackingRange(10).fireImmune().noSave().build("light_giant"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.HaulChest>> HAUL_CHEST = ENTITIES.register("haul_chest",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.HaulChest>of(com.snowikss.fadedworld.act1.HaulChest::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(8).updateInterval(2).fireImmune().noSave().build("haul_chest"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.LightBlade>> LIGHT_BLADE = ENTITIES.register("light_blade",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.LightBlade>of(com.snowikss.fadedworld.act1.LightBlade::new, MobCategory.MISC).sized(0.5F, 7).clientTrackingRange(10).fireImmune().noSave().build("light_blade"));

    /** Act 1, the three shadows. */
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.ShadeHelper>> SHADE_GARDENER = ENTITIES.register("shade_gardener",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.ShadeHelper>of((t, l) -> new com.snowikss.fadedworld.act1.ShadeHelper(t, l, 0), MobCategory.MISC)
                    .sized(0.7F, 2.3F)
                    .clientTrackingRange(10)
                    .noSave()
                    .build("shade_gardener"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.ShadeHelper>> SHADE_SCOUT = ENTITIES.register("shade_scout",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.ShadeHelper>of((t, l) -> new com.snowikss.fadedworld.act1.ShadeHelper(t, l, 1), MobCategory.MISC)
                    .sized(0.7F, 1.7F)
                    .clientTrackingRange(10)
                    .noSave()
                    .build("shade_scout"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.ShadeHelper>> SHADE_PORTER = ENTITIES.register("shade_porter",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.ShadeHelper>of((t, l) -> new com.snowikss.fadedworld.act1.ShadeHelper(t, l, 2), MobCategory.MISC)
                    .sized(1.3F, 2.4F)
                    .clientTrackingRange(10)
                    .noSave()
                    .build("shade_porter"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.ShadeHelper>> SHADE_NAMELESS = ENTITIES.register("shade_nameless",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.ShadeHelper>of((t, l) -> new com.snowikss.fadedworld.act1.ShadeHelper(t, l, 4), MobCategory.MISC).sized(0.6F, 1).clientTrackingRange(10).noSave().build("shade_nameless"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.ShadeHelper>> SHAWLED = ENTITIES.register("shawled",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.ShadeHelper>of((t, l) -> new com.snowikss.fadedworld.act1.ShadeHelper(t, l, 3), MobCategory.MISC)
                    .sized(0.7F, 2.3F)
                    .clientTrackingRange(10)
                    .noSave()
                    .build("shawled"));
    public static final RegistryObject<EntityType<com.snowikss.fadedworld.act1.OldRay>> OLD_RAY = ENTITIES.register("old_ray",
            () -> EntityType.Builder.<com.snowikss.fadedworld.act1.OldRay>of(com.snowikss.fadedworld.act1.OldRay::new, MobCategory.MISC)
                    .sized(3.0F, 1.0F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .noSave()
                    .build("old_ray"));

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        for (var t : java.util.List.of(SHADE_GARDENER, SHADE_SCOUT, SHADE_PORTER, SHADE_NAMELESS, SHAWLED)) event.put(t.get(), com.snowikss.fadedworld.act1.ShadeHelper.createAttributes().build());
        event.put(LIGHT_VILLAGER.get(), com.snowikss.fadedworld.act1.LightVillager.createAttributes().build());
        event.put(LIGHT_GIANT.get(), com.snowikss.fadedworld.act1.LightGiantEntity.createAttributes().build());
        for (int i = 0; i < LIGHT_FOES.size(); i++) event.put(LIGHT_FOES.get(i).get(), com.snowikss.fadedworld.act1.LightFoe.createAttributes(i).build());
        for (var b : NIGHT_BEASTS) event.put(b.get(), com.snowikss.fadedworld.act1.NightBeastEntity.createAttributes().build());
        event.put(KEEPER_BODY.get(), com.snowikss.fadedworld.entity.KeeperBody.createAttributes().build());
        event.put(WHISPERER.get(), WhispererEntity.createAttributes().build());
        event.put(WEEPER.get(), WeeperEntity.createAttributes().build());
        event.put(GLUTTON.get(), com.snowikss.fadedworld.entity.GluttonEntity.createAttributes().build());
        event.put(FOLDED.get(), com.snowikss.fadedworld.entity.FoldedEntity.createAttributes().build());
        event.put(DUSTLING.get(), com.snowikss.fadedworld.entity.DustlingEntity.createAttributes().build());
        event.put(SKULKER.get(), com.snowikss.fadedworld.entity.SkulkerEntity.createAttributes().build());
        event.put(SOOTER.get(), com.snowikss.fadedworld.entity.SooterEntity.createAttributes().build());
        event.put(KNOCKER.get(), com.snowikss.fadedworld.entity.KnockerEntity.createAttributes().build());
        event.put(GUIDE.get(), com.snowikss.fadedworld.entity.GuideEntity.createAttributes().build());
        event.put(UMBRA.get(), com.snowikss.fadedworld.entity.UmbraEntity.createAttributes().build());
        event.put(SURVEYOR.get(), com.snowikss.fadedworld.entity.SurveyorEntity.createAttributes().build());
        WONDERS.forEach(w -> event.put(w.get(), com.snowikss.fadedworld.entity.WonderEntity.createAttributes().build()));
        event.put(MENDER.get(), com.snowikss.fadedworld.entity.MenderEntity.createAttributes().build());
        event.put(HILLOCK.get(), com.snowikss.fadedworld.entity.HillockEntity.createAttributes().build());
        event.put(OLD_RAY.get(), com.snowikss.fadedworld.entity.SkyRayEntity.createAttributes().build());
        event.put(SKY_RAY.get(), com.snowikss.fadedworld.entity.SkyRayEntity.createAttributes().build());
        for (int k = 0; k < FAUNA.size(); k++) event.put(FAUNA.get(k).get(), com.snowikss.fadedworld.entity.FaunaEntity.createAttributes(k).build());
        event.put(CANDLER.get(), com.snowikss.fadedworld.entity.CandlerEntity.createAttributes().build());
        event.put(MOTHER_MOTH.get(), com.snowikss.fadedworld.entity.BeastEntity.createAttributes().build());
        event.put(DEAF_RINGER.get(), com.snowikss.fadedworld.entity.BeastEntity.createAttributes().build());
        event.put(EXTINCT.get(), com.snowikss.fadedworld.entity.ExtinctEntity.createAttributes().build());
        event.put(SLUMBERER.get(), com.snowikss.fadedworld.entity.SlumbererEntity.createAttributes().build());
        event.put(WARMLING.get(), com.snowikss.fadedworld.entity.Warmling.createAttributes().build());
        event.put(STILLKIN.get(), com.snowikss.fadedworld.entity.Stillkin.createAttributes().build());
        event.put(ASH_BIRD.get(), com.snowikss.fadedworld.entity.AshBird.createAttributes().build());
        event.put(EMBER_WISP.get(), com.snowikss.fadedworld.entity.EmberWisp.createAttributes().build());
        event.put(SHADOW_ECHO.get(), com.snowikss.fadedworld.entity.ShadowEcho.createAttributes().build());
    }

    private ModEntities() {}
}
