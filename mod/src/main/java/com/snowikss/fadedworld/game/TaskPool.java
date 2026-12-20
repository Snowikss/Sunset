package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** The resources the Core can ask for in chapter 1 (from the server config). */
public final class TaskPool {

    public record Entry(String key, double value, String category, String name) {
        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (key.startsWith("#")) {
                return stack.is(TagKey.create(Registries.ITEM, new ResourceLocation(key.substring(1))));
            }
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(key);
        }

        public List<Item> items() {
            List<Item> out = new ArrayList<>();
            if (key.startsWith("#")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, new ResourceLocation(key.substring(1)));
                BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach((Holder<Item> h) -> out.add(h.value()));
            } else {
                Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(key));
                if (item != Items.AIR) out.add(item);
            }
            return out;
        }

        /** How much the player has been dealing with this resource, by vanilla statistics. */
        public int activity(ServerPlayer player) {
            ServerStatsCounter stats = player.getStats();
            int sum = 0;
            for (Item item : items()) {
                sum += stats.getValue(Stats.ITEM_PICKED_UP.get(item));
                sum += stats.getValue(Stats.ITEM_CRAFTED.get(item));
                if (item instanceof BlockItem bi) {
                    sum += stats.getValue(Stats.BLOCK_MINED.get(bi.getBlock()));
                }
            }
            return sum;
        }
    }

    public static List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (String s : Config.TASK_POOL.get()) {
            String[] p = s.split("\\|");
            try {
                out.add(new Entry(p[0].trim(), Double.parseDouble(p[1].trim()), p[2].trim(), p[3].trim()));
            } catch (Exception e) {
                FadedWorld.LOGGER.warn("Bad task pool entry: {}", s);
            }
        }
        return out;
    }

    public static Entry byKey(String key) {
        for (Entry e : entries()) if (e.key.equals(key)) return e;
        return null;
    }

    public static Entry find(ItemStack stack) {
        for (Entry e : entries()) if (e.matches(stack)) return e;
        return null;
    }

    public static boolean isEmber(ItemStack stack) {
        return stack.is(ModItems.SMOLDERING_EMBER.get());
    }

    private TaskPool() {}
}
