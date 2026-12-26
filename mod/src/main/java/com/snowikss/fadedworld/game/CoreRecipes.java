package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Core assembly: generators are not made on a crafting table. Throw the parts on the ground next to the Core
 * and it melts them together. Shared by server (assembly) and client (Keeper's Book shows these recipes).
 */
public final class CoreRecipes {
    public record Part(Supplier<Item> item, int count) {}

    public record Recipe(String id, Supplier<Item> result, int stage, List<Part> parts, String where) {}

    private static Part p(Supplier<Item> i, int n) {
        return new Part(i, n);
    }

    public static final List<Recipe> ALL = List.of(
            new Recipe("light_drill", () -> ModItems.LIGHT_DRILL.get(), 2, List.of(
                    p(() -> Items.IRON_PICKAXE, 1), p(() -> ModItems.LIGHT_BLOCK.get(), 1), p(() -> ModItems.LIGHT_SHARD.get(), 4), p(() -> Items.IRON_INGOT, 6)),
                    "Работает в безопасной зоне. Руды и Светлая смола."),
            new Recipe("shadow_mill", () -> ModItems.SHADOW_MILL.get(), 3, List.of(
                    p(() -> Items.GRINDSTONE, 1), p(() -> ModItems.DARK_SHARD.get(), 4), p(() -> Items.POLISHED_BLACKSTONE, 6), p(() -> Items.GOLD_INGOT, 2)),
                    "Работает между безопасной зоной и Стеной. То, что оставляют тени, и Пепельная нить."),
            new Recipe("dusk_crucible", () -> ModItems.DUSK_CRUCIBLE.get(), 3, List.of(
                    p(() -> Items.CAULDRON, 1), p(() -> ModItems.LIGHT_SHARD.get(), 2), p(() -> ModItems.DARK_SHARD.get(), 2), p(() -> ModItems.SMOLDERING_EMBER.get(), 4)),
                    "Ставь на границе безопасной зоны. Сумеречная пыль, быстрее всего на закате и рассвете."),
            new Recipe("crossroads_star", () -> ModItems.CROSSROADS_STAR.get(), 3, List.of(
                    p(() -> Items.COMPASS, 1), p(() -> ModItems.LIGHT_SHARD.get(), 4), p(() -> ModItems.DARK_SHARD.get(), 4), p(() -> ModItems.DUSK_DUST.get(), 6)),
                    "ПКМ: выбери ещё одну ветку Лучей, и она откроется целиком. Твой путь и открытые узлы останутся. Лучи на узлы нужны как обычно."),
            new Recipe("core_ember", () -> ModItems.CORE_EMBER.get(), 1, List.of(
                    p(() -> ModItems.SMOLDERING_EMBER.get(), 3), p(() -> Items.CAULDRON, 1), p(() -> ModItems.LIGHT_SHARD.get(), 1)),
                    "Только для Хранителя Ядра. Ставится за Стеной и горит три минуты: вокруг него можно стоять всем. Погасший зажигает другой игрок, отдав половину жизни."),
            new Recipe("star_collector", () -> ModItems.STAR_COLLECTOR.get(), 5, List.of(
                    p(() -> Items.SPYGLASS, 1), p(() -> ModItems.LUMEN_RESIN.get(), 6), p(() -> Items.AMETHYST_SHARD, 4), p(() -> Items.GOLD_BLOCK, 1)),
                    "Работает только ночью и под открытым небом. Звёздное стекло."),
            new Recipe("echo_resonator", () -> ModItems.ECHO_RESONATOR.get(), 6, List.of(
                    p(() -> Items.SCULK_SENSOR, 1), p(() -> ModItems.ASH_THREAD.get(), 6), p(() -> ModItems.STAR_GLASS.get(), 1), p(() -> Items.ECHO_SHARD, 1)),
                    "Работает только глубоко под землёй (ниже 0). Эхо-кристалл."));

    public static Recipe byResult(Item item) {
        for (Recipe r : ALL) if (r.result().get() == item) return r;
        return null;
    }

    // ------------------------------------------------------------------ server: assembly at the Core

    private static final Map<String, Integer> COOLDOWN = new HashMap<>();

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        ServerLevel level = server.overworld();
        BlockPos c = state.corePos;
        List<ItemEntity> near = level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(3.5));
        if (near.isEmpty()) return;
        for (Recipe r : ALL) {
            if (state.stage < r.stage()) continue;
            if (!has(near, r)) continue;
            for (Part part : r.parts()) take(near, part);
            ItemEntity out = new ItemEntity(level, c.getX() + 0.5, c.getY() + 1.6, c.getZ() + 0.5, new ItemStack(r.result().get()));
            out.setDeltaMovement(0, 0.25, 0);
            out.setGlowingTag(true);
            level.addFreshEntity(out);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), c.getX() + 0.5, c.getY() + 1.2, c.getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.08);
            level.playSound(null, c, ModSounds.MACHINE_ASSEMBLE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            Ambience.fx(level, FxPacket.Kind.LIGHT_RING, c, 6, 48);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < 32 * 32) {
                    Voices.sayTo(p, "core", r.result().get() instanceof CrossroadsStarItem ? "Держи. Теперь дорог больше одной." : "Я сплавил их. Поставь его там, где ему место.", 80);
                }
            }
            FadedWorld.LOGGER.info("Core assembled {}", r.id());
            return;
        }
        // Parts lying here but not enough of them: a gentle hint, at most once a minute.
        for (Recipe r : ALL) {
            if (state.stage < r.stage() || !anyPart(near, r)) continue;
            if (COOLDOWN.merge(r.id(), -1, Integer::sum) > 0) continue;
            COOLDOWN.put(r.id(), 60);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < 12 * 12) {
                    p.displayClientMessage(Component.literal("Ядру не хватает частей. Загляни в Книгу Хранителя (клавиша J).").withStyle(ChatFormatting.GRAY), true);
                }
            }
        }
    }

    private static int count(List<ItemEntity> near, Item item) {
        int n = 0;
        for (ItemEntity e : near) if (e.isAlive() && e.getItem().is(item)) n += e.getItem().getCount();
        return n;
    }

    private static boolean has(List<ItemEntity> near, Recipe r) {
        for (Part part : r.parts()) if (count(near, part.item().get()) < part.count()) return false;
        return true;
    }

    private static boolean anyPart(List<ItemEntity> near, Recipe r) {
        for (Part part : r.parts()) if (part.item().get() != Items.IRON_INGOT && count(near, part.item().get()) > 0) return true;
        return false;
    }

    private static void take(List<ItemEntity> near, Part part) {
        int left = part.count();
        for (ItemEntity e : new ArrayList<>(near)) {
            if (left <= 0) break;
            if (!e.isAlive() || !e.getItem().is(part.item().get())) continue;
            ItemStack s = e.getItem().copy();
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
            if (s.isEmpty()) e.discard();
            else e.setItem(s);
        }
    }

    /** Announce recipes that a new ignition just opened: the Core tells about them and they light up in the Book. */
    public static void onStageReached(MinecraftServer server, int stage) {
        for (Recipe r : ALL) {
            if (r.stage() != stage) continue;
            String name = new ItemStack(r.result().get()).getHoverName().getString();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Voices.sayTo(p, "core", "Теперь я могу сплавить " + name + ". Принеси части и брось их рядом со мной.", 120);
                p.sendSystemMessage(Component.literal("Новая запись в Книге Хранителя: " + name + " (клавиша J).").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    public static void clear() {
        COOLDOWN.clear();
    }

    private CoreRecipes() {}
}
