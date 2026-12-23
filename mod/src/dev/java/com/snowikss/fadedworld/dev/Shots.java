package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.game.Companions;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.MachineBlock;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Only in runClient, never in the jar: opens a world, looks at every model in the real game, saves pictures and quits. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Shots {
    private interface Action {
        void run(ServerLevel level, ServerPlayer player, BlockPos core);
    }

    private record Shot(String name, int delay, Action action) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static final boolean ON = Boolean.getBoolean("fadedworld.shots");
    private static BlockPos core;
    private static boolean opened;
    private static int index = -1, wait;

    static {
        // A new world before the first touch: the nine blocks around the Core, Darkness right behind them.
        SHOTS.add(new Shot("prelude", 90, (l, p, c) -> {
            com.snowikss.fadedworld.data.WorldState s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
            FadedWorld.LOGGER.info("Prelude test: prelude {}, radius {}", s.prelude, s.radius);
            if (s.corePos == null || !s.prelude) return;
            p.setGameMode(GameType.SURVIVAL);
            com.snowikss.fadedworld.game.CoreManager.toPreludeSpot(p, s);
        }));
        for (int g = 0; g <= 4; g++) {
            int glow = g;
            SHOTS.add(new Shot("core" + g, 110, (l, p, c) -> {
                if (glow == 0) {
                    // the rest of the shots need the open circle
                    com.snowikss.fadedworld.data.WorldState s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
                    com.snowikss.fadedworld.game.CoreManager.reveal(l.getServer(), s);
                    s.radius = s.targetRadius;
                    p.setGameMode(GameType.SPECTATOR);
                }
                l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, glow), 3);
                p.connection.teleport(c.getX() + 3.5, c.getY() + 1.0, c.getZ() + 8.0, 158, glow < 2 ? 8 : -12);
            }));
        }
        SHOTS.add(new Shot("machines", 90, (l, p, c) -> {
            Block[] all = {ModBlocks.LIGHT_DRILL.get(), ModBlocks.SHADOW_MILL.get(), ModBlocks.DUSK_CRUCIBLE.get(), ModBlocks.STAR_COLLECTOR.get(), ModBlocks.ECHO_RESONATOR.get()};
            l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 1), 3);
            for (int i = 0; i < 5; i++) {
                l.setBlock(c.offset(i * 2 - 4, 0, 4), all[i].defaultBlockState().setValue(MachineBlock.WORKING, true).setValue(MachineBlock.LEVEL, 3), 3);
                show(l, c, i * 1.2 - 2.4, 0.2, new ItemStack(all[i]));
            }
            show(l, c, 3.6, 0.2, new ItemStack(ModBlocks.CORE.get()));
            Item[] made = {ModItems.LUMEN_RESIN.get(), ModItems.ASH_THREAD.get(), ModItems.DUSK_DUST.get(), ModItems.STAR_GLASS.get(), ModItems.ECHO_CRYSTAL.get(),
                    ModItems.CORE_LENS.get(), ModItems.DAWN_PRISM.get()};
            for (int i = 0; i < made.length; i++) show(l, c, i * 0.6 - 1.8, -0.2, new ItemStack(made[i]));
            l.setDayTime(6000);
            p.connection.teleport(c.getX() + 0.5, c.getY() + 0.9, c.getZ() + 9.5, 180, 20);
        }));
        for (int i = 0; i < 5; i++) {
            int x = i * 2 - 4;
            SHOTS.add(new Shot("machine" + i, 30, (l, p, c) -> {
                l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(20)).forEach(ItemEntity::discard);
                p.connection.teleport(c.getX() + x + 1.7, c.getY() + 0.1, c.getZ() + 6.6, 150, 24);
            }));
        }
        SHOTS.add(new Shot("weeper", 40, (l, p, c) -> mob(l, p, c, ModEntities.WEEPER.get())));
        SHOTS.add(new Shot("whisperer", 40, (l, p, c) -> mob(l, p, c, ModEntities.WHISPERER.get())));
        SHOTS.add(new Shot("echo", 40, (l, p, c) -> mob(l, p, c, ModEntities.SHADOW_ECHO.get())));
        SHOTS.add(new Shot("wisp", 40, (l, p, c) -> mob(l, p, c, ModEntities.EMBER_WISP.get())));
        SHOTS.add(new Shot("guardian", 40, (l, p, c) -> {
            if (mob(l, p, c, ModEntities.WEEPER.get()) instanceof WeeperEntity w) w.setGuardian(true);
        }));
        // The fight panel, drawn by the real HUD: mid-fight right after two shadows fell, the last ones of a big wave, the end.
        SHOTS.add(new Shot("fight", 14, (l, p, c) -> {
            fightScene(l, p, c, false);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().options.hideGui = false;
                com.snowikss.fadedworld.client.FightOverlay.demo("Осада Цитадели", 7, 12, false, 2);
            });
        }));
        SHOTS.add(new Shot("fight_glow", 30, (l, p, c) -> {
            fightScene(l, p, c, true);
            Minecraft.getInstance().execute(() -> com.snowikss.fadedworld.client.FightOverlay.demo("Осада Цитадели", 3, 12, true, 0));
        }));
        // Vanilla windows in the ash colours.
        SHOTS.add(new Shot("ui_inventory", 20, (l, p, c) -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            Item[] give = {ModItems.LIGHT_LANTERN.get(), ModItems.DARK_BLADE.get(), net.minecraft.world.item.Items.IRON_PICKAXE, ModItems.LIGHT_SHARD.get(),
                    ModItems.DARK_SHARD.get(), ModItems.SMOLDERING_EMBER.get(), net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.TORCH,
                    ModItems.LUMEN_RESIN.get(), ModItems.STAR_GLASS.get(), net.minecraft.world.item.Items.COBBLESTONE, ModItems.CORE_LENS.get()};
            for (int i = 0; i < give.length; i++) p.getInventory().setItem(i < 9 ? i : i + 9, new ItemStack(give[i], give[i].getMaxStackSize() > 1 ? 12 + i : 1));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
            com.snowikss.fadedworld.game.Relics.attach(p, new ItemStack(ModItems.RELIC_DUSK_EYE.get()), com.snowikss.fadedworld.game.Relics.Kind.DUSK_EYE);
            Minecraft.getInstance().execute(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.hideGui = false;
                if (mc.player != null) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            });
        }));
        SHOTS.add(new Shot("ui_crafting", 30, (l, p, c) -> {
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
            BlockPos at = c.offset(2, 0, 7);
            l.setBlock(at, net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
            l.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, l.getServer());
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().getToasts().clear();
                Minecraft.getInstance().gui.getChat().clearMessages(false);
            });
            p.openMenu(l.getBlockState(at).getMenuProvider(l, at));
            // The Light lantern recipe laid out: a nugget on top, shards around a lantern.
            Item shard = ModItems.LIGHT_SHARD.get();
            Item[] grid = {null, net.minecraft.world.item.Items.IRON_NUGGET, null, shard, net.minecraft.world.item.Items.LANTERN, shard, null, shard, null};
            for (int i = 0; i < 9; i++) if (grid[i] != null) p.containerMenu.getSlot(1 + i).set(new ItemStack(grid[i]));
            p.containerMenu.slotsChanged(p.containerMenu.getSlot(1).container);
            p.containerMenu.broadcastChanges();
        }));
        SHOTS.add(new Shot("ui_chest", 30, (l, p, c) -> {
            p.closeContainer();
            BlockPos at = c.offset(4, 0, 7);
            l.setBlock(at, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            if (l.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                Item[] loot = {ModItems.DUSK_DUST.get(), ModItems.ASH_THREAD.get(), net.minecraft.world.item.Items.RAW_IRON, net.minecraft.world.item.Items.COAL,
                        ModItems.ECHO_CRYSTAL.get(), net.minecraft.world.item.Items.BONE, net.minecraft.world.item.Items.STRING};
                for (int i = 0; i < loot.length; i++) chest.setItem(i * 3 + 1, new ItemStack(loot[i], 5 + i * 3));
                p.openMenu(chest);
            }
        }));
        SHOTS.add(new Shot("ui_furnace", 30, (l, p, c) -> {
            p.closeContainer();
            BlockPos at = c.offset(-2, 0, 7);
            l.setBlock(at, net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState(), 3);
            if (l.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.FurnaceBlockEntity f) {
                f.setItem(0, new ItemStack(net.minecraft.world.item.Items.RAW_IRON, 16));
                f.setItem(1, new ItemStack(net.minecraft.world.item.Items.COAL, 8));
                p.openMenu(f);
            }
        }));
        SHOTS.add(new Shot("fight_clear", 24, (l, p, c) -> {
            p.closeContainer();
            p.setGameMode(GameType.SPECTATOR);
            l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(30)).forEach(Mob::discard);
            Minecraft.getInstance().execute(() -> com.snowikss.fadedworld.client.FightOverlay.demo("Осада Цитадели", 0, 12, false, 1));
        }));
        SHOTS.add(new Shot("ui_brewing", 30, (l, p, c) -> station(l, p, c.offset(6, 0, 7), net.minecraft.world.level.block.Blocks.BREWING_STAND)));
        SHOTS.add(new Shot("ui_hopper", 30, (l, p, c) -> station(l, p, c.offset(8, 0, 7), net.minecraft.world.level.block.Blocks.HOPPER)));
        SHOTS.add(new Shot("ui_anvil", 30, (l, p, c) -> station(l, p, c.offset(10, 0, 7), net.minecraft.world.level.block.Blocks.ANVIL)));
        SHOTS.add(new Shot("ui_enchanting", 30, (l, p, c) -> {
            station(l, p, c.offset(12, 0, 7), net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE);
            p.containerMenu.getSlot(0).set(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            p.containerMenu.getSlot(1).set(new ItemStack(net.minecraft.world.item.Items.LAPIS_LAZULI, 3));
            p.containerMenu.slotsChanged(p.containerMenu.getSlot(0).container);
            p.containerMenu.broadcastChanges();
        }));
        SHOTS.add(new Shot("ui_stonecutter", 30, (l, p, c) -> {
            station(l, p, c.offset(14, 0, 7), net.minecraft.world.level.block.Blocks.STONECUTTER);
            p.containerMenu.getSlot(0).set(new ItemStack(net.minecraft.world.item.Items.STONE, 8));
            p.containerMenu.slotsChanged(p.containerMenu.getSlot(0).container);
            p.containerMenu.broadcastChanges();
        }));
        SHOTS.add(new Shot("ui_beacon", 30, (l, p, c) -> station(l, p, c.offset(16, 0, 7), net.minecraft.world.level.block.Blocks.BEACON)));
        SHOTS.add(new Shot("ui_inventory_clean", 40, (l, p, c) -> {
            p.closeContainer();
            p.setGameMode(GameType.SURVIVAL);
            Minecraft.getInstance().execute(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.getToasts().clear();
                mc.gui.getChat().clearMessages(false);
                if (mc.player != null) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            });
        }));
        SHOTS.add(new Shot("sky_sun", 40, (l, p, c) -> {
            p.closeContainer();
            p.setGameMode(GameType.SPECTATOR);
            l.setDayTime(2600);
            p.connection.teleport(c.getX() + 0.5, c.getY() + 40, c.getZ() + 0.5, -90F, -38F);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                Minecraft.getInstance().options.hideGui = true;
            });
        }));
        SHOTS.add(new Shot("fallen_body", 50, (l, p, c) -> {
            p.closeContainer();
            p.setGameMode(GameType.SURVIVAL);
            BlockPos at = c.offset(0, 0, -6);
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                l.setBlock(at.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int dy = 0; dy <= 5; dy++) l.setBlock(at.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            p.connection.teleport(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 55F);
            com.snowikss.fadedworld.game.Rescue.fall(p);
            Minecraft.getInstance().execute(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(null);
                mc.options.hideGui = true;
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            });
        }));
        SHOTS.add(new Shot("fallen_self", 20, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        })));
        // Digging beyond the Wall with a burning Dark lantern in the other hand must break the block (it used to restart).
        SHOTS.add(new Shot("mine_beyond", 330, (l, p, c) -> {
            p.closeContainer();
            com.snowikss.fadedworld.data.WorldState s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
            if (s.corePos == null) {
                FadedWorld.LOGGER.info("Mine test: skipped, no Core");
                return;
            }
            p.setGameMode(GameType.SURVIVAL);
            // Gear distortion (which used to restart digging) only runs from the tasks phase on.
            if (s.phase.ordinal() < com.snowikss.fadedworld.data.Phase.GATHERING.ordinal()) s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
            int x = s.corePos.getX() + (int) Math.ceil(s.radius) + 4, z = s.corePos.getZ();
            l.getChunk(x >> 4, z >> 4);
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos feet = new BlockPos(x, y, z);
            for (int dx = -1; dx <= 2; dx++) for (int dy = 0; dy <= 2; dy++) l.setBlock(feet.offset(dx, dy, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            for (int dx = -1; dx <= 2; dx++) l.setBlock(feet.offset(dx, -1, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            BlockPos target = feet.offset(1, 0, 0);
            l.setBlock(target, net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(), 3);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(ModItems.DARK_LANTERN.get()));
            p.connection.teleport(x + 0.5, y, z + 0.5, -90F, 35F);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                MINE = target;
                mineTicks = -40; // let the teleport settle
            });
        }));
        SHOTS.add(new Shot("rays", 30, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            com.snowikss.fadedworld.client.RaysScreen.rays = 5;
            com.snowikss.fadedworld.client.RaysScreen.rayClass = "light";
            com.snowikss.fadedworld.client.RaysScreen.NODES.clear();
            com.snowikss.fadedworld.client.RaysScreen.NODES.addAll(List.of("l1", "lm20", "l2", "lm31", "k1", "km20", "k2"));
            mc.setScreen(new com.snowikss.fadedworld.client.RaysScreen().select("lm30"));
        })));
        SHOTS.add(new Shot("ui_pause", 30, (l, p, c) -> Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)))));
    }

    private static void station(ServerLevel l, ServerPlayer p, BlockPos at, net.minecraft.world.level.block.Block block) {
        p.closeContainer();
        p.setGameMode(GameType.SURVIVAL);
        at = p.blockPosition().offset(0, 0, 2); // within reach, or the menu closes at once
        l.setBlock(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        l.setBlock(at, block.defaultBlockState(), 3);
        var mp = l.getBlockState(at).getMenuProvider(l, at);
        if (mp != null) p.openMenu(mp);
    }

    private static void fightScene(ServerLevel l, ServerPlayer p, BlockPos c, boolean glow) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(30)).forEach(Mob::discard);
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(30)).forEach(ItemEntity::discard);
        l.setDayTime(14000);
        // A low wall of blackstone, shadows behind it.
        for (int x = -5; x <= 5; x++) for (int y = 0; y < 3; y++) l.setBlock(c.offset(x, y, 2), net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
        int n = glow ? 3 : 5;
        for (int i = 0; i < n; i++) {
            Mob m = (i % 2 == 0 ? ModEntities.WHISPERER.get() : ModEntities.WEEPER.get()).create(l);
            if (m == null) continue;
            m.setNoAi(true);
            m.setPersistenceRequired();
            m.moveTo(c.getX() - 3.5 + i * (7.0 / Math.max(1, n - 1)), c.getY(), c.getZ() - 1.5 - (i % 2), 0, 0);
            if (glow) {
                m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 100000, 0, false, false));
                var team = l.getScoreboard().getPlayerTeam("fw_last_shadows");
                if (team == null) {
                    team = l.getScoreboard().addPlayerTeam("fw_last_shadows");
                    team.setColor(net.minecraft.ChatFormatting.GOLD);
                }
                l.getScoreboard().addPlayerToTeam(m.getScoreboardName(), team);
            }
            l.addFreshEntity(m);
        }
        p.connection.teleport(c.getX() + 0.5, c.getY() + 1.5, c.getZ() + 9.5, 180, 6);
    }

    private static void show(ServerLevel l, BlockPos c, double x, double y, ItemStack stack) {
        ItemEntity e = new ItemEntity(l, c.getX() + 0.5 + x, c.getY() + y, c.getZ() + 7, stack, 0, 0, 0);
        e.setNoGravity(true);
        e.setNeverPickUp();
        l.addFreshEntity(e);
    }

    private static Mob mob(ServerLevel l, ServerPlayer p, BlockPos c, EntityType<? extends Mob> type) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20)).forEach(Mob::discard);
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(20)).forEach(ItemEntity::discard);
        for (int i = 0; i < 5; i++) l.removeBlock(c.offset(i * 2 - 4, 0, 4), false);
        l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 1), 3);
        l.setBlock(c.offset(-3, 0, 6), ModBlocks.LIGHT_BLOCK.get().defaultBlockState(), 3);
        l.setDayTime(14000);
        Mob m = type.create(l);
        if (m == null) throw new IllegalStateException("cannot create " + type);
        boolean small = type == ModEntities.EMBER_WISP.get();
        m.setNoAi(true);
        m.setPersistenceRequired();
        m.moveTo(c.getX() + 0.5, c.getY() + (small ? 1.4 : 0), c.getZ() + (small ? 6.4 : 4.5), 0, 0);
        m.setYBodyRot(0);
        m.setYHeadRot(0);
        l.addFreshEntity(m);
        if (m instanceof EmberWisp w) {
            w.owner = p.getUUID();
            w.setWispLevel(4);
            w.pointAt = c.offset(0, 1, 6);      // hovers in front of the camera
            w.pointTicks = 100000;
            try {
                var field = Companions.class.getDeclaredField("WISPS");
                field.setAccessible(true);
                @SuppressWarnings("unchecked") var wisps = (java.util.Map<java.util.UUID, EmberWisp>) field.get(null);
                wisps.put(p.getUUID(), w);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
        p.connection.teleport(c.getX() + 0.5, c.getY() + 0.2, c.getZ() + 8.3, 180, 0);
        return m;
    }

    private static BlockPos MINE;
    private static int mineTicks;

    /** Holds the attack key on MINE like a player would, until the block breaks or time is up. */
    private static void mineStep(Minecraft mc) {
        if (MINE == null || mc.level == null || mc.player == null || mc.gameMode == null) return;
        if (++mineTicks <= 0) return;
        if (mc.level.getBlockState(MINE).isAir()) {
            FadedWorld.LOGGER.info("Mine test: broke the block beyond the Wall in {} ticks", mineTicks);
            MINE = null;
            return;
        }
        if (mineTicks > 280) {
            FadedWorld.LOGGER.info("Mine test: FAILED, block still there after {} ticks", mineTicks);
            MINE = null;
            return;
        }
        if (mineTicks == 1) mc.gameMode.startDestroyBlock(MINE, net.minecraft.core.Direction.WEST);
        else mc.gameMode.continueDestroyBlock(MINE, net.minecraft.core.Direction.WEST);
        mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        mineStep(mc);
        if (!opened) {
            if (!(mc.screen instanceof TitleScreen || mc.screen instanceof FadedTitleScreen)) return;
            opened = true;
            mc.createWorldOpenFlows().createFreshLevel("shots", new LevelSettings("shots", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT), WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions);
            return;
        }
        var server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) return;
        if (++wait < (index < 0 ? 100 : SHOTS.get(index).delay)) return;
        wait = 0;
        if (index < 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(50);
            mc.options.gamma().set(1.0);
            BlockPos at = mc.player.blockPosition();
            core = new BlockPos(at.getX(), 200, at.getZ());
            server.execute(() -> {
                ServerLevel l = server.overworld();
                l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                l.setDayTime(14000);
                for (BlockPos q : BlockPos.betweenClosed(core.offset(-10, -1, -10), core.offset(10, -1, 10))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
                server.getPlayerList().getPlayers().get(0).setGameMode(GameType.SPECTATOR);
            });
        } else {
            File dir = new File(mc.gameDirectory, "shots");
            dir.mkdirs();
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(new File(dir, SHOTS.get(index).name + ".png"));
                FadedWorld.LOGGER.info("Shot saved: {}", SHOTS.get(index).name);
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
        }
        if (++index >= SHOTS.size()) {
            FadedWorld.LOGGER.info("All shots saved");
            mc.stop();
            return;
        }
        Shot next = SHOTS.get(index);
        server.execute(() -> next.action.run(server.overworld(), server.getPlayerList().getPlayers().get(0), core));
    }

    private Shots() {}
}
