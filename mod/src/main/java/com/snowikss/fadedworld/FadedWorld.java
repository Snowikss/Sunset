package com.snowikss.fadedworld;

import com.snowikss.fadedworld.registry.ModParticles;
import com.mojang.logging.LogUtils;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModBlockEntities;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(FadedWorld.MODID)
public class FadedWorld {
    public static final String MODID = "fadedworld";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FadedWorld() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.TYPES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        com.snowikss.fadedworld.registry.ModEffects.EFFECTS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        modBus.addListener(this::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::register);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
