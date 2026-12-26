package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Chests with loot of their own for every Keeper. The Lootr mod does it; its chest is placed directly, because a vanilla chest
 * turns into one only while its loot is still not rolled: a single setItem() on it rolls the loot, and then the first one takes all.
 */
public final class LootChests {
    private static final ResourceLocation LOOTR = new ResourceLocation("lootr", "lootr_chest");

    /** Without Lootr (a bare test world) it is an ordinary chest. */
    private static Block chest() {
        return ForgeRegistries.BLOCKS.containsKey(LOOTR) ? ForgeRegistries.BLOCKS.getValue(LOOTR) : Blocks.CHEST;
    }

    public static boolean place(ServerLevel l, BlockPos p, Direction facing, ResourceLocation table, long seed) {
        // The old chest goes away first: a new one gets a new identity, so everybody may open it again.
        if (l.getBlockEntity(p) != null) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        BlockState s = chest().defaultBlockState();
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) s = s.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        l.setBlock(p, s, 3);
        if (!(l.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c)) return false;
        c.setLootTable(table, seed);
        c.setChanged();
        return true;
    }

    /** Whether the loot waits for each player: a Lootr chest, or a chest nobody has rolled yet. */
    static boolean personal(ServerLevel l, BlockPos p) {
        return l.getBlockState(p).is(chest()) && l.getBlockEntity(p) != null && chest() != Blocks.CHEST;
    }

    static boolean unrolled(BlockEntity be) {
        CompoundTag t = be.saveWithoutMetadata();
        return t.contains("LootTable");
    }

    /** A note lies open on a lectern beside the chest, for everyone to read. */
    static void lectern(ServerLevel l, BlockPos chest, ItemStack book) {
        for (Direction d : new Direction[]{Direction.EAST, Direction.NORTH, Direction.WEST, Direction.SOUTH}) {
            BlockPos p = chest.relative(d);
            if (!l.getBlockState(p).isAir() || l.getBlockState(p.below()).isAir()) continue;
            l.setBlock(p, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, d.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST).setValue(LecternBlock.HAS_BOOK, true), 2);
            if (l.getBlockEntity(p) instanceof LecternBlockEntity be) be.setBook(book);
            return;
        }
        Block.popResource(l, chest.above(), book);
    }

    public static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s) && !s.isEmpty()) p.drop(s, false);
    }

    private LootChests() {}
}
