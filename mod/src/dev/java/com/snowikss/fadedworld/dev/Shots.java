package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import com.snowikss.fadedworld.client.fx.ScreenFx;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.game.Companions;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.MachineBlock;
import com.snowikss.fadedworld.network.FxPacket;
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
import net.minecraft.world.phys.Vec3;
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

    private static void book(Item page) {
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.KeeperBookScreen(page)));
    }

    /** A row of frames instead of one picture: name -> what to do before each. Two ticks of the scene per frame. */
    private static final int FRAMES = 32;
    private static int frame;

    private static boolean film(String name) {
        return name.startsWith("film");
    }

    /** A Keeper's room: the small ones at the open door, or already sitting inside. */
    private static void room(ServerLevel l, ServerPlayer p, BlockPos c, boolean door) {
        BlockPos g = c.above(75);
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(80)).forEach(Mob::discard);
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-5, -1, -9), g.offset(5, 4, 5))) {
            int x = q.getX() - g.getX(), y = q.getY() - g.getY(), z = q.getZ() - g.getZ();
            boolean yard = z < -4, wall = !yard && (Math.abs(x) == 5 || z == -4 || z == 5);
            var b = y == -1 ? (yard ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS).defaultBlockState()
                    : yard ? air : y == 4 ? net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS.defaultBlockState()
                    : wall ? (Math.abs(x) == 2 && y == 1 && z == -4 ? net.minecraft.world.level.block.Blocks.GLASS : net.minecraft.world.level.block.Blocks.STRIPPED_SPRUCE_LOG).defaultBlockState() : air;
            l.setBlock(q, b, 2);
        }
        var d = net.minecraft.world.level.block.Blocks.SPRUCE_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, door);
        l.setBlock(g.offset(0, 0, -4), d, 2 | 16);
        l.setBlock(g.offset(0, 1, -4), d.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
        l.setBlock(g.offset(-4, 0, -3), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
        l.setBlock(g.offset(-3, 0, -3), net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
        for (int x : new int[]{-3, 3}) l.setBlock(g.offset(x, 3, -1), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 2);
        put(l, g.offset(3, 0, -3), "shelf", 3, 0);
        put(l, g.offset(4, 0, -3), "floor_lamp", 3, 0);
        put(l, g.offset(0, 0, 0), "tea_table", 3, 5);
        put(l, g.offset(-1, 0, -1), "armchair", 3, 5);
        put(l, g.offset(1, 0, -1), "sofa", 3, 5);
        put(l, g.offset(3, 0, 0), "rocking_horse", 2, 1);
        put(l, g.offset(-2, 0, 0), "stool", 1, 1);
        put(l, g.offset(-4, 0, 0), "daybed", 2, 3);
        put(l, g.offset(0, 0, 1), "rug", 3, 5);
        // kind, x, height, z, turn, mood
        double h = 5 / 16.0;
        double[][] folk = door ? new double[][]{{0, 0, 0, -5.2, 0, 11}, {4, -0.7, 0, -6.1, 0, 11}, {1, 0.7, 0, -6.2, 0, 11}}
                : new double[][]{{0, -1, h, -1, 0, 1}, {2, 1, h, -1, 0, 5}, {4, 3, 0.5, 0, 90, 1}, {7, -2.6, 0, -1.9, 170, 12}, {6, 2.1, 0, -2.2, 200, 12}};
        for (int i = 0; i < folk.length; i++) {
            double[] f = folk[i];
            var w = ModEntities.WARMLING.get().create(l);
            w.setNoAi(true);
            w.setKind((int) f[0]);
            w.setMood((int) f[5], 100000);
            if (door && i == 0) {
                w.setChoice(com.snowikss.fadedworld.entity.Warmling.MAY_WE_IN);
                w.setSpeech("Тук-тук. Можно?", 100000);
            }
            if (!door && i == 3) w.setSpeech("В таком сундуке можно жить втроём.", 100000);
            w.moveTo(g.getX() + 0.5 + f[1], g.getY() + f[2], g.getZ() + 0.5 + f[3], (float) f[4], 0);
            w.setYBodyRot((float) f[4]);
            w.setYHeadRot((float) f[4]);
            l.addFreshEntity(w);
        }
        if (door) {
            p.setGameMode(GameType.CREATIVE);
            p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 0.6, 180, 6);
        }
        else p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 4.2, 180, 17);
    }

    private static void put(ServerLevel l, BlockPos at, String name, int facing, int cloth) {
        var dirs = new net.minecraft.core.Direction[]{net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.SOUTH};
        l.setBlock(at, ModBlocks.GUEST.get(name).get().defaultBlockState().setValue(com.snowikss.fadedworld.game.GuestFurnitureBlock.FACING, dirs[facing])
                .setValue(com.snowikss.fadedworld.game.GuestFurnitureBlock.CLOTH, com.snowikss.fadedworld.game.GuestFurnitureBlock.Cloth.values()[cloth]), 2);
    }

    /** Words of the small ones: from arm's length, from afar, three at once, a question with a plate under the crosshair. */
    private static void speech(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        BlockPos g = c.above(75);
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(80)).forEach(Mob::discard);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-7, -1, -9), g.offset(7, 5, 9)))
            l.setBlock(q, (q.getY() < g.getY() ? net.minecraft.world.level.block.Blocks.SNOW_BLOCK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        String[] words = {"Темно... Нет, не бойся. Это хорошая темнота. В ней были дырочки, и оттуда светило.", "У костра вечер приходит раньше, чем темнеет.", "Этот пахнет вторником."};
        for (int i = 0; i < (view == 2 ? 3 : 1); i++) {
            var w = ModEntities.WARMLING.get().create(l);
            w.setNoAi(true);
            w.setKind(i);
            w.setSpeech(view == 3 ? "Тук-тук. Можно?" : words[i], 100000);
            if (view == 3) w.setChoice(com.snowikss.fadedworld.entity.Warmling.MAY_WE_IN);
            if (i == 1) w.setIcon(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARROT));
            w.moveTo(g.getX() + 0.5 + (i == 0 ? 0 : i * 2 - 3) * 0.9, g.getY(), g.getZ() + 0.5 - i * 0.4, 0, 0);
            w.setYBodyRot(0);
            w.setYHeadRot(0);
            l.addFreshEntity(w);
        }
        hold = () -> { };
        p.setGameMode(GameType.CREATIVE);
        double[][] from = {{0, 1.7, 28}, {0, 9, 4}, {0, 4, 14}, {0.25, 2.5, 5}};
        p.connection.teleport(g.getX() + 0.5 + from[view][0], g.getY(), g.getZ() + 0.5 + from[view][1], 180, (float) from[view][2]);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false);
    }

    /** The Core and its neighbours talk in their language. */
    private static void coreTalk(ServerLevel l, ServerPlayer p, BlockPos c) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(120)).forEach(Mob::discard);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-8, -1, -8), c.offset(8, 9, 10)))
            if (!q.equals(c)) l.setBlock(q, (q.getY() < c.getY() ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 2), 3);
        for (int i = 0; i < 4; i++) {
            var w = ModEntities.WARMLING.get().create(l);
            w.setNoAi(true);
            w.setKind(i);
            w.setMood(com.snowikss.fadedworld.entity.Warmling.SIT, 100000);
            if (i == 1) w.setSpeech("Ту ми эм?", 100000);
            double a = Math.PI * (0.05 + i * 0.3), x = Math.cos(a) * 3.4, z = Math.sin(a) * 3.4;
            float yaw = (float) Math.toDegrees(Math.atan2(-z, -x)) - 90;
            w.moveTo(c.getX() + 0.5 + x, c.getY(), c.getZ() + 0.5 + z, yaw, 0);
            w.setYBodyRot(yaw);
            w.setYHeadRot(yaw);
            l.addFreshEntity(w);
        }
        p.setGameMode(GameType.CREATIVE);
        p.connection.teleport(c.getX() + 0.5, c.getY(), c.getZ() + 9.0, 180, 2);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.options.hideGui = false;
            hold = () -> {
                // The pictures have a Core of their own, high above the real one.
                ClientState.hasCore = true;
                ClientState.core = c;
            };
            com.snowikss.fadedworld.client.ClientState.onSubtitle(new com.snowikss.fadedworld.network.SubtitlePacket(com.snowikss.fadedworld.game.CoreTalk.VOICE, "Ми ту-ту эм.", 390, ""));
        });
    }

    private static net.minecraft.client.player.RemotePlayer actor;

    private static void scold(ServerLevel l, ServerPlayer p, BlockPos c, boolean first, int gesture) {
        BlockPos g = c.above(30);
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(60)).forEach(Mob::discard);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, 8), g.offset(6, 2, 20))) l.setBlock(q, (q.getY() < g.getY() ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        for (int i = 0; i < 21; i++) {
            BlockPos q = g.offset(i % 7 - 3, 0, 10 + i / 7);
            l.setBlock(q.below(), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(), 2);
            l.setBlock(q, ((net.minecraft.world.level.block.CropBlock) net.minecraft.world.level.block.Blocks.CARROTS).getStateForAge(i == 17 ? 0 : 7), 2);
        }
        var w = ModEntities.WARMLING.get().create(l);
        w.setNoAi(true);
        w.setKind(4);
        w.setMood(gesture == 1 ? com.snowikss.fadedworld.entity.Warmling.SORRY : com.snowikss.fadedworld.entity.Warmling.PURR, 100000);
        if (gesture == 1) w.setSpeech(first ? "Прости... Она так пахла... Больше не буду..." : "Поймали... Я только подержать.", 100000);
        w.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 14.2, 0, 0);
        w.setYBodyRot(first ? 0 : -58);
        w.setYHeadRot(first ? 0 : -58);
        if (!first) w.moveTo(g.getX() - 0.3, g.getY(), g.getZ() + 14.5, -58, 0);
        if (gesture == 1 && !first) w.setIcon(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARROT));
        l.addFreshEntity(w);
        p.setGameMode(first ? GameType.CREATIVE : GameType.SPECTATOR);
        if (first) {
            p.getInventory().clearContent();
            p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 16.7, 180, 17);
        } else p.connection.teleport(g.getX() + 0.6, g.getY() - 0.5, g.getZ() + 17.9, 180, 0);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.getWindow().setWindowed(854, 480);
            mc.options.hideGui = !first;
            com.snowikss.fadedworld.client.DarkLanternView.shotHide = false;
            com.snowikss.fadedworld.client.Gestures.reset();
            com.snowikss.fadedworld.client.FightOverlay.reset();
            if (actor != null) actor.discard();
            com.snowikss.fadedworld.client.Gestures.frozen = 0;
            if (first) com.snowikss.fadedworld.client.Gestures.start(mc.player.getId(), gesture);
            else {
                actor = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(new java.util.UUID(3, 8), "Keeper"));
                actor.moveTo(g.getX() + 1.7, g.getY(), g.getZ() + 14.5, 90, 32);
                actor.setYBodyRot(90);
                actor.yBodyRotO = actor.yHeadRot = actor.yHeadRotO = 90;
                actor.setOldPosAndRot();
                mc.level.addPlayer(-77, actor);
                com.snowikss.fadedworld.client.Gestures.start(actor.getId(), gesture);
            }
        });
    }

    private record Shot(String name, int delay, Action action) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    /** Runs every client tick: keeps the client believing what the current picture needs. */
    private static Runnable hold = () -> { };
    private static final String[] NEWS = {"fight", "fight_far", "orders", "pin", "marks", "edge", "diary", "foes", "banner", "warning", "stool", "meal", "fire_day", "fire_dead", "fire_night", "end"};
    private static final int[] NEWS_WAIT = {200, 60, 30, 60, 60, 40, 30, 60, 50, 40, 150, 150, 80, 60, 80, 5};
    private static final boolean ON = !System.getProperty("fadedworld.shots", "").isEmpty();
    /** -Pshots=pack,garb takes only the pictures whose names begin so; for a look at one new thing (tools/shoot.sh). */
    private static final String ONLY = System.getProperty("fadedworld.shots", "true");
    private static BlockPos core;
    private static boolean opened;
    private static int index = -1, wait;

    static {
        // A new world before the first touch: the nine blocks around the Core, Darkness right behind them.
        SHOTS.add(new Shot("prelude", 90, (l, p, c) -> {
            com.snowikss.fadedworld.data.WorldState s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
            FadedWorld.LOGGER.info("Prelude test: prelude {}, radius {}", s.prelude, s.radius);
            Minecraft.getInstance().execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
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
        SHOTS.add(new Shot("walk", 345, Shots::walk));
        SHOTS.add(new Shot("weeper", 40, (l, p, c) -> mob(l, p, c, ModEntities.WEEPER.get())));
        SHOTS.add(new Shot("dustling", 40, (l, p, c) -> mob(l, p, c, ModEntities.DUSTLING.get())));
        SHOTS.add(new Shot("skulker", 40, (l, p, c) -> mob(l, p, c, ModEntities.SKULKER.get())));
        SHOTS.add(new Shot("sooter", 40, (l, p, c) -> mob(l, p, c, ModEntities.SOOTER.get())));
        SHOTS.add(new Shot("dustling_leap", 330, (l, p, c) -> fights(l, p, c, ModEntities.DUSTLING.get(), 9)));
        SHOTS.add(new Shot("skulker_bite", 330, (l, p, c) -> fights(l, p, c, ModEntities.SKULKER.get(), 9)));
        SHOTS.add(new Shot("sooter_shot", 330, (l, p, c) -> fights(l, p, c, ModEntities.SOOTER.get(), 12)));
        SHOTS.add(new Shot("knocker_poster", 70, Shots::knockerPoster));
        SHOTS.add(new Shot("siege_poster", 90, Shots::siegePoster));
        SHOTS.add(new Shot("knocker_met_early", 330, (l, p, c) -> knockerMet(l, p, c, 12)));
        SHOTS.add(new Shot("knocker_warning", 325, (l, p, c) -> knockerMet(l, p, c, 105)));
        SHOTS.add(new Shot("knocker_met_late", 70, (l, p, c) -> { }));
        SHOTS.add(new Shot("knocker_ceiling", 520, (l, p, c) -> knocker(l, p, c, 1)));
        SHOTS.add(new Shot("knocker_hole", 400, (l, p, c) -> knocker(l, p, c, 2)));
        SHOTS.add(new Shot("knocker_face", 680, (l, p, c) -> knocker(l, p, c, 0)));
        SHOTS.add(new Shot("knocker_fright", 100, (l, p, c) -> fright(p)));
        SHOTS.add(new Shot("glutton", 40, (l, p, c) -> {
            mob(l, p, c, ModEntities.GLUTTON.get());
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
        }));
        SHOTS.add(new Shot("glutton_slam", 330, Shots::slam));
        SHOTS.add(new Shot("might", 90, Shots::might));
        SHOTS.add(new Shot("folded_behind", 330, Shots::stalk));
        SHOTS.add(new Shot("folded_gone", 70, Shots::stalked));
        SHOTS.add(new Shot("guide", 40, (l, p, c) -> {
            var g = (com.snowikss.fadedworld.entity.GuideEntity) mob(l, p, c, ModEntities.GUIDE.get());
            for (int i = 0; i < 4; i++) g.light();
            p.connection.teleport(c.getX() + 3.0, c.getY() + 1.2, c.getZ() + 12.5, 160, -4);
        }));
        SHOTS.add(new Shot("candler", 40, (l, p, c) -> ((com.snowikss.fadedworld.entity.CandlerEntity) mob(l, p, c, ModEntities.CANDLER.get())).offer(true)));
        for (int k = 0; k < 4; k++) {
            int view = k;
            SHOTS.add(new Shot(new String[]{"surveyor", "surveyor_talk", "wonders", "wonder_door"}[k], 70, (l, p, c) -> outside(l, p, c, view)));
        }
        for (int k = 0; k < 6; k++) {
            int view = k;
            SHOTS.add(new Shot(new String[]{"kind_hillock", "kind_hillock_asleep", "kind_mender", "kind_mender_done", "kind_ray", "kind_ray_home"}[k], new int[]{60, 80, 110, 150, 60, 380}[k], (l, p, c) -> kind(l, p, c, view)));
        }
        for (int k = 0; k < 2; k++) {
            boolean dark = k == 1;
            SHOTS.add(new Shot(dark ? "fauna_dark" : "fauna_light", dark ? 170 : 90, (l, p, c) -> fauna(l, p, c, dark)));
        }
        SHOTS.add(new Shot("behind_far", 160, (l, p, c) -> behind(l, p, c, 0)));
        SHOTS.add(new Shot("behind_near", 12, (l, p, c) -> behind(l, p, c, 1)));
        SHOTS.add(new Shot("behind_gone", 60, (l, p, c) -> behind(l, p, c, 2)));
        SHOTS.add(new Shot("behind_menu", 30, (l, p, c) -> behind(l, p, c, 3)));
        for (int k = 0; k < NEWS.length; k++) {
            int view = k;
            SHOTS.add(new Shot("news_" + NEWS[k], NEWS_WAIT[k], (l, p, c) -> news(l, p, c, view)));
        }
        SHOTS.add(new Shot("plumb", 230, Shots::plumb));
        SHOTS.add(new Shot("plumb_dig", 70, Shots::plumbDig));
        SHOTS.add(new Shot("umbra", 80, (l, p, c) -> umbra(l, p, c, 0)));
        SHOTS.add(new Shot("umbra_deal", 130, (l, p, c) -> umbra(l, p, c, 1)));
        SHOTS.add(new Shot("guide_walk", 1050, Shots::follow));
        SHOTS.add(new Shot("beast_card", 90, (l, p, c) -> {
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false);
            enter(l, p, c, com.snowikss.fadedworld.game.Beasts.Kind.MOTH, 10, 10, 12, g -> l.setBlock(g.offset(6, 0, -4), ModBlocks.LURE_BOWL.get().defaultBlockState(), 3));
            com.snowikss.fadedworld.game.Scheduler.later(80, () -> FadedWorld.LOGGER.info("Beast test: music {}", com.snowikss.fadedworld.client.fx.Soundscape.playing()));
        }));
        SHOTS.add(new Shot("beast_moth", 440, Shots::mothHall));
        SHOTS.add(new Shot("beast_moth_end", 68, Shots::beastEnd));
        SHOTS.add(new Shot("beast_ringer", 760, Shots::ringerHall));
        SHOTS.add(new Shot("beast_toll", 420, Shots::ringerToll));
        SHOTS.add(new Shot("beast_ringer_end", 68, Shots::beastEnd));
        SHOTS.add(new Shot("candle_hands", 60, (l, p, c) -> com.snowikss.fadedworld.game.Scheduler.later(20, () -> {
            FadedWorld.LOGGER.info("Beast test: ringer gone {}", Shots.beast.isRemoved());
            l.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(Shots.hall).inflate(16)).forEach(ItemEntity::discard);
            p.getInventory().clearContent();
            p.removeAllEffects();
            ItemStack burnt = new ItemStack(ModItems.STRANGE_CANDLE.get());
            com.snowikss.fadedworld.game.StrangeCandleItem.set(burnt, 100, 60);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.STRANGE_CANDLE.get()));
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, burnt);
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false);
        })));
        SHOTS.add(new Shot("finale_place", 260, Shots::finalePlace));
        SHOTS.add(new Shot("finale_kneel", 620, Shots::finaleKneel));
        SHOTS.add(new Shot("finale_end", 420, Shots::finaleEnd));
        SHOTS.add(new Shot("whisperer", 40, (l, p, c) -> {
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
            p.getInventory().clearContent();
            p.setGameMode(GameType.SPECTATOR);
            mob(l, p, c, ModEntities.WHISPERER.get());
        }));
        SHOTS.add(new Shot("echo", 40, (l, p, c) -> mob(l, p, c, ModEntities.SHADOW_ECHO.get())));
        SHOTS.add(new Shot("wisp", 40, (l, p, c) -> mob(l, p, c, ModEntities.EMBER_WISP.get())));
        SHOTS.add(new Shot("life", 90, (l, p, c) -> {
            mob(l, p, c, ModEntities.WARMLING.get()).discard();
            l.setDayTime(12600);
            for (int i = 0; i < 8; i++) {
                var w = ModEntities.WARMLING.get().create(l);
                w.setNoAi(true);
                w.setKind(i);
                w.setMood(i % 5, 100000);
                w.moveTo(c.getX() - 1.6 + (i % 4) * 1.35, c.getY(), c.getZ() + 5.4 - (i / 4) * 1.5, 0, 0);
                w.setYBodyRot(0);
                w.setYHeadRot(0);
                if (i == 0 || i == 7) w.setGear(i == 0 ? 2 : 1);
                if (i == 5) w.setIcon(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE));
                if (i == 1) w.setSpeech("Этот пахнет вторником.", 100000);
                l.addFreshEntity(w);
            }
            for (int i = 0; i < 3; i++) l.setBlock(c.offset(i * 2 - 2, 0, 2), ModBlocks.WARM_NEST.get().defaultBlockState()
                    .setValue(com.snowikss.fadedworld.game.WarmNestBlock.STEP, i).setValue(com.snowikss.fadedworld.game.WarmNestBlock.LIT, i == 2)
                    .setValue(com.snowikss.fadedworld.game.WarmNestBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
            var b = ModEntities.ASH_BIRD.get().create(l);
            b.moveTo(c.getX() + 1.9, c.getY(), c.getZ() + 6.6, 30, 0);
            l.addFreshEntity(b);
            p.connection.teleport(c.getX() + 0.5, c.getY() + 0.4, c.getZ() + 10.2, 180, 8);
        }));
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
        SHOTS.add(new Shot("mine_words", 90, (l, p, c) -> {
            BlockPos m = c.below(40);
            for (BlockPos q : BlockPos.betweenClosed(m.offset(-2, -1, -9), m.offset(2, 3, 2))) {
                boolean in = Math.abs(q.getX() - m.getX()) < 2 && q.getY() >= m.getY() && q.getY() < m.getY() + 3 && q.getZ() < m.getZ() + 2 && q.getZ() > m.getZ() - 9;
                l.setBlock(q, (in ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), 2);
            }
            // This world has no hills: a stone far overhead, here and on four sides, stands for the ground.
            for (int[] o : new int[][]{{0, 0}, {16, 0}, {-16, 0}, {0, 16}, {0, -16}}) for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++)
                l.setBlock(m.offset(o[0] + x, 30, o[1] + z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            l.setBlock(m.offset(1, 0, -4), net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState(), 2);
            p.setGameMode(GameType.CREATIVE);
            p.connection.teleport(m.getX() + 0.5, m.getY(), m.getZ() + 0.5, 180, 4);
            com.snowikss.fadedworld.game.Scheduler.later(25, () -> com.snowikss.fadedworld.game.Depths.again(p));
            com.snowikss.fadedworld.game.Scheduler.later(70, () -> Minecraft.getInstance().execute(() ->
                    FadedWorld.LOGGER.info("Depths test: stone overhead {}", com.snowikss.fadedworld.client.fx.Soundscape.under())));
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
        // The three games play themselves; the next picture reports what the block gave.
        SHOTS.add(new Shot("game_forge", 70, (l, p, c) -> {
            BlockPos at = gameBlock(l, p, ModBlocks.EMBER_FORGE.get(), ItemStack.EMPTY);
            com.snowikss.fadedworld.data.WorldState.get(p.server).forgeLoads.put(at.asLong(), new int[]{12, 8, 4, 0});
            com.snowikss.fadedworld.game.MiniGames.start(p, com.snowikss.fadedworld.game.MiniGames.Kind.FORGE, at, true);
        }));
        SHOTS.add(new Shot("game_forge_end", 160, (l, p, c) -> { }));
        SHOTS.add(new Shot("game_still", 90, (l, p, c) -> {
            FadedWorld.LOGGER.info("Game test: forge keys {}, embers {}", got(l, p, ModItems.CORE_KEY.get()), got(l, p, ModItems.SMOLDERING_EMBER.get()));
            BlockPos at = gameBlock(l, p, ModBlocks.DISTILLER.get(), new ItemStack(ModItems.DARK_SHARD.get(), 9));
            com.snowikss.fadedworld.game.MiniGames.start(p, com.snowikss.fadedworld.game.MiniGames.Kind.STILL, at, true);
        }));
        SHOTS.add(new Shot("game_still_end", 170, (l, p, c) -> { }));
        SHOTS.add(new Shot("game_lens", 46, (l, p, c) -> {
            FadedWorld.LOGGER.info("Game test: still light {}, dark left {}", got(l, p, ModItems.LIGHT_SHARD.get()), got(l, p, ModItems.DARK_SHARD.get()));
            ItemStack pick = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
            com.snowikss.fadedworld.game.Distortion.set(pick, 70);
            BlockPos at = gameBlock(l, p, ModBlocks.CLEANSING_WORKSHOP.get(), pick);
            p.getInventory().setItem(9, new ItemStack(ModItems.LIGHT_SHARD.get(), 5));
            com.snowikss.fadedworld.game.MiniGames.start(p, com.snowikss.fadedworld.game.MiniGames.Kind.LENS, at, true);
        }));
        SHOTS.add(new Shot("game_lens_end", 330, (l, p, c) -> { }));
        SHOTS.add(new Shot("game_over", 10, (l, p, c) -> {
            FadedWorld.LOGGER.info("Game test: lens light left {}, distortion {}", got(l, p, ModItems.LIGHT_SHARD.get()), Math.round(com.snowikss.fadedworld.game.Distortion.get(p.getMainHandItem())));
            com.snowikss.fadedworld.client.MiniGameScreen.itself = false;
            p.getInventory().clearContent();
            l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12)).forEach(ItemEntity::discard);
        }));
        SHOTS.add(new Shot("ui_trade", 40, (l, p, c) -> {
            p.closeContainer();
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.COAL, 14));
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.RAW_IRON, 5));
            com.snowikss.fadedworld.game.Trades.sync(p, true);
        }));
        // The Core's task as the server really sends it; then the smallest interface with a fight on.
        // A line of the Core, half spoken: they must stand still and be readable.
        SHOTS.add(new Shot("subtitle_core", 50, (l, p, c) -> {
            p.closeContainer();
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                com.snowikss.fadedworld.client.ClientState.onSubtitle(new com.snowikss.fadedworld.network.SubtitlePacket(
                        "core", "Когда-то оно горело так ярко, что ночи были короче вздоха. Потом пришла Тьма.", 130, ""));
            });
        }));
        SHOTS.add(new Shot("task_hud", 60, (l, p, c) -> {
            p.closeContainer();
            var s = com.snowikss.fadedworld.data.WorldState.get(p.server);
            var r = s.player(p.getUUID());
            s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
            r.taskKey = "minecraft:charcoal";
            r.taskAmount = 32;
            r.taskDelivered = 12;
            r.concern = 30;
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.CHARCOAL, 9));
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
        }));
        SHOTS.add(new Shot("task_book", 20, (l, p, c) -> Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.KeeperBookScreen()))));
        // The pages of the materials; on the way the Echo crystal carries a real player home.
        SHOTS.add(new Shot("book_dust", 20, (l, p, c) -> {
            var core = com.snowikss.fadedworld.data.WorldState.get(p.server).corePos;
            Vec3 was = p.position();
            p.teleportTo(core.getX() + 14.5, core.getY() + 12, core.getZ() + 0.5);
            GameType mode = p.gameMode.getGameModeForPlayer();
            p.setGameMode(GameType.SURVIVAL);
            ItemStack echo = new ItemStack(ModItems.ECHO_CRYSTAL.get(), 2);
            echo.getItem().finishUsingItem(echo, l, p);
            FadedWorld.LOGGER.info("Echo test: near {}, spent {}", p.position().distanceTo(Vec3.atCenterOf(core)) < 9, 2 - echo.getCount());
            p.setGameMode(mode);
            p.teleportTo(was.x, was.y, was.z);
            book(ModItems.DUSK_DUST.get());
        }));
        SHOTS.add(new Shot("book_light", 20, (l, p, c) -> book(ModItems.LIGHT_SHARD.get())));
        SHOTS.add(new Shot("book_glass", 20, (l, p, c) -> book(ModItems.STAR_GLASS.get())));
        SHOTS.add(new Shot("book_lens", 20, (l, p, c) -> book(ModItems.CORE_LENS.get())));
        SHOTS.add(new Shot("task_small", 60, (l, p, c) -> {
            hold = () -> com.snowikss.fadedworld.client.FightOverlay.demo("Осада Цитадели", 7, 12, false, 0);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                Minecraft.getInstance().getWindow().setWindowed(640, 480);
            });
        }));
        SHOTS.add(new Shot("task_done", 60, (l, p, c) -> {
            hold = () -> { };
            var r = com.snowikss.fadedworld.data.WorldState.get(p.server).player(p.getUUID());
            r.taskDelivered = r.taskAmount;
            Minecraft.getInstance().execute(() -> {
                com.snowikss.fadedworld.client.FightOverlay.reset();
                Minecraft.getInstance().getWindow().setWindowed(854, 480);
            });
        }));
        // The goal of the Epoch: the real cards as they are after the third ignition.
        SHOTS.add(new Shot("path_screen", 40, (l, p, c) -> {
            var s = com.snowikss.fadedworld.data.WorldState.get(p.server);
            var phase = s.phase;
            int stage = s.stage, keys = s.keysInserted;
            s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
            s.stage = 3;
            s.keysInserted = 1;
            var cards = com.snowikss.fadedworld.game.Quests.list(p, s);
            s.phase = phase;
            s.stage = stage;
            s.keysInserted = keys;
            FadedWorld.LOGGER.info("Path test: {}", String.join(" ", cards.stream().filter(q -> q.look() >= com.snowikss.fadedworld.game.Quests.GOAL).map(q -> q.id() + ":" + q.look()).toList()));
            hold = () -> com.snowikss.fadedworld.client.QuestHud.onPacket(new com.snowikss.fadedworld.network.QuestsPacket("", "", cards));
            hold.run();
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.QuestScreen()));
        }));
        SHOTS.add(new Shot("path_hud", 40, (l, p, c) -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null))));
        // Quests: the real list with a real pin first, then a full one for the pictures.
        SHOTS.add(new Shot("quest_pin", 90, (l, p, c) -> {
            hold = () -> { };       // the cards of path_screen would hide the real list
            p.closeContainer();
            p.setGameMode(GameType.SPECTATOR);
            l.setDayTime(3000);
            p.connection.teleport(c.getX() + 0.5, c.getY() + 3, c.getZ() + 16.0, 165, 8);
            var s = com.snowikss.fadedworld.data.WorldState.get(p.server);
            s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
            p.getInventory().add(new ItemStack(ModItems.STRANGE_CANDLE.get()));
            com.snowikss.fadedworld.game.Quests.pin(p, "candle", false);
            com.snowikss.fadedworld.game.Scheduler.later(30, () -> {
                var seen = com.snowikss.fadedworld.client.QuestHud.state;
                var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                var full = quests(c, "k0");
                com.snowikss.fadedworld.network.QuestsPacket.encode(full, buf);
                boolean same = com.snowikss.fadedworld.network.QuestsPacket.decode(buf).equals(full);
                FadedWorld.LOGGER.info("Quest test: pinned {}, listed {}, packet {}", seen.pin(), seen.quests().stream().anyMatch(q -> q.id().equals("candle")), same);
                hold = () -> com.snowikss.fadedworld.client.QuestHud.onPacket(full);
            });
        }));
        SHOTS.add(new Shot("quest_screen", 40, (l, p, c) -> Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.QuestScreen()))));
        SHOTS.add(new Shot("quest_requests", 40, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            com.snowikss.fadedworld.client.QuestScreen.turn(1);
            Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.QuestScreen());
        })));
        SHOTS.add(new Shot("quest_needs", 40, (l, p, c) -> {
            hold = () -> com.snowikss.fadedworld.client.QuestHud.onPacket(quests(c, "village"));
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                Minecraft.getInstance().getWindow().setWindowed(1280, 720);
            });
        }));
        SHOTS.add(new Shot("quest_screen_big", 40, (l, p, c) -> Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.QuestScreen()))));
        // One more request than before: its banner flies in from above, over a real hotbar and a pinned card.
        SHOTS.add(new Shot("quest_new", 50, (l, p, c) -> {
            var full = quests(c, "k0");
            var more = new java.util.ArrayList<>(full.quests());
            more.add(new com.snowikss.fadedworld.game.Quests.Quest("k7", 1, 7, net.minecraft.world.item.Items.AIR, "Зорька", "«Там, внизу, темно и тихо...»", List.of(), "", null, 0));
            var next = new com.snowikss.fadedworld.network.QuestsPacket("k0", "", more);
            hold = () -> com.snowikss.fadedworld.client.QuestHud.onPacket(next);
            p.setGameMode(GameType.CREATIVE);
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
        }));
        SHOTS.add(new Shot("quest_end", 20, (l, p, c) -> {
            hold = () -> { };
            p.setGameMode(GameType.SPECTATOR);
            p.getInventory().clearContent();
            com.snowikss.fadedworld.game.Quests.pin(p, "", false);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                Minecraft.getInstance().getWindow().setWindowed(854, 480);
            });
        }));
        SHOTS.add(new Shot("sky_sun", 40, (l, p, c) -> {
            p.closeContainer();
            var ws = com.snowikss.fadedworld.data.WorldState.get(p.server);
            ws.phase = com.snowikss.fadedworld.data.Phase.DORMANT;
            ws.player(p.getUUID()).taskKey = "";
            ws.player(p.getUUID()).concern = 0;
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
            com.snowikss.fadedworld.client.RaysScreen.first = "light";
            com.snowikss.fadedworld.client.RaysScreen.garb = 3;
            mc.setScreen(new com.snowikss.fadedworld.client.RaysScreen().select("lm30"));
        })));
        SHOTS.add(new Shot("rays_sizes", 20, (l, p, c) -> Minecraft.getInstance().execute(Shots::raysSizes)));
        SHOTS.add(new Shot("rays_near", 20, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            // The same tree zoomed in, as a player sees it with the wheel.
            if (Minecraft.getInstance().screen instanceof com.snowikss.fadedworld.client.RaysScreen r) for (int i = 0; i < 5; i++) r.mouseScrolled(r.width * 0.36, r.height * 0.5, 1);
        })));
        // A Star has been used and waits for a path; then the path is open and its far nodes are not locked any more.
        SHOTS.add(new Shot("rays_star", 20, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            com.snowikss.fadedworld.client.RaysScreen.spare = 1;
            Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.RaysScreen().select("s4"));
        })));
        SHOTS.add(new Shot("rays_open", 20, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            com.snowikss.fadedworld.client.RaysScreen.spare = 0;
            com.snowikss.fadedworld.client.RaysScreen.OPENED.add("shadow");
            Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.RaysScreen());
        })));
        SHOTS.add(new Shot("rays_first", 20, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            com.snowikss.fadedworld.client.RaysScreen.OPENED.clear();
            com.snowikss.fadedworld.client.RaysScreen.NODES.clear();
            com.snowikss.fadedworld.client.RaysScreen.first = com.snowikss.fadedworld.client.RaysScreen.rayClass = "";
            Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.RaysScreen());
        })));
        SHOTS.add(new Shot("ore_guide", 30, (l, p, c) -> oreScene(l, p, c, 180)));
        SHOTS.add(new Shot("ore_arrow", 20, (l, p, c) -> oreScene(l, p, c, 70)));
        SHOTS.add(new Shot("wisp_gift", 30, (l, p, c) -> {
            if (mob(l, p, c, ModEntities.EMBER_WISP.get()) instanceof EmberWisp w) {
                w.pointAt = c.offset(0, 1, 6);
                w.setWispLevel(1);
                w.setLearned(0);
                w.setWear(1);
                w.carry(new ItemStack(net.minecraft.world.item.Items.OAK_LOG, 3));
            }
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
        }));
        // It watches real digging and chopping, fights and feels a lair; the next picture's start measures where it hung.
        SHOTS.add(new Shot("wisp_dig", 62, (l, p, c) -> workScene(l, p, c, false)));
        SHOTS.add(new Shot("wisp_chop", 75, (l, p, c) -> {
            moodReport(p, "dig");
            workScene(l, p, c, true);
        }));
        SHOTS.add(new Shot("wisp_fight", 58, (l, p, c) -> {
            moodReport(p, "chop");
            moodScene(l, p, c);
            Mob z = EntityType.ZOMBIE.create(l);
            if (z == null) return;
            z.setNoAi(true);
            z.moveTo(c.getX() + 5.5, c.getY(), c.getZ() + 7.5, 90, 0);
            z.setYHeadRot(90);
            l.addFreshEntity(z);
            z.setTarget(p);
            var r = com.snowikss.fadedworld.data.WorldState.get(l.getServer()).player(p.getUUID());
            r.hasWisp = true;
            r.wispXp = 30;
            r.wispNodes.add("balls");
        }));
        SHOTS.add(new Shot("wisp_lair", 90, (l, p, c) -> {
            moodReport(p, "fight");
            var r = com.snowikss.fadedworld.data.WorldState.get(l.getServer()).player(p.getUUID());
            FadedWorld.LOGGER.info("Bolt test: hits {}", r.wispUse.getOrDefault("balls", 0.0).intValue());
            r.hasWisp = false;
            r.wispNodes.remove("balls");
            moodScene(l, p, c);
            com.snowikss.fadedworld.game.LairSense.everywhere = true;
            Vec3 lair = Vec3.atCenterOf(c).add(30, 0, -14);
            com.snowikss.fadedworld.game.LairSense.SOURCES.add((level, at, reach) -> SHOTS.get(index).name.equals("wisp_lair") ? lair : null);
        }));
        // A whole errand in the real game: it flies to the beds, takes what is ripe, plants again and brings it home.
        SHOTS.add(new Shot("wisp_harvest", 34, (l, p, c) -> {
            moodScene(l, p, c);
            var wheat = (net.minecraft.world.level.block.CropBlock) net.minecraft.world.level.block.Blocks.WHEAT;
            for (int i = 0; i < 6; i++) {
                BlockPos bed = c.offset(4 + i % 3, 0, 6 + i / 3 * 2);
                l.setBlock(bed.below(), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), 2);
                // The big halls of the other shots hang above and shade this place: without a lamp of its own a bed stands on the
                // edge of the light a crop needs and drops out as soon as its neighbour changes. The lamp shines a moment later,
                // so the beds are put down without asking the neighbours (16).
                l.setBlock(bed.above(3), net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState(), 2);
                l.setBlock(bed, wheat.getStateForAge(i == 5 ? 3 : wheat.getMaxAge()), 2 | 16);
            }
            var r = com.snowikss.fadedworld.data.WorldState.get(l.getServer()).player(p.getUUID());
            r.hasWisp = true;
            r.wispNodes.add("fetch");
            p.getInventory().clearOrCountMatchingItems(s -> s.is(net.minecraft.world.item.Items.WHEAT), -1, p.inventoryMenu.getCraftSlots());
            Companions.order(p, "crop");
        }));
        SHOTS.add(new Shot("wisp_harvest_home", 200, (l, p, c) -> { }));
        // A plain right click: it comes up and answers, no screen opens.
        SHOTS.add(new Shot("wisp_pet", 26, (l, p, c) -> {
            harvestReport(l, p, c);
            moodScene(l, p, c);
            for (EmberWisp w : l.getEntitiesOfClass(EmberWisp.class, new net.minecraft.world.phys.AABB(c).inflate(16))) {
                w.tickCount = 200;
                w.setLearned(0);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.EMBER_MITT.get()));
                Companions.feedWisp(p, w, p.getMainHandItem());
            }
        }));
        // A talk with a neighbour: the light starts right before their face and has to go aside.
        SHOTS.add(new Shot("wisp_company", 50, (l, p, c) -> {
            moodReport(p, "pet");
            FadedWorld.LOGGER.info("Pet test: screen {}", Minecraft.getInstance().screen == null ? "none" : "opened");
            moodScene(l, p, c);
            Mob friend = ModEntities.STILLKIN.get().create(l);
            if (friend == null) throw new IllegalStateException("no neighbour");
            friend.setNoAi(true);
            friend.moveTo(c.getX() + 2.7, c.getY(), c.getZ() + 7.5, 90, 0);
            friend.setYBodyRot(90);
            friend.setYHeadRot(90);
            l.addFreshEntity(friend);
            for (EmberWisp w : l.getEntitiesOfClass(EmberWisp.class, new net.minecraft.world.phys.AABB(c).inflate(16))) {
                w.tickCount = 400;
                w.moveTo(c.getX() + 2.2, friend.getEyeY(), c.getZ() + 7.5);
            }
        }));
        SHOTS.add(new Shot("wisp_tree", 30, (l, p, c) -> {
            moodReport(p, "company");
            Minecraft.getInstance().execute(() -> {
            com.snowikss.fadedworld.client.WispTreeScreen.onState(new com.snowikss.fadedworld.network.WispPacket(4, 55, 2,
                    List.of("ore", "pull", "dash", "ward", "home"), List.of("ore", "dash"),
                    java.util.Map.of("ore", 20F, "pull", 60F, "dash", 11F, "ward", 5F, "home", 4F), 2, List.of("iron", "gold", "diamond", "shard"), 64, "", 0, 0));
            Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.WispTreeScreen().select("pull"));
            });
        }));
        // The trees of the classes. On each the key skill of the class is on the card, then a skill only this class has.
        for (String[] k : new String[][]{{"light", "k_light", "shield"}, {"shadow", "k_shadow", "glow"}, {"keeper", "k_keeper", "aura"}, {"binder", "k_binder", "grow"}}) {
            SHOTS.add(new Shot("wisp_tree_" + k[0], 30, (l, p, c) -> Minecraft.getInstance().execute(() -> {
                com.snowikss.fadedworld.client.WispTreeScreen.onState(new com.snowikss.fadedworld.network.WispPacket(4, 55, 2,
                        List.of("ore", "fetch", k[2]), List.of("ore"), java.util.Map.of("ore", 20F, "fetch", 60F, k[2], 11F), 0, List.of("iron", "gold"), 64, k[0], 0, 0));
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.WispTreeScreen().select(k[1]));
            })));
        }
        SHOTS.add(new Shot("wisp_menu", 30, (l, p, c) -> Minecraft.getInstance().execute(() -> {
            com.snowikss.fadedworld.client.ClientState.wispNodes = List.of("ore", "fetch", "home");
            com.snowikss.fadedworld.client.ClientState.wispKind = "keeper";
            Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.WispMenuScreen());
        })));
        // Up close it draws back and rams the foe; the hearts of its Keeper are in the flame of the violet one.
        SHOTS.add(new Shot("wisp_ram", 50, (l, p, c) -> {
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                com.snowikss.fadedworld.client.ClientState.wispKind = "";
                com.snowikss.fadedworld.client.WispGuard.show(com.snowikss.fadedworld.network.WispGuardPacket.SHIELD, 2, 200);
            });
            moodScene(l, p, c);
            Mob z = EntityType.ZOMBIE.create(l);
            if (z == null) return;
            z.setNoAi(true);
            z.setInvulnerable(false);
            z.moveTo(c.getX() + 4.0, c.getY(), c.getZ() + 7.5, 90, 0);
            z.setYHeadRot(90);
            l.addFreshEntity(z);
            z.setTarget(p);
            var r = com.snowikss.fadedworld.data.WorldState.get(l.getServer()).player(p.getUUID());
            r.hasWisp = true;
            r.wispXp = 30;
            r.wispNodes.add("ram");
        }));
        SHOTS.add(new Shot("wisp_ram_after", 40, (l, p, c) -> {
            var r = com.snowikss.fadedworld.data.WorldState.get(l.getServer()).player(p.getUUID());
            FadedWorld.LOGGER.info("Ram test: hits {}", r.wispUse.getOrDefault("ram", 0.0).intValue());
            r.wispNodes.remove("ram");
            r.hasWisp = false;
            moodScene(l, p, c);
        }));
        SHOTS.add(new Shot("ui_pause", 30, (l, p, c) -> Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)))));
        SHOTS.add(new Shot("fx_ignition", 80, (l, p, c) -> {
            com.snowikss.fadedworld.game.Rescue.release(p);
            p.setGameMode(GameType.SPECTATOR);
            l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20)).forEach(Mob::discard);
            l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 3), 3);
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, 0, -4), c.offset(10, 8, 6))) if (!q.equals(c)) l.removeBlock(q, false);     // the stone of the ore pictures
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
            l.setDayTime(18000);
            p.connection.teleport(c.getX() + 2.5, c.getY() + 0.3, c.getZ() + 18.0, 176, -22);
            hold = () -> world(c, 60, true);
        }));
        SHOTS.add(new Shot("fx_wave", 24, (l, p, c) -> {
            p.connection.teleport(c.getX() + 2.5, c.getY() + 5, c.getZ() + 18.0, 176, 8);
            Minecraft.getInstance().execute(() -> ScreenFx.onFx(new FxPacket(FxPacket.Kind.LIGHT_WAVE, c, 40)));
        }));
        // The closing scene of an ignition, moment by moment, with the flying camera. The flash comes 240 ticks after the start.
        SHOTS.add(new Shot("cinema_1", 75, (l, p, c) -> {
            p.setGameMode(GameType.CREATIVE);
            p.connection.teleport(c.getX() + 1.5, c.getY(), c.getZ() + 9.0, 176, -8);
            hold = () -> cinema(c, 19, true);
            com.snowikss.fadedworld.game.Ambience.fx(l, FxPacket.Kind.CHARGE, c, 240, 0);
            com.snowikss.fadedworld.game.Cinema.play(List.of(p), "ignition", c, 370);
        }));
        SHOTS.add(new Shot("cinema_2", 100, (l, p, c) -> { }));
        SHOTS.add(new Shot("cinema_3", 42, (l, p, c) -> { }));
        SHOTS.add(new Shot("cinema_4", 8, (l, p, c) -> {
            FadedWorld.LOGGER.info("Cinema test: watching {}, safe {}, hurt {}", com.snowikss.fadedworld.game.Cinema.watching(p), com.snowikss.fadedworld.game.Cinema.safe(p),
                    p.hurt(p.damageSources().starve(), 1));
            hold = () -> cinema(c, 34, false);
            l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 4), 3);
            com.snowikss.fadedworld.game.Ambience.fx(l, FxPacket.Kind.LIGHT_WAVE, c, 46, 0);
        }));
        SHOTS.add(new Shot("cinema_5", 45, (l, p, c) -> { }));
        SHOTS.add(new Shot("cinema_end", 130, (l, p, c) -> { }));
        SHOTS.add(new Shot("prologue_1", 60, (l, p, c) -> {
            FadedWorld.LOGGER.info("Cinema test: camera back {}, watching {}", Minecraft.getInstance().getCameraEntity() == Minecraft.getInstance().player,
                    com.snowikss.fadedworld.game.Cinema.watching(p));
            l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 0), 3);
            l.setDayTime(3000);
            hold = () -> cinema(c, 1.6F, false);
            com.snowikss.fadedworld.game.Cinema.play(List.of(p), "prologue", c, 560);
        }));
        SHOTS.add(new Shot("prologue_2", 200, (l, p, c) -> { }));
        SHOTS.add(new Shot("prologue_3", 180, (l, p, c) -> { }));
        SHOTS.add(new Shot("reveal_1", 45, (l, p, c) -> {
            hold = () -> cinema(c, Math.min(18, ClientState.radius + 0.1F), false);
            com.snowikss.fadedworld.game.Cinema.play(List.of(p), "reveal", c, 300);
        }));
        SHOTS.add(new Shot("reveal_2", 130, (l, p, c) -> {
            l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 1), 3);
            Minecraft.getInstance().execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
            com.snowikss.fadedworld.game.Cinema.play(List.of(p), "reveal", c, 300);
        }));
        SHOTS.add(new Shot("wall_out", 60, (l, p, c) -> {
            Minecraft.getInstance().execute(() -> {
                com.snowikss.fadedworld.client.fx.Cinema.stop();
                Minecraft.getInstance().options.hideGui = true;
            });
            p.setGameMode(GameType.SPECTATOR);
            l.setDayTime(13200);
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-14, -1, 10), c.offset(14, -1, 34))) l.setBlock(q, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            mob(l, p, c, ModEntities.WEEPER.get()).moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 20.0, 180, 0);
            p.connection.teleport(c.getX() - 2.5, c.getY() + 0.3, c.getZ() + 10.5, -16, -4);
            hold = () -> world(c, 19, false);
            Minecraft.getInstance().execute(() -> ScreenFx.onFx(new FxPacket(FxPacket.Kind.WALL_STIR, c.offset(0, 0, 19), 8)));
        }));
        // The living surface of the Wall from near, by day.
        for (int k = 0; k < 4; k++) {
            int n = k;
            SHOTS.add(new Shot("wall_near" + n, n == 0 ? 90 : 60, (l, p, c) -> {
                l.setDayTime(5000);
                l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40)).forEach(Mob::discard);
                double back = n < 2 ? 7 : n == 2 ? 1.5 : 6;
                p.connection.teleport(c.getX() + 0.5, c.getY() + 0.1, c.getZ() + 0.5 + 19 - back, n == 3 ? 30 : 0, n == 3 ? -20 : -4);
                hold = () -> world(c, 19, false);
                if (n == 1) Minecraft.getInstance().execute(() -> com.snowikss.fadedworld.client.fx.WallLife.show(Math.PI / 2 - 0.16, 100));
                if (n == 2) FadedWorld.LOGGER.info("Wall test: somebody seen {}", com.snowikss.fadedworld.client.fx.WallLife.seen());
            }));
        }
        // A torn place in the Wall with a way to something behind it: from afar, from near, on the way, and back from the Darkness.
        for (int k = 0; k < 4; k++) {
            int n = k;
            SHOTS.add(new Shot("tear_" + n, n == 0 ? 120 : 60, (l, p, c) -> {
                l.setDayTime(n == 1 ? 14000 : 5000);
                if (n == 0) for (BlockPos q : BlockPos.betweenClosed(c.offset(-14, -1, 34), c.offset(14, -1, 60))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
                double at = 19 + new double[]{-11, -5, 2.5, 13}[n];
                p.connection.teleport(c.getX() + (n == 0 ? 3.5 : 0.8), c.getY() + 0.1, c.getZ() + 0.5 + at, n == 3 ? 180 : n == 0 ? 14 : 4, -4);
                hold = () -> {
                    world(c, 19, false);
                    com.snowikss.fadedworld.client.fx.WallTear.set(List.of(new com.snowikss.fadedworld.network.PassagePacket.Tear(c.getX() + 0.5F, c.getZ() + 40.5F, 13, 2.6F)));
                };
            }));
        }
        // From the Darkness the same Wall is a curtain of light.
        for (int k = 0; k < 2; k++) {
            int n = k;
            SHOTS.add(new Shot("wall_light" + n, 60, (l, p, c) -> {
                p.connection.teleport(c.getX() + 0.5, c.getY() + (n == 0 ? 0.3 : 3), c.getZ() + 0.5 + (n == 0 ? 31 : 48), 180, -4);
                hold = () -> world(c, 19, false);
            }));
        }
        SHOTS.add(new Shot("fx_aurora", 140, (l, p, c) -> {
            p.connection.teleport(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 9.0, 225, -26);
            hold = () -> world(c, 90, false);
        }));
        SHOTS.add(new Shot("fx_thread", 60, (l, p, c) -> {
            l.setDayTime(13500);
            p.connection.teleport(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 9.0, 180, 4);
            hold = () -> {
                world(c, 90, false);
                com.snowikss.fadedworld.client.fx.PartnerThread.demo = net.minecraft.world.phys.Vec3.atCenterOf(c.offset(5, 1, 0));
            };
        }));
        SHOTS.add(new Shot("fx_dark", 200, (l, p, c) -> {
            l.setDayTime(6000);
            p.connection.teleport(c.getX() + 6, c.getY() + 0.5, c.getZ() + 8.5, 145, -6);
            com.snowikss.fadedworld.client.fx.PartnerThread.demo = null;
            hold = () -> world(c.offset(60, 0, 60), 20, false);
        }));
        SHOTS.add(new Shot("fx_sky_dark", 40, (l, p, c) -> {
            com.snowikss.fadedworld.client.fx.SkyFx.demoWatchers = true;
            p.connection.teleport(c.getX() + 6, c.getY() + 0.5, c.getZ() + 8.5, 0, -16);
        }));
        // Last, because it moves the edge of the light far away: a small village by day, as a Keeper would see it.
        SHOTS.add(new Shot("village", 120, (l, p, c) -> {
            hold = () -> { };
            com.snowikss.fadedworld.client.fx.SkyFx.demoWatchers = false;
            mob(l, p, c, ModEntities.WARMLING.get()).discard();
            l.setDayTime(3000);
            var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
            s.radius = s.targetRadius = 90;
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                com.snowikss.fadedworld.client.ClientState.shownRadius = com.snowikss.fadedworld.client.ClientState.radius = 90;
                mc.getWindow().setWindowed(1280, 720);
            });
            BlockPos g = c.above(30);
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-24, -1, -26), g.offset(24, -1, 15))) {
                l.setBlock(q, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                int h = Math.floorMod(q.getX() * 31 + q.getZ() * 17 + q.getX() * q.getZ(), 29);
                if (h < 5) l.setBlock(q.above(), (h == 0 ? net.minecraft.world.level.block.Blocks.DANDELION : h == 1 ? net.minecraft.world.level.block.Blocks.POPPY
                        : net.minecraft.world.level.block.Blocks.GRASS).defaultBlockState(), 2);
            }
            // fire, table, kitchen, forge, well, stall, garden, birds, laundry
            int[][] at = {{0, -1, 3}, {2, -6, 1}, {4, -6, -4}, {3, 5, -1}, {1, 0, -7}, {5, 9, -7}, {6, -12, -2}, {7, 5, -11}, {8, -3, -11}};
            for (int[] a : at) {
                BlockPos b = g.offset(a[1], 0, a[2]);
                BlockPos.betweenClosed(b.offset(-3, 0, -3), b.offset(3, 0, 3)).forEach(q -> l.removeBlock(q, false));
            }
            for (int[] a : at) com.snowikss.fadedworld.game.Village.raise(l, a[0], g.offset(a[1], 0, a[2]), net.minecraft.core.Direction.SOUTH,
                    "minecraft:cobblestone", "minecraft:spruce_planks", "minecraft:spruce_log");
            int[][] homes = {{3, 5}, {-3, -7}, {3, -5}, {8, 2}};
            for (int[] h : homes) l.setBlock(g.offset(h[0], 0, h[1]), ModBlocks.WARM_NEST.get().defaultBlockState().setValue(com.snowikss.fadedworld.game.WarmNestBlock.STEP, 2)
                    .setValue(com.snowikss.fadedworld.game.WarmNestBlock.LIT, true).setValue(com.snowikss.fadedworld.game.WarmNestBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
            // kind, x, height, z, turn, mood
            double s5 = 5 / 16.0;
            double[][] folk = {{0, 1.9, 0, 5.8, 20, 0}, {3, -3, s5, 2, -90, 1}, {1, -2, s5, 1, -30, 1}, {6, 1, s5, 2, 70, 1}, {2, -5.6, 0, -3, 0, 0}, {4, 3, 0, 1.6, 0, 2}, {7, 4, 0, -1, -60, 0}, {5, -7, s5, 0, 0, 1}};
            for (double[] f : folk) {
                var w = ModEntities.WARMLING.get().create(l);
                w.setNoAi(true);
                w.setKind((int) f[0]);
                w.setMood((int) f[5], 100000);
                w.moveTo(g.getX() + 0.5 + f[1], g.getY() + f[2], g.getZ() + 0.5 + f[3], (float) f[4], 0);
                w.setYBodyRot((float) f[4]);
                w.setYHeadRot((float) f[4]);
                l.addFreshEntity(w);
            }
            p.connection.teleport(g.getX() + 0.5, g.getY() + 1.6, g.getZ() + 10.6, 180, 14);
        }));
        SHOTS.add(new Shot("guests", 100, (l, p, c) -> room(l, p, c, true)));
        SHOTS.add(new Shot("core_talk", 60, Shots::coreTalk));
        for (int k = 0; k < 4; k++) {
            int view = k;
            SHOTS.add(new Shot("speech_" + new String[]{"near", "far", "crowd", "ask"}[k], 60, (l, p, c) -> speech(l, p, c, view)));
        }
        SHOTS.add(new Shot("furniture", 100, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            room(l, p, c, false);
        }));
        for (int k = 0; k < 3; k++) {
            int view = k;
            SHOTS.add(new Shot("quiet_" + k, k == 0 ? 160 : 60, (l, p, c) -> quiet(l, p, view)));
        }
        SHOTS.add(new Shot("blight_0", 260, (l, p, c) -> sickLand(l, p, 0)));
        SHOTS.add(new Shot("blight_1", 80, (l, p, c) -> sickLand(l, p, 1)));
        SHOTS.add(new Shot("quiet_near", 60, (l, p, c) -> {
            var all = l.getEntitiesOfClass(com.snowikss.fadedworld.entity.Stillkin.class, p.getBoundingBox().inflate(60));
            if (all.isEmpty()) throw new IllegalStateException("nobody in the quiet place");
            var k = all.get(0);
            k.setPose(com.snowikss.fadedworld.entity.Stillkin.CALM, 100000);
            Vec3 way = Vec3.directionFromRotation(0, k.getYRot() + 24);
            p.connection.teleport(k.getX() + way.x * 3.6, k.getY() - 0.1, k.getZ() + way.z * 3.6, k.getYRot() + 24 + 180, 2);
        }));
        SHOTS.add(new Shot("quiet_enter", 50, (l, p, c) -> quietCards(0)));
        SHOTS.add(new Shot("quiet_offer", 20, (l, p, c) -> quietCards(1)));
        SHOTS.add(new Shot("quiet_deal", 20, (l, p, c) -> quietCards(2)));
        SHOTS.add(new Shot("quiet_trunk", 20, (l, p, c) -> quietCards(3)));
        SHOTS.add(new Shot("lantern_shade", 60, (l, p, c) -> darkLantern(l, p, c, false)));
        SHOTS.add(new Shot("lantern_hide", 60, (l, p, c) -> darkLantern(l, p, c, true)));
        SHOTS.add(new Shot("film_scold", 80, (l, p, c) -> scold(l, p, c, false, 1)));
        SHOTS.add(new Shot("film_scold_own", 80, (l, p, c) -> scold(l, p, c, true, 1)));
        SHOTS.add(new Shot("film_pet_own", 80, (l, p, c) -> scold(l, p, c, true, 0)));
        // Both lanterns in the hands, every state in the slots, the three beacons on the ground, one of each dropped.
        for (int k = 0; k < 2; k++) {
            boolean front = k == 1;
            SHOTS.add(new Shot(front ? "lanterns_carried" : "lanterns", 90, (l, p, c) -> lanterns(l, p, c, front)));
        }
        // Both armours from the front and the back with their weapons, then the hand and the slots.
        SHOTS.add(new Shot("shard_dawn", 80, (l, p, c) -> shardGear(l, p, c, 0, 1)));
        SHOTS.add(new Shot("shard_dusk", 50, (l, p, c) -> shardGear(l, p, c, 1, 1)));
        SHOTS.add(new Shot("shard_dusk_back", 50, (l, p, c) -> shardGear(l, p, c, 1, 2)));
        SHOTS.add(new Shot("shard_hand", 50, (l, p, c) -> shardGear(l, p, c, 0, 0)));
        SHOTS.add(new Shot("shard_hand_dark", 50, (l, p, c) -> shardGear(l, p, c, 1, 0)));
        SHOTS.add(new Shot("shard_bag", 50, (l, p, c) -> shardGear(l, p, c, 1, 3)));
        SHOTS.add(new Shot("warp_low", 50, (l, p, c) -> warped(l, p, c, net.minecraft.world.item.Items.IRON_SWORD, 2, 11, 854, 480)));
        SHOTS.add(new Shot("warp_tool", 50, (l, p, c) -> warped(l, p, c, net.minecraft.world.item.Items.IRON_PICKAXE, 46, 63, 1280, 720)));
        SHOTS.add(new Shot("warp_small", 50, (l, p, c) -> warped(l, p, c, net.minecraft.world.item.Items.IRON_SWORD, 94, 100, 640, 480)));
        SHOTS.add(new Shot("warp_none", 20, (l, p, c) -> warped(l, p, c, net.minecraft.world.item.Items.IRON_SWORD, 0, 0, 854, 480)));
        for (int k = 0; k < 6; k++) {
            int view = k;
            SHOTS.add(new Shot(new String[]{"pack_back", "pack_side", "pack_front", "pack_hand", "pack_bag", "pack_open"}[k], 60, (l, p, c) -> pack(l, p, c, view)));
        }
        SHOTS.add(new Shot("pack_off", 40, Shots::packOff));
        // The clothes and the glow of the first path: four in a row from both sides, over armour, on the own body and in the bag.
        SHOTS.add(new Shot("garb_front", 80, (l, p, c) -> garb(l, p, c, 0)));
        SHOTS.add(new Shot("garb_back", 40, (l, p, c) -> garb(l, p, c, 1)));
        SHOTS.add(new Shot("garb_armour", 40, (l, p, c) -> garb(l, p, c, 2)));
        SHOTS.add(new Shot("garb_armour_back", 40, (l, p, c) -> garb(l, p, c, 3)));
        SHOTS.add(new Shot("garb_night", 40, (l, p, c) -> garb(l, p, c, 4)));
        SHOTS.add(new Shot("garb_bag", 40, (l, p, c) -> garb(l, p, c, 5)));
        SHOTS.add(new Shot("garb_book", 30, (l, p, c) -> garb(l, p, c, 6)));
        SHOTS.add(new Shot("buildings", 90, Shots::buildings));
        SHOTS.add(new Shot("ores", 90, (l, p, c) -> ores(l, p, c, false)));
        SHOTS.add(new Shot("gear", 40, (l, p, c) -> ores(l, p, c, true)));
        double[][] from = {{13, 6, 15}, {9, 6, 17}, {15, 9, 21}, {5, 11, 20}};
        for (com.snowikss.fadedworld.game.Holds.Kind k : com.snowikss.fadedworld.game.Holds.Kind.values()) {
            double[] f = from[k.ordinal()];
            SHOTS.add(new Shot("hold_" + k.name().toLowerCase(java.util.Locale.ROOT), 130, (l, p, c) -> hold(l, p, c, k, f)));
        }
        SHOTS.add(new Shot("hold_inside", 60, (l, p, c) -> {
            BlockPos o = c.offset(2 * 48, -50, 0);      // the house stands second in the row
            p.connection.teleport(o.getX() + 3.0, o.getY() + 0.6, o.getZ() + 2.8, 140, 14);
        }));
        // the two big buildings: from outside, their halls, a side room
        lair("mill", com.snowikss.fadedworld.game.Lairs.Kind.MILL, new double[][]{{26, 13, 34, 0, 8}, {8.5, 1.5, 9.5, -3, 5}, {-13, 0.2, 9, -15.5, 1.5}});
        lair("choir", com.snowikss.fadedworld.game.Lairs.Kind.CHOIR, new double[][]{{25, 11, 43, 0, 11}, {0.5, 0.2, 12.5, 0, 4}, {12, 0.2, 3.5, 12, 1.5}});
        SHOTS.add(new Shot("armour", 90, (l, p, c) -> armour(l, p, c, false)));
        SHOTS.add(new Shot("armour_back", 40, (l, p, c) -> armour(l, p, c, true)));
        // Clouds of motes behind stone while things fly into the bag one after another: nothing of them may be seen through it.
        SHOTS.add(new Shot("motes_behind_stone", 40, (l, p, c) -> {
            BlockPos o = c.offset(0, 30, 0);
            p.closeContainer();
            p.getInventory().clearContent();
            p.setGameMode(GameType.SURVIVAL);
            var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-6, -1, -2), o.offset(6, -1, 8))) l.setBlock(q, stone, 2);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-6, 0, 4), o.offset(6, 5, 4))) if (Math.abs(q.getX() - o.getX()) != 4) l.setBlock(q, stone, 2);
            p.connection.teleport(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
            for (int i = 0; i < 34; i++) {
                var thing = new net.minecraft.world.entity.item.ItemEntity(l, o.getX() + 0.5, o.getY() + 0.2, o.getZ() + 1.3, new ItemStack(net.minecraft.world.item.Items.WOODEN_SWORD), 0, 0, 0);
                thing.setPickUpDelay(22 + i);
                l.addFreshEntity(thing);
            }
            com.snowikss.fadedworld.game.Scheduler.later(15, () -> {
                l.sendParticles(com.snowikss.fadedworld.registry.ModParticles.LIGHT_MOTE.get(), o.getX() + 0.5, o.getY() + 2, o.getZ() + 7.5, 250, 2, 0.8, 0.5, 0);
                l.sendParticles(com.snowikss.fadedworld.registry.ModParticles.DARK_WISP.get(), o.getX() + 0.5, o.getY() + 2, o.getZ() + 7.5, 60, 2, 0.8, 0.5, 0);
            });
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setScreen(null);
                Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            });
        }));
        // The four classes: the choice, every key skill as it is really used, the Core's ember.
        SHOTS.add(new Shot("class_choice", 40, (l, p, c) -> {
            calling(l, p, c, "", false);
            Minecraft.getInstance().execute(() -> com.snowikss.fadedworld.client.ClassChoiceScreen.open(2));
        }));
        SHOTS.add(new Shot("class_choice_shadow", 30, (l, p, c) -> Minecraft.getInstance().execute(() ->
                Minecraft.getInstance().screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT, 0, 0))));
        SHOTS.add(new Shot("class_lift", 40, (l, p, c) -> calling(l, p, c, "keeper", true)));
        SHOTS.add(new Shot("class_bow", 12, (l, p, c) -> {
            FadedWorld.LOGGER.info("Class test: lifted {}, height {}", com.snowikss.fadedworld.game.Callings.shows(p, com.snowikss.fadedworld.game.Callings.LIFTED), Math.round(p.getY() - c.getY()));
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        }));
        SHOTS.add(new Shot("class_grown", 90, (l, p, c) -> {
            for (int i = -2; i <= 2; i++) {
                l.setBlock(c.offset(i * 2, -1, 3), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(), 2);
                l.setBlock(c.offset(i * 2, 0, 3), net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState(), 2);
            }
            calling(l, p, c, "binder", true);
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, -1, 9))) {
                if (!l.getBlockState(q).is(net.minecraft.world.level.block.Blocks.FARMLAND)) l.setBlock(q, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }));
        SHOTS.add(new Shot("class_veil", 40, (l, p, c) -> {
            int tallest = -1; // it feeds places at random, one bed may be passed over
            for (int i = -2; i <= 2; i++) tallest = Math.max(tallest, l.getBlockState(c.offset(i * 2, 0, 3)).getOptionalValue(net.minecraft.world.level.block.CropBlock.AGE).orElse(-1));
            FadedWorld.LOGGER.info("Class test: wheat stands {}", tallest);
            calling(l, p, c, "shadow", true);
        }));
        SHOTS.add(new Shot("class_flare", 24, (l, p, c) -> {
            FadedWorld.LOGGER.info("Class test: veiled {}, seen {}", com.snowikss.fadedworld.game.Callings.shows(p, com.snowikss.fadedworld.game.Callings.VEILED), !p.isInvisible());
            calling(l, p, c, "light", false); // first, it clears the mobs away
            Mob foe = ModEntities.WEEPER.get().create(l);
            foe.setNoAi(true);
            foe.moveTo(c.getX() + 2.5, c.getY(), c.getZ() + 3.5, 0, 0);
            l.addFreshEntity(foe);
            float had = foe.getHealth();
            com.snowikss.fadedworld.game.Scheduler.later(60, () -> FadedWorld.LOGGER.info("Class test: flare hurt {}", foe.getHealth() < had));
        }));
        SHOTS.add(new Shot("class_flare_after", 50, (l, p, c) -> { }));
        SHOTS.add(new Shot("class_ember", 40, (l, p, c) -> {
            calling(l, p, c, "", false);
            BlockPos at = c.offset(0, 0, 3);
            l.setBlock(at.offset(-1, 0, 0), ModBlocks.CORE_EMBER.get().defaultBlockState(), 2);
            l.setBlock(at.offset(1, 0, 0), ModBlocks.CORE_EMBER.get().defaultBlockState().setValue(com.snowikss.fadedworld.game.CoreEmbers.EmberBlock.FIRE, 0), 2);
            var body = ModEntities.KEEPER_BODY.get().create(l);
            body.stand(p, c);
            body.moveTo(c.getX() + 1.5, c.getY(), c.getZ() + 1.5, 135, 0);
            l.addFreshEntity(body);
            p.connection.teleport(c.getX() + 0.5, c.getY(), c.getZ() + 6.5, 180, 24);
        }));
        // How the short scenes of the skills sit on their cards.
        for (String[] k : new String[][]{{"light", "lkey"}, {"shadow", "skey"}, {"keeper", "kb"}, {"binder", "bm30"}}) {
            SHOTS.add(new Shot("scheme_" + k[0], 38, (l, p, c) -> Minecraft.getInstance().execute(() -> {
                var nodes = com.snowikss.fadedworld.client.RaysScreen.NODES;
                Minecraft.getInstance().options.hideGui = false;
                com.snowikss.fadedworld.client.RaysScreen.rays = 5;
                com.snowikss.fadedworld.client.RaysScreen.first = com.snowikss.fadedworld.client.RaysScreen.rayClass = k[0];
                nodes.clear();
                nodes.addAll(List.of(k[0].charAt(0) + "1", k[1]));
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.RaysScreen().select(k[1]));
            })));
        }
        for (String[] k : new String[][]{{"", "ram"}, {"light", "k_light"}, {"shadow", "mark"}}) {
            SHOTS.add(new Shot("scheme_wisp_" + k[1], 34, (l, p, c) -> Minecraft.getInstance().execute(() -> {
                com.snowikss.fadedworld.client.WispTreeScreen.onState(new com.snowikss.fadedworld.network.WispPacket(4, 55, 2,
                        List.of("ore", "balls", "ram", "dash", "mark"), List.of("ore"), java.util.Map.of("ore", 20F, "ram", 60F, "mark", 11F), 0, List.of("iron", "gold"), 64, k[0], 0, 0));
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.WispTreeScreen().select(k[1]));
            })));
        }
        for (int k = 0; k < 4; k++) {
            int view = k;
            SHOTS.add(new Shot("watch_" + k, k == 0 ? 120 : k == 1 ? 140 : 60, (l, p, c) -> watch(l, p, c, view)));
        }
        SHOTS.add(new Shot("acts_0", 60, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            mcShow();
            FadedWorld.LOGGER.info("Acts test: {}", com.snowikss.fadedworld.act1.Act1.status(p));
        }));
        SHOTS.add(new Shot("acts_1", 500, (l, p, c) -> com.snowikss.fadedworld.game.Scheduler.later(480, () -> snap("acts_late"))));
        SHOTS.add(new Shot("kept_z", 40, (l, p, c) -> reel = 0));
        SHOTS.add(new Shot("kept_zarts", 60, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            p.connection.teleport(9.5, 72, -18.5, 90, 0);
            for (BlockPos q : BlockPos.betweenClosed(-2, 72, -25, 18, 81, -12)) if (!p.serverLevel().getBlockState(q).isAir()) p.serverLevel().setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
            com.snowikss.fadedworld.game.Scheduler.later(40, () -> {
                arts = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_x", 40, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            p.connection.teleport(-5.5, 64, 45.5, 0, 4);
            var who = ModEntities.SHAWLED.get().create(p.serverLevel());
            who.moveTo(-5.1, 64, 48.6, 180, 0);
            who.setYHeadRot(180);
            who.setYBodyRot(180);
            p.serverLevel().addFreshEntity(who);
            com.snowikss.fadedworld.game.Scheduler.later(25, () -> {
                talker = who.getId();
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_valley", 140, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.renderDistance().set(10));
            p.connection.teleport(0.5, 90, -14, 180, 20);
            com.snowikss.fadedworld.game.Scheduler.later(90, () -> {
                clientTicks = serverTicks = 0;
                valley = town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_glade", 140, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            p.connection.teleport(0.5, 74, -25, 0, 0);
            com.snowikss.fadedworld.game.Scheduler.later(90, () -> {
                clientTicks = serverTicks = 0;
                glade = town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_fight", 200, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            for (int i = 0; i < 2; i++) com.snowikss.fadedworld.act1.Act1.take(p, i);
            com.snowikss.fadedworld.act1.Act1.grow(p, 0);
            var b = com.snowikss.fadedworld.act1.Act1.beacon(2);
            p.connection.teleport(b.x - 1, b.y + 1, b.z - 16, 0, 0);
            com.snowikss.fadedworld.game.Scheduler.later(150, () -> {
                clientTicks = serverTicks = 0;
                fight = town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_zhouse", 500, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            com.snowikss.fadedworld.act1.Act1.blind = true;
            Shots.indoors = com.snowikss.fadedworld.act1.Act1.raidLand(p, 7919);
            p.setGameMode(GameType.ADVENTURE);
            for (int i = 0; i < 3; i++) Shots.ROOM[i] = com.snowikss.fadedworld.act1.Act1.house(i);
            var h = Shots.indoors.houses.get(Shots.ROOM[0]);
            p.teleportTo(p.server.getLevel(com.snowikss.fadedworld.act1.Act1.RAID), h.x() + 0.5 + h.dx() * 8, 64 + Shots.indoors.height(h.x(), h.z()), h.z() + 0.5 + h.dz() * 8, 0, 0);
            com.snowikss.fadedworld.game.Scheduler.later(300, () -> {
                clientTicks = serverTicks = 0;
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_folk", 400, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            com.snowikss.fadedworld.act1.Act1.blind = true;
            for (int i = 0; i < 2; i++) com.snowikss.fadedworld.act1.Act1.take(p, i);
            com.snowikss.fadedworld.act1.Act1.grow(p, 0);
            com.snowikss.fadedworld.act1.Act1.folk(p, 6);
            com.snowikss.fadedworld.game.Scheduler.later(340, () -> {
                clientTicks = serverTicks = 0;
                Shots.scene = "folk";
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_beasts", 400, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            com.snowikss.fadedworld.act1.Act1.blind = true;
            for (int i = 0; i < 2; i++) com.snowikss.fadedworld.act1.Act1.take(p, i);
            com.snowikss.fadedworld.act1.Act1.grow(p, 0);
            com.snowikss.fadedworld.game.Scheduler.later(340, () -> {
                clientTicks = serverTicks = 0;
                Shots.scene = "beasts";
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("acts_siege", 400, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            com.snowikss.fadedworld.act1.Act1.blind = true;
            for (int i = 0; i < 3; i++) com.snowikss.fadedworld.act1.Act1.take(p, i);
            com.snowikss.fadedworld.act1.Act1.grow(p, 0);
            com.snowikss.fadedworld.act1.Act1.folk(p, 4);
            com.snowikss.fadedworld.game.Scheduler.later(340, () -> {
                clientTicks = serverTicks = 0;
                Shots.scene = "siege";
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("acts_giant", 260, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            com.snowikss.fadedworld.act1.Act1.giant(p, 0);
            com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
                clientTicks = serverTicks = 0;
                Shots.scene = "giant";
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_last", 260, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            com.snowikss.fadedworld.act1.Act1.giant(p, 3);
            com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
                clientTicks = serverTicks = 0;
                Shots.scene = "last";
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_meet", 400, (l, p, c) -> {
            p.setGameMode(GameType.ADVENTURE);
            com.snowikss.fadedworld.act1.Act1.take(p, 0);
            com.snowikss.fadedworld.game.Scheduler.later(340, () -> {
                clientTicks = serverTicks = 0;
                Shots.scene = "meet";
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("kept_zland", 700, (l, p, c) -> {
            p.setGameMode(GameType.SPECTATOR);
            long before = System.nanoTime();
            land = com.snowikss.fadedworld.act1.Act1.raidLand(p, 7919);
            FadedWorld.LOGGER.info("Acts test: the land of a raid stands after {} ms", (System.nanoTime() - before) / 1000000);
            p.teleportTo(p.server.getLevel(com.snowikss.fadedworld.act1.Act1.RAID), 0.5, 96, 60, 180, 20);
            com.snowikss.fadedworld.game.Scheduler.later(600, () -> {
                clientTicks = serverTicks = 0;
                town = true;
                reel = 0;
            });
        }));
        SHOTS.add(new Shot("act1_0", 160, (l, p, c) -> act1(l, p, 0)));
        SHOTS.add(new Shot("act1_1", 300, (l, p, c) -> act1(l, p, 1)));
        SHOTS.add(new Shot("act1_2", 500, (l, p, c) -> act1(l, p, 2)));
        SHOTS.add(new Shot("act1_3", 500, (l, p, c) -> act1(l, p, 3)));
        SHOTS.add(new Shot("act1_5", 160, (l, p, c) -> act1(l, p, 5)));
        SHOTS.add(new Shot("act1_6", 700, (l, p, c) -> act1(l, p, 6)));
        SHOTS.add(new Shot("act1_lock", 60, (l, p, c) -> act1(l, p, 18)));
        SHOTS.add(new Shot("act1_9", 100, (l, p, c) -> act1(l, p, 9)));
        SHOTS.add(new Shot("act1_b", 300, (l, p, c) -> act1(l, p, 11)));
        SHOTS.add(new Shot("act1_c", 160, (l, p, c) -> act1(l, p, 12)));
        SHOTS.add(new Shot("act1_d", 420, (l, p, c) -> act1(l, p, 13)));
        SHOTS.add(new Shot("act1_e", 420, (l, p, c) -> act1(l, p, 14)));
        SHOTS.add(new Shot("act1_f", 200, (l, p, c) -> act1(l, p, 15)));
        SHOTS.add(new Shot("act1_g", 90, (l, p, c) -> act1(l, p, 16)));
        SHOTS.add(new Shot("act1_4", 60, (l, p, c) -> act1(l, p, 4)));
    }

    /** The circle menu on film: the number of the frame, -1 = nobody films. 30 frames a second of the menu's own clock, however slow the machine is. */
    private static volatile int reel = -1;
    /** Second, x, y of the mouse in the measure of the picture. */
    private static final float[][] HAND = {{0, 0, 0}, {3.3F, 0, 0}, {3.8F, 0, -140}, {4.6F, 10, -130}, {5, 122, -70}, {5.7F, 130, -60}, {6.1F, 122, 70}, {6.8F, 115, 80}, {7.2F, 0, 140}, {7.9F, -10, 135}, {8.3F, -122, 70}, {8.8F, -122, 66},
            {9.8F, 0, -141}, {10.4F, 6, -138}, {10.8F, 122, 70}, {11.4F, 120, 74}, {12.2F, 122, -70}, {12.8F, 122, -70}, {14, 0, -141}, {14.9F, 20, -120}, {15.6F, 60, 20}, {19, 60, 20}};

    private static void reel(Minecraft mc) {
        float at = reel / 30F;
        int i = 1;
        while (i < HAND.length - 1 && HAND[i][0] < at) i++;
        float k = net.minecraft.util.Mth.clamp((at - HAND[i - 1][0]) / (HAND[i][0] - HAND[i - 1][0]), 0, 1);
        k = k * k * (3 - 2 * k);
        com.snowikss.fadedworld.client.act1.CircleScreen.film = 1 / 30F;
        com.snowikss.fadedworld.client.act1.CircleScreen.puppet = new float[]{HAND[i - 1][1] + (HAND[i][1] - HAND[i - 1][1]) * k, HAND[i - 1][2] + (HAND[i][2] - HAND[i - 1][2]) * k};
        var circle = mc.screen instanceof com.snowikss.fadedworld.client.act1.CircleScreen s ? s : null;
        if (reel == 12 || reel == 500) com.snowikss.fadedworld.client.act1.CircleScreen.onPacket(new com.snowikss.fadedworld.network.CirclePacket(reelPages()));
        else if (circle != null) switch (reel) {
            case 264 -> circle.choose(4);
            case 354 -> circle.choose(-1);
            case 384 -> circle.choose(1);
            case 462, 545 -> circle.onClose();
            default -> { }
        }
    }

    private static List<List<com.snowikss.fadedworld.network.CirclePacket.Token>> reelPages() {
        record T(String a, String b, String c, float d, int e) {
            com.snowikss.fadedworld.network.CirclePacket.Token t() {
                return new com.snowikss.fadedworld.network.CirclePacket.Token(a, b, c, d, e);
            }
        }
        return List.of(List.of(new T("Вынесено", "17 из 24", "17", 0.7F, -1).t(), new T("Земля", "41 из 60", "41", 0.68F, -1).t()),
                List.of(new T("Плакальщица", "Растит цветы у домика", "shade:0", -1, 30).t(), new T("Рыскарь", "Следит за жителями с края", "shade:1", -1, 31).t(), new T("Прорва", "Строит ратушу", "shade:2", -1, 32).t()),
                List.of(new T("Врата", "", "item:minecraft:lodestone", -1, -1).t(), new T("Уровень", "Опыт 4 из 10", "2", 0.4F, -1).t()),
                List.of(new T("", "Нужна вылазка", "lock", -1, -2).t()),
                List.of(new T("Уйти во тьму", "Клавиша 1", "icon:0", -1, -1).t(), new T("Проскользнуть", "Клавиша 2", "icon:1", -1, -1).t(), new T("Уровень 5", "", "lock", -1, -1).t()),
                List.of(new T("В запасе", "", "12", -1, -1).t(), new T("Карманы", "3 из 8", "icon:3", 0.375F, -1).t()));
    }

    /** The film of a conversation with this one, 0 = none. */
    private static volatile int talker;
    /** The film of the choice of the act. */
    private static boolean door;

    private static void door(Minecraft mc) {
        float at = reel / 30F, k = between(at, 1.4F, 2.1F), m = between(at, 3.2F, 3.9F);
        com.snowikss.fadedworld.client.act1.CircleScreen.film = 1 / 30F;
        com.snowikss.fadedworld.client.act1.CircleScreen.puppet = new float[]{-150 * k + 300 * m, 160 - 150 * k};
        if (reel == 138 && mc.screen instanceof com.snowikss.fadedworld.client.act1.ActsScreen s) s.enter(1);
    }

    private static void talk(Minecraft mc) {
        float at = reel / 30F, k = between(at, 4.2F, 4.8F), m = between(at, 5.4F, 5.9F), n = between(at, 9.6F, 10.2F);
        com.snowikss.fadedworld.client.act1.CircleScreen.film = 1 / 30F;
        com.snowikss.fadedworld.client.act1.CircleScreen.puppet = new float[]{200 + 150 * k, 200 - 110 * k + 26 * m - 40 * n};
        var a = List.of(new com.snowikss.fadedworld.network.TalkPacket.Answer("a", "Как ты сегодня?"), new com.snowikss.fadedworld.network.TalkPacket.Answer("b", "Что там, за барьером?"));
        var b = List.of(new com.snowikss.fadedworld.network.TalkPacket.Answer("c", "Мне там не по себе"), new com.snowikss.fadedworld.network.TalkPacket.Answer("d", "А если я останусь здесь?"));
        if (reel == 12) com.snowikss.fadedworld.client.act1.TalkScreen.onPacket(new com.snowikss.fadedworld.network.TalkPacket(991, 1, talker, "Вот и ты. Рядом с тобой даже темнота теплее.", false, a, "", "", 32));
        var t = mc.screen instanceof com.snowikss.fadedworld.client.act1.TalkScreen s ? s : null;
        if (t == null) return;
        if (reel == 200) t.press(1);
        if (reel == 215) com.snowikss.fadedworld.client.act1.TalkScreen.onPacket(new com.snowikss.fadedworld.network.TalkPacket(991, 2, talker, "Там светло. Слишком светло для нас двоих. Но ты умеешь ходить тихо, я видела.", false, b, "", "", 41));
        if (reel == 375) mc.setScreen(null);
    }

    /** The film of the village. The world goes slower together with the machine: a frame is always a thirtieth of its second. */
    private static volatile boolean town;
    private static volatile int clientTicks, serverTicks;
    private static long frameAt, measured;
    private static double frameMs = 50;
    private static float turned = Float.NaN;
    private static final int TOWN = 540;

    private static void pace(Minecraft mc, float msPerTick) {
        try {
            var t = Minecraft.class.getDeclaredField("timer");
            t.setAccessible(true);
            var f = net.minecraft.client.Timer.class.getDeclaredField("msPerTick");
            f.setAccessible(true);
            f.setFloat(t.get(mc), msPerTick);
        } catch (ReflectiveOperationException ex) {
            FadedWorld.LOGGER.error("No slow time", ex);
        }
    }

    @SubscribeEvent
    public static void slowClient(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END) clientTicks++;
    }

    @SubscribeEvent
    public static void slowServer(TickEvent.ServerTickEvent e) {
        if (!town || e.phase != TickEvent.Phase.START) return;
        serverTicks++;
        for (int i = 0; i < 1000 && town && serverTicks > clientTicks; i++) {
            try {
                Thread.sleep(2);
            } catch (InterruptedException ex) {
                return;
            }
        }
    }

    private static void look(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        var p = mc.player;
        p.setPos(x, y, z);
        p.xo = p.xOld = x;
        p.yo = p.yOld = y;
        p.zo = p.zOld = z;
        p.setDeltaMovement(0, 0, 0);
        p.setYRot(yaw);
        p.yRotO = yaw;
        p.setXRot(pitch);
        p.xRotO = pitch;
    }

    private static volatile com.snowikss.fadedworld.act1.RaidLand land;

    private static double ground(double x, double z) {
        double sum = 0;
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
            var deck = land.bridge.get(new com.snowikss.fadedworld.act1.Act1Map.Spot((int) Math.floor(x) + a, 0, (int) Math.floor(z) + b));
            sum += deck != null ? deck : land.height((int) Math.floor(x) + a, (int) Math.floor(z) + b);
        }
        return 64 + sum / 25;
    }

    /** Along a road from one of its points to another, the eye at the height of somebody who walks or sneaks. */
    private static void along(Minecraft mc, int road, double from, double to, float k, double side, float turn, float pitch, double up) {
        var way = land.way(road);
        double at = (from + (to - from) * k) * (way.size() - 1);
        int i = (int) Math.min(way.size() - 2, at);
        double[] a = way.get(i), b = way.get(i + 1), c = way.get(Math.max(0, i - 24)), d = way.get(Math.min(way.size() - 1, i + 24));
        double s = Math.signum(to - from), dx = (d[0] - c[0]) * s, dz = (d[1] - c[1]) * s, n = Math.hypot(dx, dz);
        double x = a[0] + (b[0] - a[0]) * (at - i) - dz / n * side + 0.5, z = a[1] + (b[1] - a[1]) * (at - i) + dx / n * side + 0.5;
        look(mc, x, ground(x, z) + up, z, (float) Math.toDegrees(Math.atan2(-dx, dz)) + turn, pitch);
    }

    private static void land(Minecraft mc, float at) {
        mc.options.renderDistance().set(10);
        if (at < 6) {
            float k = at / 6;
            k = k * k * (3 - 2 * k);
            look(mc, 6 - 10 * k, 98 - 8 * k, 78 - 30 * k, 176 + 8 * k, 27 - 3 * k);
        } else if (at < 11) along(mc, 0, 0.99, 0.72, (at - 6) / 5, 0, 0, 2, 0);              // out of the woods
        else if (at < 15) along(mc, 4, 0.18, 0.55, (at - 11) / 4, 0, 0, 4, 0.2);           // over the river
        else if (at < 19) along(mc, 1, 0.95, 0.55, (at - 15) / 4, 1.5, 12, 3, -0.3);        // among the gardens
        else along(mc, 2, 0.5, 0.06, (at - 19) / 5, 0.5, 0, 3, 0);                          // to the heart
    }

    /** The land of the Darkness: burnt, with the beam that goes round; then the beacon goes out and the part at the lake blooms. */
    private static volatile boolean valley, glade;

    private static void aim(Minecraft mc, double x, double y, double z, double tx, double ty, double tz) {
        look(mc, x, y, z, (float) Math.toDegrees(Math.atan2(x - tx, tz - z)), (float) Math.toDegrees(Math.atan2(y - ty, Math.hypot(tx - x, tz - z))));
    }

    private static volatile com.snowikss.fadedworld.act1.RaidLand indoors;
    private static final int[] ROOM = new int[3];
    private static float yawNow, pitchNow;

    /** What one does in the houses of the light: search, open, take, hide, lure somebody in. */
    private static void indoors(Minecraft mc, float at) {
        mc.options.hideGui = false;
        int which = at < 15 ? 0 : at < 24 ? 1 : 2;
        int n = ROOM[which];
        var h = indoors.houses.get(n);
        float t = at - (which == 0 ? 0 : which == 1 ? 15 : 24);
        String what = which == 0 ? t < 2.5F ? "use_mirror" : t < 4.6F ? "dresser" : t < 7.2F ? "wardrobe" : t < 9.2F ? "chest" : t < 10.6F ? "loot" : "wardrobe"
                : which == 1 ? t < 2 ? "use_stove" : t < 3.4F ? "use_horn_noise" : "wardrobe" : t < 2 ? "use_nest_noise" : t < 4 ? "use_toy" : "use_bed_high";
        String hand = which == 0 ? reel == 84 ? "dresser" : reel == 144 ? "wardrobe" : reel == 226 || reel == 250 ? "chest" : reel == 292 ? "loot" : null : reel == 465 ? "wardrobe" : reel == 540 ? "use_horn_noise" : null;
        var it = com.snowikss.fadedworld.act1.Act1.thingOf(n, what);
        var box = com.snowikss.fadedworld.act1.Act1.thingOf(n, "wardrobe");
        if (it == null || box == null) return;
        if (hand != null) mc.getSingleplayerServer().execute(() -> com.snowikss.fadedworld.act1.Act1.handOn(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0), n, hand));
        double cx = h.x() + 0.5, cz = h.z() + 0.5, floor = 64 + indoors.height(h.x(), h.z()), out = which == 0 ? Math.max(0, 7 * (1 - t / 2.4)) : Math.max(0, 1.2 * (1 - t / 2));
        double x = cx + h.dx() * out, z = cz + h.dz() * out;
        float in = net.minecraft.util.Mth.clamp(which == 0 ? t - 11 : which == 1 ? t - 3.6F : 0, 0, 1);      // into the wardrobe, and down
        in = in * in * (3 - 2 * in);
        x += (box.x - x) * in;
        z += (box.z - z) * in;
        boolean low = in > 0.8F;
        mc.options.keyShift.setDown(low);
        double tx = it.x, ty = it.y + (what.equals("wardrobe") ? 1.2 : 0.35), tz = it.z;
        if (in > 0.1F) {
            tx = cx + h.dx() * 3;
            ty = floor + 1.3;
            tz = cz + h.dz() * 3;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(x - tx, tz - z)), pitch = (float) Math.toDegrees(Math.atan2(floor + (low ? 1.27 : 1.62) - ty, Math.hypot(tx - x, tz - z)));
        boolean cut = reel == 0 || reel == 450 || reel == 720;
        yawNow += net.minecraft.util.Mth.wrapDegrees(yaw - yawNow) * (cut ? 1 : 0.14F);
        pitchNow += (pitch - pitchNow) * (cut ? 1 : 0.14F);
        look(mc, x, floor, z, yawNow, pitchNow);
        if (reel % 60 == 0) FadedWorld.LOGGER.info("Acts test: house {} at {}, {}", n, reel, com.snowikss.fadedworld.client.act1.StealthHud.hint());
    }

    private static volatile String scene;

    private static net.minecraft.server.level.ServerPlayer one(Minecraft mc) {
        return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static volatile double[] subject;

    /** The inhabitants, each for some seconds: shades at work, the gentle beasts, somebody who is not gentle. */
    private static void folk(Minecraft mc, float at) {
        int[] who = "beasts".equals(scene) ? new int[]{40, 41, 42, 43, 44, 32, 34, 31} : new int[]{0, 1, 2, 3, 10, 11, 20};
        int n = Math.min(who.length - 1, (int) (at / 4));
        boolean cut = reel % 120 == 0;
        mc.getSingleplayerServer().execute(() -> {
            var e = com.snowikss.fadedworld.act1.Act1.inhabitant(who[n]);
            subject = e == null ? null : new double[]{e.getX(), e.getY(), e.getZ(), e.getBbHeight(), e.getYRot()};
            if (reel % 120 == 60) FadedWorld.LOGGER.info("Acts test: inhabitant {} {}", who[n], e);
        });
        double[] s = subject;
        if (s == null) return;
        double d = who[n] >= 30 ? 1.7 + s[3] * 1.5 : who[n] >= 20 ? 6 : who[n] == 11 ? 5 : 3.2;
        if (reel % 120 < 8) {
            // from a side where nothing stands between
            turned = (float) s[4] + 25;
            for (int k = 0; k < 24; k++) {
                float try1 = (float) s[4] + 25 + (k % 2 == 0 ? 1 : -1) * (k + 1) / 2 * 15;
                var eye = new net.minecraft.world.phys.Vec3(s[0] - Math.sin(Math.toRadians(try1)) * d, 0, s[2] + Math.cos(Math.toRadians(try1)) * d);
                eye = eye.add(0, stand(eye.x, eye.z, s[1]) + 1.62, 0);
                var to = new net.minecraft.world.phys.Vec3(s[0], s[1] + s[3] * 0.6, s[2]);
                if (mc.level.clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS
                        && mc.level.getBlockState(net.minecraft.core.BlockPos.containing(eye)).isAir()) {
                    turned = try1;
                    break;
                }
            }
        } else turned += 0.1F;
        double a = Math.toRadians(turned), x = s[0] - Math.sin(a) * d, z = s[2] + Math.cos(a) * d;
        aim(mc, x, stand(x, z, s[1]), z, s[0], s[1] + s[3] * 0.55 - 1.62, s[2]);
    }

    /** Where the feet of the camera are: a low look, but never inside the hill. */
    private static double stand(double x, double z, double y) {
        return Math.max(64 + HILL.height((int) Math.floor(x), (int) Math.floor(z)), y) - 0.7;
    }

    /** The end of act 1 through one's own eyes: it sinks down, it speaks, the choice is made, and home. */
    private static void last(Minecraft mc) {
        mc.options.hideGui = false;
        com.snowikss.fadedworld.client.act1.CircleScreen.film = 1 / 30F;
        if (reel == 500) mc.getSingleplayerServer().execute(() -> com.snowikss.fadedworld.act1.Act1.giantEnds(one(mc), 1));
        var c = com.snowikss.fadedworld.act1.Act1.ARENA;
        if (reel < 730) aim(mc, c.x, c.y, c.z + 13, c.x, c.y + 4 - Math.min(1, reel / 200.0), c.z - 3);
        if (reel % 100 == 0) FadedWorld.LOGGER.info("Acts test: last at {}, screen {}", reel, mc.screen);
    }

    /** The three phases of the giant, seen from the ground. */
    private static void giant(Minecraft mc, float at) {
        int go = reel == 110 ? com.snowikss.fadedworld.client.model.LightGiant.SLAM : reel == 210 ? com.snowikss.fadedworld.client.model.LightGiant.SWEEP : reel == 720 ? com.snowikss.fadedworld.client.model.LightGiant.SMASH
                : reel == 1140 ? com.snowikss.fadedworld.client.model.LightGiant.LANCES : reel == 1290 ? com.snowikss.fadedworld.client.model.LightGiant.RAY : -1;
        int ticks = reel == 1290 ? 130 : reel == 1140 ? 64 : 56;
        if (go >= 0) mc.getSingleplayerServer().execute(() -> com.snowikss.fadedworld.act1.Act1.giantDoes(one(mc), go, ticks));
        if (reel == 330 || reel == 830) mc.getSingleplayerServer().execute(() -> com.snowikss.fadedworld.act1.Act1.giant(one(mc), reel < 600 ? 1 : 2));
        var c = com.snowikss.fadedworld.act1.Act1.ARENA;
        double a = Math.toRadians(90 + 16 * Math.sin(at * 0.22)), d = at < 3 ? 15 : reel < 830 ? 11.5 : 15;
        double high = reel < 830 ? 6.5 : 9;
        aim(mc, c.x + Math.cos(a) * d, c.y + 0.2, c.z + Math.sin(a) * d, c.x, c.y + high - 1.6, c.z);
        if (reel % 150 == 0) FadedWorld.LOGGER.info("Acts test: giant at {}, {}", reel, mc.level.getEntitiesOfClass(com.snowikss.fadedworld.act1.LightGiantEntity.class, mc.player.getBoundingBox().inflate(60)));
    }

    private static volatile boolean fight;
    private static double fx, fz;
    private static float turnTo;
    private static int cutAt;

    /** The first guard, and somebody who keeps his feet moving: back while it strikes, in again when it is out of breath. */
    private static void fight(Minecraft mc, float at) {
        mc.options.hideGui = false;
        var me = mc.player;
        com.snowikss.fadedworld.act1.LightFoe foe = null;
        for (var e : mc.level.entitiesForRendering()) if (e instanceof com.snowikss.fadedworld.act1.LightFoe f && f.isAlive() && (foe == null || me.distanceToSqr(f) < me.distanceToSqr(foe))) foe = f;
        if (reel == 0) {
            fx = me.getX();
            fz = me.getZ();
            turnTo = 0;
            cutAt = 0;
        }
        if (foe != null) {
            double dx = foe.getX() - fx, dz = foe.getZ() - fz, d = Math.max(0.1, Math.hypot(dx, dz)), step = 0, side = 0;
            float want = (float) Math.toDegrees(Math.atan2(-dx, dz)), blow = foe.strikeAmount(0);
            turnTo += net.minecraft.util.Mth.wrapDegrees(want - turnTo) * 0.2F;
            if (at < 4) step = d > 9 ? 2.2 : 0;
            else if (blow > 0.05 && blow < 0.6) { step = d < 4.6 ? -5 : 0; side = 1.5; }
            else if (d > 2.2) step = 4.2;
            else side = 1;
            fx += (dx / d * step - dz / d * side) / 30;
            fz += (dz / d * step + dx / d * side) / 30;
            if (d < 3 && blow <= 0 && reel > cutAt) {
                cutAt = reel + 20;
                me.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                int id = foe.getId();
                mc.getSingleplayerServer().execute(() -> {
                    var p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                    com.snowikss.fadedworld.act1.Act1.strike(p, p.level().getEntity(id));
                });
            }
        }
        double y = 64 + HILL.height((int) Math.floor(fx), (int) Math.floor(fz));
        y = reel == 0 ? y : me.getY() + (y - me.getY()) * 0.35;
        look(mc, fx, y, fz, turnTo, 14);
        me.setYBodyRot(turnTo);
        me.yHeadRot = me.yHeadRotO = turnTo;
        if (reel % 90 == 0) FadedWorld.LOGGER.info("Acts test: fight at {}, foe {}, {}", reel, foe == null ? "none" : foe.getHealth() + " at " + Math.sqrt(me.distanceToSqr(foe)), com.snowikss.fadedworld.client.act1.Arts.state());
    }

    private static final com.snowikss.fadedworld.act1.HomeLand HILL = new com.snowikss.fadedworld.act1.HomeLand();

    /** Her glade: the house grows, one goes in, then the homes of the shadows rise and the way to the door is lit. */
    private static void glade(Minecraft mc, float at) {
        int step = reel == 60 ? 0 : reel == 130 ? 1 : reel == 500 ? 2 : reel == 610 ? 3 : reel == 720 ? 4 : reel == 840 ? 5 : -1;
        if (step >= 0) mc.getSingleplayerServer().execute(() -> com.snowikss.fadedworld.act1.Act1.grow(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0), step));
        float k;
        if (at < 6) {
            k = at / 6;
            aim(mc, 5 - 4 * k, 75 - k, -27 + 3 * k, 0.5, 79, 0);
        } else if (at < 14.5F) {                                  // in at the door, and a look around: she is busy there
            k = (at - 6) / 8.5F;
            float in = Math.min(1, k * 3), turn = k < 0.35F ? 0 : (k - 0.35F) / 0.65F;
            look(mc, 0.5 + 0.7 * turn, 73.4, -12 + 10.2 * in * in * (3 - 2 * in), turn < 0.5F ? 50 * Math.min(1, turn * 4) : 50 - 100 * (turn - 0.5F) * 2, 8);
        } else if (at < 26) {                                     // around it
            k = (at - 14.5F) / 11.5F;
            double a = Math.toRadians(-120 - 210 * k);
            aim(mc, 0.5 + Math.cos(a) * 30, 86 - 3 * k, 2 + Math.sin(a) * 30, 0.5, 76, 2);
        } else {                                                  // the gate, and the way of lamps
            k = (at - 26) / 5;
            aim(mc, -9 + 9 * k, 74.5, -25 - 2 * k, -15 + 15 * k, 75 + k, -13 + 8 * k);
        }
    }


    private static void valley(Minecraft mc, float at) {
        mc.options.renderDistance().set(10);
        if (reel == 360) mc.getSingleplayerServer().execute(() -> FadedWorld.LOGGER.info("Acts test: the beacon goes out, {}",
                com.snowikss.fadedworld.act1.Act1.take(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0), 0)));
        if (reel == 760) mc.getSingleplayerServer().execute(() -> FadedWorld.LOGGER.info("Acts test: in bloom, {}",
                com.snowikss.fadedworld.act1.Act1.landStatus(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0))));
        float k;
        if (at < 6) {                                             // from her glade over the burnt land
            k = at / 6;
            k = k * k * (3 - 2 * k);
            look(mc, -6 + 10 * k, 96 - 10 * k, 14 - 22 * k, 196 + 8 * k, 24 - 2 * k);
        } else if (at < 10) {                                     // up the road, as one walks
            k = (at - 6) / 4;
            look(mc, 10 + 9 * k, 82 - 9 * k, -15 - 10 * k, 215 - 20 * k, 14 - 8 * k);
        } else if (at < 22) {                                     // around the lake, while it wakes
            k = (at - 10) / 12;
            k = k * k * (3 - 2 * k);
            double a = Math.toRadians(100 - 120 * k), r = 27 - 5 * k;
            look(mc, 24 + Math.cos(a) * r, 84 - 4 * k, -41 + Math.sin(a) * r, (float) (100 - 120 * k) + 90, 24 - 3 * k);
        } else {                                                  // and through it
            k = (at - 22) / 6;
            look(mc, 17 + 4 * k, 69.5 - 0.5 * k, -20 - 9 * k, 190 + 14 * k, 0);
        }
    }

    private static void town(Minecraft mc) {
        long now = System.nanoTime();
        if (reel > 0) frameMs += ((now - frameAt) / 1e6 - frameMs) * 0.3;
        frameAt = now;
        pace(mc, (float) Math.max(5, frameMs * 1.5));
        mc.options.hideGui = true;
        mc.options.renderDistance().set(8);
        float at = reel / 30F;
        if (land != null) {
            land(mc, at);
            return;
        }
        if ("folk".equals(scene) || "beasts".equals(scene)) {
            folk(mc, at);
            return;
        }
        if ("siege".equals(scene)) {
            if (reel == 20) mc.getSingleplayerServer().execute(() -> FadedWorld.LOGGER.info("Acts test: the Light comes, {}", com.snowikss.fadedworld.act1.Act1.attack(mc.getSingleplayerServer(), 1)));
            var b = com.snowikss.fadedworld.act1.Act1.beacon(1);
            double a = Math.toRadians(40 + at * 7);
            aim(mc, b.x + Math.cos(a) * 11, b.y + 6, b.z + Math.sin(a) * 11, b.x, b.y - 1, b.z);
            return;
        }
        if ("meet".equals(scene)) {
            mc.options.hideGui = false;
            mc.getSingleplayerServer().execute(() -> {
                var e = com.snowikss.fadedworld.act1.Act1.shade(0);
                subject = e == null ? null : new double[]{e.getX(), e.getY(), e.getZ()};
            });
            double[] s = subject;
            if (s == null) return;
            double away = Math.hypot(s[0], s[2]), k = Math.min(1, at / 7), d = 15 - 12 * k * k * (3 - 2 * k), x = s[0] - s[0] / away * d, z = s[2] - s[2] / away * d;
            aim(mc, x, 64 + HILL.height((int) Math.floor(x), (int) Math.floor(z)) + 0.06 * Math.sin(at * 9) * (k < 1 ? 1 : 0), z, s[0], s[1] - 0.4, s[2]);
            return;
        }
        if ("last".equals(scene)) {
            last(mc);
            return;
        }
        if ("giant".equals(scene)) {
            giant(mc, at);
            return;
        }
        if (indoors != null) {
            indoors(mc, at);
            return;
        }
        if (fight) {
            fight(mc, at);
            return;
        }
        if (glade) {
            glade(mc, at);
            return;
        }
        if (valley) {
            valley(mc, at);
            return;
        }
        if (at < 6) {
            float k = at / 6;
            k = k * k * (3 - 2 * k);
            look(mc, 1.5 - k, 73.5 - 4.5 * k, 31 - 19 * k, 180 + 10 * (float) Math.sin(k * 3), 24 - 4 * k);
        } else if (at < 9) {
            float k = (at - 6) / 3;
            look(mc, -9.2 - 0.8 * k, 64.2, 8.2 + 0.8 * k, 80 + 3 * k, -14);           // the house in the west and its lamp
        } else if (at < 18) {
            int kind = (int) ((at - 9) / 3);
            if ((reel - 270) % 90 == 0) turned = Float.NaN;
            for (var v : mc.level.entitiesForRendering()) if (v instanceof com.snowikss.fadedworld.act1.LightVillager one && Math.floorMod(one.kind(), 3) == kind) {
                float pt = mc.getFrameTime(), body = net.minecraft.util.Mth.rotLerp(pt, one.yBodyRotO, one.yBodyRot) + (kind == 2 ? -28 : 24);
                turned = Float.isNaN(turned) ? body : turned + net.minecraft.util.Mth.wrapDegrees(body - turned) * 0.08F;
                double a = Math.toRadians(turned), d = 3.1;
                look(mc, net.minecraft.util.Mth.lerp(pt, one.xo, one.getX()) - Math.sin(a) * d, one.getY() - 0.1, net.minecraft.util.Mth.lerp(pt, one.zo, one.getZ()) + Math.cos(a) * d, turned + 180, 12);
                break;
            }
        } else {
            // not on the film: what the houses cost
            look(mc, 0.5, 73, 31, 180, 22);
            com.snowikss.fadedworld.client.act1.CandleHouseRenderer.off = reel >= TOWN + 60;
            if (reel == TOWN + 20 || reel == TOWN + 80) measured = now;
            if (reel == TOWN + 59 || reel == TOWN + 119) FadedWorld.LOGGER.info("Acts test: a frame of the village takes {} ms, houses {}", (now - measured) / 39 / 1000 / 1000F, reel < TOWN + 60);
        }
    }

    /** The arts of the shadow, each from outside and through the eyes of the one who uses it. */
    private static volatile boolean arts;

    private static void arts(Minecraft mc) {
        float at = reel / 30F, yaw = 90 + 35, pitch = 8;
        double x = 9.5, z = -18.5;
        boolean self = at > 6 && at < 10.5F || at > 13.5F && at < 15.5F || at > 19.5F;
        int art = reel == 30 || reel == 30 * 6 + 20 ? 0 : reel == 30 * 11 + 10 || reel == 30 * 14 ? 1 : reel == 30 * 16 ? 2 : -1;
        if (at < 10.5F) {
            float from = at < 6 ? 0 : 6;
            x -= 3.2 * between(at - from, 1.4F, 4.2F);
            if (at > 6) yaw = 100;
        } else if (at < 15.5F) {
            float hit = at < 13.5F ? 11 + 10 / 30F : 14;
            x = 12 - (at >= hit ? 7 : 0);
            yaw = at < 13.5F ? 150 : 90;
        }
        com.snowikss.fadedworld.client.act1.Arts.film = reel * 20 / 30F;
        net.minecraft.world.phys.Vec3 before = art == 1 ? new net.minecraft.world.phys.Vec3(12, 72, z) : new net.minecraft.world.phys.Vec3(x, 72, z);
        mc.player.setPos(x, 72, z);
        mc.player.xo = mc.player.xOld = x;
        mc.player.yo = mc.player.yOld = 72;
        mc.player.zo = mc.player.zOld = z;
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.yHeadRot = mc.player.yHeadRotO = mc.player.yBodyRot = mc.player.yBodyRotO = yaw;
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
        mc.options.setCameraType(self ? net.minecraft.client.CameraType.FIRST_PERSON : at < 10.5F || at > 16 ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if (art >= 0) com.snowikss.fadedworld.client.act1.Arts.begin(com.snowikss.fadedworld.network.ArtPacket.of(mc.player, art, art == 0 ? 80 : art == 2 ? 130 : 0, before));
        if (reel == 90 || reel == 250 || reel == 500) FadedWorld.LOGGER.info("Acts test: arts, {}", com.snowikss.fadedworld.client.act1.Arts.state());
        com.snowikss.fadedworld.client.act1.CircleScreen.film = 1 / 30F;
        com.snowikss.fadedworld.client.act1.StealthHud.puppet = new com.snowikss.fadedworld.network.StealthPacket(0, 0, 0, Float.NaN, 1, 3, false, 0, 8, 20, 24, 41, 60, 60, "", 0, "", 4, -6, "", 0,
                new int[]{at < 1 ? 0 : Math.max(1, 45 - (int) at), at < 11.3F ? 0 : Math.max(1, 18 - (int) (at - 11)), at < 16 ? 0 : 50});
    }

    /** The second film: the screen while one sneaks, with made-up news from the server. */
    private static volatile boolean sneak;

    private static float between(float at, float a, float b) {
        return net.minecraft.util.Mth.clamp((at - a) / (b - a), 0, 1);
    }

    private static void sneak(Minecraft mc) {
        float at = reel / 30F, go = between(at, 0, 8), k = go * go * (3 - 2 * go), yaw = -165 - 40 * k - 20 * between(at, 8, 15);
        double x = -5.5 + 8.5 * k, z = 31 - 25 * k;
        mc.player.setPos(x, 64, z);
        mc.player.xo = mc.player.xOld = x;
        mc.player.yo = mc.player.yOld = 64;
        mc.player.zo = mc.player.zOld = z;
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.setXRot(2);
        mc.player.xRotO = 2;
        com.snowikss.fadedworld.client.act1.CircleScreen.film = 1 / 30F;
        boolean in = at > 2 && at < 11.5F;
        int mood = at < 5 ? 0 : at < 8.6F ? 1 : at < 11.5F ? 2 : at < 13.4F ? 3 : 0;
        float notice = at < 5 ? 0 : at < 7 ? 0.6F * between(at, 5, 7) : at < 8 ? 0.6F - 0.35F * between(at, 7, 7.6F) : at < 11.5F ? 0.25F + 0.75F * between(at, 8, 8.6F) : 0;
        float budget = at < 3 ? 1 : at < 11.5F ? 1 - 0.85F * between(at, 3, 11.5F) : 0.15F + 0.85F * between(at, 11.8F, 14.8F);
        int carried = at > 13.2F ? 0 : at > 4.9F ? 3 : at > 4.2F ? 2 : at > 3.5F ? 1 : 0, rest = at < 7 ? 0 : Math.max(0, 45 - (int) ((at - 7) * 7)), dash = at < 9.4F ? 0 : Math.max(0, 18 - (int) ((at - 9.4F) * 5));
        com.snowikss.fadedworld.client.act1.StealthHud.puppet = new com.snowikss.fadedworld.network.StealthPacket(notice, mood, mood == 2 ? (int) (20 - at) : (int) (40 - at), at < 5 ? Float.NaN : yaw + 50 * (float) Math.sin(at * 0.9), budget, at > 3 ? 9 : 3, in,
                carried, 8, at > 13.2F ? 20 : 17, 24, 41, 60, 60, "", 0, at < 3.5F ? "Загляни в сундук у дома" : at < 13.2F ? "Возьми ещё или выноси" : "Кто-то плачет в темноте, найди", 4, -6, "", 0, new int[]{rest, dash, 0});
        if (reel == 399) com.snowikss.fadedworld.client.act1.Notes.onPacket(new com.snowikss.fadedworld.network.NotePacket("Три находки уже дома. Хорошая работа, тень.", 0xB79AE8));
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (reel < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (e.phase == TickEvent.Phase.START) {
            if (door) door(mc);
            else if (town) town(mc);
            else if (talker != 0) talk(mc);
            else if (arts) arts(mc);
            else if (sneak) sneak(mc);
            else reel(mc);
        } else {
            if (!town || valley || glade || fight || land != null || indoors != null || scene != null || reel < TOWN) photo(mc, String.format(scene != null ? scene + "_%04d" : indoors != null ? "house_%04d" : land != null ? "land_%04d" : fight ? "fight_%04d" : glade ? "glade_%04d" : valley ? "valley_%04d" : town ? "town_%04d" : door ? "door_%04d" : talker != 0 ? "talk_%04d" : arts ? "arts_%04d" : sneak ? "sneak_%04d" : "reel_%04d", reel));
            if (++reel > (scene != null ? scene.equals("folk") ? 838 : scene.equals("beasts") ? 958 : scene.equals("meet") ? 720 : scene.equals("siege") ? 900 : scene.equals("last") ? 1290 : 1470 : indoors != null ? 900 : land != null ? 720 : fight ? 660 : glade ? 930 : valley ? 840 : town ? TOWN + 120 : door ? 165 : talker != 0 ? 390 : arts ? 660 : sneak ? 480 : 565)) {
                reel = -1;
                door = false;
                if (town) {
                    pace(mc, 50);
                    com.snowikss.fadedworld.client.act1.CandleHouseRenderer.off = false;
                }
                town = valley = glade = fight = false;
                land = indoors = null;
                scene = null;
                mc.options.keyShift.setDown(false);
                com.snowikss.fadedworld.act1.Act1.blind = false;
                talker = 0;
                arts = false;
                com.snowikss.fadedworld.client.act1.Arts.film = -1;
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                com.snowikss.fadedworld.client.act1.StealthHud.puppet = null;
                com.snowikss.fadedworld.client.act1.CircleScreen.film = 0;
                com.snowikss.fadedworld.client.act1.CircleScreen.puppet = null;
                FadedWorld.LOGGER.info("Acts test: reel");
            }
        }
    }

    private static String before1;

    private static void mcShow() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.options.hideGui = false;
            mc.options.gamma().set(0.5);
            mc.options.fov().set(70);
        });
    }

    private static void snap(String name) {
        Minecraft.getInstance().execute(() -> photo(Minecraft.getInstance(), name));
    }

    /** Act 1: the way in; noticed, alarm, thrown out; a theft carried home and a lamp put out; the village from the shade; the way back. */
    private static void act1(ServerLevel l, ServerPlayer p, int view) {
        Minecraft mc = Minecraft.getInstance();
        hold = () -> { };
        mc.execute(() -> {
            mc.options.hideGui = view == 0;
            mc.options.gamma().set(0.5);
            mc.options.fov().set(70);
        });
        switch (view) {
            case 0 -> {
                p.setGameMode(GameType.SURVIVAL);
                p.getFoodData().setFoodLevel(13);
                com.snowikss.fadedworld.act1.Act1.seen(p);
                before1 = com.snowikss.fadedworld.act1.Act1.start(p);
                com.snowikss.fadedworld.game.Scheduler.later(30, () -> {
                    FadedWorld.LOGGER.info("Act1 test: start {}, {}", before1, com.snowikss.fadedworld.act1.Act1.status(p));
                    p.connection.teleport(0.5, 72, -19.5, 190, -4);
                });
            }
            // the three things on the glade, and home with them
            case 1 -> {
                var land = new com.snowikss.fadedworld.act1.HomeLand();
                land.gifts.forEach((g, part) -> {
                    if (part < 2) com.snowikss.fadedworld.act1.Act1.touch(p, new BlockPos(g.x(), 64 + g.y(), g.z()));
                });
                String have = com.snowikss.fadedworld.act1.Act1.status(p);
                p.connection.teleport(0.5, 72, 0.5, 180, 0);
                until(() -> com.snowikss.fadedworld.act1.Act1.status(p).contains("stock 3"), 100, () -> {
                    FadedWorld.LOGGER.info("Act1 test: gifts [{}], home [{}], {}", have, com.snowikss.fadedworld.act1.Act1.status(p), com.snowikss.fadedworld.act1.Act1.landStatus(p));
                    p.connection.teleport(15.5, 72, -16.5, 205, 0);
                });
            }
            // the beam of the first beacon: in the open it throws one back, at the foot of the beacon it does not reach
            case 2 -> {
                long from = l.getServer().getTickCount();
                p.connection.teleport(20.5, 68, -24.5, 190, 0);
                until(() -> p.distanceToSqr(0.5, 72, -18.5) < 9, 450, () -> {
                    long after = l.getServer().getTickCount() - from;
                    FadedWorld.LOGGER.info("Act1 test: beam, thrown back {} after {}", p.distanceToSqr(0.5, 72, -18.5) < 9, after);
                });
            }
            case 3 -> {
                p.connection.teleport(26.2, 66, -40.5, 90, 0);
                com.snowikss.fadedworld.game.Scheduler.later(60, () -> {
                    String before = com.snowikss.fadedworld.act1.Act1.landStatus(p);
                    for (int i = 0; i < 4; i++) com.snowikss.fadedworld.act1.Act1.touch(p, new BlockPos(24, 68, -41));
                    String at = com.snowikss.fadedworld.act1.Act1.landStatus(p);
                    until(() -> com.snowikss.fadedworld.act1.Act1.landStatus(p).contains("blooming false"), 400, () -> {
                        var g = new com.snowikss.fadedworld.act1.HomeLand().gifts.entrySet().stream().filter(x -> x.getValue() == 1).map(x -> new BlockPos(x.getKey().x(), 64 + x.getKey().y(), x.getKey().z())).findFirst().orElseThrow();
                        FadedWorld.LOGGER.info("Act1 test: beacon, before [{}], then [{}], now [{}], grass {}, gift {}", before, at, com.snowikss.fadedworld.act1.Act1.landStatus(p),
                                l.getBlockState(new BlockPos(22, 65, -37)).getBlock(), l.getBlockState(g).is(net.minecraft.world.level.block.Blocks.LARGE_AMETHYST_BUD));
                        p.connection.teleport(17.5, 68.5, -24.5, 200, 0);
                    });
                });
            }
            // who has hidden there is found; then the first ring, and the light goes back
            case 5 -> {
                var she = com.snowikss.fadedworld.act1.Act1.shade(0);
                if (she != null) she.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                FadedWorld.LOGGER.info("Act1 test: found {}, {}", she != null, com.snowikss.fadedworld.act1.Act1.landStatus(p));
                com.snowikss.fadedworld.act1.Act1.take(p, 1);
                com.snowikss.fadedworld.act1.Act1.take(p, 2);
                mc.execute(() -> mc.options.hideGui = true);
                p.connection.teleport(20.5, 70, 20.5, 320, 0);
            }
            case 6 -> until(() -> com.snowikss.fadedworld.act1.Act1.landStatus(p).contains("ring 76"), 600, () -> {
                com.snowikss.fadedworld.act1.Act1.gather(p);
                FadedWorld.LOGGER.info("Act1 test: ring, {}", com.snowikss.fadedworld.act1.Act1.landStatus(p));
                p.connection.teleport(0.5, 72, -21.5, 160, 0);
            });
            case 12 -> {
                mc.execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
                com.snowikss.fadedworld.game.Scheduler.later(5, () -> {
                    p.connection.teleport(0.5, 72, -2.5, 30, 2);
                    var lady = com.snowikss.fadedworld.act1.Act1.lady();
                    com.snowikss.fadedworld.game.Scheduler.later(30, () -> snap("act1_lady"));
                    com.snowikss.fadedworld.game.Scheduler.later(34, () -> lady.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND));
                    for (int i = 0; i < 2; i++) com.snowikss.fadedworld.game.Scheduler.later(60 + i * 25, () -> mc.execute(() -> {
                        if (mc.screen instanceof com.snowikss.fadedworld.client.act1.TalkScreen t) t.press(0);
                    }));
                    com.snowikss.fadedworld.game.Scheduler.later(150, () -> mc.execute(() -> FadedWorld.LOGGER.info("Act1 test: talk {}, window {}",
                            com.snowikss.fadedworld.act1.Act1.talked(p), mc.screen instanceof com.snowikss.fadedworld.client.act1.TalkScreen, com.snowikss.fadedworld.act1.Act1.ray().blockPosition())));
                });
            }
            // the old Ray comes down to the stone
            case 13 -> {
                mc.execute(() -> mc.setScreen(null));
                p.connection.teleport(14, 72, -17, -15, -4);
                until(() -> com.snowikss.fadedworld.act1.Act1.ray() != null && com.snowikss.fadedworld.act1.Act1.ray().low(), 330, () -> {
                    snap("act1_ray");
                    boolean low = com.snowikss.fadedworld.act1.Act1.ray().low();
                    com.snowikss.fadedworld.act1.Act1.ray().interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                    com.snowikss.fadedworld.game.Scheduler.later(50, () -> mc.execute(() -> FadedWorld.LOGGER.info("Act1 test: ray low {}, window {}, at {}", low,
                            mc.screen instanceof com.snowikss.fadedworld.client.act1.TalkScreen, com.snowikss.fadedworld.act1.Act1.ray().blockPosition())));
                });
            }
            // a raid: the gate, another village, the skills and the old place in it
            case 14 -> {
                mc.execute(() -> mc.setScreen(null));
                p.connection.teleport(-14.5, 72, -20.5, 0, -2);
                com.snowikss.fadedworld.game.Scheduler.later(25, () -> snap("act1_gate"));
                com.snowikss.fadedworld.game.Scheduler.later(40, () -> {
                    FadedWorld.LOGGER.info("Act1 test: raid, {}", com.snowikss.fadedworld.act1.Act1.raid(p));
                });
                com.snowikss.fadedworld.game.Scheduler.later(190, () -> {
                    snap("act1_in");
                    var at = com.snowikss.fadedworld.act1.Act1.onRoad(0, 0.5);
                    p.connection.teleport(at.x, at.y, at.z, 180, 4);
                });
            }
            case 15 -> FadedWorld.LOGGER.info("Act1 test: raided, {}", com.snowikss.fadedworld.act1.Act1.raided(p));
            // the curtain of light: from afar, at a gap, and close by
            // the circle menu, opened as the key does it, then two of its pages
            case 16 -> {
                mc.execute(() -> com.snowikss.fadedworld.client.act1.CircleScreen.ask(10));
                com.snowikss.fadedworld.game.Scheduler.later(9, () -> snap("act1_circle1"));
                com.snowikss.fadedworld.game.Scheduler.later(40, () -> snap("act1_circle2"));
                com.snowikss.fadedworld.game.Scheduler.later(50, () -> mc.execute(() -> {
                    FadedWorld.LOGGER.info("Act1 test: circle {}", mc.screen instanceof com.snowikss.fadedworld.client.act1.CircleScreen);
                    if (mc.screen instanceof com.snowikss.fadedworld.client.act1.CircleScreen s) s.choose(1);
                }));
                com.snowikss.fadedworld.game.Scheduler.later(70, () -> snap("act1_circle3"));
                com.snowikss.fadedworld.game.Scheduler.later(74, () -> mc.execute(() -> {
                    if (mc.screen instanceof com.snowikss.fadedworld.client.act1.CircleScreen s) s.choose(4);
                }));
            }
            // the circle before the town hall stands: some of it is locked
            case 18 -> mc.execute(() -> com.snowikss.fadedworld.client.act1.CircleScreen.ask(10));
            // the town hall; the land from its table; the opening
            case 9 -> {
                mc.execute(() -> mc.setScreen(null));
                FadedWorld.LOGGER.info("Act1 test: hall, {}", com.snowikss.fadedworld.act1.Act1.raise(p));
                p.connection.teleport(8.5, 72, -23.5, 20, -8);
            }
            case 11 -> {
                mc.execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
                com.snowikss.fadedworld.game.Scheduler.later(5, () -> com.snowikss.fadedworld.act1.Act1.opening(p));
                com.snowikss.fadedworld.game.Scheduler.later(60, () -> snap("act1_open1"));
                com.snowikss.fadedworld.game.Scheduler.later(200, () -> snap("act1_open2"));
            }
            default -> {
                mc.execute(() -> mc.setScreen(null));
                mc.execute(() -> mc.setScreen(null));
                com.snowikss.fadedworld.act1.Act1.leave(p);
                FadedWorld.LOGGER.info("Act1 test: home {}, mode {}, food {}, speed {}", p.level() == l, p.gameMode.getGameModeForPlayer().getName(), p.getFoodData().getFoodLevel(),
                        p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > 0.0999);
            }
        }
    }

    /** Both trees in windows of many sizes: no two skills may touch in any of them. */
    private static void raysSizes() {
        Minecraft mc = Minecraft.getInstance();
        var was = mc.screen;
        int bad = 0;
        StringBuilder where = new StringBuilder();
        int level = com.snowikss.fadedworld.client.ClientState.wispLevel;
        for (int[] w : new int[][]{{320, 240}, {340, 240}, {380, 240}, {427, 240}, {480, 270}, {512, 288}, {640, 360}, {683, 384}, {960, 540}, {1280, 720}}) {
            // As usual; with a Star that waits and one button more; before the very first choice.
            for (int k = 0; k < 3; k++) {
                com.snowikss.fadedworld.client.ClientState.wispLevel = k % 2 * 4;
                com.snowikss.fadedworld.client.RaysScreen.spare = k % 2;
                com.snowikss.fadedworld.client.RaysScreen.first = com.snowikss.fadedworld.client.RaysScreen.rayClass = k == 2 ? "" : "light";
                var r = new com.snowikss.fadedworld.client.RaysScreen();
                r.init(mc, w[0], w[1]);
                var t = new com.snowikss.fadedworld.client.WispTreeScreen();
                t.init(mc, w[0], w[1]);
                int a = r.touching(), b = t.touching();
                bad += a + b;
                if (a + b > 0) where.append(' ').append(w[0]).append('x').append(w[1]).append(new String[]{"", "+", "?"}[k]).append(':').append(a).append('/').append(b);
            }
        }
        com.snowikss.fadedworld.client.ClientState.wispLevel = level;
        com.snowikss.fadedworld.client.RaysScreen.spare = 0;
        com.snowikss.fadedworld.client.RaysScreen.first = com.snowikss.fadedworld.client.RaysScreen.rayClass = "light";
        FadedWorld.LOGGER.info("Rays test: skills that touch {}{}", bad, where);
        mc.setScreen(was);
    }

    private static ServerPlayer friend;
    private static double wasRadius;

    /** A second player without a computer behind them, enough to be looked at. */
    private static ServerPlayer guest(ServerLevel l) {
        var way = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var line = new io.netty.channel.embedded.EmbeddedChannel();
        line.pipeline().addLast("packet_handler", way);
        line.pipeline().fireChannelActive();
        // Said by the handshake of a real client; without it Forge fails on the first packet.
        line.attr(io.netty.util.AttributeKey.<String>valueOf("fml:netversion")).set(net.minecraftforge.network.NetworkConstants.NETVERSION);
        ServerPlayer q = new ServerPlayer(l.getServer(), l, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("friend".getBytes()), "Friend"));
        try {
            l.getServer().getPlayerList().placeNewPlayer(way, q);
        } catch (Exception e) {
            StringBuilder where = new StringBuilder();
            for (Throwable t = e; t != null; t = t.getCause()) {
                where.append(" | ").append(t);
                for (int i = 0; i < Math.min(7, t.getStackTrace().length); i++) where.append(" < ").append(t.getStackTrace()[i]);
            }
            FadedWorld.LOGGER.info("Watch test: the friend did not come in{}", where);
            if (!l.getServer().getPlayerList().getPlayers().contains(q)) return null;
        }
        q.setGameMode(GameType.CREATIVE);
        return q;
    }

    /** The Keeper looks through the Core at a friend: 0 still in the light, 1 they have gone beyond the Wall, 2 the same without the noise, 3 back home. */
    private static void watch(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (view == 0) {
            calling(l, p, c, "keeper", false);
            if (friend == null) friend = guest(l);
            wasRadius = s.targetRadius;
            s.radius = s.targetRadius = 40;     // room for a friend who is away and still in the light
        } else watched(view - 1);
        if (friend == null) return;
        if (view == 3) {
            com.snowikss.fadedworld.game.KeeperWatch.end(p, "");
            com.snowikss.fadedworld.game.Scheduler.later(30, () -> {
                FadedWorld.LOGGER.info("Watch test: home {}", p.position().distanceTo(Vec3.atBottomCenterOf(c)) < 12 && !p.isSpectator());
                l.getServer().getPlayerList().remove(friend);
                s.radius = s.targetRadius = wasRadius;
                friend = null;
            });
            return;
        }
        if (view == 2) {
            s.player(p.getUUID()).rayNodes.add("k4");
            return;
        }
        int x = c.getX() + (int) s.radius + (view == 0 ? -14 : 18), z = c.getZ();
        l.getChunk(x >> 4, z >> 4);
        BlockPos g = new BlockPos(x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-8, -1, -8), g.offset(8, 5, 8)))
            l.setBlock(q, (q.getY() < g.getY() ? ModBlocks.GLOOM_GRASS.get() : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        friend.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.DARK_LANTERN.get()));
        friend.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, -90, 4);
        friend.setYHeadRot(-90);
        l.getChunkSource().move(friend);
        if (view == 1) {
            Mob m = ModEntities.WEEPER.get().create(l);
            m.setNoAi(true);
            m.setSilent(true);
            m.moveTo(g.getX() + 7.5, g.getY(), g.getZ() + 2, 100, 0);
            m.setYBodyRot(100);
            m.setYHeadRot(100);
            l.addFreshEntity(m);
            return;
        }
        com.snowikss.fadedworld.game.Scheduler.later(30, () -> {
            com.snowikss.fadedworld.game.Callings.forget(p);
            p.connection.teleport(c.getX() + 0.5, c.getY(), c.getZ() + 3.5, 180, 4);
            FadedWorld.LOGGER.info("Watch test: began {}", com.snowikss.fadedworld.game.KeeperWatch.begin(p));
        });
    }

    private static void watched(int view) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> FadedWorld.LOGGER.info("Watch test: view {}, through a friend {}, beyond {}, dark {}", view, mc.getCameraEntity() != mc.player,
                com.snowikss.fadedworld.client.WorldRenderer.edgeDistance() < 0, com.snowikss.fadedworld.client.fx.DeepDark.shown() > 0.9F));
    }

    /** A meadow by the Core at dusk, the player of this class with everything open; the key is pressed for them. */
    private static void calling(ServerLevel l, ServerPlayer p, BlockPos c, String id, boolean face) {
        hold = () -> { };
        p.closeContainer();
        var s = com.snowikss.fadedworld.data.WorldState.get(p.server);
        s.corePos = c;
        s.prelude = false;
        s.radius = Math.max(s.radius, 40);
        if (s.phase.ordinal() < com.snowikss.fadedworld.data.Phase.GATHERING.ordinal()) s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
        l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(c).inflate(24)).forEach(Mob::discard);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, 0, -9), c.offset(9, 7, 9))) {
            if (!q.equals(c) && !(l.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.CropBlock)) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, -1, 9))) {
            if (!l.getBlockState(q).is(net.minecraft.world.level.block.Blocks.FARMLAND)) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        }
        l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 1), 3);
        l.setDayTime(12800);
        p.getInventory().clearContent();
        p.removeAllEffects();
        p.setGameMode(GameType.SURVIVAL);
        p.setHealth(p.getMaxHealth());
        p.connection.teleport(c.getX() + 0.5, c.getY(), c.getZ() + 5.5, face ? 0 : 180, 4);
        com.snowikss.fadedworld.game.Callings.forget(p);
        var r = s.player(p.getUUID());
        r.rayClass = id;
        r.garb = 0;
        r.rayNodes.clear();
        if (!id.isEmpty()) r.rayNodes.add(com.snowikss.fadedworld.game.Rays.keyOf(com.snowikss.fadedworld.game.Rays.Branch.of(id)));
        com.snowikss.fadedworld.game.Rays.sync(p, false);
        com.snowikss.fadedworld.game.Scheduler.later(8, () -> com.snowikss.fadedworld.game.Callings.key(p));
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(null);
            mc.options.hideGui = false;
            mc.options.fov().set(70);
            mc.gui.getChat().clearMessages(false);
            com.snowikss.fadedworld.client.Gestures.reset();
            mc.options.setCameraType(face ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.FIRST_PERSON);
        });
    }

    /** Every kind of armour on a stand, the bow or the crossbow in the hand. */
    private static void armour(ServerLevel l, ServerPlayer p, BlockPos c, boolean back) {
        BlockPos g = c.above(60);
        p.closeContainer();
        p.getInventory().clearContent();
        l.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-9, 0, -6), g.offset(9, 6, 8))) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, -3), g.offset(6, -1, 6))) l.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        var item = (java.util.function.Function<String, Item>) n -> net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(n));
        String[] tiers = {"leather", "chainmail", "iron", "golden", "diamond", "netherite"}, parts = {"helmet", "chestplate", "leggings", "boots"};
        var slots = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < tiers.length; i++) {
            var stand = new net.minecraft.world.entity.decoration.ArmorStand(l, g.getX() + 0.5 + (i - 2.5) * 1.1, g.getY(), g.getZ() + 0.5);
            stand.moveTo(stand.getX(), stand.getY(), stand.getZ(), back ? 150 : 20, 0);
            for (int k = 0; k < 4; k++) stand.setItemSlot(slots[k], new ItemStack(item.apply(tiers[i] + "_" + parts[k])));
            l.addFreshEntity(stand);
        }
        String[] hand = {"bow", "crossbow", "arrow", "leather_chestplate", "chainmail_helmet", "iron_chestplate", "golden_helmet", "diamond_chestplate", "netherite_helmet"};
        for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(item.apply(hand[i])));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        p.setGameMode(GameType.CREATIVE);
        l.setDayTime(6000);
        p.connection.teleport(g.getX() + 0.5, g.getY() + 0.1, g.getZ() + 4.2, 180, 8);
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(null);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            if (mc.player != null) mc.player.getInventory().selected = back ? 1 : 0;
        });
    }

    /** A wall of every ore, stone tools in the hands; or the bag open with all tools, metals and gems. */
    private static void ores(ServerLevel l, ServerPlayer p, BlockPos c, boolean bag) {
        BlockPos g = c.above(60);
        String[] kinds = {"coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald"};
        var item = (java.util.function.Function<String, Item>) n -> net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(n));
        p.closeContainer();
        p.getInventory().clearContent();
        String[] tiers = {"stone", "wooden", "iron", "golden", "diamond", "netherite"}, tools = {"pickaxe", "sword", "axe", "shovel", "hoe"};
        if (!bag) {
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-9, -1, -6), g.offset(9, 6, 8))) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, -3), g.offset(6, -1, 6))) l.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, 0, -3), g.offset(6, 5, -3))) l.setBlock(q, (q.getY() - g.getY() > 2 ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.DEEPSLATE).defaultBlockState(), 2);
            for (int i = 0; i < 8; i++) for (int k = 0; k < 4; k++) {
                int x = i - 4 + (k % 2);                    // two of each, one above the other, a step aside
                l.setBlock(g.offset(x, new int[]{4, 3, 2, 1}[k], -3), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                        new net.minecraft.resources.ResourceLocation((k > 1 ? "deepslate_" : "") + kinds[i] + "_ore")).defaultBlockState(), 2);
            }
            Block[] rest = {ModBlocks.LIGHT_ORE.get(), ModBlocks.DARK_ORE.get(), net.minecraft.world.level.block.Blocks.NETHER_QUARTZ_ORE,
                    net.minecraft.world.level.block.Blocks.NETHER_GOLD_ORE, net.minecraft.world.level.block.Blocks.ANCIENT_DEBRIS};
            for (int i = 0; i < rest.length; i++) l.setBlock(g.offset(i * 2 - 4, 0, -1), rest[i].defaultBlockState(), 2);
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(item.apply(tiers[i / 5] + "_" + tools[i % 5])));
        } else {
            int s = 0;
            for (String t : tiers) for (String k : tools) p.getInventory().setItem(s++, new ItemStack(item.apply(t + "_" + k)));
            for (String n : new String[]{"raw_iron", "raw_copper", "raw_gold", "iron_ingot", "copper_ingot", "coal"}) p.getInventory().setItem(s++, new ItemStack(item.apply(n)));
        }
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        p.setGameMode(bag ? GameType.SURVIVAL : GameType.CREATIVE);
        l.setDayTime(6000);
        p.connection.teleport(g.getX() + 0.5, g.getY() + 0.1, g.getZ() + 3.2, 180, -4);
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            mc.gui.getChat().clearMessages(false);
            if (mc.player != null) mc.player.getInventory().selected = 0;
            mc.setScreen(bag ? new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player) : null);
        });
    }

    /** view: 0 from the eyes, 1 from the front, 2 from behind, 3 the bag open. */
    /** Signs of distortion beside the hotbar: a thing in hand and a chestplate, in a window of the given size. */
    private static void warped(ServerLevel l, ServerPlayer p, BlockPos c, Item tool, float held, float worn, int w, int h) {
        shardGear(l, p, c, 0, 0);
        ItemStack hand = new ItemStack(tool), chest = new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE);
        com.snowikss.fadedworld.game.Distortion.set(hand, held);
        com.snowikss.fadedworld.game.Distortion.set(chest, worn);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, hand);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().getWindow().setWindowed(w, h));
    }

    private static void shardGear(ServerLevel l, ServerPlayer p, BlockPos c, int side, int view) {
        BlockPos g = c.above(60);
        BlockPos.betweenClosed(g.offset(-8, 0, -8), g.offset(8, 6, 8)).forEach(q -> l.removeBlock(q, false));
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-8, -1, -8), g.offset(8, -1, 8))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        p.closeContainer();
        p.setGameMode(view == 3 ? GameType.SURVIVAL : GameType.CREATIVE);
        p.getAbilities().flying = view != 3;
        p.onUpdateAbilities();
        p.getInventory().clearContent();
        var sides = com.snowikss.fadedworld.game.ShardArmorItem.Side.values();
        for (var a : ModItems.ARMOR.get(sides[side])) p.setItemSlot(((net.minecraft.world.item.ArmorItem) a.get()).getEquipmentSlot(), new ItemStack(a.get()));
        Item[] arms = {side == 0 ? ModItems.DAWN_GLAIVE.get() : ModItems.DARK_BLADE.get(), side == 0 ? ModItems.DARK_BLADE.get() : ModItems.DAWN_GLAIVE.get(), ModItems.MOTH_GLAIVE.get(), ModItems.BELL_BLADE.get()};
        for (int i = 0; i < 4; i++) p.getInventory().setItem(i, new ItemStack(arms[i]));
        for (int i = 0; i < 4; i++) p.getInventory().setItem(i + 4, new ItemStack(ModItems.ARMOR.get(sides[1 - side]).get(i).get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        l.setDayTime(6000);
        p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 3.0, 180, 4);
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = view == 1 || view == 2;
            com.snowikss.fadedworld.client.Gestures.reset();
            mc.gui.getChat().clearMessages(false);
            mc.options.setCameraType(view == 1 ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : view == 2 ? net.minecraft.client.CameraType.THIRD_PERSON_BACK : net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.player != null) mc.player.getInventory().selected = 0;
            mc.setScreen(view == 3 ? new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player) : null);
        });
    }

    private static final List<net.minecraft.client.player.RemotePlayer> WEARERS = new ArrayList<>();

    /** The scout's pack: 0 behind, 1 aside, 2 in front, 3 in the hand, 4 in its place in the inventory, 5 open with things inside. */
    private static void pack(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        var state = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (state.prelude) {        // these pictures may be taken alone, without the ones that open the circle
            com.snowikss.fadedworld.game.CoreManager.reveal(l.getServer(), state);
            Minecraft.getInstance().execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
            com.snowikss.fadedworld.game.Cinema.skipped(p, "prologue");        // the server's half too: no window opens during a scene
        }
        state.corePos = c;
        state.radius = Math.max(state.targetRadius, 40);
        l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 2), 3);
        shardGear(l, p, c, 0, 3);
        p.getInventory().clearContent();
        if (!com.snowikss.fadedworld.game.Packs.worn(p).isEmpty()) com.snowikss.fadedworld.game.InvTools.handle(p, "pack", 0, 0);
        p.getInventory().clearContent();
        Item[] things = {net.minecraft.world.item.Items.IRON_PICKAXE, net.minecraft.world.item.Items.DIAMOND_CHESTPLATE, net.minecraft.world.item.Items.BOW, net.minecraft.world.item.Items.RAW_IRON,
                net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.TORCH, ModItems.LIGHT_SHARD.get(), ModItems.DAWN_GLAIVE.get()};
        for (int i = 0; i < things.length; i++) p.getInventory().setItem(9 + i, new ItemStack(things[i], things[i].getMaxStackSize() > 1 ? 9 + i : 1));
        ItemStack pack = new ItemStack(ModItems.PACK.get());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pack);
        if (view != 3) pack.use(l, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        FadedWorld.LOGGER.info("Pack test: view {}, worn {}", view, !com.snowikss.fadedworld.game.Packs.worn(p).isEmpty());
        if (view == 5) {
            com.snowikss.fadedworld.game.InvTools.handle(p, "packopen", 0, 0);
            var menu = p.containerMenu;
            for (var s : List.copyOf(menu.slots)) if (s.container == p.getInventory() && s.hasItem()) menu.quickMoveStack(p, s.index);
            menu.broadcastChanges();
            FadedWorld.LOGGER.info("Pack test: open {}, inside {}", menu instanceof net.minecraft.world.inventory.ShulkerBoxMenu, com.snowikss.fadedworld.game.Packs.filled(com.snowikss.fadedworld.game.Packs.worn(p)));
        }
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.getWindow().setWindowed(1280, 720);
            mc.options.hideGui = view < 3;
            mc.options.setCameraType(view < 3 ? net.minecraft.client.CameraType.THIRD_PERSON_BACK : net.minecraft.client.CameraType.FIRST_PERSON);
            hold = () -> {
                if (mc.player == null || view > 2) return;
                float turn = view == 0 ? 25 : view == 1 ? 80 : 160;     // the figure turns, the camera stays
                mc.player.yBodyRot = mc.player.yBodyRotO = 180 + turn;
                mc.player.yHeadRot = mc.player.yHeadRotO = 180 + turn;
            };
            if (view < 4) mc.setScreen(null);
            if (view == 4) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
    }

    private static void packOff(ServerLevel l, ServerPlayer p, BlockPos c) {
        p.closeContainer();
        com.snowikss.fadedworld.game.InvTools.handle(p, "pack", 0, 0);
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.PACK.get())) n = com.snowikss.fadedworld.game.Packs.filled(s);
        FadedWorld.LOGGER.info("Pack test: off {}, things in it {}", com.snowikss.fadedworld.game.Packs.worn(p).isEmpty(), n);
        FadedWorld.LOGGER.info(com.snowikss.fadedworld.game.Packs.selfTest(p.server));
        p.getInventory().clearContent();
        hold = () -> { };
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
    }

    private static void garb(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        shardGear(l, p, c, 0, 0);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(ModItems.CROSSROADS_STAR.get()));
        BlockPos g = c.above(60);
        l.setDayTime(view == 4 ? 18000 : 6000);
        p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 3.4, 180, 8);
        if (view == 5) p.setGameMode(GameType.SURVIVAL);
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = view < 5;
            WEARERS.forEach(net.minecraft.world.entity.Entity::discard);
            WEARERS.clear();
            java.util.Map<java.util.UUID, Integer> looks = new java.util.HashMap<>();
            for (int k = 0; k < 4 && view < 5; k++) {
                var id = new java.util.UUID(7, k);
                looks.put(id, k | 12);
                var a = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(id, "Keeper" + k));
                a.setCustomNameVisible(false);
                float yaw = (view & 1) == 1 ? 180 + (k - 1.5F) * 8 : (1.5F - k) * 8;
                a.moveTo(g.getX() + 0.5 + (k - 1.5) * 1.55, g.getY(), g.getZ() + 0.2, yaw, 0);
                a.yBodyRot = a.yBodyRotO = a.yHeadRot = a.yHeadRotO = yaw;
                a.setOldPosAndRot();
                if (view == 2 || view == 3) {
                    Item[] chest = {ModItems.armor(com.snowikss.fadedworld.game.ShardArmorItem.Side.DAWN, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE), net.minecraft.world.item.Items.IRON_CHESTPLATE,
                            net.minecraft.world.item.Items.DIAMOND_CHESTPLATE, ModItems.armor(com.snowikss.fadedworld.game.ShardArmorItem.Side.DUSK, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE)};
                    a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(chest[k]));
                }
                mc.level.addPlayer(-90 - k, a);
                WEARERS.add(a);
            }
            if (mc.player != null) looks.put(mc.player.getUUID(), view >= 5 ? 2 | 12 : -1);
            com.snowikss.fadedworld.client.model.PathGarbRenderer.onPacket(new com.snowikss.fadedworld.network.GarbPacket(true, looks));
            com.snowikss.fadedworld.client.ClientState.stage = 5;
            if (view == 5) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            if (view == 6) mc.setScreen(new com.snowikss.fadedworld.client.KeeperBookScreen().open(ModItems.CROSSROADS_STAR.get()));
        });
    }

    /** Every building of the base on one floor, the same as items in the slots. */
    private static void buildings(ServerLevel l, ServerPlayer p, BlockPos c) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        BlockPos g = c.above(60);
        BlockPos.betweenClosed(g.offset(-8, 0, -8), g.offset(8, 3, 8)).forEach(q -> l.removeBlock(q, false));
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-8, -1, -8), g.offset(8, -1, 8))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(20)).forEach(ItemEntity::discard);
        Block[] all = {ModBlocks.HEARTH.get(), ModBlocks.EMBER_FORGE.get(), ModBlocks.CLEANSING_WORKSHOP.get(), ModBlocks.GREENHOUSE.get(), ModBlocks.OBSERVATORY.get(),
                ModBlocks.WATCHTOWER.get(), ModBlocks.SHADOW_TRAP.get(), ModBlocks.LIGHT_WARDEN.get(), ModBlocks.LIGHT_BLOCK.get(), ModBlocks.DISTILLER.get()};
        p.closeContainer();
        p.setGameMode(GameType.CREATIVE);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.getInventory().clearContent();
        for (int i = 0; i < all.length; i++) {
            var state = all[i].defaultBlockState();
            if (all[i] == ModBlocks.SHADOW_TRAP.get()) state = state.setValue(com.snowikss.fadedworld.game.ShadowTrapBlock.EMBERS, 3).setValue(com.snowikss.fadedworld.game.ShadowTrapBlock.SHARDS, 2);
            l.setBlock(g.offset(i % 5 * 2 - 4, 0, i / 5 * 2 - 1), state, 3);
            if (i < 9) p.getInventory().setItem(i, new ItemStack(all[i]));
        }
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        l.setDayTime(6000);
        p.connection.teleport(g.getX() + 0.5, g.getY() + 1.4, g.getZ() + 5.6, 180, 28);
    }

    private static void lanterns(ServerLevel l, ServerPlayer p, BlockPos c, boolean front) {
        BlockPos g = c.above(60);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-8, -1, -8), g.offset(8, -1, 8))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        for (int t = 1; t <= 3; t++) l.setBlock(g.offset(t * 2 - 4, 0, -1), ModBlocks.LIGHT_BEACON.get().defaultBlockState().setValue(com.snowikss.fadedworld.game.LightBeaconBlock.TIER, t), 3);
        l.setBlock(g.offset(-2, 0, 1), ModBlocks.DISTILLER.get().defaultBlockState(), 3);
        p.closeContainer();
        p.setGameMode(GameType.CREATIVE);
        p.getAbilities().flying = true;       // the floor reaches the client a moment later
        p.onUpdateAbilities();
        p.getInventory().clearContent();
        for (int i = 0; i < 3; i++) {
            ItemStack light = new ItemStack(ModItems.LIGHT_LANTERN.get()), dark = new ItemStack(ModItems.DARK_LANTERN.get());
            com.snowikss.fadedworld.game.LightLanternItem.setCharge(light, new int[]{300, 60, 0}[i]);
            dark.setDamageValue(new int[]{0, 240, 299}[i]);
            p.getInventory().setItem(i, light);
            p.getInventory().setItem(i + 3, dark);
            p.getInventory().setItem(i + 6, com.snowikss.fadedworld.game.WispWearItem.stack(i + 2));
        }
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(ModItems.DARK_LANTERN.get()));
        if (!front) for (int i = 0; i < 2; i++) {
            ItemEntity e = new ItemEntity(l, g.getX() + i * 2 - 0.5, g.getY() + 0.1, g.getZ() + 1, p.getInventory().getItem(i * 3).copy(), 0, 0, 0);
            e.setNeverPickUp();
            l.addFreshEntity(e);
        }
        Item[] small = {ModItems.LIGHT_SHARD.get(), ModItems.DARK_SHARD.get(), ModItems.SMOLDERING_EMBER.get()};
        for (int i = 0; i < 3 && !front; i++) {
            ItemEntity e = new ItemEntity(l, g.getX() + 2 + i * 0.6, g.getY() + 0.1, g.getZ() + 1.8, new ItemStack(small[i]), 0, 0, 0);
            e.setNeverPickUp();
            l.addFreshEntity(e);
        }
        l.setDayTime(14000);
        p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 4.0, 180, 12);
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(null);
            mc.options.hideGui = false;
            mc.options.fov().set(70);
            com.snowikss.fadedworld.client.Gestures.reset();       // the last film leaves a frozen hand
            mc.gui.getChat().clearMessages(false);
            mc.options.setCameraType(front ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.player != null) mc.player.getInventory().selected = 0;
        });
    }

    /** As {@link #world}, but the Wall moves by itself, as it does in a scene. */
    private static void cinema(BlockPos at, float radius, boolean igniting) {
        float shown = ClientState.shownRadius;
        world(at, radius, igniting);
        ClientState.shownRadius = Math.abs(shown - radius) > 40 ? radius : shown;
        Minecraft.getInstance().options.hideGui = false;
    }

    private static void world(BlockPos at, float radius, boolean igniting) {
        if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null);
        ClientState.hasCore = true;
        ClientState.core = at;
        ClientState.stage = 4;
        ClientState.radius = ClientState.shownRadius = radius;
        ClientState.igniting = igniting;
    }

    /** A wall of stone with ore inside, the small light in front of it. */
    /** The light free to do what it likes, its Keeper looking east on a floor of their own. */
    private static void moodScene(ServerLevel l, ServerPlayer p, BlockPos c) {
        MINE = null;
        l.setDayTime(6000);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-7, 0, 1), c.offset(9, 6, 10))) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        com.snowikss.fadedworld.game.Rescue.forget(p.getUUID());
        com.snowikss.fadedworld.game.Rescue.sync(l.getServer());
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.setGameMode(GameType.SURVIVAL);
        if (mob(l, p, c, ModEntities.EMBER_WISP.get()) instanceof EmberWisp w) w.pointTicks = 0;
        l.setDayTime(6000);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.connection.teleport(c.getX() + 0.5, c.getY(), c.getZ() + 7.5, -90, 12);
        Minecraft.getInstance().execute(() -> {
            Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().options.hideGui = false;
            Minecraft.getInstance().gui.getChat().clearMessages(false);
        });
    }

    private static void workScene(ServerLevel l, ServerPlayer p, BlockPos c, boolean tree) {
        moodScene(l, p, c);
        BlockPos at = c.offset(3, 1, 7);
        for (int y = 0; y <= (tree ? 4 : 1); y++) {
            l.setBlock(at.atY(c.getY() + y), (tree ? net.minecraft.world.level.block.Blocks.OAK_LOG : net.minecraft.world.level.block.Blocks.OBSIDIAN).defaultBlockState(), 3);
        }
        if (!tree) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
        else p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
        Minecraft.getInstance().execute(() -> {
            MINE = at;
            mineTicks = -20;
        });
    }

    private static void harvestReport(ServerLevel l, ServerPlayer p, BlockPos c) {
        int young = 0, left = 0;
        for (int i = 0; i < 6; i++) {
            BlockPos bed = c.offset(4 + i % 3, 0, 6 + i / 3 * 2);
            var s = l.getBlockState(bed);
            if (s.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop) {
                // a bed may have grown a step while we waited
                if (crop.getAge(s) <= 1) young++;
                if (i == 5 && crop.getAge(s) >= 3) left++;
            }
            l.setBlock(bed.above(3), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            l.setBlock(bed, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            l.setBlock(bed.below(), ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        }
        FadedWorld.LOGGER.info("Harvest test: planted again {}, young left {}, wheat brought {}", young, left, p.getInventory().countItem(net.minecraft.world.item.Items.WHEAT));
        var r = com.snowikss.fadedworld.data.WorldState.get(l.getServer()).player(p.getUUID());
        r.hasWisp = false;
        r.wispNodes.remove("fetch");
    }

    /** How far from the crosshair the light hangs and what it is at: it must neither hide the work nor catch the blow. */
    private static void moodReport(ServerPlayer p, String scene) {
        for (EmberWisp w : p.serverLevel().getEntitiesOfClass(EmberWisp.class, p.getBoundingBox().inflate(12))) {
            Vec3 to = w.position().add(0, 0.15, 0).subtract(p.getEyePosition());
            FadedWorld.LOGGER.info("Wisp mood test: {}, mood {}, off crosshair {}, away {}, in the way {}, feels {}", scene, w.mood(),
                    Math.round(Math.toDegrees(Math.acos(p.getViewVector(1).dot(to.normalize())))), String.format(java.util.Locale.ROOT, "%.1f", to.length()), w.isPickable(), w.feel());
        }
    }

    private static void oreScene(ServerLevel l, ServerPlayer p, BlockPos c, float yaw) {
        l.setDayTime(6000);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-7, 0, 0), c.offset(9, 6, 4))) l.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        BlockPos ore = c.offset(2, 1, 2);
        l.setBlock(ore, net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState(), 3);
        com.snowikss.fadedworld.game.Rescue.forget(p.getUUID());
        com.snowikss.fadedworld.game.Rescue.sync(l.getServer());
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        Mob m = mob(l, p, c, ModEntities.EMBER_WISP.get());
        if (m instanceof EmberWisp w) {
            w.pointAt = ore;
            w.pointOre = true;
        }
        p.connection.teleport(c.getX() + 0.5, c.getY() + 0.2, c.getZ() + 9.3, yaw, 0);
        Minecraft.getInstance().execute(() -> {
            Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().options.hideGui = false;
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.getInventory().selected = 2;
        });
        // A little later: before the new stone has reached the client, it sees air there and lets the ore go.
        com.snowikss.fadedworld.game.Scheduler.later(10, () -> Minecraft.getInstance().execute(() -> com.snowikss.fadedworld.client.OreGuide.show(ore, 400)));
    }

    private static BlockPos gameBlock(ServerLevel l, ServerPlayer p, net.minecraft.world.level.block.Block block, ItemStack hand) {
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12)).forEach(ItemEntity::discard);
        // the platform ends here: what jumps out of the block must not fall off it
        BlockPos floor = p.blockPosition().offset(0, -1, 2);
        for (BlockPos q : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(3, 0, 3))) if (l.getBlockState(q).isAir()) l.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        station(l, p, p.blockPosition(), block);
        p.getInventory().clearContent();
        p.getInventory().selected = 0;
        p.getInventory().setItem(0, hand);
        com.snowikss.fadedworld.client.MiniGameScreen.itself = true;
        return p.blockPosition().offset(0, 0, 2);
    }

    /** How many of a thing the player has or could pick up. */
    private static int got(ServerLevel l, ServerPlayer p, Item item) {
        int n = p.getInventory().countItem(item);
        for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12))) if (e.getItem().is(item)) n += e.getItem().getCount();
        return n;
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

    private static BlockPos sickSpot;

    /** The land beyond the Wall by day: from a hill and from the eyes of a Keeper. */
    private static void sickLand(ServerLevel l, ServerPlayer p, int view) {
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        var solid = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        if (view == 0) {
            int best = -1;
            for (int i = 0; i < 9; i++) {      // dry land with some trees on it
                BlockPos at = new BlockPos((int) (s.corePos.getX() + Math.cos(i * 0.7) * 210), 0, (int) (s.corePos.getZ() + Math.sin(i * 0.7) * 210));
                int score = 0;
                for (BlockPos q : BlockPos.betweenClosed(at.offset(-24, 0, -24), at.offset(24, 0, 24))) {
                    if ((q.getX() + q.getZ() & 3) != 0) continue;
                    l.getChunk(q);
                    int y = l.getHeight(solid, q.getX(), q.getZ());
                    if (!l.getFluidState(new BlockPos(q.getX(), y - 1, q.getZ())).isEmpty()) continue;
                    boolean leaves = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, q.getX(), q.getZ()) > y;
                    score += leaves ? 3 : 2;
                }
                if (score > best) {
                    best = score;
                    sickSpot = at.immutable();
                }
            }
            FadedWorld.LOGGER.info("Shot sick land: {} ms at {}", com.snowikss.fadedworld.game.Blight.force(l, sickSpot, 4, s.radius), sickSpot);
        }
        l.setDayTime(4000);
        p.setGameMode(GameType.SPECTATOR);
        double x = sickSpot.getX() + 0.5, z = sickSpot.getZ() + (view == 0 ? 26.5 : 8.5);
        int y = l.getHeight(solid, (int) Math.floor(x), (int) Math.floor(z));
        if (view == 0) {
            for (int i = -4; i <= 4; i++) for (int k = -12; k <= 2; k += 2) y = Math.max(y, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x) + i, (int) Math.floor(z) + k));
        } else {
            // the clearest place nearby: an open view to the north
            int best = -1;
            for (int i = -20; i <= 20; i += 2) for (int k = -4; k <= 20; k += 2) {
                int gx = sickSpot.getX() + i, gz = sickSpot.getZ() + k, g = l.getHeight(solid, gx, gz), free = 0;
                if (!l.getFluidState(new BlockPos(gx, g - 1, gz)).isEmpty() || l.getBlockState(new BlockPos(gx, g - 1, gz)).is(net.minecraft.tags.BlockTags.LOGS)) continue;
                while (free < 14 && l.getBlockState(new BlockPos(gx, g + 1, gz - free)).isAir() && l.getBlockState(new BlockPos(gx + 1, g + 1, gz - free)).isAir()) free++;
                if (free <= best) continue;
                best = free;
                x = gx + 0.5;
                z = gz + 0.5;
                y = g;
            }
        }
        p.connection.teleport(x, y + (view == 0 ? 3 : 0.2), z, 180, view == 0 ? 22 : 2);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.setScreen(null);
            mc.options.hideGui = true;
            mc.getWindow().setWindowed(1280, 720);
            com.snowikss.fadedworld.client.QuietView.set(null);
            com.snowikss.fadedworld.client.QuietView.inside = 0;
        });
    }

    /** The place beyond the Wall on the real ground, grown up: from outside, under the crown, and disturbed. */
    private static void quiet(ServerLevel l, ServerPlayer p, int view) {
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        l.setDayTime(14000);
        if (view == 0) {
            if (s.corePos == null) s.corePos = l.getSharedSpawnPos();
            FadedWorld.LOGGER.info("Shot place: {}", com.snowikss.fadedworld.game.Quiet.force(l.getServer(), 4));
        }
        BlockPos o = com.snowikss.fadedworld.game.Quiet.center(s);
        if (o == null) return;
        l.getEntitiesOfClass(com.snowikss.fadedworld.entity.Stillkin.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
        double dx = s.corePos.getX() - o.getX(), dz = s.corePos.getZ() - o.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        dx /= d;
        dz /= d;
        double back = view == 0 ? 13 : view == 1 ? 7.5 : 11;
        for (long b : s.quiet.getLongArray("blooms")) {
            BlockPos at = BlockPos.of(b);
            if (l.getBlockState(at).is(ModBlocks.HUSH_BLOOM.get())) l.setBlock(at, ModBlocks.HUSH_BLOOM.get().defaultBlockState().setValue(com.snowikss.fadedworld.game.QuietBlocks.Bloom.STAGE, 2), 3);
        }
        for (long b : s.quiet.getLongArray("tree")) {
            BlockPos at = BlockPos.of(b);
            var st = l.getBlockState(at);
            if (view == 2 && st.is(ModBlocks.SILENT_WOOD.get()) && st.getValue(com.snowikss.fadedworld.game.QuietBlocks.Wood.EYE) == 1) l.setBlock(at, st.setValue(com.snowikss.fadedworld.game.QuietBlocks.Wood.EYE, 2), 3);
        }
        double[][] folk = {{3.6, 1.9, 0}, {4.6, -3.0, view == 2 ? 2 : 1}};
        for (double[] f : folk) {
            var k = ModEntities.STILLKIN.get().create(l);
            if (k == null) continue;
            double x = o.getX() + 0.5 + dx * f[0] - dz * f[1], z = o.getZ() + 0.5 + dz * f[0] + dx * f[1];
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + (float) f[1] * 9;
            k.setNoAi(true);
            k.home = o;
            k.setPose((int) f[2], 100000);
            k.moveTo(x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z, yaw, 0);
            k.setYBodyRot(yaw);
            k.setYHeadRot(yaw);
            l.addFreshEntity(k);
        }
        p.setGameMode(GameType.SPECTATOR);
        double px = o.getX() + 0.5 + dx * back, pz = o.getZ() + 0.5 + dz * back;
        double py = Math.max(o.getY() + 0.4, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px), (int) Math.floor(pz)) + 0.2);
        p.connection.teleport(px, py, pz, (float) Math.toDegrees(Math.atan2(dx, -dz)), view == 0 ? -16 : -5);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.setScreen(null);
            mc.options.hideGui = true;
            mc.getWindow().setWindowed(1280, 720);
            com.snowikss.fadedworld.client.QuietView.set(o);
            com.snowikss.fadedworld.client.QuietView.inside = 1;
        });
    }

    /** What the holder of the Dark lantern sees: their own shade where the step back leads; dissolved, with a shadow going by. */
    private static void darkLantern(ServerLevel l, ServerPlayer p, BlockPos c, boolean hide) {
        Mob m = mob(l, p, c, ModEntities.WEEPER.get());
        if (hide) m.moveTo(c.getX() - 0.7, c.getY(), c.getZ() + 4.6, -70, 0);
        else m.discard();
        m.setYBodyRot(-70);
        m.setYHeadRot(-70);
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().clearContent();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.DARK_LANTERN.get()));
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-4, 0, 5), c.offset(4, 2, 10))) l.removeBlock(q, false);
        p.connection.teleport(c.getX() + 0.5, c.getY(), c.getZ() + 9.3, 180, 2);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.setScreen(null);
            mc.options.hideGui = false;
            com.snowikss.fadedworld.client.QuietHud.reset();
            com.snowikss.fadedworld.client.DarkLanternView.shotShade = hide ? null : new net.minecraft.world.phys.Vec3(c.getX() + 0.1, c.getY(), c.getZ() + 5.6);
            com.snowikss.fadedworld.client.DarkLanternView.shotHide = hide;
        });
    }

    /** The cards of the quiet place, with the longest texts. */
    private static void quietCards(int k) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.options.hideGui = false;
            com.snowikss.fadedworld.client.QuietHud.reset();
            for (var pk : com.snowikss.fadedworld.game.QuietCards.demo(k)) com.snowikss.fadedworld.client.QuietHud.onPacket(pk);
        });
    }

    private static void show(ServerLevel l, BlockPos c, double x, double y, ItemStack stack) {
        ItemEntity e = new ItemEntity(l, c.getX() + 0.5 + x, c.getY() + y, c.getZ() + 7, stack, 0, 0, 0);
        e.setNoGravity(true);
        e.setNeverPickUp();
        l.addFreshEntity(e);
    }

    /** A long floor high up, the player on it in survival, one shadow some blocks to the south of them. */
    private static void meet(ServerLevel l, ServerPlayer p, BlockPos c, EntityType<? extends Mob> type, int far, float yaw, java.util.function.Consumer<Mob> then) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20)).forEach(Mob::discard);
        BlockPos g = c.above(100);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, -6), g.offset(6, -1, 32))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        l.setBlock(g.offset(-4, 0, 3), ModBlocks.LIGHT_BLOCK.get().defaultBlockState(), 3);
        l.getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false, l.getServer());
        p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, yaw, 0);
        com.snowikss.fadedworld.game.Scheduler.later(15, () -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.setHealth(p.getMaxHealth());
            p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, yaw, 0);
            Mob m = type.create(l);
            m.setPersistenceRequired();
            m.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5 + far, 180, 0);
            l.addFreshEntity(m);
            m.setTarget(p);
            then.accept(m);
        });
    }

    /** One new mob against a player who stands still and looks away from time to time: it has to hurt, within 300 ticks and not at once. */
    private static void fights(ServerLevel l, ServerPlayer p, BlockPos c, EntityType<? extends Mob> type, int far) {
        meet(l, p, c, type, far, 0, m -> {
            // Skulkers bite only those who do not watch.
            if (type == ModEntities.SKULKER.get()) com.snowikss.fadedworld.game.Scheduler.later(60, () -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, 0));
            fightsWait(p, m, 0, new StringBuilder());
        });
    }

    private static void fightsWait(ServerPlayer p, Mob m, int t, StringBuilder way) {
        com.snowikss.fadedworld.game.Scheduler.later(1, () -> {
            boolean hurt = p.getHealth() < p.getMaxHealth();
            if (t % 10 == 0) way.append(String.format(java.util.Locale.ROOT, " %.1f", m.distanceTo(p))).append(m instanceof com.snowikss.fadedworld.entity.SkulkerEntity s ? s.thoughts() : "");
            if (!hurt && t < 290 && !m.isRemoved()) {
                fightsWait(p, m, t + 1, way);
                return;
            }
            FadedWorld.LOGGER.info("Horde fight: {} hurt {} after {} ticks, health left {}, {} blocks away, way{}", EntityType.getKey(m.getType()).getPath(), hurt, t, p.getHealth(),
                    String.format(java.util.Locale.ROOT, "%.1f", m.distanceTo(p)), way);
            m.setNoAi(true);
            p.removeAllEffects();
            p.setGameMode(GameType.SPECTATOR);
            p.connection.teleport(m.getX() + 1.2, m.getY() + 0.2, m.getZ() - 4.2, 14, 4);
        });
    }

    private static com.snowikss.fadedworld.entity.KnockerEntity guest;

    /** A picture to be shown to people: an old tunnel, a big window, nothing of the test in sight. */
    private static void knockerPoster(ServerLevel l, ServerPlayer p, BlockPos c) {
        var B = new Object() {
            final net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState(), rubble = net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                    tuff = net.minecraft.world.level.block.Blocks.TUFF.defaultBlockState(), iron = net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(),
                    log = net.minecraft.world.level.block.Blocks.OAK_FENCE.defaultBlockState(), beam = net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState();
        };
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40)).forEach(Mob::discard);
        BlockPos g = c.above(30);
        var random = new java.util.Random(7);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -4, -4), g.offset(6, 7, 26))) {
            int r = random.nextInt(24);
            l.setBlock(q, r == 0 ? B.iron : r < 5 ? B.tuff : r < 9 ? B.rubble : B.stone, 2);
        }
        for (int z = -2; z < 24; z++) for (int x = -2; x <= 2; x++) for (int y = 0; y < 4; y++) {
            boolean edge = Math.abs(x) == 2 || y == 3;
            if (!edge || random.nextInt(3) == 0 && !(Math.abs(x) == 2 && y == 3)) l.removeBlock(g.offset(x, y, z), false);
        }
        for (int z = 1; z < 24; z++) if (z % 7 != 5) l.setBlock(g.offset(0, 0, z), net.minecraft.world.level.block.Blocks.RAIL.defaultBlockState(), 2);
        for (int z = 6; z < 24; z += 6) {
            for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x += 2) l.setBlock(g.offset(x, y, z), y == 2 ? B.beam : B.log, 2);
            l.setBlock(g.offset(0, 2, z), B.beam, 2);
        }
        l.setBlock(g.offset(1, 0, 9), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState(), 3);
        l.setBlock(g.offset(1, 0, -2), net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState(), 3);
        guest = ModEntities.KNOCKER.get().create(l);
        guest.setNoAi(true);
        guest.setPersistenceRequired();
        guest.moveTo(g.getX() + 0.35, g.getY(), g.getZ() + 3.6, 172, 0);
        guest.setYBodyRot(172);
        guest.setYHeadRot(176);
        l.addFreshEntity(guest);
        p.setGameMode(GameType.SPECTATOR);
        p.connection.teleport(g.getX() + 0.6, g.getY() - 0.1, g.getZ() + 0.6, 3, -2);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().getWindow().setWindowed(1920, 1080));
    }

    /** A wave for four Keepers comes to the Core from two sides. */
    private static void siegePoster(ServerLevel l, ServerPlayer p, BlockPos c) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(80)).forEach(Mob::discard);
        BlockPos g = c.above(60);
        var random = new java.util.Random(11);
        l.setDayTime(13400);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-24, -1, -26), g.offset(24, 14, 12))) {
            var b = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            if (q.getY() < g.getY()) b = (q.getZ() < g.getZ() - 9 - random.nextInt(4) ? ModBlocks.ASH_SOIL.get() : random.nextInt(5) == 0 ? net.minecraft.world.level.block.Blocks.COARSE_DIRT : random.nextInt(3) == 0 ? net.minecraft.world.level.block.Blocks.PODZOL : net.minecraft.world.level.block.Blocks.GRASS_BLOCK).defaultBlockState();
            else if (q.getY() == g.getY() && q.distSqr(g) > 12 && q.getZ() < g.getZ() + 5 && random.nextInt(4) == 0) b = (q.getZ() < g.getZ() - 9 ? net.minecraft.world.level.block.Blocks.DEAD_BUSH : net.minecraft.world.level.block.Blocks.GRASS).defaultBlockState();
            l.setBlock(q, b, 2);
        }
        l.setBlock(g, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 3), 3);
        for (int[] t : new int[][]{{-4, -2}, {4, -2}, {9, -4}, {-1, -5}}) l.setBlock(g.offset(t[0], 0, t[1]), net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState(), 3);
        List<EntityType<? extends Mob>> kinds = List.of(ModEntities.SKULKER.get(), ModEntities.WEEPER.get(), ModEntities.DUSTLING.get(), ModEntities.SOOTER.get(), ModEntities.SKULKER.get(), ModEntities.WEEPER.get());
        for (int i = 0; i < 12; i++) {
            Mob m = (i == 9 ? ModEntities.GLUTTON.get() : kinds.get(i % 6)).create(l);
            if (m == null) continue;
            double[] at = {-7, -4, -4.5, -6, -2, -4.5, 0.5, -6.5, 2.5, -3.5, 4.6, -5.5, 6.6, -3, 8.6, -5.5, 11, -4, 12, -8, 7, -9, 3, -9.5};
            double x = at[i * 2], z = at[i * 2 + 1];
            float yaw = (float) Math.toDegrees(Math.atan2(-z, -x)) - 90;
            m.setNoAi(true);
            m.setPersistenceRequired();
            m.moveTo(g.getX() + 0.5 + x, g.getY(), g.getZ() + 0.5 + z, yaw, 0);
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
            l.addFreshEntity(m);
        }
        p.setGameMode(GameType.SPECTATOR);
        p.connection.teleport(g.getX() + 5.5, g.getY() - 0.4, g.getZ() + 6.5, 176, -5);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.options.hideGui = true;
            mc.getWindow().setWindowed(1920, 1080);
        });
    }

    /** The guest of the mines, all three ways to show itself: right before the eyes, for half a heart; and when half a heart is all there is, for nothing. */
    private static void knocker(ServerLevel l, ServerPlayer p, BlockPos c, int way) {
        if (way == 1) {     // the first after the poster of the siege
            l.setDayTime(6000);
            l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(80)).forEach(Mob::discard);
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-24, 59, -26), c.offset(24, 60, 12))) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-6, 26, -4), c.offset(6, 37, 26))) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().getWindow().setWindowed(854, 480));
        BlockPos g = c.above(100);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-3, 0, -2), g.offset(3, 5, 4))) l.removeBlock(q, false);
        meet(l, p, c, ModEntities.KNOCKER.get(), 14, 0, m -> {
            if (way == com.snowikss.fadedworld.entity.KnockerEntity.HOLE) l.setBlock(g.offset(0, 1, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            guest = (com.snowikss.fadedworld.entity.KnockerEntity) m;
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false);
            guest.haunt(p, way != 0, way);
            if (way == com.snowikss.fadedworld.entity.KnockerEntity.HOLE) com.snowikss.fadedworld.game.Scheduler.later(290, () -> p.gameMode.destroyBlock(g.offset(0, 1, 2)));
            until(() -> guest.isFacing() || guest.isRemoved(), 640, () -> {
                float before = way == com.snowikss.fadedworld.entity.KnockerEntity.CEILING ? 1 : p.getMaxHealth();
                p.setHealth(before);
                com.snowikss.fadedworld.game.Scheduler.later(12, () -> {
                    FadedWorld.LOGGER.info("Knocker test: way {}, face {}, health {} then {}, on the screen {}", way, guest.isFacing(), before, p.getHealth(), com.snowikss.fadedworld.client.fx.FrightFx.faced());
                });
            });
        });
    }

    /** The player turns round so many ticks after the first word: the guest stands there, the nearer the later, takes nothing and goes. */
    private static void knockerMet(ServerLevel l, ServerPlayer p, BlockPos c, int late) {
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-6, 26, -4), c.offset(6, 37, 26))) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        Minecraft.getInstance().execute(() -> {
            Minecraft.getInstance().getWindow().setWindowed(854, 480);
            Minecraft.getInstance().options.hideGui = false;       // the words are drawn with the HUD
        });
        meet(l, p, c, ModEntities.KNOCKER.get(), 14, 180, m -> {
            var k = (com.snowikss.fadedworld.entity.KnockerEntity) m;
            k.haunt(p, true, 0);
            until(() -> k.isWarning() || k.isRemoved(), 500, () -> com.snowikss.fadedworld.game.Scheduler.later(late, () -> {
                float before = p.getHealth();
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 0);
                until(() -> k.isMet() || k.isRemoved(), 60, () -> {
                    String far = String.format(java.util.Locale.ROOT, "%.1f", k.distanceTo(p));
                    until(k::isRemoved, 120, () -> FadedWorld.LOGGER.info("Knocker met: turned after {}, {} blocks away, gone {}, unhurt {}", late, far, k.isRemoved(), p.getHealth() == before));
                });
            }));
        });
    }

    /** What the player sees a second and a half after the face is gone. */
    private static void fright(ServerPlayer p) {
        com.snowikss.fadedworld.game.Scheduler.later(90, () -> FadedWorld.LOGGER.info("Knocker test: gone {}", guest.isRemoved()));
    }

    /** The Glutton walks up and comes down on the player: the blow must land once and be survivable, then its belly stays open for the picture. */
    private static void slam(ServerLevel l, ServerPlayer p, BlockPos c) {
        meet(l, p, c, ModEntities.GLUTTON.get(), 9, 0, m -> slamWait(p, (com.snowikss.fadedworld.entity.GluttonEntity) m, 0, 0));
    }

    /** The same blow of a Weeper against no armour, iron and diamond, early and late in the Epoch; then the beam of the lantern on a row of foes. */
    private static void might(ServerLevel l, ServerPlayer p, BlockPos c) {
        meet(l, p, c, ModEntities.WEEPER.get(), 7, 0, m -> {
            m.setNoAi(true);
            var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
            int stage = s.stage;
            Item[][] sets = {{}, {net.minecraft.world.item.Items.IRON_BOOTS, net.minecraft.world.item.Items.IRON_LEGGINGS, net.minecraft.world.item.Items.IRON_CHESTPLATE, net.minecraft.world.item.Items.IRON_HELMET},
                    {net.minecraft.world.item.Items.DIAMOND_BOOTS, net.minecraft.world.item.Items.DIAMOND_LEGGINGS, net.minecraft.world.item.Items.DIAMOND_CHESTPLATE, net.minecraft.world.item.Items.DIAMOND_HELMET}};
            java.util.List<net.minecraft.world.entity.EquipmentSlot> slots = java.util.List.of(net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.HEAD);
            StringBuilder out = new StringBuilder();
            for (int k = 0; k < 6; k++) {
                int set = k / 2, late = k % 2;
                com.snowikss.fadedworld.game.Scheduler.later(2 + k * 4, () -> {
                    s.stage = late == 1 ? 3 : 1;
                    for (int i = 0; i < sets[set].length; i++) p.setItemSlot(slots.get(i), new ItemStack(sets[set][i]));
                });
                com.snowikss.fadedworld.game.Scheduler.later(4 + k * 4, () -> {       // the armour counts from the next tick on
                    p.setHealth(p.getMaxHealth());
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().mobAttack(m), 5);
                    out.append(String.format(java.util.Locale.ROOT, " %.1f", p.getMaxHealth() - p.getHealth()));
                    p.setHealth(p.getMaxHealth());
                });
            }
            com.snowikss.fadedworld.game.Scheduler.later(32, () -> {
                s.stage = stage;
                p.removeAllEffects();
                p.connection.teleport(m.getX(), m.getY(), m.getZ() - 7, 0, 0);       // six blows have pushed the player away
                ItemStack lamp = new ItemStack(ModItems.LIGHT_LANTERN.get());
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, lamp);
                double fist = p.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                EntityType<?>[] row = {ModEntities.DUSTLING.get(), ModEntities.SOOTER.get(), EntityType.HUSK};
                for (int i = 0; i < row.length; i++) {
                    Mob e = (Mob) row[i].create(l);
                    e.setNoAi(true);
                    e.moveTo(m.getX() + (i < 1 ? -2 : i * 2), m.getY(), m.getZ() + 1, 180, 0);
                    l.addFreshEntity(e);
                }
                com.snowikss.fadedworld.game.Scheduler.later(8, () -> {
                    StringBuilder hit = new StringBuilder();
                    for (Mob e : l.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(6))) {
                        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getEyePosition());
                        p.getCooldowns().removeCooldown(lamp.getItem());
                        float before = e.getHealth();
                        lamp.use(l, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                        if (e.getHealth() < before) hit.append(' ').append(EntityType.getKey(e.getType()).getPath());
                    }
                    // one more for the picture
                    com.snowikss.fadedworld.game.Scheduler.later(24, () -> {
                        p.connection.teleport(m.getX(), m.getY(), m.getZ() - 5, 0, 4);
                        com.snowikss.fadedworld.game.Scheduler.later(5, () -> lamp.use(l, p, net.minecraft.world.InteractionHand.MAIN_HAND));
                    });
                    FadedWorld.LOGGER.info("Might test: weeper{}, beam on{}, lantern in hand {}", out, hit, Math.round(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) - fist));
                });
            });
        });
    }

    private static void slamWait(ServerPlayer p, com.snowikss.fadedworld.entity.GluttonEntity m, int t, int opened) {
        com.snowikss.fadedworld.game.Scheduler.later(1, () -> {
            int at = opened == 0 && m.isOpen() ? t : opened;
            boolean hurt = p.getHealth() < p.getMaxHealth();
            if (!hurt && t < 290 && !m.isRemoved()) {
                slamWait(p, m, t + 1, at);
                return;
            }
            FadedWorld.LOGGER.info("Glutton test: hurt {}, warned {} ticks before, health left {}, open {}", hurt, at == 0 ? 0 : t - at, p.getHealth(), m.isOpen());
            com.snowikss.fadedworld.game.Scheduler.later(12, () -> {
                m.setNoAi(true);
                p.setGameMode(GameType.SPECTATOR);
                p.connection.teleport(m.getX() + 1.2, m.getY() + 0.3, m.getZ() - 4.2, 14, 4);
            });
        });
    }

    // ------------------------------------------------------------------ the rare beasts

    private static com.snowikss.fadedworld.entity.BeastEntity beast;
    private static BlockPos hall;

    private static void until(java.util.function.BooleanSupplier done, int most, Runnable then) {
        com.snowikss.fadedworld.game.Scheduler.later(1, () -> {
            if (done.getAsBoolean() || most <= 0) then.run();
            else until(done, most - 1, then);
        });
    }

    /** A hall high in the air with the player and the beast in it. */
    private static void enter(ServerLevel l, ServerPlayer p, BlockPos c, com.snowikss.fadedworld.game.Beasts.Kind kind, int hx, int hz, int h, java.util.function.Consumer<BlockPos> build) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40)).forEach(Mob::discard);
        BlockPos g = hall = c.above(110);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-hx - 1, -1, -hz - 1), g.offset(hx + 1, h, hz + 1))) {
            boolean shell = q.getY() < g.getY() || Math.abs(q.getX() - g.getX()) > hx || Math.abs(q.getZ() - g.getZ()) > hz;
            l.setBlock(q, (shell ? ModBlocks.SHADED_STONE.get() : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        }
        build.accept(g);
        l.setDayTime(6000);
        l.getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false, l.getServer());
        p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 5.5, 180, 0);
        com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.removeAllEffects();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 4000, 2, false, false));      // one naked player, several blows
            p.setHealth(p.getMaxHealth());
            beast = kind.type().create(l);
            beast.settle(g, hx, hz, h);
            beast.moveTo(g.getX() + 0.5, g.getY() + (kind == com.snowikss.fadedworld.game.Beasts.Kind.MOTH ? h - 5 : 0), g.getZ() + 0.5, 0, 0);
            l.addFreshEntity(beast);
        });
    }

    private static float bite(ServerPlayer p, float amount) {
        float before = beast.getHealth();
        beast.invulnerableTime = 0;
        beast.hurt(beast.damageSources().playerAttack(p), amount);
        return before - beast.getHealth();
    }

    private static com.snowikss.fadedworld.entity.ExtinctEntity foe() {
        return com.snowikss.fadedworld.game.Finale.foe();
    }

    private static void look(ServerPlayer p, BlockPos g, double x, double y, double z, float yaw, float pitch) {
        p.connection.teleport(g.getX() + x, g.getY() + y, g.getZ() + z, yaw, pitch);
    }

    /** Through the door: the place and the one in it, seen from the way in. */
    private static void finalePlace(ServerLevel l, ServerPlayer p, BlockPos c) {
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setHealth(p.getMaxHealth());
        com.snowikss.fadedworld.game.Finale.admin(p, "enter");
        until(() -> foe() != null, 200, () -> {
            FadedWorld.LOGGER.info("Finale test: inside {}, there {}", com.snowikss.fadedworld.game.Finale.isHere(p.level()), foe() != null);
            p.setGameMode(GameType.SPECTATOR);
            look(p, com.snowikss.fadedworld.game.Finale.CENTER, 3.5, 1.2, 13, 166, -8);
        });
    }

    /** Two bowls are warmed the way one player would do it; then it kneels and can be hurt. */
    private static void finaleKneel(ServerLevel l, ServerPlayer p, BlockPos c) {
        BlockPos g = com.snowikss.fadedworld.game.Finale.CENTER;
        p.setGameMode(GameType.SURVIVAL);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 600, 4, false, false));
        look(p, g, 0.5, 0, 6.5, 180, 0);
        until(() -> foe() != null && foe().fighting(), 160, () -> {
            beast = foe();
            float closed = bite(p, 10);
            int from = beast.tickCount;
            warm(p, 0, () -> warm(p, 1, () -> until(() -> foe().isOpen(), 60, () -> {
                boolean open = foe().isOpen();
                int took = beast.tickCount - from;
                float bite = bite(p, 10);
                bite(p, 1000);
                FadedWorld.LOGGER.info("Finale test: kneels {}, after {} ticks, bite closed {}, open {}, left of a quarter {}, stands up {}", open, took, Math.round(closed * 10), Math.round(bite * 10), Math.round(100 * beast.getHealth() / beast.getMaxHealth()), !foe().isOpen());
                foe().dazzle((ServerLevel) p.level());
                p.setGameMode(GameType.SPECTATOR);
                com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
                    foe().setYRot(20);
                    foe().setYBodyRot(20);
                    foe().setYHeadRot(20);
                    p.connection.teleport(foe().getX() - 1.5, foe().getY() + 0.8, foe().getZ() + 8, 191, -7);
                });
                foe().setNoAi(true);        // it stays down for the picture
            })));
        });
    }

    private static void warm(ServerPlayer p, int bowl, Runnable then) {
        BlockPos b = com.snowikss.fadedworld.game.Finale.bowlSpot(bowl);
        int[] t = {0};
        until(() -> {
            if (t[0]++ % 8 == 0) p.connection.teleport(b.getX() + 0.5, b.getY(), b.getZ() + 2.0, 0, 0);
            return t[0] > 48;
        }, 60, then);
    }

    /** The last blow, the gifts, and the way home. */
    private static void finaleEnd(ServerLevel l, ServerPlayer p, BlockPos c) {
        foe().setNoAi(false);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.connection.teleport(foe().getX(), foe().getY(), foe().getZ() + 5, 180, 0);
        var dead = foe();
        beast = dead;
        for (int i = 0; i < 4 && !dead.fading(); i++) {
            dead.dazzle((ServerLevel) p.level());
            bite(p, 1000);
        }
        boolean fell = dead.fading();
        until(dead::isRemoved, 160, () -> com.snowikss.fadedworld.game.Scheduler.later(40, () -> {
            int trophies = p.getInventory().countItem(ModItems.TROPHY_SUN.get());
            for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(30))) if (e.getItem().is(ModItems.TROPHY_SUN.get())) trophies++;
            com.snowikss.fadedworld.game.Finale.admin(p, "home");
            FadedWorld.LOGGER.info("Finale test: fell {}, gone {}, trophies {}, home {}", fell, dead.isRemoved(), trophies, p.level() == l);
            com.snowikss.fadedworld.game.Finale.admin(p, "reset");
            // a wall for the trophy
            BlockPos g = c.above(60);
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-4, -2, 0), g.offset(4, 4, 0))) l.setBlock(q, ModBlocks.SHADED_STONE.get().defaultBlockState(), 2);
            l.setBlock(g.offset(0, 1, 1), ModBlocks.TROPHY_SUN.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
            for (int x : new int[]{-2, 2}) l.setBlock(g.offset(x, 1, 1), net.minecraft.world.level.block.Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
            p.getInventory().clearContent();
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            p.setGameMode(GameType.SPECTATOR);
            p.connection.teleport(g.getX() - 0.6, g.getY() + 0.1, g.getZ() + 3.2, 198, 2);
            beast = null;
        }));
    }

    /** The bowl calls her down, she burns herself and lies open. */
    private static void mothHall(ServerLevel l, ServerPlayer p, BlockPos c) {
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
        until(() -> beast != null && beast.fighting() && beast.tickCount > 50, 200, () -> {
            float closed = bite(p, 10);
            com.snowikss.fadedworld.game.LureBowlBlock.light(l, hall.offset(6, 0, -4));
            int from = beast.tickCount;
            until(() -> beast.isOpen(), 300, () -> {
                int took = beast.tickCount - from;
                com.snowikss.fadedworld.game.Scheduler.later(20, () -> {
                    FadedWorld.LOGGER.info("Beast test: moth down {}, after {} ticks, bite closed {}, open {}, player {}", beast.isOpen(), took, Math.round(closed * 10), Math.round(bite(p, 10) * 10), Math.round(p.getHealth()));
                    beast.setNoAi(true);
                    p.setGameMode(GameType.SPECTATOR);
                    p.connection.teleport(beast.getX() - 4.5, beast.getY() + 1.8, beast.getZ() + 4.5, 225, 18);
                });
            });
        });
    }

    /** The last blow, then the light breaks out: seen from close by. */
    private static void beastEnd(ServerLevel l, ServerPlayer p, BlockPos c) {
        beast.setNoAi(false);
        p.setGameMode(GameType.SURVIVAL);
        double x = hall.getX() + 0.5 - beast.getX(), z = hall.getZ() + 0.5 - beast.getZ(), n = Math.max(0.1, Math.sqrt(x * x + z * z));
        double px = beast.getX() + x / n * 5.5, pz = beast.getZ() + z / n * 5.5;
        p.connection.teleport(px, hall.getY(), pz, (float) Math.toDegrees(Math.atan2(beast.getZ() - pz, beast.getX() - px)) - 90, -8);
        com.snowikss.fadedworld.game.Scheduler.later(5, () -> {
            beast.spend();
            bite(p, 1000);
        });
    }

    /** First the moth's gifts, then the other hall: a struck bell stops the Ringer. */
    private static void ringerHall(ServerLevel l, ServerPlayer p, BlockPos c) {
        com.snowikss.fadedworld.game.Scheduler.later(1, () -> {
            var dead = beast;
            until(dead::isRemoved, 140, () -> {
                java.util.Set<String> got = new java.util.TreeSet<>();
                var box = new net.minecraft.world.phys.AABB(hall).inflate(12);
                l.getEntitiesOfClass(ItemEntity.class, box).forEach(e -> got.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath()));
                p.getInventory().items.forEach(i -> { if (!i.isEmpty()) got.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i.getItem()).getPath()); });
                FadedWorld.LOGGER.info("Beast test: moth gone {}, wing {}, trophy {}", dead.isRemoved(), got.contains("moth_wing"), got.contains("trophy_moth"));
                l.getEntitiesOfClass(ItemEntity.class, box).forEach(ItemEntity::discard);
                beast = null;
                enter(l, p, c, com.snowikss.fadedworld.game.Beasts.Kind.RINGER, 8, 13, 10, g -> {
                    for (int x : new int[]{-5, 4}) for (int z : new int[]{-10, -4, 3, 9}) for (BlockPos q : BlockPos.betweenClosed(g.offset(x, 0, z), g.offset(x + 1, 9, z + 1))) l.setBlock(q, net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
                    for (int[] b : new int[][]{{-7, -12}, {7, 0}, {-7, 12}}) l.setBlock(g.offset(b[0], 0, b[1]), net.minecraft.world.level.block.Blocks.BELL.defaultBlockState(), 3);
                });
                until(() -> beast != null && beast.fighting() && beast.tickCount > 60, 200, () -> {
                    BlockPos b = hall.offset(7, 0, 0);
                    ((net.minecraft.world.level.block.BellBlock) net.minecraft.world.level.block.Blocks.BELL).attemptToRing(l, b, net.minecraft.core.Direction.WEST);
                    int from = beast.tickCount;
                    until(() -> beast.isOpen(), 260, () -> {
                        int took = beast.tickCount - from;
                        com.snowikss.fadedworld.game.Scheduler.later(15, () -> {
                            FadedWorld.LOGGER.info("Beast test: ringer down {}, after {} ticks, bite open {}, player {}", beast.isOpen(), took, Math.round(bite(p, 10) * 10), Math.round(p.getHealth()));
                            beast.setNoAi(true);
                            p.setGameMode(GameType.SPECTATOR);
                            beast.setYRot(70);
                            beast.setYBodyRot(70);
                            beast.setYHeadRot(70);
                            p.connection.teleport(beast.getX() - 4.2, beast.getY() + 0.6, beast.getZ() + 1.4, 252, 2);
                        });
                    });
                });
            });
        });
    }

    /** Three strokes: behind a column nothing happens, in the open it hurts. */
    private static void ringerToll(ServerLevel l, ServerPlayer p, BlockPos c) {
        beast.setNoAi(false);
        p.setGameMode(GameType.SURVIVAL);
        var r = (com.snowikss.fadedworld.entity.RingerEntity) beast;
        tollOnce(l, p, r, true, behind -> tollOnce(l, p, r, false, open -> {
            FadedWorld.LOGGER.info("Beast test: toll behind a column {}, in the open {}", Math.round(behind), Math.round(open));
            p.getInventory().clearContent();
            p.getInventory().setItem(9, new ItemStack(ModItems.MOTH_WING.get(), 2));     // not into the hand, the glaive goes there
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(ModItems.BELL_TONGUE.get()));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.DAWN_GLAIVE.get()));
            com.snowikss.fadedworld.game.ShardForge.use(p, l, hall, p.getMainHandItem());
            boolean glaive = p.getMainHandItem().is(ModItems.MOTH_GLAIVE.get());
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.DARK_BLADE.get()));
            com.snowikss.fadedworld.game.ShardForge.use(p, l, hall, p.getMainHandItem());
            FadedWorld.LOGGER.info("Beast test: glaive {}, wings left {}, blade {}, tongues left {}", glaive, p.getInventory().countItem(ModItems.MOTH_WING.get()), p.getMainHandItem().is(ModItems.BELL_BLADE.get()),
                    p.getInventory().countItem(ModItems.BELL_TONGUE.get()));
            p.getInventory().clearContent();
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            p.setGameMode(GameType.SPECTATOR);
        }));
    }

    private static void tollOnce(ServerLevel l, ServerPlayer p, com.snowikss.fadedworld.entity.RingerEntity r, boolean hide, java.util.function.Consumer<Float> then) {
        until(() -> {
            r.hurryToll();
            return r.tolling();
        }, 200, () -> {
            find:
            for (int x = -7; x <= 7; x++) for (int z = -12; z <= 12; z++) {
                BlockPos q = hall.offset(x, 0, z);
                if (!l.getBlockState(q).isAir() || q.distToCenterSqr(r.position()) < 36) continue;
                p.connection.teleport(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, 0, 0);
                if (r.covered(l, p) == hide) break find;
            }
            p.setHealth(p.getMaxHealth());
            until(() -> !r.tolling(), 160, () -> then.accept(p.getMaxHealth() - p.getHealth()));
        });
    }

    /** Beyond the Wall with the Guide: no lantern, no harm; whoever steps out of its light is pulled back. A candle burns down meanwhile. */
    private static void follow(ServerLevel l, ServerPlayer p, BlockPos c) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20)).forEach(Mob::discard);
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (s.corePos == null) s.corePos = c;
        double radius = s.radius, target = s.targetRadius;
        var phase = s.phase;
        s.radius = s.targetRadius = 18;
        s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
        l.setDayTime(6000);
        double cx = s.corePos.getX() + 0.5, cz = s.corePos.getZ() + 0.5;
        var g = ModEntities.GUIDE.get().create(l);
        p.connection.teleport(cx + 14, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) cx + 14, (int) cz), cz, 0, 0);
        // The candle comes first: the Candler takes fifteen seconds to notice it, and the way out may be shorter.
        com.snowikss.fadedworld.game.Scheduler.later(5, () -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(ModItems.STRANGE_CANDLE.get())));
        com.snowikss.fadedworld.game.Scheduler.later(160, () -> {
            g.moveTo(cx + 15, p.getY(), cz, 0, 0);
            l.addFreshEntity(g);
            com.snowikss.fadedworld.game.LightFolk.use(g);
            g.rush();
            HURT_BY.clear();
            p.setGameMode(GameType.SURVIVAL);
            p.setHealth(p.getMaxHealth());
            p.getInventory().clearContent();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(ModItems.STRANGE_CANDLE.get()));
            followWait(l, p, g, 0, () -> {
                s.radius = radius;
                s.targetRadius = target;
                s.phase = phase;
            });
        });
    }

    /** The Surveyor at work and in talk, then what stands beyond the Wall, on a piece of dark ground in the air. */
    /** The three kind guests: how they look, and whether they do what they are for. */
    private static void kind(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        BlockPos g = c.above(75);
        Vec3 o = Vec3.atBottomCenterOf(g);
        var state = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (state.prelude) {        // these pictures may be taken alone, without the ones that open the circle
            com.snowikss.fadedworld.game.CoreManager.reveal(l.getServer(), state);
            Minecraft.getInstance().execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
            com.snowikss.fadedworld.game.Cinema.skipped(p, "prologue");
            state.corePos = c;
            state.radius = Math.max(state.targetRadius, 24);
        }
        if (view == 3) {
            ItemStack s = p.getMainHandItem();
            com.snowikss.fadedworld.game.Scheduler.later(130, () -> FadedWorld.LOGGER.info("Kind test: mended {}, worn {}, seam {}, patches {}", com.snowikss.fadedworld.game.Distortion.get(s) == 0,
                    s.getDamageValue(), s.hasTag() && s.getTag().contains(com.snowikss.fadedworld.game.Distortion.STITCH), state.lights.getInt("patches")));
            return;
        }
        com.snowikss.fadedworld.game.KindGuests.stopping();
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(120)).forEach(Mob::discard);
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(30)).forEach(ItemEntity::discard);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-12, -1, -12), g.offset(12, 6, 12)))
            l.setBlock(q, (q.getY() < g.getY() ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        l.setDayTime(view < 4 ? 6000 : 14000);
        if (state.corePos == null) state.corePos = c;
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = view != 2);
        if (view < 2) {
            var h = ModEntities.HILLOCK.get().create(l);
            h.setNoAi(true);
            h.moveTo(o.x, o.y, o.z, 35, 0);
            h.setYBodyRot(35);
            h.setYHeadRot(35);
            h.setGarden(63);
            h.setRests(view == 1);
            l.addFreshEntity(h);
            stand(p, o.add(0, 0, 6.5), 180, 0);
            if (view == 0) {
                state.lights.remove("kinds");
                boolean first = com.snowikss.fadedworld.game.KindGuests.plant(p, h, new ItemStack(net.minecraft.world.item.Items.POPPY));
                boolean again = com.snowikss.fadedworld.game.KindGuests.plant(p, h, new ItemStack(net.minecraft.world.item.Items.POPPY));
                boolean other = com.snowikss.fadedworld.game.KindGuests.plant(p, h, new ItemStack(net.minecraft.world.item.Items.WHEAT_SEEDS));
                int beds = h.garden();
                com.snowikss.fadedworld.game.KindGuests.woke(l, h);
                h.setGarden(63);
                FadedWorld.LOGGER.info("Kind test: planted {} {} {}, beds {}, gifts {}", first, again, other, beds, l.getEntitiesOfClass(ItemEntity.class, h.getBoundingBox().inflate(4)).size());
                state.lights.remove("kinds");
            } else com.snowikss.fadedworld.game.Scheduler.later(70, () -> FadedWorld.LOGGER.info("Kind test: solid asleep {}", h.canBeCollidedWith()));
        } else if (view == 2) {
            var m = ModEntities.MENDER.get().create(l);
            state.lights.remove("turns");
            state.lights.putInt("patches", 3);
            m.moveTo(o.x, o.y, o.z, 0, 0);
            m.setPatches(3);
            l.addFreshEntity(m);
            stand(p, o.add(0.8, 0, 3.4), 170, 6);
            ItemStack s = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
            s.setDamageValue(200);
            com.snowikss.fadedworld.game.Distortion.set(s, 40);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
            com.snowikss.fadedworld.game.Scheduler.later(40, () -> m.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND));
        } else {
            // floors of other pictures may still hang above this one
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-12, 7, -12), new BlockPos(g.getX() + 12, l.getMaxBuildHeight() - 1, g.getZ() + 12)))
                if (!l.getBlockState(q).isAir()) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            stand(p, o.add(0, 0, 5), 180, view == 4 ? -32 : -20);
            var two = com.snowikss.fadedworld.game.KindGuests.pairFor(l, o.add(view == 4 ? 2 : 0, 0, view == 4 ? -1.5 : 3), o.add(view == 4 ? -0.5 : 10, view == 4 ? 5.5 : 18, view == 4 ? -4 : 0));
            if (view == 4) {
                two[0].setNoAi(true);
                two[0].setYRot(25);
                two[0].setYBodyRot(25);
                two[0].setYHeadRot(25);
                return;
            }
            com.snowikss.fadedworld.game.Scheduler.later(12, () -> {
                boolean lay = two[1].step() == com.snowikss.fadedworld.entity.SkyRayEntity.Step.LOST;
                two[1].interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                boolean goes = two[1].step() == com.snowikss.fadedworld.entity.SkyRayEntity.Step.CARRIED;
                com.snowikss.fadedworld.game.Scheduler.later(300, () -> {
                    FadedWorld.LOGGER.info("Kind test: young lay {}, carried {}, home {}, stars {}, then {} and {}, apart {}, night event {}", lay, goes, two[1].step() == com.snowikss.fadedworld.entity.SkyRayEntity.Step.HOME,
                            p.getInventory().countItem(ModItems.STAR_GLASS.get()) + l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16)).stream().filter(i -> i.getItem().is(ModItems.STAR_GLASS.get())).mapToInt(i -> i.getItem().getCount()).sum(),
                            two[0].step(), two[1].step(), Math.round(two[0].distanceTo(two[1])), com.snowikss.fadedworld.game.NightEvents.isActive());
                    com.snowikss.fadedworld.game.Scheduler.later(30, com.snowikss.fadedworld.game.KindGuests::stopping);
                });
            });
        }
    }

    /** The ordinary animals: how they look, and whether they give what they should and mind what they should. */
    /** The one behind: keeps its distance from a Keeper who has stopped, thins out up close, goes away and comes back when told. */
    private static void behind(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        Vec3 o = Vec3.atBottomCenterOf(c.above(75));
        var state = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        var r = state.player(p.getUUID());
        java.util.function.Supplier<com.snowikss.fadedworld.entity.ShadowEcho> echo = () -> l.getEntitiesOfClass(com.snowikss.fadedworld.entity.ShadowEcho.class, p.getBoundingBox().inflate(40))
                .stream().filter(e -> p.getUUID().equals(e.owner)).findFirst().orElse(null);
        if (view == 0) {
            if (state.prelude) {
                com.snowikss.fadedworld.game.CoreManager.reveal(l.getServer(), state);
                Minecraft.getInstance().execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
                com.snowikss.fadedworld.game.Cinema.skipped(p, "prologue");
                state.corePos = c;
                state.radius = Math.max(state.targetRadius, 24);
            }
            l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(120)).forEach(Mob::discard);
            state.phase = com.snowikss.fadedworld.data.Phase.GATHERING;       // before it nobody walks behind
            // The open circle plants its trees and animals on this ground too, so it is swept again before the picture.
            Runnable sweep = () -> {
                l.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, p.getBoundingBox().inflate(60)).forEach(Mob::discard);
                for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(o).offset(-12, -1, -12), BlockPos.containing(o).offset(12, 9, 12)))
                    l.setBlock(q, (q.getY() >= o.y ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.GRASS_BLOCK).defaultBlockState(), 2);
            };
            sweep.run();
            com.snowikss.fadedworld.game.Scheduler.later(25, sweep);
            com.snowikss.fadedworld.game.Scheduler.later(120, sweep);
            l.setDayTime(3000);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
            stand(p, o.add(0, 0, 9), 180, 6);
            r.hasEcho = true;
            r.echoAway = r.echoBroken = false;
            // eight blocks ahead, then the Keeper stops and turns round
            for (int i = 1; i <= 40; i++) {
                int step = i;
                com.snowikss.fadedworld.game.Scheduler.later(30 + i, () -> p.connection.teleport(o.x, o.y, o.z + 9 - step * 0.2, 180, 6));
            }
            com.snowikss.fadedworld.game.Scheduler.later(72, () -> p.connection.teleport(o.x, o.y, o.z + 1, 0, 6));
            com.snowikss.fadedworld.game.Scheduler.later(150, () -> {
                var e = echo.get();
                double far = e == null ? -1 : e.distanceTo(p);
                FadedWorld.LOGGER.info("Behind test: keeps away {}, {}", far >= 2.9 && far < 5, far);
            });
        } else if (view == 1) {
            var e = echo.get();
            if (e != null) p.connection.teleport(e.getX(), e.getY(), e.getZ() - 1.1, 0, 6);
        } else if (view == 2) {
            com.snowikss.fadedworld.game.Companions.toggleEcho(p);
            com.snowikss.fadedworld.game.Scheduler.later(45, () -> FadedWorld.LOGGER.info("Behind test: sent away {}, kept {}", echo.get() == null,
                    com.snowikss.fadedworld.data.PlayerRecord.load(r.save()).echoAway));
        } else {
            com.snowikss.fadedworld.game.Companions.toggleEcho(p);
            com.snowikss.fadedworld.game.Scheduler.later(5, () -> FadedWorld.LOGGER.info("Behind test: came back {}", echo.get() != null));
            com.snowikss.fadedworld.game.Scheduler.later(10, () -> Minecraft.getInstance().execute(() -> {
                com.snowikss.fadedworld.client.ClientState.wispNodes = List.of("ore", "fetch", "home");
                com.snowikss.fadedworld.client.ClientState.wispKind = "keeper";
                com.snowikss.fadedworld.client.ClientState.echo = 1;
                Minecraft.getInstance().setScreen(new com.snowikss.fadedworld.client.WispMenuScreen());
            }));
            // the pictures after this one know nobody behind
            com.snowikss.fadedworld.game.Scheduler.later(60, () -> {
                r.hasEcho = false;
                var e = echo.get();
                if (e != null) e.discard();
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
            });
        }
    }

    private static com.snowikss.fadedworld.entity.StoolEntity stool;

    private static double fromCross(ServerPlayer p, EmberWisp w) {
        return Math.toDegrees(Math.acos(Math.min(1, p.getViewVector(1).dot(w.position().add(0, 0.15, 0).subtract(p.getEyePosition()).normalize()))));
    }

    /** Alex's list of 2026-12-27: the light in a fight, its own key, marks, the journal of enemies, the warning, a stool at the table, the strange fire. */
    private static void news(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        Minecraft mc = Minecraft.getInstance();
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        var r = s.player(p.getUUID());
        BlockPos g = c.above(75);
        Vec3 o = Vec3.atBottomCenterOf(g);
        Runnable bare = () -> {
            l.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, p.getBoundingBox().inflate(60)).forEach(Mob::discard);
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-20, -1, -20), g.offset(20, 9, 20)))
                l.setBlock(q, (q.getY() >= g.getY() ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.GRASS_BLOCK).defaultBlockState(), 2);
        };
        java.util.function.Consumer<Boolean> hud = on -> mc.execute(() -> {
            mc.setScreen(null);
            mc.options.hideGui = !on;
            mc.gui.getChat().clearMessages(false);
        });
        switch (NEWS[view]) {
            case "fight", "fight_far" -> {
                boolean far = view == 1;
                if (!far) {
                    if (s.prelude) {
                        com.snowikss.fadedworld.game.CoreManager.reveal(l.getServer(), s);
                        mc.execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
                        com.snowikss.fadedworld.game.Cinema.skipped(p, "prologue");
                        s.corePos = c;
                        s.radius = Math.max(s.targetRadius, 40);
                    }
                    s.phase = com.snowikss.fadedworld.data.Phase.GATHERING;
                    r.hasEcho = false;
                    mc.execute(() -> mc.getWindow().setWindowed(1280, 720));
                }
                Runnable begin = () -> {
                    bare.run();
                    l.setDayTime(3000);
                    p.setGameMode(GameType.SURVIVAL);
                    p.setHealth(p.getMaxHealth());
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                    hud.accept(true);
                    stand(p, o, 180, 6);
                    r.hasWisp = true;
                    r.wispXp = 30;
                    r.wispNodes.add("balls");
                    l.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, p.getBoundingBox().inflate(60)).forEach(Mob::discard);
                    Mob z = ModEntities.DUSTLING.get().create(l);
                    if (z == null) return;
                    z.setNoAi(true);
                    z.setHealth(z.getMaxHealth());
                    z.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 2000, 4, false, false));
                    z.moveTo(o.x, o.y, o.z - (far ? 9 : 4), 0, 0);
                    z.setYHeadRot(0);
                    l.addFreshEntity(z);
                    z.setTarget(p);
                };
                if (far) begin.run();
                else com.snowikss.fadedworld.game.Scheduler.later(130, begin);
                // the nearest it has come to the crosshair while the fight goes on
                double[] least = {180, 99};
                int from = far ? 25 : 165;
                for (int i = 0; i < 30; i++) com.snowikss.fadedworld.game.Scheduler.later(from + i, () -> {
                    for (EmberWisp w : l.getEntitiesOfClass(EmberWisp.class, p.getBoundingBox().inflate(16))) {
                        least[0] = Math.min(least[0], fromCross(p, w));
                        least[1] = Math.min(least[1], w.position().distanceTo(p.getEyePosition()));
                    }
                });
                com.snowikss.fadedworld.game.Scheduler.later(from + 30, () -> FadedWorld.LOGGER.info("News test: the light in a fight{} keeps aside {}, {} degrees, {} blocks", far ? " far away" : "",
                        least[0] >= 15 && least[0] < 180, Math.round(least[0]), String.format(java.util.Locale.ROOT, "%.1f", least[1])));
            }
            case "orders" -> {
                l.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, p.getBoundingBox().inflate(60)).forEach(Mob::discard);
                r.wispNodes.add("ore");
                r.wispNodes.add("home");
                mc.execute(() -> net.minecraft.client.KeyMapping.click(com.snowikss.fadedworld.client.ClientEvents.WISP_MENU_KEY.getKey()));
                com.snowikss.fadedworld.game.Scheduler.later(20, () -> mc.execute(() ->
                        FadedWorld.LOGGER.info("News test: own key opens the orders {}", mc.screen instanceof com.snowikss.fadedworld.client.WispMenuScreen)));
            }
            case "pin" -> {
                r.hasWisp = false;
                l.getEntitiesOfClass(EmberWisp.class, p.getBoundingBox().inflate(60)).forEach(Mob::discard);
                hud.accept(true);
                var at = o.add(-3, 0, -14);
                hold = () -> com.snowikss.fadedworld.client.QuestHud.onPacket(new com.snowikss.fadedworld.network.QuestsPacket("candle", "", List.of(
                        new com.snowikss.fadedworld.game.Quests.Quest("candle", 0, 101, net.minecraft.world.item.Items.AIR, "Свечник", "Сидит у края света и ждёт, кто подойдёт.", List.of(), "", at, 0))));
                stand(p, o, 180, 4);
            }
            case "marks" -> {
                hold = () -> { };
                stand(p, o, 180, 4);
                var key = com.snowikss.fadedworld.client.ClientEvents.MARK_KEY.getKey();
                BlockPos[] at = {g.offset(-5, 0, -13), g.offset(4, 0, -16), g.offset(9, 0, -12)};
                for (BlockPos q : at) com.snowikss.fadedworld.game.Marks.asked(p, com.snowikss.fadedworld.game.Marks.PUT, "", "", q);
                String id = "mark:" + p.getUUID().toString().substring(0, 8) + ":";
                com.snowikss.fadedworld.game.Marks.asked(p, com.snowikss.fadedworld.game.Marks.RENAME, id + 1, "Наш дом", g);
                com.snowikss.fadedworld.game.Marks.asked(p, com.snowikss.fadedworld.game.Marks.RENAME, id + 2, "Шахта", g);
                com.snowikss.fadedworld.game.Marks.asked(p, com.snowikss.fadedworld.game.Marks.RENAME, "mark:00000000:1", "чужая", g);
                // the key itself: one goes up where the player looks and is wiped by the second press on it
                com.snowikss.fadedworld.game.Scheduler.later(14, () -> stand(p, o, 90, 30));
                com.snowikss.fadedworld.game.Scheduler.later(26, () -> mc.execute(() -> net.minecraft.client.KeyMapping.click(key)));
                com.snowikss.fadedworld.game.Scheduler.later(32, () -> {
                    int put = r.marks.size();
                    mc.execute(() -> net.minecraft.client.KeyMapping.click(key));
                    com.snowikss.fadedworld.game.Scheduler.later(6, () -> {
                        FadedWorld.LOGGER.info("News test: marks {} {}, named {}, kept {}", put, r.marks.size(), r.marks.get(0).title(), com.snowikss.fadedworld.data.PlayerRecord.load(r.save()).marks.equals(r.marks));
                        stand(p, o, 180, 4);
                        com.snowikss.fadedworld.game.Quests.pin(p, id + 2, false);
                    });
                });
            }
            case "edge" -> stand(p, o, 60, 4);
            case "diary" -> {
                hud.accept(true);
                mc.execute(() -> {
                    com.snowikss.fadedworld.client.QuestScreen.turn(3);
                    mc.setScreen(new com.snowikss.fadedworld.client.QuestScreen());
                });
            }
            case "foes" -> {
                r.foes.clear();
                for (EntityType<? extends Mob> t : List.of(ModEntities.DUSTLING.get(), ModEntities.GLUTTON.get(), ModEntities.SKULKER.get(), EntityType.ZOMBIE)) {
                    Mob m = t.create(l);
                    if (m == null) continue;
                    m.moveTo(o.x + 3, o.y, o.z + 3, 0, 0);
                    l.addFreshEntity(m);
                    m.hurt(l.damageSources().playerAttack(p), 10000);
                }
                com.snowikss.fadedworld.game.Scheduler.later(20, () -> FadedWorld.LOGGER.info("News test: journal of enemies {}, kept {}", r.foes.size(), com.snowikss.fadedworld.data.PlayerRecord.load(r.save()).foes.equals(r.foes)));
                com.snowikss.fadedworld.game.Scheduler.later(25, () -> mc.execute(() -> {
                    com.snowikss.fadedworld.client.QuestScreen.turn(4);
                    mc.setScreen(new com.snowikss.fadedworld.client.QuestScreen());
                }));
            }
            case "banner" -> hud.accept(true);
            case "warning" -> mc.execute(() -> mc.setScreen(new com.snowikss.fadedworld.client.ScareWarning(null)));
            case "stool" -> {
                hud.accept(false);
                r.marks.clear();
                com.snowikss.fadedworld.game.Quests.pin(p, "", false);
                bare.run();
                l.setDayTime(2000);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.getFoodData().setFoodLevel(8);
                stand(p, o.add(0.5, 0, 4.5), 180, 24);
                boolean called = com.snowikss.fadedworld.game.Settlers.testMeal(l, s, g);
                com.snowikss.fadedworld.game.Scheduler.later(140, () -> {
                    stool = l.getEntitiesOfClass(com.snowikss.fadedworld.entity.StoolEntity.class, p.getBoundingBox().inflate(16)).stream().findFirst().orElse(null);
                    FadedWorld.LOGGER.info("News test: meal called {}, {}", called, com.snowikss.fadedworld.game.Settlers.testMealReport());
                });
            }
            case "meal" -> {
                if (stool == null) return;
                stool.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                double dx = g.getX() + 0.5 - stool.getX(), dz = g.getZ() + 0.5 - stool.getZ();
                float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
                mc.execute(() -> {
                    mc.player.setYRot(yaw);
                    mc.player.setXRot(14);
                });
                com.snowikss.fadedworld.game.Scheduler.later(140, () -> FadedWorld.LOGGER.info("News test: sits {}, food {}, {}", p.getVehicle() == stool, p.getFoodData().getFoodLevel(), com.snowikss.fadedworld.game.Settlers.testMealReport()));
            }
            case "fire_day" -> {
                p.stopRiding();
                com.snowikss.fadedworld.game.Settlers.testMealEnd(s);
                bare.run();
                l.setDayTime(9000);
                tale(l, p, s, "fire");
                BlockPos f = taleFire(s);
                stand(p, Vec3.atBottomCenterOf(f).add(-3.4, 0.5, -3.4), -45, 18);
                tale(l, p, s, "evening");
            }
            case "fire_dead" -> {
                tale(l, p, s, "dead");
                BlockPos f = taleFire(s);
                com.snowikss.fadedworld.game.Scheduler.later(25, () -> l.setBlock(f, net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(), 3));
                com.snowikss.fadedworld.game.Scheduler.later(55, () -> FadedWorld.LOGGER.info("News test: lit by hand, {}", tale(l, p, s, "status")));
            }
            case "fire_night" -> {
                l.setDayTime(14500);
                com.snowikss.fadedworld.game.Scheduler.later(60, () -> FadedWorld.LOGGER.info("News test: at night, {}", tale(l, p, s, "status")));
            }
            default -> {
                tale(l, p, s, "end");
                hud.accept(true);
            }
        }
    }

    private static String tale(ServerLevel l, ServerPlayer p, com.snowikss.fadedworld.data.WorldState s, String what) {
        return com.snowikss.fadedworld.game.Tale.admin(l.getServer(), what);
    }

    private static BlockPos taleFire(com.snowikss.fadedworld.data.WorldState s) {
        return BlockPos.of(s.tales.getCompound("camp").getLong("fire"));
    }

    private static void fauna(ServerLevel l, ServerPlayer p, BlockPos c, boolean dark) {
        BlockPos g = c.above(75);
        Vec3 o = Vec3.atBottomCenterOf(g);
        var state = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (state.prelude) {
            com.snowikss.fadedworld.game.CoreManager.reveal(l.getServer(), state);
            Minecraft.getInstance().execute(com.snowikss.fadedworld.client.fx.Cinema::stop);
            com.snowikss.fadedworld.game.Cinema.skipped(p, "prologue");
            state.corePos = c;
            state.radius = Math.max(state.targetRadius, 24);
        }
        com.snowikss.fadedworld.game.KindGuests.stopping();
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(120)).forEach(Mob::discard);
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(30)).forEach(ItemEntity::discard);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-12, -1, -12), g.offset(12, 6, 12)))
            l.setBlock(q, (q.getY() >= g.getY() ? net.minecraft.world.level.block.Blocks.AIR : dark ? ModBlocks.GLOOM_GRASS.get() : net.minecraft.world.level.block.Blocks.GRASS_BLOCK).defaultBlockState(), 2);
        l.setDayTime(dark ? 13400 : 3000);
        p.setGameMode(GameType.SURVIVAL);
        p.setHealth(p.getMaxHealth());
        p.getInventory().clearContent();
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
        // kind, x, z, turn, grazes, young
        double[][] herd = dark ? new double[][]{{3, -1.5, -0.6, -40, 0, 0}, {3, -3.6, -2.6, -80, 1, 0}, {4, 1.7, 0.4, 35, 0, 0}, {4, 3.6, -2.0, -50, 1, 0}}
                : new double[][]{{1, 0.3, -1.4, 35, 0, 0}, {0, -2.4, 0.2, -40, 0, 0}, {0, -4.0, -2.2, -100, 1, 0}, {0, -1.4, 1.0, -70, 0, 1}, {2, 2.4, 0.6, 30, 0, 0}, {2, 3.8, -1.4, -60, 1, 0}};
        List<com.snowikss.fadedworld.entity.FaunaEntity> all = new ArrayList<>();
        for (double[] h : herd) {
            var f = ModEntities.FAUNA.get((int) h[0]).get().create(l);
            f.setNoAi(true);
            f.setPersistenceRequired();
            f.moveTo(o.x + h[1], o.y, o.z + h[2], (float) h[3], 0);
            f.setYBodyRot(f.getYRot());
            f.setYHeadRot(f.getYRot());
            f.setGrazing(h[4] > 0);
            f.setBaby(h[5] > 0);
            l.addFreshEntity(f);
            all.add(f);
        }
        stand(p, o.add(0, 0, 5.6), 180, 6);
        if (!dark) {
            var sheep = all.get(2);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.SHEARS));
            p.interactOn(sheep, net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean shorn = sheep.isShorn(), again = sheep.isShearable(ItemStack.EMPTY, l, g);
            int wool = l.getEntitiesOfClass(ItemEntity.class, sheep.getBoundingBox().inflate(3)).stream().mapToInt(i -> i.getItem().getCount()).sum();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BUCKET));
            p.interactOn(all.get(0), net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean milk = p.getMainHandItem().is(net.minecraft.world.item.Items.MILK_BUCKET);
            p.getInventory().clearContent();
            l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(30)).forEach(ItemEntity::discard);
            FadedWorld.LOGGER.info("Fauna test: shorn {}, again {}, wool {}, milk {}", shorn, again, wool, milk);
            return;
        }
        // two more behind the Keeper's back, who may do as they like
        var mole = ModEntities.FAUNA.get(com.snowikss.fadedworld.entity.FaunaEntity.BURROWER).get().create(l);
        var deer = ModEntities.FAUNA.get(com.snowikss.fadedworld.entity.FaunaEntity.PALEHORN).get().create(l);
        for (var f : List.of(mole, deer)) {
            f.setPersistenceRequired();
            f.moveTo(o.x + (f == mole ? 2 : -2), o.y, o.z + 8.5, 0, 0);
            l.addFreshEntity(f);
        }
        Vec3 from = deer.position();
        com.snowikss.fadedworld.game.Scheduler.later(50, () -> {
            boolean calm = mole.getTarget() == null, shy = deer.position().distanceTo(from) > 1.5;
            mole.hurt(l.damageSources().playerAttack(p), 1);
            com.snowikss.fadedworld.game.Scheduler.later(20, () -> {
                boolean angry = mole.getTarget() == p;
                deer.hurt(l.damageSources().playerAttack(p), 100);
                mole.hurt(l.damageSources().playerAttack(p), 100);
                com.snowikss.fadedworld.game.Scheduler.later(30, () -> {
                    int meat = l.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(g).inflate(30)).stream().filter(i -> i.getItem().is(ModItems.GLOOM_MEAT.get())).mapToInt(i -> i.getItem().getCount()).sum() + p.getInventory().countItem(ModItems.GLOOM_MEAT.get());
                    FadedWorld.LOGGER.info("Fauna test: calm {}, shy {}, angry {}, meat {}", calm, shy, angry, meat);
                });
            });
        });
    }

    /** Comes a little after the floor: in the same tick the client would let the player fall through it. */
    private static void stand(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.connection.teleport(at.x, at.y + 1, at.z, yaw, pitch);
        com.snowikss.fadedworld.game.Scheduler.later(8, () -> p.connection.teleport(at.x, at.y, at.z, yaw, pitch));
    }

    private static void outside(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        BlockPos g = c.above(75);
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(120)).forEach(Mob::discard);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-12, -1, -12), g.offset(12, 6, 12)))
            l.setBlock(q, (q.getY() < g.getY() ? ModBlocks.GLOOM_GRASS.get() : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        l.setDayTime(view < 2 ? 12400 : 13400);
        Vec3 o = Vec3.atBottomCenterOf(g);
        if (view < 2) {
            var s = ModEntities.SURVEYOR.get().create(l);
            s.setNoAi(true);
            s.moveTo(o.x, o.y, o.z, view == 0 ? 50 : 15, 0);
            s.setYBodyRot(s.getYRot());
            s.setYHeadRot(s.getYRot());
            s.setAct(view == 0 ? com.snowikss.fadedworld.entity.SurveyorEntity.MEASURE : com.snowikss.fadedworld.entity.SurveyorEntity.TALK);
            l.addFreshEntity(s);
            if (view == 1) {
                s.say(com.snowikss.fadedworld.game.SurveyorTalk.QUESTION[1], 100000);
                s.showQuestion(1);
            }
        } else for (int k = 0; k < 3; k++) {
            if (view == 3 && k != 1) continue;
            var w = com.snowikss.fadedworld.game.Outside.place(l, view == 3 ? o : o.add(k * 3 - 3, 0, k == 1 ? -1.5 : 0), k, k * 20 - 20);
            w.setNoAi(true);
            if (view == 3) w.setOpen(true);
        }
        p.setGameMode(GameType.CREATIVE);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.connection.teleport(o.x, o.y, o.z + (view == 2 ? 6.5 : 4.6), 180, view == 1 ? -4 : 2);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = view != 1);
    }

    /** The Darkness in person with what she pays with, then a whole deal with her. */
    private static void umbra(ServerLevel l, ServerPlayer p, BlockPos c, int view) {
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (s.corePos == null) s.corePos = c;
        BlockPos g = BlockPos.containing(s.corePos.getX() + s.radius + 60, 190, s.corePos.getZ());
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-12, -1, -12), g.offset(12, -1, 12))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        l.setDayTime(12800);
        p.setGameMode(GameType.CREATIVE);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Vec3 o = Vec3.atBottomCenterOf(g);
        l.getEntitiesOfClass(com.snowikss.fadedworld.entity.UmbraEntity.class, new net.minecraft.world.phys.AABB(g).inflate(30)).forEach(net.minecraft.world.entity.Entity::discard);
        if (view == 0) {
            l.setBlock(g.offset(-2, 0, 0), ModBlocks.NIGHT_NOOK.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
            for (int k = 0; k < 2; k++) l.setBlock(g.offset(2 + k, 0, 0), ModBlocks.NIGHT_POOL.get().defaultBlockState().setValue(com.snowikss.fadedworld.game.NightBlocks.Pool.FILL, 1 + k), 2);
            for (int x = -4; x <= 4; x++) for (int y = 0; y < 3; y++) l.setBlock(g.offset(x, y, -3), ModBlocks.NIGHT_CURTAIN.get().defaultBlockState().setValue(com.snowikss.fadedworld.game.NightBlocks.Curtain.HEM, y == 0), 2);
            var e = ModEntities.UMBRA.get().create(l);
            e.moveTo(o.x, o.y, o.z, 0, 0);
            e.comeTo(p);
            l.addFreshEntity(e);
            e.act(com.snowikss.fadedworld.entity.UmbraEntity.GIVE, 100000);
            e.ask(7);
        }
        p.connection.teleport(o.x, o.y, o.z + 4.2, 180, 2);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false);
        if (view == 1) com.snowikss.fadedworld.game.Scheduler.later(20, () -> com.snowikss.fadedworld.game.Umbra.playTest(p, t -> FadedWorld.LOGGER.info(t)));
    }

    private static com.snowikss.fadedworld.entity.WonderEntity shell;
    private static int gifts;

    private static int count(ServerLevel l, ServerPlayer p) {
        int n = 0;
        for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40))) if (e.getItem().getItem() instanceof com.snowikss.fadedworld.game.FindItem) n++;
        for (ItemStack s : p.getInventory().items) if (s.getItem() instanceof com.snowikss.fadedworld.game.FindItem) n += s.getCount();
        return n;
    }

    /** Beyond the Wall: the player stands in the cast as it stands, then takes the plumb in the hand. */
    private static void plumb(ServerLevel l, ServerPlayer p, BlockPos c) {
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        if (s.corePos == null) s.corePos = c;
        BlockPos g = BlockPos.containing(s.corePos.getX() + s.radius + 34, 190, s.corePos.getZ());
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-24, -1, -24), g.offset(24, -1, 24))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        l.setDayTime(12600);
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().clearContent();
        Vec3 o = Vec3.atBottomCenterOf(g);
        p.connection.teleport(o.x, o.y, o.z, 0, 8);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false);
        com.snowikss.fadedworld.game.Scheduler.later(30, () -> {
            shell = com.snowikss.fadedworld.game.Outside.place(l, p.position(), 0, p.getYRot());
            shell.setPose(com.snowikss.fadedworld.entity.WonderEntity.LOOKS);
        });
        com.snowikss.fadedworld.game.Scheduler.later(150, () -> {
            gifts = count(l, p);
            FadedWorld.LOGGER.info("Outside test: cast worn {}, gave {}", shell.isRemoved(), gifts);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.PLUMB.get()));
        });
    }

    private static void plumbDig(ServerLevel l, ServerPlayer p, BlockPos c) {
        ItemStack s = p.getMainHandItem();
        Vec3 at = com.snowikss.fadedworld.game.PlumbItem.target(s);
        boolean early = false;
        // What the cast gave is counted already.
        l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(60)).forEach(ItemEntity::discard);
        p.getInventory().items.replaceAll(i -> i == s ? i : ItemStack.EMPTY);
        if (at != null) {
            early = s.use(l, p, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction();
            p.connection.teleport(at.x, at.y, at.z + 1, 180, 40);
        }
        boolean tooSoon = early;
        com.snowikss.fadedworld.game.Scheduler.later(5, () -> {
            // The button is held for real: without it the client lets the plumb go in the next tick.
            hold(true);
            boolean[] digs = new boolean[1];
            com.snowikss.fadedworld.game.Scheduler.later(10, () -> digs[0] = p.isUsingItem());
            com.snowikss.fadedworld.game.Scheduler.later(58, () -> {
                hold(false);
                FadedWorld.LOGGER.info("Outside test: plumb pulls {}, from afar {}, digs {}, gave {}", at != null, tooSoon, digs[0], count(l, p));
            });
        });
    }

    private static void hold(boolean down) {
        Minecraft.getInstance().execute(() -> {
            if (down) Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().options.keyUse.setDown(down);
        });
    }

    /** What hurt the player since the last look. Beasts and falls of a random world say nothing about the light. */
    private static final java.util.Set<String> HURT_BY = new java.util.TreeSet<>();

    private static void noteHurt(ServerPlayer p) {
        if (p.getHealth() >= p.getMaxHealth()) return;
        HURT_BY.add(p.getLastDamageSource() == null ? "unknown" : p.getLastDamageSource().getMsgId());
        p.setHealth(p.getMaxHealth());
    }

    /** The Darkness beyond the Wall hurts with magic. */
    private static boolean burnt() {
        return HURT_BY.contains("magic") || HURT_BY.contains("unknown");
    }

    private static void followWait(ServerLevel l, ServerPlayer p, com.snowikss.fadedworld.entity.GuideEntity g, int t, Runnable after) {
        var s = com.snowikss.fadedworld.data.WorldState.get(l.getServer());
        com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
            noteHurt(p);
            double out = com.snowikss.fadedworld.game.Border.distToCenter(s, p.position()) - s.radius;
            if (out < 9 && t < 640 && !g.isRemoved()) {
                var back = g.position().subtract(net.minecraft.world.phys.Vec3.atCenterOf(s.corePos)).multiply(1, 0, 1).normalize().scale(-3);
                int x = (int) Math.floor(g.getX() + back.x), z = (int) Math.floor(g.getZ() + back.z);
                p.connection.teleport(x + 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 0, 0);
                followWait(l, p, g, t + 10, after);
                return;
            }
            boolean hurt = burnt();
            g.setNoAi(true);
            double x = p.getX(), z = p.getZ(), far = g.reach() + 4;
            int gx = (int) Math.floor(g.getX() + (x - g.getX()) / 3), gz = (int) Math.floor(g.getZ() + far);
            // an even lane between the two: a hill of a random world would stop the pull
            int gy = g.blockPosition().getY(), x0 = Math.min(gx, g.getBlockX()) - 1, x1 = Math.max(gx, g.getBlockX()) + 1;
            for (BlockPos q : BlockPos.betweenClosed(new BlockPos(x0, gy - 1, g.getBlockZ() - 1), new BlockPos(x1, gy + 3, gz + 1)))
                l.setBlock(q, (q.getY() < gy ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
            p.connection.teleport(gx + 0.5, gy, gz + 0.5, 180, 0);
            double before = p.position().subtract(g.position()).horizontalDistance();
            for (int k = 15; k < 60; k += 15) com.snowikss.fadedworld.game.Scheduler.later(k, () -> noteHurt(p));      // the game forgets after two seconds what it was
            com.snowikss.fadedworld.game.Scheduler.later(60, () -> {
                double now = p.position().subtract(g.position()).horizontalDistance();
                noteHurt(p);
                FadedWorld.LOGGER.info("Guide test: outside {}, ticks {}, hurt {}, pulled {}, hurt then {}, candle left {}, hurt by {}, candler back {}", Math.round(out), t, hurt, now < before - 0.5, burnt(),
                        com.snowikss.fadedworld.game.StrangeCandleItem.left(p.getOffhandItem()), HURT_BY, com.snowikss.fadedworld.game.LightFolk.isThere());
                p.setGameMode(GameType.SPECTATOR);
                p.connection.teleport(g.getX() + 3, g.getY() + 2, g.getZ() + 8, 160, 0);
                com.snowikss.fadedworld.game.Scheduler.later(120, () -> {
                    after.run();
                    g.discard();
                    com.snowikss.fadedworld.game.LightFolk.stopping();
                    p.getInventory().clearContent();
                    p.removeAllEffects();
                });
            });
        });
    }

    private static com.snowikss.fadedworld.entity.FoldedEntity stalker;

    /** The Folded one: looked at, it must not move; behind the back it must come and stand up. Then the player turns round. */
    private static void stalk(ServerLevel l, ServerPlayer p, BlockPos c) {
        meet(l, p, c, ModEntities.FOLDED.get(), 12, 0, m -> {
            stalker = (com.snowikss.fadedworld.entity.FoldedEntity) m;
            com.snowikss.fadedworld.game.Scheduler.later(10, () -> {
                var before = m.position();
                com.snowikss.fadedworld.game.Scheduler.later(40, () -> {
                    double moved = m.position().subtract(before).horizontalDistance();
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, 0);
                    stalkWait(p, moved, 0);
                });
            });
        });
    }

    private static void stalkWait(ServerPlayer p, double moved, int t) {
        com.snowikss.fadedworld.game.Scheduler.later(1, () -> {
            if (!stalker.isStanding() && !stalker.isRemoved() && t < 230) {
                stalkWait(p, moved, t + 1);
                return;
            }
            FadedWorld.LOGGER.info("Folded test: moved while watched {}, stood up {}, ticks {}, {} blocks away", String.format(java.util.Locale.ROOT, "%.2f", moved), stalker.isStanding(), t,
                    String.format(java.util.Locale.ROOT, "%.1f", stalker.distanceTo(p)));
            com.snowikss.fadedworld.game.Scheduler.later(20, () -> {
                stalker.setNoAi(true);
                p.connection.teleport(p.getX(), p.getY(), p.getZ() - 1.2, 0, -14);
            });
        });
    }

    /** Seen, it goes away by itself and leaves no wound. */
    private static void stalked(ServerLevel l, ServerPlayer p, BlockPos c) {
        stalker.setNoAi(false);
        com.snowikss.fadedworld.game.Scheduler.later(45, () -> {
            FadedWorld.LOGGER.info("Folded test: gone {}, player unhurt {}", stalker.isRemoved(), p.getHealth() >= p.getMaxHealth());
            stalker.discard();
            p.setGameMode(GameType.SPECTATOR);
            p.removeAllEffects();
            p.connection.teleport(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 9.0, 180, 4);
        });
    }

    /** Not a picture but a measurement: the Weeper crosses a long floor towards the player and must neither stop nor leap. */
    private static void walk(ServerLevel l, ServerPlayer p, BlockPos c) {
        BlockPos g = c.above(100);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-4, -1, -4), g.offset(4, -1, 32))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        // The client must have the floor before the player stands on it, or it falls a hundred blocks and dies.
        l.getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false, l.getServer());
        p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 180, 0);
        com.snowikss.fadedworld.game.Scheduler.later(15, () -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.connection.teleport(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 180, 0);
            WeeperEntity w = ModEntities.WEEPER.get().create(l);
            w.setPersistenceRequired();
            w.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 28.5, 180, 0);
            l.addFreshEntity(w);
            w.setTarget(p);
            measure(p, w, c, w.position(), new int[3], 0);
        });
    }

    /** seen: ticks, standing still now, the longest stand. */
    private static void measure(ServerPlayer p, WeeperEntity w, BlockPos c, net.minecraft.world.phys.Vec3 before, int[] seen, double top) {
        com.snowikss.fadedworld.game.Scheduler.later(1, () -> {
            double step = w.position().subtract(before).horizontalDistance(), max = Math.max(top, step);
            if (++seen[0] > 20) {        // it needs a moment to notice and set off
                seen[1] = step < 0.01 ? seen[1] + 1 : 0;
                seen[2] = Math.max(seen[2], seen[1]);
            }
            if (seen[1] == 10) FadedWorld.LOGGER.info("Walk test: stands at tick {}, {} blocks away, target {}, way {}, frozen {}, on ground {}, player alive {}", seen[0],
                    (int) w.distanceTo(p), w.getTarget() == null ? "none" : w.getTarget().getType().toShortString(), !w.getNavigation().isDone(), w.isFrozen(), w.onGround(), p.isAlive());
            boolean came = w.distanceTo(p) < 3;
            if (!came && !w.isRemoved() && seen[0] < 300) {
                measure(p, w, c, w.position(), seen, max);
                return;
            }
            FadedWorld.LOGGER.info("Walk test: came {}, ticks {}, longest stand {}, longest step {}", came, seen[0], seen[2], String.format(java.util.Locale.ROOT, "%.2f", max));
            w.discard();
            p.setGameMode(GameType.SPECTATOR);
            p.setHealth(p.getMaxHealth());
            p.connection.teleport(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 9.0, 180, 4);
        });
    }

    private static com.snowikss.fadedworld.network.QuestsPacket quests(BlockPos c, String pin) {
        var none = net.minecraft.world.item.Items.AIR;
        var at = Vec3.atCenterOf(c);
        List<com.snowikss.fadedworld.game.Quests.Quest> all = List.of(
                new com.snowikss.fadedworld.game.Quests.Quest("k0", 1, 0, none, "Узелок", "«Узлы кончаются. Мне бы нитку...»", List.of(), "", at.add(5, 0, -3), 0),
                new com.snowikss.fadedworld.game.Quests.Quest("candle", 0, 101, none, "Свечник", "Огонёк погас. Он может зажечь его снова.", List.of(),
                        "Сейчас его нет, но он вернётся за свечой к краю света.", null, 0),
                new com.snowikss.fadedworld.game.Quests.Quest("village", 0, 100, none, "Мечтают: Колодец", "Отдай любому из них, что найдётся.",
                        List.of(new com.snowikss.fadedworld.game.Quests.Need(net.minecraft.world.item.Items.COBBLESTONE, "камень", 12, 8),
                                new com.snowikss.fadedworld.game.Quests.Need(net.minecraft.world.item.Items.OAK_PLANKS, "доски", 2, 5),
                                new com.snowikss.fadedworld.game.Quests.Need(net.minecraft.world.item.Items.TORCH, "факелы", 0, 1)), "", at.add(-9, 0, 2), 0),
                new com.snowikss.fadedworld.game.Quests.Quest("wish", 0, 2, none, "Корочка", "Хочет одну вещь прямо сейчас. Отдай её в руки.",
                        List.of(new com.snowikss.fadedworld.game.Quests.Need(net.minecraft.world.item.Items.APPLE, "Яблоко", 0, 1)), "", at.add(2, 0, 7), 95),
                new com.snowikss.fadedworld.game.Quests.Quest("k4", 2, 4, none, "Прыг", "Кажется, чего-то хочет. Подойди и расспроси.", List.of(), "Сейчас дома", at.add(-4, 0, -9), 0),
                new com.snowikss.fadedworld.game.Quests.Quest("key", 3, -1, ModItems.CORE_KEY.get(), "Ключ Ядра", "Столб света во Тьме.", List.of(), "", at.add(40, 0, -44), 0),
                new com.snowikss.fadedworld.game.Quests.Quest("star", com.snowikss.fadedworld.game.Quests.EVENT, -1, ModItems.STAR_GLASS.get(), "Упавшая искра", "Над ней видно свет. Она остывает.", List.of(), "", at.add(4, 0, 62), 214),
                new com.snowikss.fadedworld.game.Quests.Quest("split0", com.snowikss.fadedworld.game.Quests.EVENT, -1, ModItems.DUSK_DUST.get(), "Раскол", "Ищи столб фиолетового света и иди на гул. Постой у трещины 30 секунд, пока не закроется.", List.of(), "", at.add(-37, 0, 5), 45));
        return new com.snowikss.fadedworld.network.QuestsPacket(pin, "", all);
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
            w.setLearned(EmberWisp.learned("", List.of("ore", "pull", "dash", "ward", "home")));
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

    private static void hold(ServerLevel l, ServerPlayer p, BlockPos c, com.snowikss.fadedworld.game.Holds.Kind k, double[] from) {
        BlockPos o = c.offset((k.ordinal() + 1) * 48, -50, 0);
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-17, -1, -17), o.offset(17, -1, 17))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        com.snowikss.fadedworld.game.Holds.show(l, o, k);
        l.setDayTime(12900);
        hold = () -> world(o, 44, false);       // no Wall between the camera and the place
        p.setGameMode(GameType.SPECTATOR);
        double x = from[0], y = from[1], z = from[2], look = k == com.snowikss.fadedworld.game.Holds.Kind.LAMPS ? 8 : 3;
        p.connection.teleport(o.getX() + 0.5 + x, o.getY() + y, o.getZ() + 0.5 + z, (float) Math.toDegrees(Math.atan2(x, -z)), (float) Math.toDegrees(Math.atan2(y + 1.6 - look, Math.hypot(x, z))));
        Minecraft.getInstance().execute(() -> {
            Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().getWindow().setWindowed(854, 480);
            Minecraft.getInstance().options.hideGui = true;
        });
    }

    /** Views: x, y, z of the camera, then x and height of the point it looks at (outside at the middle, inside eight blocks further on). */
    private static void lair(String name, com.snowikss.fadedworld.game.Lairs.Kind k, double[][] views) {
        String[] part = {"", "_hall", "_room"};
        for (int i = 0; i < views.length; i++) {
            double[] v = views[i];
            boolean out = i == 0;
            SHOTS.add(new Shot("lair_" + name + part[i], out ? 150 : 60, (l, p, c) -> {
                BlockPos o = c.offset(k.ordinal() * 100, -50, 110);
                if (out) {
                    for (BlockPos q : BlockPos.betweenClosed(o.offset(-34, -1, -34), o.offset(34, -1, 34))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
                    com.snowikss.fadedworld.game.Lairs.show(l, o, k);
                    l.setDayTime(12700);
                    hold = () -> world(o, 90, false);
                    p.setGameMode(GameType.SPECTATOR);
                }
                double dx = v[3] - v[0], dz = out ? -v[2] : -8, dy = v[4] - v[1] - 1.6;
                p.connection.teleport(o.getX() + 0.5 + v[0], o.getY() + v[1], o.getZ() + 0.5 + v[2], (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
            }));
        }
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

    private static FadedTitleScreen menu;
    private static int menuButton = -1, menuTicks;

    /** Before any world: the main menu is photographed, its four buttons are pressed one by one, then it is broken on purpose. */
    private static boolean menuStep(Minecraft mc) {
        if (menuButton > 4 || !(ONLY.equals("true") || ONLY.equals("menu"))) return false;
        if (menu == null) {
            if (!(mc.screen instanceof FadedTitleScreen s)) return true;
            menu = s;
        }
        menuTicks++;
        if (menuButton < 0) {
            if (menuTicks < 80) return true;
            photo(mc, "menu");
        } else if (menuButton < 4) {
            if (menuTicks == 1) menu.button(menuButton).onPress();
            if (menuTicks == 7 && mc.screen == menu) photo(mc, "menu_press" + menuButton);
            if (mc.screen == menu && menuTicks < 200) return true;
            // a list of worlds needs a moment, and an empty one opens the creation of a new world at once
            if (menuTicks < 30) return true;
            FadedWorld.LOGGER.info("Menu test: button {} opened {}, broken {}", menuButton, mc.screen == menu ? "nothing" : "a screen", FadedTitleScreen.isBroken());
            if (menuButton == 3) photo(mc, "menu_options");
            mc.setScreen(menu);
        } else {
            if (menuTicks == 1) FadedTitleScreen.testFail(true);
            if (menuTicks == 12) {
                photo(mc, "menu_old");
                menu.button(3).onPress();
                FadedWorld.LOGGER.info("Menu test: old menu {}, its button works {}", FadedTitleScreen.isBroken(), mc.screen != menu);
                FadedTitleScreen.testFail(false);
                mc.setScreen(menu);
            }
            if (menuTicks < 40) return true;
        }
        menuButton++;
        menuTicks = 0;
        return true;
    }

    private static void photo(Minecraft mc, String name) {
        File dir = new File(mc.gameDirectory, "shots");
        dir.mkdirs();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(new File(dir, name + ".png"));
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    /** The world of act 1, opened from the menu: how long its screen has been up. */
    private static int acts;

    /** The server's tick in which the action of this shot was run. */
    private static volatile int begun;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        mineStep(mc);
        if (!opened) {
            // the sizes in options.txt are not read
            if (mc.getWindow().getWidth() != 1280 && (ONLY.startsWith("act"))) mc.getWindow().setWindowed(1280, 720);
            if (menuStep(mc)) return;
            if (ONLY.equals("acts") && acts > 0) {
                if (mc.getOverlay() != null || acts++ < 40) return;
                if (!door && reel < 0 && !opened) {
                    photo(mc, "acts_menu");
                    mc.setScreen(new com.snowikss.fadedworld.client.act1.ActsScreen(mc.screen));
                    door = true;
                    reel = 0;
                }
                opened = true; // the world opens by itself when one has fallen into the window
                return;
            }
            if (!(mc.screen instanceof TitleScreen || mc.screen instanceof FadedTitleScreen)) return;
            if (ONLY.equals("acts")) {
                acts = 1;
                mc.setScreen(new com.snowikss.fadedworld.client.act1.ActsScreen(mc.screen));
                return;
            }
            opened = true;
            if (ONLY.equals("menu")) { // nothing else is wanted, no world is needed
                FadedWorld.LOGGER.info("All shots saved");
                mc.stop();
                return;
            }
            mc.createWorldOpenFlows().createFreshLevel("shots", new LevelSettings("shots", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT), WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions);
            return;
        }
        var server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) return;
        if (reel >= 0) return;
        hold.run();
        mc.getToasts().clear(); // "new recipes" over the pictures
        if (index >= 0 && film(SHOTS.get(index).name) && frame > 0) {
            com.snowikss.fadedworld.client.Gestures.frozen = frame * 2;
            for (var e2 : mc.level.entitiesForRendering()) if (e2 instanceof com.snowikss.fadedworld.entity.Warmling) e2.tickCount = 200 + frame * 2;
        }
        if (++wait < (index < 0 ? 100 : frame > 0 ? 4 : SHOTS.get(index).delay)) return;
        // A slow machine: the server may be behind the client, and the scene is not played out yet.
        if (index >= 0 && frame == 0 && server.getTickCount() - begun < SHOTS.get(index).delay && wait < SHOTS.get(index).delay + 200) return;
        wait = 0;
        if (index < 0) {
            // The films of act 1 are taken on their own (tools/shoot.sh): the whole check has no time for them.
            if (ONLY.equals("true")) SHOTS.removeIf(s -> s.name.startsWith("acts_") || s.name.startsWith("kept_"));
            else SHOTS.removeIf(s -> java.util.Arrays.stream(ONLY.split(",")).noneMatch(s.name::startsWith));
            mc.options.hideGui = true;
            mc.options.fov().set(50);
            mc.options.gamma().set(1.0);
            BlockPos at = mc.player.blockPosition();
            core = new BlockPos(at.getX(), 200, at.getZ());
            server.execute(() -> {
                ServerLevel l = server.overworld();
                l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);     // nobody else may walk into the pictures and the measurement
                l.setDayTime(14000);
                for (BlockPos q : BlockPos.betweenClosed(core.offset(-10, -1, -10), core.offset(10, -1, 10))) l.setBlock(q, ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
                server.getPlayerList().getPlayers().get(0).setGameMode(GameType.SPECTATOR);
            });
        } else {
            File dir = new File(mc.gameDirectory, "shots");
            dir.mkdirs();
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(new File(dir, SHOTS.get(index).name + (film(SHOTS.get(index).name) ? String.format("_%02d", frame) : "") + ".png"));
                FadedWorld.LOGGER.info("Shot saved: {}", SHOTS.get(index).name);
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
        }
        if (index >= 0 && film(SHOTS.get(index).name) && ++frame < FRAMES) return;
        frame = 0;
        if (++index >= SHOTS.size()) {
            FadedWorld.LOGGER.info("All shots saved");
            mc.stop();
            return;
        }
        Shot next = SHOTS.get(index);
        begun = Integer.MAX_VALUE;
        server.execute(() -> {
            begun = server.getTickCount();
            next.action.run(server.overworld(), server.getPlayerList().getPlayers().get(0), core);
        });
    }

    private Shots() {}
}
