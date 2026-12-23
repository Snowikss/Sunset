package com.snowikss.fadedmarks;

import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(FadedMarks.MODID)
public final class FadedMarks {
    public static final String MODID = "fadedmarks";
    static final Logger LOG = LogUtils.getLogger();

    public FadedMarks() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        Watcher watcher = new Watcher();
        FMLJavaModLoadingContext.get().getModEventBus().addListener(watcher::keys);
        MinecraftForge.EVENT_BUS.register(watcher);
    }
}
