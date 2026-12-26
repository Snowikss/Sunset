package com.snowikss.fadedworld.dev;

import com.mojang.blaze3d.platform.NativeImage;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.FadedTitleScreen;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.KnockerEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.Timer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Only in runClient -Pscare, never in the jar: films the guest of the mines as a player sees it, HUD and all. Everything in the picture is done
 * by the game itself; only the player is moved by the script. The clock is replaced, so that every drawn frame is exactly 1/FPS of a second,
 * and the server waits for the client. Sounds cannot be recorded that way: they are written down with their time and place (SOUND lines),
 * and tools/scare_cut.py puts them back.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class ScareFilm {
    /** turn: ticks between the first word and the turn of the head, -1 = never. */
    private record Take(String name, int turn, int words, int length) {}

    private static final String WHICH = System.getProperty("fadedworld.scare", "");
    private static final boolean ON = !WHICH.isEmpty();
    private static final List<Take> TAKES = java.util.stream.Stream.of(new Take("early", 20, 0, 410), new Take("late", 98, 1, 470), new Take("never", -1, 0, 680))
            .filter(t -> WHICH.contains(t.name)).toList();
    private static final int FPS = 30;

    private static final class FilmTimer extends Timer {
        private final Timer real;

        FilmTimer(Timer real) {
            super(20, 0);
            this.real = real;
        }

        @Override
        public int advanceTime(long now) {
            if (!rolling) {
                int n = real.advanceTime(now);
                partialTick = real.partialTick;
                tickDelta = real.tickDelta;
                return n;
            }
            tickDelta = 20F / FPS;
            partialTick += tickDelta;
            int n = (int) (partialTick + 1e-4F);
            partialTick = Math.max(0, partialTick - n);
            return n;
        }
    }

    private static final Semaphore SERVER = new Semaphore(0);
    private static volatile boolean rolling;
    private static volatile KnockerEntity guest;
    private static volatile int warnedAt = -1;
    private static boolean opened;
    private static int index = -1, waited, frame, ticks;
    private static BlockPos mine;
    private static Process ffmpeg;
    private static OutputStream pipe;
    private static byte[] row;
    private static final List<SoundInstance> HEARD = new ArrayList<>();

    @SubscribeEvent
    public static void server(TickEvent.ServerTickEvent e) throws InterruptedException {
        if (!ON || !rolling) return;
        if (e.phase == TickEvent.Phase.START) SERVER.tryAcquire(20, TimeUnit.SECONDS);
        else if (guest != null && guest.isWarning() && warnedAt < 0) warnedAt = ticks;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opened) {
            if (e.phase == TickEvent.Phase.END && (mc.screen instanceof TitleScreen || mc.screen instanceof FadedTitleScreen)) {
                opened = true;
                mc.getWindow().setWindowed(1920, 1080);
                mc.createWorldOpenFlows().createFreshLevel("scare", new LevelSettings("scare", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(20261226L, true, false), WorldPresets::createNormalWorldDimensions);
            }
            return;
        }
        var server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) return;
        if (rolling) {
            if (e.phase == TickEvent.Phase.START) play(mc);
            else {
                ticks++;
                SERVER.release();
            }
            return;
        }
        if (e.phase != TickEvent.Phase.END) return;
        waited++;
        if (index < 0) {
            if (waited == 60) prepare(mc);
            if (waited == 1200) next(mc);          // the first words of a new world are over by then
        } else if (waited == 200) roll(mc);
    }

    private static void prepare(Minecraft mc) {
        com.snowikss.fadedworld.client.fx.Cinema.stop();
        try {
            for (Field f : Minecraft.class.getDeclaredFields()) if (f.getType() == Timer.class) {
                f.setAccessible(true);
                f.set(mc, new FilmTimer((Timer) f.get(mc)));
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        mc.options.gamma().set(1.0);
        mine = new BlockPos(mc.player.getBlockX(), -30, mc.player.getBlockZ());
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel l = server.overworld();
            GameRules r = l.getGameRules();
            r.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            r.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            r.getRule(GameRules.RULE_RANDOMTICKING).set(0, server);
            WorldState s = WorldState.get(server);
            s.prelude = false;
            s.radius = s.targetRadius = 90;
        });
    }

    /** An old tunnel, the player at its blind end with a wall of coal and iron to dig. */
    private static void build(ServerLevel l) {
        BlockState stone = Blocks.DEEPSLATE.defaultBlockState(), rubble = Blocks.COBBLED_DEEPSLATE.defaultBlockState(), tuff = Blocks.TUFF.defaultBlockState();
        Random random = new Random(7);
        for (BlockPos q : BlockPos.betweenClosed(mine.offset(-6, -4, -24), mine.offset(6, 7, 12))) {
            int r = random.nextInt(24);
            l.setBlock(q, r < 5 ? tuff : r < 9 ? rubble : stone, 2);
        }
        for (int z = -20; z <= 5; z++) for (int x = -2; x <= 2; x++) for (int y = 0; y < 4; y++) {
            boolean edge = Math.abs(x) == 2 || y == 3;
            if (!edge || z < 2 && random.nextInt(4) == 0 && !(Math.abs(x) == 2 && y == 3)) l.removeBlock(mine.offset(x, y, z), false);
        }
        l.setBlock(mine.offset(0, 1, 6), Blocks.DEEPSLATE_COAL_ORE.defaultBlockState(), 2);
        l.setBlock(mine.offset(1, 1, 6), Blocks.DEEPSLATE_COAL_ORE.defaultBlockState(), 2);
        l.setBlock(mine.offset(0, 2, 6), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 2);
        l.setBlock(mine.offset(-1, 0, 6), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 2);
        for (int z = -18; z < 2; z++) if (Math.floorMod(z, 7) != 5) l.setBlock(mine.offset(0, 0, z), Blocks.RAIL.defaultBlockState(), 2);
        for (int z = -17; z < 0; z += 7) {
            for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x += 2) l.setBlock(mine.offset(x, y, z), (y == 2 ? Blocks.OAK_PLANKS : Blocks.OAK_FENCE).defaultBlockState(), 2);
            l.setBlock(mine.offset(0, 2, z), Blocks.OAK_PLANKS.defaultBlockState(), 2);
        }
        l.setBlock(mine.offset(1, 0, 4), Blocks.TORCH.defaultBlockState(), 3);
        l.setBlock(mine.offset(-1, 0, -7), Blocks.TORCH.defaultBlockState(), 3);
        l.setBlock(mine.offset(1, 0, -1), Blocks.TORCH.defaultBlockState(), 3);
    }

    private static void next(Minecraft mc) {
        if (++index >= TAKES.size()) {
            FadedWorld.LOGGER.info("The scare is filmed");
            mc.stop();
            return;
        }
        waited = 0;
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel l = server.overworld();
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            List<Entity> out = new ArrayList<>();
            for (Entity x : l.getAllEntities()) if (!(x instanceof ServerPlayer)) out.add(x);
            out.forEach(Entity::discard);
            build(l);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            p.getInventory().setItem(1, new ItemStack(Items.TORCH, 23));
            p.getInventory().setItem(2, new ItemStack(Items.BREAD, 5));
            p.getInventory().selected = 0;
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            p.connection.teleport(mine.getX() + 0.5, mine.getY(), mine.getZ() - 4.5, 0, 6);
            CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            kept.putInt(KnockerEntity.HEARD, TAKES.get(index).words);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        });
    }

    private static void roll(Minecraft mc) {
        Take t = TAKES.get(index);
        warnedAt = -1;
        frame = ticks = 0;
        HEARD.clear();
        mc.gui.getChat().clearMessages(true);
        mc.options.hideGui = false;
        mc.player.getInventory().selected = 0;
        try {
            File dir = new File(mc.gameDirectory, "film");
            dir.mkdirs();
            int w = mc.getMainRenderTarget().width, h = mc.getMainRenderTarget().height;
            ffmpeg = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", "" + FPS, "-i", "-",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "12", "-pix_fmt", "yuv420p", new File(dir, t.name + ".mp4").getPath())
                    .redirectErrorStream(true).redirectOutput(new File(dir, t.name + ".log")).start();
            pipe = ffmpeg.getOutputStream();
            row = new byte[w * h * 4];
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        SERVER.drainPermits();
        rolling = true;
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            KnockerEntity k = ModEntities.KNOCKER.get().create(server.overworld());
            k.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
            server.overworld().addFreshEntity(k);
            k.haunt(p, true, KnockerEntity.FRONT);
            guest = k;
        });
        FadedWorld.LOGGER.info("Rolling {}", t.name);
    }

    // ------------------------------------------------------------------ the player

    private static float ease(double t) {
        double k = Mth.clamp(t, 0, 1);
        return (float) (k * k * (3 - 2 * k));
    }

    /** Where the player looks: down the tunnel, at the wall while digging, and round if this one listens. */
    private static float[] look(double t) {
        double since = warnedAt < 0 ? -1 : t - warnedAt;
        float yaw = (float) (1.4 * Math.sin(t * 0.05) + 0.5 * Math.sin(t * 0.13)), pitch = (float) (3 + 5 * ease((t - 38) / 14) + 0.7 * Math.sin(t * 0.083));
        int turn = TAKES.get(index).turn;
        if (since >= 0 && turn >= 0) {
            float k = ease((since - turn) / 11);
            yaw += 184 * k - 4 * ease((since - turn - 11) / 8);
            pitch -= 7 * k;
        } else if (since > 135) {      // it is light again: looks about, shrugs, goes on digging
            yaw += -30 * ease((since - 138) / 8) + 30 * ease((since - 154) / 10);
            pitch -= 5 - 5 * ease((since - 154) / 10);
        } else if (since >= 0) {       // hears it, hesitates, does not believe it
            yaw += 26 * ease((since - 45) / 9) - 26 * ease((since - 72) / 12);
            pitch -= 5 * ease((since - 40) / 12);
        }
        return new float[]{yaw, pitch};
    }

    private static void play(Minecraft mc) {
        mc.getToasts().clear();
        boolean calm = warnedAt < 0 || ticks < warnedAt + 9 || ticks > warnedAt + 164 && !guest.isRemoved() && !guest.isFacing();
        mc.options.keyUp.setDown(mc.player.getZ() < mine.getZ() + 2.9 && calm);
        if (mc.player.getZ() < mine.getZ() + 2.7 || !calm || ticks < 52) {
            mc.gameMode.stopDestroyBlock();
            return;
        }
        if (mc.hitResult instanceof BlockHitResult hit && !mc.level.getBlockState(hit.getBlockPos()).isAir() && ticks % 46 > 6) {
            if (mc.gameMode.continueDestroyBlock(hit.getBlockPos(), hit.getDirection())) {
                mc.particleEngine.crack(hit.getBlockPos(), hit.getDirection());
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
        }
    }

    // ------------------------------------------------------------------ the picture and what is heard

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void sound(PlaySoundEvent e) {
        if (ON && rolling && e.getSound() != null) HEARD.add(e.getSound());
    }

    /** By now the engine has chosen the file of each of them. */
    private static void write(Minecraft mc) {
        List<SoundInstance> all = List.copyOf(HEARD);
        HEARD.clear();
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        for (SoundInstance s : all) try {
            var file = s.getSound();
            if (file == null) {
                FadedWorld.LOGGER.info("SOUND {} {} {} not resolved", TAKES.get(index).name, frame, s.getLocation());
                continue;
            }
            boolean flat = s.isRelative() || s.getAttenuation() == SoundInstance.Attenuation.NONE;
            Vec3 d = flat ? Vec3.ZERO : new Vec3(s.getX(), s.getY(), s.getZ()).subtract(ear);
            double right = Math.toRadians(mc.player.getYRot());
            FadedWorld.LOGGER.info("SOUND {} {} {} {} {}", TAKES.get(index).name, frame, s.getLocation(), file.getPath(), String.format(Locale.ROOT, "vol %.3f pitch %.3f far %.2f range %d side %.2f ahead %.2f loop %b",
                    s.getVolume(), s.getPitch(), d.length(), file.getAttenuationDistance(), -d.x * Math.cos(right) - d.z * Math.sin(right), -d.x * Math.sin(right) + d.z * Math.cos(right), s.isLooping()));
            Path to = Path.of(mc.gameDirectory.getPath(), "film", "sounds", file.getPath().toString().replace(':', '_').replace('/', '_'));
            if (Files.exists(to)) continue;
            Files.createDirectories(to.getParent());
            try (var in = mc.getResourceManager().open(file.getPath())) {
                Files.copy(in, to);
            }
        } catch (IOException | RuntimeException ex) {
            FadedWorld.LOGGER.info("SOUND lost: {} {}", s.getLocation(), ex.toString());
        }
    }

    @SubscribeEvent
    public static void draw(TickEvent.RenderTickEvent e) {
        if (!ON || !rolling) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (e.phase == TickEvent.Phase.START) {
            float[] now = look(ticks + e.renderTickTime);
            mc.player.setYRot(now[0]);
            mc.player.setXRot(now[1]);
            mc.player.yRotO = now[0];
            mc.player.xRotO = now[1];
            return;
        }
        write(mc);
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            ByteBuffer.wrap(row).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(image.getPixelsRGBA());
            pipe.write(row);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        if (++frame < TAKES.get(index).length * FPS / 20) return;
        FadedWorld.LOGGER.info("Take {}: warned at tick {}, health {}, guest gone {}", TAKES.get(index).name, warnedAt, mc.player.getHealth(), guest == null || guest.isRemoved());
        rolling = false;
        SERVER.release(4);
        mc.options.keyUp.setDown(false);
        try {
            pipe.close();
            ffmpeg.waitFor();
        } catch (IOException | InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
        next(mc);
    }

    private ScareFilm() {}
}
