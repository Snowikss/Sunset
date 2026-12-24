package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Core Keys: at some ignitions the Core needs a Key. One lies at a guarded site in Darkness
 * (the Core shows the way with a pillar of light), or the Keepers forge one by hand in the Ember Forge.
 */
public final class CoreKeys {
    private static final Random RANDOM = new Random();
    private static final String[] DIRS = {"севере", "северо-востоке", "востоке", "юго-востоке", "юге", "юго-западе", "западе", "северо-западе"};

    public static int keysRequired(WorldState state) {
        int n = 0;
        for (Integer k : Config.KEY_STAGES.get()) if (k <= state.stage) n++;
        return n;
    }

    public static boolean keyNeeded(WorldState state) {
        return state.phase == Phase.GATHERING && state.keysInserted < keysRequired(state);
    }

    public static void everySecond(MinecraftServer server, WorldState state, ServerLevel level) {
        if (state.corePos == null) return;
        if (!keyNeeded(state)) return;
        if (state.keySite == null) {
            chooseSite(server, state, level);
            CoreManager.sayAll(server, "key.hint", Map.of());
            for (ServerPlayer p : server.getPlayerList().getPlayers()) sendHint(p, state);
            if (Config.DISCORD_SEALS.get()) Discord.send("🗝 Ядру нужен Ключ. Его место отмечено столбом света во Тьме.");
            state.addJournal("Ядру понадобился Ключ.");
        }
        if (!state.keySiteBuilt) tryBuild(level, state);
        BlockPos s = state.keySite;
        if (s == null) return;
        // Pillar of light the Core shows the way with.
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(s.getX(), p.getY(), s.getZ()) > 300 * 300) continue;
            for (int i = 0; i < 10; i++) {
                level.sendParticles(p, ParticleTypes.END_ROD, true, s.getX() + 0.5, s.getY() + 2 + i * 4 + RANDOM.nextDouble() * 4, s.getZ() + 0.5, 1, 0.1, 1.0, 0.1, 0.0);
            }
        }
        if (state.keySiteBuilt && !state.keyGuardSpawned) {
            for (ServerPlayer p : level.players()) {
                if (p.isCreative() || p.isSpectator()) continue;
                if (p.distanceToSqr(s.getX() + 0.5, s.getY(), s.getZ() + 0.5) < 14 * 14) {
                    state.keyGuardSpawned = true;
                    state.setDirty();
                    boolean solo = CoreManager.activePlayers(server, state).size() <= 1;
                    spawnGuard(level, state, s, ModEntities.WEEPER.get(), 0);
                    if (!solo) spawnGuard(level, state, s, ModEntities.WHISPERER.get(), Math.PI);
                    level.playSound(null, s, ModSounds.AMBUSH_BURST.get(), SoundSource.HOSTILE, 1.0F, 0.8F);
                    break;
                }
            }
        }
    }

    private static void chooseSite(MinecraftServer server, WorldState state, ServerLevel level) {
        boolean solo = CoreManager.activePlayers(server, state).size() <= 1;
        int beyond = Config.KEY_SITE_BEYOND.get();
        if (solo) beyond = Math.max(4, beyond / 2);
        double dist = Math.max(state.radius, state.targetRadius) + beyond;
        double a = DarknessWorldgen.hash(level.getSeed(), state.anchor().getX() + state.keysInserted * 31, 11, state.anchor().getZ()) * Math.PI * 2;
        int x = (int) Math.floor(state.corePos.getX() + 0.5 + Math.cos(a) * dist);
        int z = (int) Math.floor(state.corePos.getZ() + 0.5 + Math.sin(a) * dist);
        for (int i = 1; i < 14 && Holds.near(level, new BlockPos(x, 0, z), 8); i++) {
            x = (int) Math.floor(state.corePos.getX() + 0.5 + Math.cos(a + i * 0.45) * dist);
            z = (int) Math.floor(state.corePos.getZ() + 0.5 + Math.sin(a + i * 0.45) * dist);
        }
        state.keySite = new BlockPos(x, state.corePos.getY(), z);
        state.keySiteBuilt = false;
        state.keyGuardSpawned = false;
        state.setDirty();
    }

    /** Admin/test helper: place the next site now even if the Core does not need a Key yet. */
    public static void forceSite(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        chooseSite(server, state, level);
        tryBuild(level, state);
    }

    private static void tryBuild(ServerLevel level, WorldState state) {
        BlockPos p = state.keySite;
        if (p == null) return;
        if (!level.hasChunkAt(p.offset(-6, 0, -6)) || !level.hasChunkAt(p.offset(6, 0, 6))
                || !level.hasChunkAt(p.offset(-6, 0, 6)) || !level.hasChunkAt(p.offset(6, 0, -6))) return;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        BlockPos o = new BlockPos(p.getX(), y, p.getZ());
        Random rnd = new Random(level.getSeed() ^ (o.asLong() * 31));
        try {
            build(level, o, rnd);
            FadedWorld.LOGGER.info("Built Key site at {}", o);
        } catch (Exception e) {
            FadedWorld.LOGGER.error("Key site failed", e);
        }
        state.keySite = o;
        state.keySiteBuilt = true;
        state.setDirty();
    }

    private static void build(ServerLevel l, BlockPos o, Random rnd) {
        var stone = ModBlocks.SHADED_STONE.get().defaultBlockState();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > 3.6) continue;
                l.setBlock(o.offset(dx, -1, dz), rnd.nextFloat() < 0.75 ? stone : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 2);
                for (int d = 2; d <= 4; d++) {
                    BlockPos under = o.offset(dx, -d, dz);
                    if (l.getBlockState(under).isAir() || !l.getFluidState(under).isEmpty()) l.setBlock(under, stone, 2);
                }
                for (int dy = 0; dy <= 6; dy++) l.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        int[][] pillars = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}};
        for (int[] pc : pillars) {
            int h = 2 + rnd.nextInt(3);
            for (int dy = 0; dy < h; dy++) {
                l.setBlock(o.offset(pc[0], dy, pc[1]), dy == h - 1 && rnd.nextBoolean()
                        ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
                        : (rnd.nextFloat() < 0.3 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState(), 2);
            }
            if (rnd.nextBoolean()) {
                l.setBlock(o.offset(pc[0], h, pc[1]), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 2);
            }
        }
        l.setBlock(o.offset(0, -1, 0), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
        l.setBlock(o, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
        if (l.getBlockEntity(o) instanceof RandomizableContainerBlockEntity c) {
            c.setItem(13, new ItemStack(ModItems.CORE_KEY.get()));       // one Key for all; the loot is in the other chest
        }
        for (int i = 0; i < 5; i++) {
            BlockPos w = o.offset(rnd.nextInt(5) - 2, 0, rnd.nextInt(5) - 2);
            if (!w.equals(o)) l.setBlock(w, Blocks.COBWEB.defaultBlockState(), 2);
        }
        LootChests.place(l, o.offset(2, 0, 0), Direction.WEST, FadedWorld.id("chests/key_site"), rnd.nextLong());
    }

    private static <T extends DarkMonster> void spawnGuard(ServerLevel level, WorldState state, BlockPos site, EntityType<T> type, double angle) {
        double a = angle + RANDOM.nextDouble() * 1.2;
        int x = (int) Math.floor(site.getX() + Math.cos(a) * 5);
        int z = (int) Math.floor(site.getZ() + Math.sin(a) * 5);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        T mob = type.create(level);
        if (mob == null) return;
        BlockPos pos = new BlockPos(x, y, z);
        mob.moveTo(x + 0.5, y, z + 0.5, RANDOM.nextFloat() * 360F, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
        mob.applyDarknessStage(DarknessGrowth.stage(state) + 1);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x + 0.5, y + 1, z + 0.5, 30, 0.4, 1.0, 0.4, 0.02);
    }

    /** Right-click on the Core with a Key. */
    public static boolean tryInsert(ServerPlayer p, WorldState state, ItemStack stack) {
        if (!stack.is(ModItems.CORE_KEY.get())) return false;
        MinecraftServer server = p.server;
        if (!keyNeeded(state)) {
            p.displayClientMessage(Component.literal("Ядру пока не нужен Ключ. Сохрани его.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return true;
        }
        stack.shrink(1);
        state.keysInserted++;
        Quests.done(server, "key", "Ключ Ядра");
        state.keySite = null;
        state.keySiteBuilt = false;
        state.keyGuardSpawned = false;
        state.setDirty();
        ServerLevel level = server.overworld();
        BlockPos c = state.corePos;
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 120, 0.4, 2.5, 0.4, 0.15);
        level.sendParticles(ParticleTypes.FLASH, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.playSound(null, c, ModSounds.CORE_KEY.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, c, 30, 0);
        CoreManager.setGlow(level, state, 4);
        CoreManager.sayAll(server, "key.insert", Map.of("name", p.getGameProfile().getName()));
        state.addJournal(p.getGameProfile().getName() + " вставил Ключ Ядра (" + state.keysInserted + ").");
        if (Config.DISCORD_IGNITION.get()) Discord.send("🗝 " + p.getGameProfile().getName() + " вставил Ключ Ядра. Безопасная зона стала шире.");
        int safe = (int) CoreManager.safeRadius(state, state.radius);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            o.sendSystemMessage(Component.literal("Ключ Ядра вставлен. Безопасная зона теперь " + safe + " бл.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            if (state.keysInserted == 1) {
                o.sendSystemMessage(Component.literal("Открыта постройка: Сторожевая башня.").withStyle(ChatFormatting.GOLD));
            }
        }
        return true;
    }

    public static void sendHint(ServerPlayer p, WorldState state) {
        if (!keyNeeded(state)) return;
        if (state.keySite == null) {
            p.sendSystemMessage(Component.literal("Ядру нужен Ключ.").withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }
        double dx = state.keySite.getX() - state.corePos.getX(), dz = state.keySite.getZ() - state.corePos.getZ();
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        int idx = Math.floorMod((int) Math.round(deg / 45.0), 8);
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        p.sendSystemMessage(Component.literal("Ключ Ядра: на " + DIRS[idx] + ", ~" + dist + " бл. от Ядра, столб света во Тьме. "
                + "Без Фонаря Тьмы туда не пройти. Или выкуйте Ключ в Кузне.").withStyle(ChatFormatting.LIGHT_PURPLE).append(Quests.way("key")));
    }

    private CoreKeys() {}
}
