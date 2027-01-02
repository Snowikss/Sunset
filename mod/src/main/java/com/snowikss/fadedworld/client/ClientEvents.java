package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.CoreRenderer;
import com.snowikss.fadedworld.client.model.EchoModel;
import com.snowikss.fadedworld.client.model.MachineModel;
import com.snowikss.fadedworld.client.model.MachineRenderer;
import com.snowikss.fadedworld.client.model.WeeperModel;
import com.snowikss.fadedworld.client.model.WhispererModel;
import com.snowikss.fadedworld.client.model.DarkMobRenderers;
import com.snowikss.fadedworld.registry.ModBlockEntities;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.client.fx.FadeParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class ClientEvents {
    public static final net.minecraft.client.KeyMapping RAYS_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.rays", com.mojang.blaze3d.platform.InputConstants.KEY_K, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping HUD_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.hud", com.mojang.blaze3d.platform.InputConstants.KEY_H, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping BOOK_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.book", com.mojang.blaze3d.platform.InputConstants.KEY_J, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping TASK_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.task", com.mojang.blaze3d.platform.InputConstants.KEY_Y, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping QUESTS_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.quests", com.mojang.blaze3d.platform.InputConstants.KEY_I, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping WISP_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.wisp", com.mojang.blaze3d.platform.InputConstants.KEY_U, "key.categories.fadedworld");
    /** The skill of the class. It keeps the name it had while it was shared with the orders, so nobody's own choice of a key is lost. */
    public static final net.minecraft.client.KeyMapping CALLING_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.wisp_menu", com.mojang.blaze3d.platform.InputConstants.KEY_R, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping WISP_MENU_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.wisp_orders", com.mojang.blaze3d.platform.InputConstants.KEY_C, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping MARK_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.mark", com.mojang.blaze3d.platform.InputConstants.KEY_GRAVE, "key.categories.fadedworld");
    public static final net.minecraft.client.KeyMapping WISP_HOME_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.wisp_home", com.mojang.blaze3d.platform.InputConstants.KEY_B, "key.categories.fadedworld");

    public static final net.minecraft.client.KeyMapping WISP_SKILL_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.wisp_skill", com.mojang.blaze3d.platform.InputConstants.KEY_Z, "key.categories.fadedworld");

    public static final net.minecraft.client.KeyMapping PACK_KEY = new net.minecraft.client.KeyMapping(
            "key.fadedworld.pack", com.mojang.blaze3d.platform.InputConstants.KEY_X, "key.categories.fadedworld");

    @Mod.EventBusSubscriber(modid = FadedWorld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        /** What the lantern models look at: burning, running low, out. */
        @SubscribeEvent
        public static void lanterns(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
            var drained = new net.minecraft.resources.ResourceLocation(FadedWorld.MODID, "drained");
            com.snowikss.fadedworld.client.fx.Prelude.hideWhile = com.snowikss.fadedworld.client.fx.Cinema::far;
            e.enqueueWork(() -> {
                var duskBow = com.snowikss.fadedworld.registry.ModItems.DUSK_BOW.get();
                net.minecraft.client.renderer.item.ItemProperties.register(duskBow, new net.minecraft.resources.ResourceLocation("pulling"), (s, l, who, n) -> who != null && who.isUsingItem() && who.getUseItem() == s ? 1 : 0);
                net.minecraft.client.renderer.item.ItemProperties.register(duskBow, new net.minecraft.resources.ResourceLocation("pull"), (s, l, who, n) -> who == null || who.getUseItem() != s ? 0 : com.snowikss.fadedworld.act1.DuskBow.pull(s.getUseDuration() - who.getUseItemRemainingTicks()));
                net.minecraft.client.renderer.item.ItemProperties.register(com.snowikss.fadedworld.registry.ModItems.LIGHT_LANTERN.get(), drained,
                        (s, level, who, seed) -> com.snowikss.fadedworld.game.LightLanternItem.drained(s));
                net.minecraft.client.renderer.item.ItemProperties.register(com.snowikss.fadedworld.registry.ModItems.DARK_LANTERN.get(), drained,
                        (s, level, who, seed) -> com.snowikss.fadedworld.game.DarkLanternItem.drained(s));
                net.minecraft.client.renderer.item.ItemProperties.register(com.snowikss.fadedworld.registry.ModItems.STRANGE_CANDLE.get(), drained,
                        (s, level, who, seed) -> com.snowikss.fadedworld.game.StrangeCandleItem.look(s));
            });
        }

        @SubscribeEvent
        public static void keys(net.minecraftforge.client.event.RegisterKeyMappingsEvent e) {
            e.register(RAYS_KEY);
            e.register(BOOK_KEY);
            e.register(WISP_SKILL_KEY);
            e.register(PACK_KEY);
            e.register(HUD_KEY);
            e.register(TASK_KEY);
            e.register(QUESTS_KEY);
            e.register(WISP_KEY);
            e.register(CALLING_KEY);
            e.register(WISP_MENU_KEY);
            e.register(MARK_KEY);
            e.register(WISP_HOME_KEY);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerBelowAll("screen_fx", (gui, g, pt, w, h) -> com.snowikss.fadedworld.client.fx.ScreenFx.draw(g, pt, w, h));
            // Under the crosshair and the player's own panels.
            e.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PORTAL.id(), "speech", new Speech());
            e.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PORTAL.id(), "faded_marks", MarkHud::render);
            e.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PLAYER_HEALTH.id(), "wisp_guard", WispGuard::hearts);
            e.registerAboveAll("wisp_key", WispGuard::rest);
            e.registerAboveAll("darkness_vignette", (gui, g, pt, w, h) -> drawVignette(g, w, h));
            e.registerAboveAll("quiet_cards", new QuietHud());
            e.registerAboveAll("subtitles", new SubtitleOverlay());
            e.registerAboveAll("act1_stealth", new com.snowikss.fadedworld.client.act1.StealthHud());
            e.registerAboveAll("faded_hud", new HudOverlay());
            e.registerAboveAll("faded_task", new TaskHud());
            e.registerAboveAll("faded_calling", (gui, g, pt, w, h) -> CallingClient.overlay(g, pt, w, h));
            e.registerAboveAll("faded_quests", new QuestHud());
            e.registerAboveAll("faded_fight", new FightOverlay());
            e.registerAboveAll("beast_card", BeastCard::draw);
            e.registerAboveAll("ore_guide", OreGuide::overlay);
        }

        @SubscribeEvent
        public static void particles(net.minecraftforge.client.event.RegisterParticleProvidersEvent e) {
            e.registerSpriteSet(ModParticles.LIGHT_MOTE.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.LIGHT));
            e.registerSpriteSet(ModParticles.DARK_WISP.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.DARK));
            e.registerSpriteSet(ModParticles.FIREFLY.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.FIREFLY));
            e.registerSpriteSet(ModParticles.LEAF.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.LEAF));
            e.registerSpriteSet(ModParticles.MIST.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.MIST));
            e.registerSpriteSet(ModParticles.PETAL.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.PETAL));
            e.registerSpriteSet(ModParticles.GROW_MOTE.get(), s -> new FadeParticles.Provider(s, FadeParticles.Style.GROW));
            e.registerSpriteSet(ModParticles.GROW_SEED.get(), com.snowikss.fadedworld.client.fx.GrowFx.SeedProvider::new);
            e.registerSpriteSet(ModParticles.BLOOM.get(), com.snowikss.fadedworld.client.fx.GrowFx.BloomProvider::new);
            e.registerSpriteSet(net.minecraft.core.particles.ParticleTypes.END_ROD, com.snowikss.fadedworld.client.fx.SignalLight.Provider::new);
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
            com.snowikss.fadedworld.client.model.ShardArmorRenderer.layers(e);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.WarmlingModel.LAYER, com.snowikss.fadedworld.client.model.WarmlingModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.AshBirdModel.LAYER, com.snowikss.fadedworld.client.model.AshBirdModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.StillkinModel.LAYER, com.snowikss.fadedworld.client.model.StillkinModel::createBodyLayer);
            com.snowikss.fadedworld.client.model.PathGarbRenderer.layers(e);
            com.snowikss.fadedworld.client.model.PackRenderer.layers(e);
            CallingClient.layers(e);
            e.registerLayerDefinition(WhispererModel.LAYER, WhispererModel::createBodyLayer);
            for (MachineModel.Kind k : MachineModel.Kind.values()) e.registerLayerDefinition(k.layer, k.mesh);
            e.registerLayerDefinition(EchoModel.LAYER, EchoModel::createBodyLayer);
            e.registerLayerDefinition(WeeperModel.LAYER, WeeperModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.GluttonModel.LAYER, com.snowikss.fadedworld.client.model.GluttonModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.FoldedModel.LAYER, com.snowikss.fadedworld.client.model.FoldedModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.DustlingModel.LAYER, com.snowikss.fadedworld.client.model.DustlingModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.SkulkerModel.LAYER, com.snowikss.fadedworld.client.model.SkulkerModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.SooterModel.LAYER, com.snowikss.fadedworld.client.model.SooterModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.KnockerModel.LAYER, com.snowikss.fadedworld.client.model.KnockerModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.GuideModel.LAYER, com.snowikss.fadedworld.client.model.GuideModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.SlumbererModel.LAYER, com.snowikss.fadedworld.client.model.SlumbererModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.MothModel.LAYER, com.snowikss.fadedworld.client.model.MothModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.RingerModel.LAYER, com.snowikss.fadedworld.client.model.RingerModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.ShawledModel.LAYER, com.snowikss.fadedworld.client.model.ShawledModel::createBodyLayer);
            for (int i = 0; i < 3; i++) {
                int kind = i;
                e.registerLayerDefinition(com.snowikss.fadedworld.client.model.CandleFolkModel.LAYERS[i], () -> com.snowikss.fadedworld.client.model.CandleFolkModel.createBodyLayer(kind));
            }
            for (var k : com.snowikss.fadedworld.client.model.NightBeastModel.Kind.values()) e.registerLayerDefinition(com.snowikss.fadedworld.client.act1.NightBeastRenderer.layer(k), k::layer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightHoundModel.LAYER, com.snowikss.fadedworld.client.model.LightHoundModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightLamplighterModel.LAYER, com.snowikss.fadedworld.client.model.LightLamplighterModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightBellringerModel.LAYER, com.snowikss.fadedworld.client.model.LightBellringerModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightGiantModel.LAYER, com.snowikss.fadedworld.client.model.LightGiantModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightKnightModel.LAYER, com.snowikss.fadedworld.client.model.LightKnightModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.ShadeGardenerModel.LAYER, com.snowikss.fadedworld.client.model.ShadeGardenerModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.ShadeScoutModel.LAYER, com.snowikss.fadedworld.client.model.ShadeScoutModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.ShadeNamelessModel.LAYER, com.snowikss.fadedworld.client.model.ShadeNamelessModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightLampCatModel.LAYER, com.snowikss.fadedworld.client.model.LightLampCatModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.LightMothDeerModel.LAYER, com.snowikss.fadedworld.client.model.LightMothDeerModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.ShadePorterModel.LAYER, com.snowikss.fadedworld.client.model.ShadePorterModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.SurveyorModel.LAYER, com.snowikss.fadedworld.client.model.SurveyorModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.UmbraModel.LAYER, com.snowikss.fadedworld.client.model.UmbraModel::createBodyLayer);
            for (int k = 0; k < com.snowikss.fadedworld.entity.WonderEntity.KINDS; k++) {
                int kind = k;
                e.registerLayerDefinition(com.snowikss.fadedworld.client.model.WonderModel.LAYER[k], () -> com.snowikss.fadedworld.client.model.WonderModel.create(kind));
            }
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.PlumbRenderer.LAYER, com.snowikss.fadedworld.client.model.mesh.PlumbMesh::create);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.ExtinctModel.LAYER, com.snowikss.fadedworld.client.model.ExtinctModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.MenderModel.LAYER, com.snowikss.fadedworld.client.model.MenderModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.HillockModel.LAYER, com.snowikss.fadedworld.client.model.HillockModel::createBodyLayer);
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.SkyRayModel.LAYER, com.snowikss.fadedworld.client.model.SkyRayModel::createBodyLayer);
            for (int k = 0; k < com.snowikss.fadedworld.client.model.FaunaModel.LAYER.length; k++) {
                int kind = k;
                e.registerLayerDefinition(com.snowikss.fadedworld.client.model.FaunaModel.LAYER[k], () -> com.snowikss.fadedworld.client.model.FaunaModel.create(kind));
            }
            e.registerLayerDefinition(com.snowikss.fadedworld.client.model.CandlerModel.LAYER, com.snowikss.fadedworld.client.model.CandlerModel::createBodyLayer);
        }

        @SubscribeEvent
        public static void wornGlow(EntityRenderersEvent.AddLayers e) {
            com.snowikss.fadedworld.client.model.ShardArmorRenderer.addGlow(e);
            com.snowikss.fadedworld.client.model.PathGarbRenderer.add(e);
            com.snowikss.fadedworld.client.model.PackRenderer.add(e);
            com.snowikss.fadedworld.client.model.PathGarbRenderer.pack = com.snowikss.fadedworld.client.model.PackRenderer::depth;
            CallingClient.add(e);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerBlockEntityRenderer(ModBlockEntities.CORE.get(), CoreRenderer::new);
            e.registerBlockEntityRenderer(ModBlockEntities.CANDLE_HOUSE.get(), com.snowikss.fadedworld.client.act1.CandleHouseRenderer::new);
            e.registerBlockEntityRenderer(ModBlockEntities.RIFT.get(), com.snowikss.fadedworld.client.model.RiftRenderer::new);
            e.registerBlockEntityRenderer(ModBlockEntities.MACHINE.get(), MachineRenderer::new);
            e.registerEntityRenderer(ModEntities.KEEPER_BODY.get(), CallingClient.Body::new);
            e.registerEntityRenderer(ModEntities.SHAWLED.get(), com.snowikss.fadedworld.client.act1.ShadeHelperRenderer::lady);
            e.registerEntityRenderer(ModEntities.SHADE_GARDENER.get(), com.snowikss.fadedworld.client.act1.ShadeHelperRenderer::gardener);
            e.registerEntityRenderer(ModEntities.SHADE_SCOUT.get(), com.snowikss.fadedworld.client.act1.ShadeHelperRenderer::scout);
            e.registerEntityRenderer(ModEntities.SHADE_NAMELESS.get(), com.snowikss.fadedworld.client.act1.ShadeHelperRenderer::nameless);
            e.registerEntityRenderer(ModEntities.SHADE_PORTER.get(), com.snowikss.fadedworld.client.act1.ShadeHelperRenderer::porter);
            e.registerEntityRenderer(ModEntities.LIGHT_VILLAGER.get(), com.snowikss.fadedworld.client.act1.LightVillagerRenderer::new);
            e.registerEntityRenderer(ModEntities.LIGHT_GIANT.get(), com.snowikss.fadedworld.client.act1.LightGiantRenderer::new);
            e.registerEntityRenderer(ModEntities.HAUL_CHEST.get(), com.snowikss.fadedworld.client.act1.HaulChestRenderer::new);
            e.registerEntityRenderer(ModEntities.LIGHT_BLADE.get(), com.snowikss.fadedworld.client.act1.LightBladeRenderer::new);
            for (var k : com.snowikss.fadedworld.client.model.NightBeastModel.Kind.values()) e.registerEntityRenderer(ModEntities.NIGHT_BEASTS.get(k.ordinal()).get(), c -> new com.snowikss.fadedworld.client.act1.NightBeastRenderer(c, k));
            for (int i = 0; i < ModEntities.LIGHT_FOES.size(); i++) {
                int kind = i;
                e.registerEntityRenderer(ModEntities.LIGHT_FOES.get(i).get(), c -> com.snowikss.fadedworld.client.act1.LightFoeRenderer.of(c, kind));
            }
            e.registerEntityRenderer(ModEntities.WARMLING.get(), com.snowikss.fadedworld.client.model.WarmlingRenderer::new);
            e.registerEntityRenderer(ModEntities.ASH_BIRD.get(), com.snowikss.fadedworld.client.model.WarmlingRenderer.Bird::new);
            e.registerEntityRenderer(ModEntities.STILLKIN.get(), com.snowikss.fadedworld.client.model.StillkinRenderer::new);
            e.registerEntityRenderer(ModEntities.WHISPERER.get(), DarkMobRenderers.Whisperer::new);
            e.registerEntityRenderer(ModEntities.WEEPER.get(), DarkMobRenderers.Weeper::new);
            e.registerEntityRenderer(ModEntities.GLUTTON.get(), DarkMobRenderers.Glutton::new);
            e.registerEntityRenderer(ModEntities.FOLDED.get(), DarkMobRenderers.Folded::new);
            e.registerEntityRenderer(ModEntities.DUSTLING.get(), DarkMobRenderers.Dustling::new);
            e.registerEntityRenderer(ModEntities.SKULKER.get(), DarkMobRenderers.Skulker::new);
            e.registerEntityRenderer(ModEntities.SOOTER.get(), DarkMobRenderers.Sooter::new);
            e.registerEntityRenderer(ModEntities.KNOCKER.get(), DarkMobRenderers.Knocker::new);
            e.registerEntityRenderer(ModEntities.SOOT_CLOT.get(), c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 1.2F, true));
            e.registerEntityRenderer(ModEntities.GUIDE.get(), DarkMobRenderers.Guide::new);
            e.registerEntityRenderer(ModEntities.SLUMBERER.get(), DarkMobRenderers.Slumberer::new);
            e.registerEntityRenderer(ModEntities.MOTHER_MOTH.get(), DarkMobRenderers.Moth::new);
            e.registerEntityRenderer(ModEntities.DEAF_RINGER.get(), DarkMobRenderers.Ringer::new);
            e.registerEntityRenderer(ModEntities.SURVEYOR.get(), DarkMobRenderers.Surveyor::new);
            e.registerEntityRenderer(ModEntities.UMBRA.get(), DarkMobRenderers.Umbra::new);
            for (int k = 0; k < com.snowikss.fadedworld.entity.WonderEntity.KINDS; k++) {
                int kind = k;
                e.registerEntityRenderer(ModEntities.WONDERS.get(k).get(), ctx -> new DarkMobRenderers.Wonder(ctx, kind));
            }
            e.registerEntityRenderer(ModEntities.EXTINCT.get(), DarkMobRenderers.Extinct::new);
            e.registerEntityRenderer(ModEntities.MENDER.get(), DarkMobRenderers.Mender::new);
            e.registerEntityRenderer(ModEntities.HILLOCK.get(), DarkMobRenderers.Hillock::new);
            e.registerEntityRenderer(ModEntities.OLD_RAY.get(), DarkMobRenderers.SkyRay::new);
            e.registerEntityRenderer(ModEntities.SKY_RAY.get(), DarkMobRenderers.SkyRay::new);
            for (int k = 0; k < ModEntities.FAUNA.size(); k++) {
                int kind = k;
                e.registerEntityRenderer(ModEntities.FAUNA.get(k).get(), ctx -> new DarkMobRenderers.Fauna(ctx, kind));
            }
            e.registerEntityRenderer(ModEntities.CANDLER.get(), DarkMobRenderers.Candler::new);
            e.registerEntityRenderer(ModEntities.STOOL.get(), com.snowikss.fadedworld.client.model.StoolRenderer::new);
            e.registerEntityRenderer(ModEntities.EMBER_WISP.get(), DarkMobRenderers.Wisp::new);
            e.registerEntityRenderer(ModEntities.EMBER_BOLT.get(), DarkMobRenderers.Bolt::new);
            e.registerEntityRenderer(ModEntities.SHADOW_ECHO.get(), DarkMobRenderers.Echo::new);
        }
    }

    @Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void raysKey(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            var me = Minecraft.getInstance().player;
            if (me != null && com.snowikss.fadedworld.act1.Act1.isHere(me.level())) {
                // the circle has the key of the diary; the other books of act 0 stay shut here
                while (QUESTS_KEY.consumeClick()) if (Minecraft.getInstance().screen == null) com.snowikss.fadedworld.client.act1.CircleScreen.ask(10);
                for (var other : java.util.List.of(RAYS_KEY, BOOK_KEY, TASK_KEY, WISP_KEY, CALLING_KEY, WISP_MENU_KEY, WISP_HOME_KEY, WISP_SKILL_KEY, PACK_KEY, MARK_KEY)) while (other.consumeClick()) { }
            }
            while (TASK_KEY.consumeClick()) TaskHud.hidden = !TaskHud.hidden;
            while (HUD_KEY.consumeClick()) {
                HudOverlay.hidden = !HudOverlay.hidden;
            }
            QuestHud.tick();
            while (MARK_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) MarkHud.press();
            }
            while (WISP_MENU_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null && !CallingClient.watching()) {
                    com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.WispActionPacket("menu", ""));
                }
            }
            while (QUESTS_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    Minecraft.getInstance().setScreen(new QuestScreen());
                }
            }
            while (BOOK_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    Minecraft.getInstance().setScreen(new KeeperBookScreen());
                }
            }
            while (PACK_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) openPack();
            }
            while (WISP_HOME_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.WispActionPacket("order", "home"));
                }
            }
            WispGuard.tick();
            while (WISP_SKILL_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.WispActionPacket("key", ""));
                }
            }
            while (WISP_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.WispActionPacket("open", ""));
                }
            }
            while (RAYS_KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.RaysActionPacket("open", ""));
                }
            }
        }

        private static void openPack() {
            com.snowikss.fadedworld.network.Net.CHANNEL.sendToServer(new com.snowikss.fadedworld.network.InvActionPacket("packopen", 0, 0));
        }

        /** The key of the pack goes from the inventory to the pack and closes the pack again. */
        @SubscribeEvent
        public static void packOverInventory(net.minecraftforge.client.event.ScreenEvent.KeyPressed.Pre e) {
            if (!PACK_KEY.matches(e.getKeyCode(), e.getScanCode()) || e.getScreen().getFocused() instanceof net.minecraft.client.gui.components.EditBox box && box.isFocused()) return;
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            if (e.getScreen() instanceof com.snowikss.fadedworld.client.ui.KeeperInventoryScreen s) {
                if (!s.getMenu().getCarried().isEmpty()) return;
                openPack();
            } else if (e.getScreen() instanceof com.snowikss.fadedworld.client.ui.FadedChestScreen<?> s && s.isPack()) player.closeContainer();
            else return;
            e.setCanceled(true);
        }

        /** The book key over a thing in any inventory opens the page about it. */
        @SubscribeEvent
        public static void bookOverSlot(net.minecraftforge.client.event.ScreenEvent.KeyPressed.Pre e) {
            if (!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s)) return;
            if (!BOOK_KEY.matches(e.getKeyCode(), e.getScanCode()) || s.getFocused() instanceof net.minecraft.client.gui.components.EditBox box && box.isFocused()) return;
            var slot = s.getSlotUnderMouse();
            var player = Minecraft.getInstance().player;
            if (slot == null || !slot.hasItem() || player == null || !s.getMenu().getCarried().isEmpty()) return;
            var item = slot.getItem().getItem();
            if (KeeperBookScreen.page(item) < 0) return;
            player.closeContainer();
            Minecraft.getInstance().setScreen(new KeeperBookScreen(item));
            e.setCanceled(true);
        }

        /** Our main menu instead of the vanilla one. */
        @SubscribeEvent
        public static void screenOpening(net.minecraftforge.client.event.ScreenEvent.Opening e) {
            if (e.getNewScreen() != null && e.getNewScreen().getClass() == net.minecraft.client.gui.screens.TitleScreen.class) {
                e.setNewScreen(new FadedTitleScreen());
            }
            var ours = com.snowikss.fadedworld.client.ui.FadedScreens.replace(e.getNewScreen());
            if (ours != null) e.setNewScreen(ours);
            if (e.getNewScreen() != null && LoadingDecor.decorates(e.getNewScreen()) && !LoadingDecor.decorates(e.getCurrentScreen())) {
                LoadingDecor.reset();
            }
        }

        @SubscribeEvent
        public static void screenBackground(net.minecraftforge.client.event.ScreenEvent.BackgroundRendered e) {
            var s = e.getScreen();
            if (LoadingDecor.decorates(s)) {
                LoadingDecor.background(e.getGuiGraphics(), s);
            } else if (Minecraft.getInstance().level == null && !(s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen)) {
                // Menus outside the world (world list, servers, options): the same night sky as the main menu.
                LoadingDecor.background(e.getGuiGraphics(), s);
                e.getGuiGraphics().fillGradient(0, s.height - 60, s.width, s.height, 0x00000000, 0x90000000);
            } else if (s instanceof net.minecraft.client.gui.screens.PauseScreen) {
                // Pause: the world fades into ash, a thin gold line under the title.
                var g = e.getGuiGraphics();
                boolean shade = Minecraft.getInstance().level != null && com.snowikss.fadedworld.act1.Act1.isHere(Minecraft.getInstance().level);
                g.fillGradient(0, 0, s.width, s.height, shade ? 0x80120A20 : 0x60100C14, shade ? 0xD0120A20 : 0xB0100C14);
                g.fill(s.width / 2 - 70, 53, s.width / 2 + 70, 54, shade ? 0xFFB79AE8 : 0xFFD9A85B);
                UiTheme.disc(g, s.width / 2, 53, 2, shade ? 0xFFE9E2F6 : 0xFFFFC870);
            }
        }

        @SubscribeEvent
        public static void screenPost(net.minecraftforge.client.event.ScreenEvent.Render.Post e) {
            if (LoadingDecor.decorates(e.getScreen())) LoadingDecor.foreground(e.getGuiGraphics(), e.getScreen());
        }

        /** The HUD shows the Core itself, so the Core boss bar is hidden while the HUD is on. */
        @SubscribeEvent
        public static void bossBar(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress e) {
            if (HudOverlay.replacesBossBar() && HudOverlay.last.visible()) {
                String n = e.getBossEvent().getName().getString();
                if (n.startsWith("Ядро:") || n.startsWith("Разжигание")) {
                    e.setCanceled(true);
                    e.setIncrement(0);
                    return;
                }
            }
            EventBars.note(e);
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            ClientState.tick();
            QuietView.tick();
            BeastCard.tick();
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || !ClientState.hasCore || mc.isPaused()) return;
            com.snowikss.fadedworld.client.fx.PartnerThread.tick(mc);
            double dxs = mc.player.getX() - ClientState.core.getX() - 0.5, dzs = mc.player.getZ() - ClientState.core.getZ() - 0.5;
            double toSafe = Math.sqrt(dxs * dxs + dzs * dzs) - ClientState.safe;
            if (Math.abs(toSafe) < 8 && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.level.random.nextInt(2) == 0) {
                // Warm glow on the border of the safe zone.
                var r = mc.level.random;
                double a = Math.atan2(dzs, dxs) + (r.nextDouble() - 0.5) * 0.9;
                mc.level.addParticle(ModParticles.LIGHT_MOTE.get(),
                        ClientState.core.getX() + 0.5 + Math.cos(a) * ClientState.safe, mc.player.getY() - 0.5 + r.nextDouble() * 2.5,
                        ClientState.core.getZ() + 0.5 + Math.sin(a) * ClientState.safe, 0, 0.01, 0);
            }
            double edge = WorldRenderer.edgeDistance();
            if (Math.abs(edge) < 12) {
                var r = mc.level.random;
                for (int i = 0; i < 3; i++) {
                    double a = Math.atan2(mc.player.getZ() - ClientState.core.getZ() - 0.5, mc.player.getX() - ClientState.core.getX() - 0.5)
                            + (r.nextDouble() - 0.5) * 0.6;
                    double rr = ClientState.shownRadius + r.nextDouble() * 2;
                    mc.level.addParticle(ParticleTypes.ASH,
                            ClientState.core.getX() + 0.5 + Math.cos(a) * rr,
                            mc.player.getY() + (r.nextDouble() - 0.3) * 6,
                            ClientState.core.getZ() + 0.5 + Math.sin(a) * rr, 0, 0.02, 0);
                }
            }
        }

        @SubscribeEvent
        public static void beforeMob(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> e) {
            WorldRenderer.beforeMob(e.getPartialTick());
        }

        @SubscribeEvent
        public static void renderLevel(RenderLevelStageEvent e) {
            WorldRenderer.render(e);
        }

        @SubscribeEvent
        public static void fog(ViewportEvent.RenderFog e) {
            if (!ClientState.hasCore) return;
            if (com.snowikss.fadedworld.client.fx.Cinema.far()) {
                e.setNearPlaneDistance(6);
                e.setFarPlaneDistance(Math.min(e.getFarPlaneDistance(), 78));
                e.setCanceled(true);
                return;
            }
            double edge = WorldRenderer.edgeDistance();
            if (edge < 8) {
                float far = QuietView.fog((float) Math.max(22, 40 + edge * 6));
                if (far < e.getFarPlaneDistance()) {
                    e.setFarPlaneDistance(far);
                    e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far * 0.1F));
                    e.setCanceled(true);
                }
            }
        }

        @SubscribeEvent
        public static void fogColor(ViewportEvent.ComputeFogColor e) {
            if (!ClientState.hasCore) return;
            double edge = WorldRenderer.edgeDistance();
            if (edge < 8) {
                float k = (float) Math.max(0, Math.min(1, (edge + 2) / 10)), dark = com.snowikss.fadedworld.client.fx.Shaders.dark();
                e.setRed(e.getRed() * k + 0.080F * dark * (1 - k));
                e.setGreen(e.getGreen() * k + 0.052F * dark * (1 - k));
                e.setBlue(e.getBlue() * k + 0.145F * dark * (1 - k));
                QuietView.color(e);
            } else {
                // Inside the light mornings and evenings are warmer than they should be.
                Minecraft mc = Minecraft.getInstance();
                if (mc.level == null || mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
                if (com.snowikss.fadedworld.ClientConfig.SKY.get() && e.getCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE) {
                    float k = com.snowikss.fadedworld.client.fx.SkyFx.day(mc, (float) e.getPartialTick()) * 0.9F;
                    float[] smoke = com.snowikss.fadedworld.client.fx.SkyFx.SMOKE;
                    e.setRed(net.minecraft.util.Mth.lerp(k, e.getRed(), smoke[0]));
                    e.setGreen(net.minecraft.util.Mth.lerp(k, e.getGreen(), smoke[1]));
                    e.setBlue(net.minecraft.util.Mth.lerp(k, e.getBlue(), smoke[2]));
                }
                float day = mc.level.getTimeOfDay((float) e.getPartialTick());
                float gold = Math.max(0, 1 - Math.abs(Math.min(Math.abs(day - 0.25F), Math.abs(day - 0.75F))) * 14) * (1 - mc.level.getRainLevel((float) e.getPartialTick()));
                e.setRed(Math.min(1, e.getRed() + 0.10F * gold));
                e.setGreen(Math.min(1, e.getGreen() + 0.035F * gold));
                e.setBlue(e.getBlue() * (1 - 0.12F * gold));
            }
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
            ClientState.reset();
            TaskHud.reset();
            QuestHud.reset();
            QuietView.reset();
        }
    }

    static void drawVignette(GuiGraphics g, int w, int h) {
        if (!WorldRenderer.holdingDarkLantern()) return;
        g.drawManaged(() -> closeIn(g, w, h, DarkLanternView.depth(Minecraft.getInstance().getFrameTime())));
    }

    /** Dark edges; while the holder is dissolved they close in and only the middle is left. */
    private static void closeIn(GuiGraphics g, int w, int h, float deep) {
        int band = (int) (Math.max(w, h) / 6 * (1 + deep * 0.9F));
        if (deep > 0) g.fill(0, 0, w, h, (int) (70 * deep) << 24 | 0x0A0414);
        for (int i = 0; i < band; i += 2) {
            int a = (int) ((150 + 40 * deep) * (1 - i / (float) band));
            int c = a << 24;
            g.fill(0, i, w, i + 2, c);
            g.fill(0, h - i - 2, w, h - i, c);
            g.fill(i, 0, i + 2, h, c);
            g.fill(w - i - 2, 0, w - i, h, c);
        }
    }

    private ClientEvents() {}
}
