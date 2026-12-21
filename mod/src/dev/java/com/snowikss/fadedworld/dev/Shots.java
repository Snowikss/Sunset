package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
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
        for (int g = 0; g <= 4; g++) {
            int glow = g;
            SHOTS.add(new Shot("core" + g, 110, (l, p, c) -> {
                l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, glow), 3);
                p.connection.teleport(c.getX() + 3.5, c.getY() + 1.0, c.getZ() + 8.0, 158, glow < 2 ? 8 : -12);
            }));
        }
        SHOTS.add(new Shot("weeper", 40, (l, p, c) -> mob(l, p, c, ModEntities.WEEPER.get())));
        SHOTS.add(new Shot("whisperer", 40, (l, p, c) -> mob(l, p, c, ModEntities.WHISPERER.get())));
        SHOTS.add(new Shot("echo", 40, (l, p, c) -> mob(l, p, c, ModEntities.SHADOW_ECHO.get())));
        SHOTS.add(new Shot("wisp", 40, (l, p, c) -> mob(l, p, c, ModEntities.EMBER_WISP.get())));
        SHOTS.add(new Shot("guardian", 40, (l, p, c) -> {
            if (mob(l, p, c, ModEntities.WEEPER.get()) instanceof WeeperEntity w) w.setGuardian(true);
        }));
    }

    private static Mob mob(ServerLevel l, ServerPlayer p, BlockPos c, EntityType<? extends Mob> type) {
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20)).forEach(Mob::discard);
        l.setBlock(c, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 1), 3);
        l.setBlock(c.offset(-3, 0, 6), ModBlocks.LIGHT_BLOCK.get().defaultBlockState(), 3);
        Mob m = type.create(l);
        if (m == null) throw new IllegalStateException("cannot create " + type);
        boolean small = type == ModEntities.EMBER_WISP.get();
        m.setNoAi(true);
        m.setPersistenceRequired();
        m.moveTo(c.getX() + 0.5, c.getY() + (small ? 1.4 : 0), c.getZ() + (small ? 6.4 : 4.5), 0, 0);
        m.setYBodyRot(0);
        m.setYHeadRot(0);
        l.addFreshEntity(m);
        p.connection.teleport(c.getX() + 0.5, c.getY() + 0.2, c.getZ() + 8.3, 180, 0);
        return m;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opened) {
            if (!(mc.screen instanceof TitleScreen)) return;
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
