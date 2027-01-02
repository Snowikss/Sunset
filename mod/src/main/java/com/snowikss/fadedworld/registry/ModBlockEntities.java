package com.snowikss.fadedworld.registry;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.CoreBlockEntity;
import com.snowikss.fadedworld.game.MachineBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, FadedWorld.MODID);

    public static final RegistryObject<BlockEntityType<CoreBlockEntity>> CORE = TYPES.register("core",
            () -> BlockEntityType.Builder.of(CoreBlockEntity::new, ModBlocks.CORE.get()).build(null));

    public static final RegistryObject<BlockEntityType<MachineBlockEntity>> MACHINE = TYPES.register("machine",
            () -> BlockEntityType.Builder.of(MachineBlockEntity::new, ModBlocks.LIGHT_DRILL.get(), ModBlocks.SHADOW_MILL.get(), ModBlocks.DUSK_CRUCIBLE.get(),
                    ModBlocks.STAR_COLLECTOR.get(), ModBlocks.ECHO_RESONATOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.snowikss.fadedworld.game.RiftBlockEntity>> RIFT = TYPES.register("rift",
            () -> BlockEntityType.Builder.of(com.snowikss.fadedworld.game.RiftBlockEntity::new, ModBlocks.RIFT.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.snowikss.fadedworld.game.NightPoolBlockEntity>> NIGHT_POOL = TYPES.register("night_pool",
            () -> BlockEntityType.Builder.of(com.snowikss.fadedworld.game.NightPoolBlockEntity::new, ModBlocks.NIGHT_POOL.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.snowikss.fadedworld.act1.CandleHouseBlock.Body>> CANDLE_HOUSE = TYPES.register("candle_house",
            () -> BlockEntityType.Builder.of(com.snowikss.fadedworld.act1.CandleHouseBlock.Body::new, ModBlocks.CANDLE_HOUSE.get()).build(null));

    private ModBlockEntities() {}
}
