package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.CoreBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, FadedWorld.MODID);

    public static final RegistryObject<BlockEntityType<CoreBlockEntity>> CORE = TYPES.register("core",
            () -> BlockEntityType.Builder.of(CoreBlockEntity::new, ModBlocks.CORE.get()).build(null));

    private ModBlockEntities() {}
}
