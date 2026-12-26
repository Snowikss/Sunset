package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModBlockEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** What is let down into the pool with a piece of midnight comes back as two. Only plain materials. */
public class NightPoolBlockEntity extends BlockEntity {
    private ItemStack in = ItemStack.EMPTY;
    private long ready;

    public NightPoolBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NIGHT_POOL.get(), pos, state);
    }

    private static final Set<Item> PLAIN = Set.of(Items.IRON_INGOT, Items.RAW_IRON, Items.GOLD_INGOT, Items.RAW_GOLD, Items.COPPER_INGOT, Items.RAW_COPPER, Items.COAL, Items.REDSTONE,
            Items.LAPIS_LAZULI, Items.QUARTZ, Items.GLOWSTONE_DUST, Items.LEATHER, Items.STRING, Items.GUNPOWDER, Items.BONE, Items.SLIME_BALL);

    /** How many of a thing it takes at once, 0 for what it does not take. */
    static int takes(ItemStack s) {
        if (s.hasTag()) return 0;
        if (PLAIN.contains(s.getItem())) return 8;
        if (s.is(ModItems.LIGHT_SHARD.get()) || s.is(ModItems.DARK_SHARD.get())) return 4;
        return s.is(Items.DIAMOND) || s.is(Items.EMERALD) ? 2 : 0;
    }

    private void fill(int k) {
        level.setBlock(worldPosition, getBlockState().setValue(NightBlocks.Pool.FILL, k), 3);
        setChanged();
    }

    void ripen() {
        if (!in.isEmpty() && level.getGameTime() >= ready && getBlockState().getValue(NightBlocks.Pool.FILL) == 1) {
            fill(2);
            level.playSound(null, worldPosition, ModSounds.WELL_BACK.get(), SoundSource.BLOCKS, 0.7F, 1.2F);
        }
    }

    /** Everything that lies in it now, doubled if it has lain long enough. */
    List<ItemStack> take() {
        List<ItemStack> out = new ArrayList<>();
        if (in.isEmpty()) return out;
        out.add(in.copy());
        if (level.getGameTime() >= ready) out.add(in.copy());
        in = ItemStack.EMPTY;
        setChanged();
        return out;
    }

    void put(ItemStack s, int ticks) {
        in = s;
        ready = level.getGameTime() + ticks;
        level.scheduleTick(worldPosition, getBlockState().getBlock(), ticks);
        fill(1);
    }

    void used(ServerPlayer p) {
        ripen();
        if (!in.isEmpty()) {
            long left = (ready - level.getGameTime()) / 20;
            if (left > 0) {
                p.displayClientMessage(LightFolk.quiet("Дна не видно. Ещё " + (left / 60) + ":" + String.format("%02d", left % 60) + "."), true);
                return;
            }
            for (ItemStack s : take()) if (!p.getInventory().add(s)) p.drop(s, false);
            level.playSound(null, worldPosition, ModSounds.PLUMB_FOUND.get(), SoundSource.BLOCKS, 0.8F, 1);
            fill(0);
            return;
        }
        ItemStack held = p.getMainHandItem();
        int n = Math.min(held.getCount(), takes(held));
        if (n == 0) {
            p.displayClientMessage(LightFolk.quiet(held.isEmpty() ? "Опусти сюда простой материал. Понадобится осколок полночи." : "Омут этого не держит. Ему нужны простые материалы."), true);
            return;
        }
        if (!p.isCreative()) {
            ItemStack price = find(p);
            if (price.isEmpty()) {
                p.displayClientMessage(LightFolk.quiet("Вода ждёт осколок полночи."), true);
                return;
            }
            price.shrink(1);
        }
        put(held.split(n), NightBlocks.Pool.TIME);
        level.playSound(null, worldPosition, ModSounds.WELL_DROP.get(), SoundSource.BLOCKS, 0.7F, 1.2F);
    }

    private static ItemStack find(ServerPlayer p) {
        if (p.getOffhandItem().is(ModItems.MIDNIGHT.get())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.MIDNIGHT.get())) return s;
        return ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        if (!in.isEmpty()) t.put("in", in.save(new CompoundTag()));
        t.putLong("ready", ready);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        in = ItemStack.of(t.getCompound("in"));
        ready = t.getLong("ready");
    }
}
