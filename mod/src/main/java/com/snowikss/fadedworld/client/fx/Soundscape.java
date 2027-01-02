package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.BeastCard;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.RaysScreen;
import com.snowikss.fadedworld.client.WorldRenderer;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.Depths;
import com.snowikss.fadedworld.network.AmbiencePacket;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.function.DoubleSupplier;

/**
 * Music director and ambience loops. Quiet music plays once and is followed by a long silence;
 * dangerous music starts at once and fades when the danger is over.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class Soundscape {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final AmbiencePacket SILENT = new AmbiencePacket(0, 0, 0, 0, 0);
    public static AmbiencePacket now = SILENT;

    /** A piece of music, its length in ticks (0 = loop until told otherwise), and the silence after it in seconds. */
    private enum Track {
        SCENE(132 * 20, 600, 600, true),
        /** The fights with the two rare beasts. */
        MOTH(0, 0, 0, true),
        RINGER(0, 0, 0, true),
        SIEGE(0, 0, 0, true),
        CITADEL(0, 0, 0, true),
        COUNTER(0, 0, 0, true),
        /** Its last chord lands on second 128, when the light goes out over the world. */
        FINALE(133 * 20, 600, 600, true),
        CREEPING(86 * 20, 40, 80, true),
        IGNITION(96 * 20, 70, 130, true),
        OUTSIDE(118 * 20, 80, 180, true),
        /** Under the ground. */
        DEEP(118 * 20, 70, 160, false),
        DAY(119 * 20, 150, 320, false),
        NIGHT(120 * 20, 120, 260, false),
        /** Act 1: at home in the dark, and on tiptoe in the light. */
        VELVET(110 * 20, 50, 110, false),
        TIPTOE(82 * 20, 4, 10, true);

        final int length, gapMin, gapMax;
        /** Urgent pieces cut the calm ones short. */
        final boolean urgent;

        Track(int length, int gapMin, int gapMax, boolean urgent) {
            this.length = length;
            this.gapMin = gapMin;
            this.gapMax = gapMax;
            this.urgent = urgent;
        }

        /** Starts at full volume, without waiting. */
        boolean sudden() {
            return this == SCENE || this == MOTH || this == RINGER || this == SIEGE || this == CITADEL || this == COUNTER || this == FINALE;
        }

        SoundEvent sound() {
            return switch (this) {
                case SCENE -> ModSounds.MUSIC_AWAKENING.get();
                case MOTH -> ModSounds.MUSIC_MOTH.get();
                case RINGER -> ModSounds.MUSIC_RINGER.get();
                case SIEGE -> ModSounds.MUSIC_STORM.get();
                case CITADEL -> ModSounds.MUSIC_FORTRESS.get();
                case COUNTER -> ModSounds.MUSIC_SIEGE.get();
                case FINALE -> ModSounds.MUSIC_ASCENSION.get();
                case CREEPING -> ModSounds.MUSIC_CREEPING.get();
                case IGNITION -> ModSounds.MUSIC_REKINDLING.get();
                case OUTSIDE -> ModSounds.MUSIC_BEYOND_WALL.get();
                case DEEP -> ModSounds.MUSIC_HOLLOW.get();
                case DAY -> ModSounds.MUSIC_WARM_CIRCLE.get();
                case NIGHT -> ModSounds.MUSIC_EMBER_NIGHT.get();
                case VELVET -> ModSounds.MUSIC_VELVET.get();
                case TIPTOE -> ModSounds.MUSIC_TIPTOE.get();
            };
        }
    }

    /** Seconds before the end of an ignition at which its finale has to start. */
    private static final int FINALE_AT = 128;

    private static Track wanted;
    private static MusicInstance music;
    private static int silence = 200, outsideFor;
    /** Ticks of forced silence left, see {@link #hush}. */
    private static int hush;
    private static int heartTimer, farTimer = 400, birdTimer = 100;
    /** Half seconds spent under the ground, up to 40; the music of the mines waits for them and forgives a short look outside. */
    private static int underFor;
    /** 0 in the open, 1 with a good deal of stone overhead; and the same for the old stone below zero. */
    private static float under, old;
    private static int dripTimer = 100, stoneTimer = 500, mineFarTimer = 1500, digging, answerIn = -1, answerRest = 3000;
    private static Loop coreLoop, darkLoop, cricketLoop, windLoop, raysLoop, mineLoop, deepLoop;
    private static float darkVol, cricketVol, windVol, mineVol, deepVol;

    public static void onAmbience(AmbiencePacket p) {
        now = p;
    }

    /** Everything of ours falls silent at once and comes back slowly. Battles are never interrupted. */
    public static void hush(int ticks) {
        if (now.event() == AmbiencePacket.NONE) hush = ticks;
    }

    /** For tests: the piece that sounds now, or null. */
    public static String playing() {
        return music == null || music.isStopped() || music.fading() ? null : music.track.name();
    }

    public static Phase phase() {
        Phase[] all = Phase.values();
        return all[Mth.clamp(now.phase(), 0, all.length - 1)];
    }

    // ------------------------------------------------------------------ instances

    private static final class MusicInstance extends AbstractTickableSoundInstance {
        final Track track;
        private float target = 1;
        private float step = 1 / 40F;
        private int age;

        MusicInstance(Track track) {
            super(track.sound(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.track = track;
            this.volume = track.sudden() ? 1 : 0.05F;
            this.looping = track.length == 0;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        void fadeOut(int ticks) {
            target = 0;
            step = 1F / ticks;
        }

        boolean fading() {
            return target == 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            age++;
            if (track.length > 0 && age > track.length - 60 && !fading()) fadeOut(60);
            float duck = Minecraft.getInstance().screen instanceof RaysScreen ? 0.35F : VoicePlayer.speaking() ? 0.45F : 1;
            float goal = target * duck;
            if (hush > 0) volume = Math.min(volume, 0.0005F);
            else volume += Mth.clamp(goal - volume, -step, step);
            if (fading() && volume <= 0.002F) stop();
        }
    }

    /** An endless loop whose volume follows a value; it stops by itself after being silent for a while. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private final DoubleSupplier level;
        private int quiet;

        Loop(SoundEvent sound, SoundSource source, BlockPos at, DoubleSupplier level) {
            super(sound, source, SoundInstance.createUnseededRandom());
            this.level = level;
            this.looping = true;
            this.delay = 0;
            this.volume = 0;
            if (at == null) {
                this.relative = true;
                this.attenuation = Attenuation.NONE;
            } else {
                this.x = at.getX() + 0.5;
                this.y = at.getY() + 0.5;
                this.z = at.getZ() + 0.5;
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = hush > 0 && source != SoundSource.MASTER ? 0.0005F : volume + ((float) level.getAsDouble() - volume) * 0.03F;
            quiet = volume < 0.004F ? quiet + 1 : 0;
            if (quiet > 100) stop();
        }
    }

    private static Loop keep(Loop loop, double level, java.util.function.Supplier<Loop> make) {
        Minecraft mc = Minecraft.getInstance();
        if (level <= 0.004 || (loop != null && !loop.isStopped() && mc.getSoundManager().isActive(loop))) return loop;
        Loop fresh = make.get();
        mc.getSoundManager().play(fresh);
        return fresh;
    }

    /** A tear in the ground hums for as long as it is open: called every tick by its block. */
    public static void rift(com.snowikss.fadedworld.game.RiftBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().getGameTime() % 10 != 0 && be.hum != null) return;
        BlockPos at = be.getBlockPos().above(2);
        DoubleSupplier level = () -> be.isRemoved() ? 0 : 0.9 * (1 - 0.5 * be.sealed(1));
        be.hum = keep((Loop) be.hum, level.getAsDouble(), () -> new Loop(ModSounds.EVENT_RIFT_LOOP.get(), SoundSource.HOSTILE, at, level));
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        if (mc.isPaused()) return;
        if (hush > 0) hush--;
        tickMusic(mc, mc.player);
        if (mc.level.getGameTime() % 10 == 0) {
            feelStone(mc, mc.player);
            tickLoops(mc, mc.player);
        }
        if (hush == 0 && ClientConfig.AMBIENT_SOUNDS.get()) tickOneShots(mc, mc.player);
    }

    private static void reset() {
        if (music != null) Minecraft.getInstance().getSoundManager().stop(music);
        music = null;
        wanted = null;
        now = SILENT;
        silence = 200;
        hush = 0;
        outsideFor = 0;
        darkVol = cricketVol = windVol = mineVol = deepVol = under = old = 0;
        underFor = digging = 0;
        answerIn = -1;
        coreLoop = darkLoop = cricketLoop = windLoop = raysLoop = mineLoop = deepLoop = null;
    }

    private static boolean inCoreWorld(Minecraft mc) {
        return ClientState.hasCore && mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    private static Track choose(Minecraft mc) {
        if (!ClientConfig.MUSIC.get()) return null;
        var beast = BeastCard.foe();
        if (beast instanceof com.snowikss.fadedworld.entity.ExtinctEntity) return Track.SIEGE;
        if (beast != null) return beast.kind() == com.snowikss.fadedworld.game.Beasts.Kind.MOTH ? Track.MOTH : Track.RINGER;
        if (mc.level != null && com.snowikss.fadedworld.game.Finale.isHere(mc.level)) return null;
        if (mc.level != null && com.snowikss.fadedworld.act1.Act1.isHere(mc.level)) return com.snowikss.fadedworld.client.act1.StealthHud.inLight() ? Track.TIPTOE : Track.VELVET;
        if (!inCoreWorld(mc)) return null;
        Phase phase = phase();
        if (phase == Phase.DORMANT || phase == Phase.COUNTDOWN) return null;
        if (phase == Phase.SCENE || phase == Phase.QUESTIONS && wanted == Track.SCENE && music != null) return Track.SCENE;
        switch (now.event()) {
            case AmbiencePacket.SIEGE -> {
                return Track.SIEGE;
            }
            case AmbiencePacket.CITADEL -> {
                return Track.CITADEL;
            }
            case AmbiencePacket.COUNTER -> {
                return Track.COUNTER;
            }
            case AmbiencePacket.ROOT, AmbiencePacket.SPLIT -> {
                return Track.CREEPING;
            }
            default -> { }
        }
        if (phase == Phase.IGNITING) {
            int left = now.ignitionLeft();
            return wanted == Track.FINALE || left > FINALE_AT - 8 && left <= FINALE_AT + 3 ? Track.FINALE : Track.IGNITION;
        }
        double edge = WorldRenderer.edgeDistance();
        outsideFor = edge < -2 ? Math.min(100, outsideFor + 1) : edge > 4 ? Math.max(0, outsideFor - 2) : outsideFor;
        if (outsideFor >= 50 || wanted == Track.OUTSIDE && outsideFor > 0) return Track.OUTSIDE;
        if (underFor >= 24 || wanted == Track.DEEP && underFor > 0) return Track.DEEP;
        long t = mc.level.getDayTime() % 24000;
        return t >= 12800 && t < 23200 ? Track.NIGHT : Track.DAY;
    }

    private static void tickMusic(Minecraft mc, LocalPlayer player) {
        Track want = choose(mc);
        boolean playing = music != null && !music.isStopped();
        if (want != wanted) {
            boolean stone = want == Track.DEEP || wanted == Track.DEEP;
            boolean calmChange = want != null && wanted != null && !want.urgent && !wanted.urgent && !stone;
            if (playing && !calmChange) music.fadeOut(want != null && want.sudden() ? 25 : music.track == Track.FINALE ? 160 : 70);
            if (want != null && want.urgent) silence = want.sudden() ? 0 : 40;
            else if (want == Track.DEEP) silence = 20 * (15 + RANDOM.nextInt(25));
            else if (!calmChange) silence = 20 * (30 + RANDOM.nextInt(60));
            wanted = want;
        }
        // The last stretch of an ignition always has its music.
        if (want == Track.IGNITION && now.ignitionLeft() > 0 && now.ignitionLeft() <= 94 && !playing) silence = 0;
        if (playing) {
            if (!mc.getSoundManager().isActive(music) && music.age > 20) music = null;
            else if (!music.fading() || music.track == want) return;
        }
        if (music != null && music.isStopped()) {
            if (music.track == want) silence = 20 * (want.gapMin + RANDOM.nextInt(want.gapMax - want.gapMin + 1));
            music = null;
        }
        if (want == null) return;
        if (want == Track.FINALE && now.ignitionLeft() > FINALE_AT) return;
        if (silence-- > 0) return;
        music = new MusicInstance(want);
        mc.getSoundManager().play(music);
        silence = 100;
    }

    private static void tickLoops(Minecraft mc, LocalPlayer p) {
        boolean core = inCoreWorld(mc);
        boolean on = ClientConfig.AMBIENT_SOUNDS.get();
        double edge = WorldRenderer.edgeDistance();
        boolean sky = mc.level.getBrightness(LightLayer.SKY, p.blockPosition()) > 8;
        long t = mc.level.getDayTime() % 24000;

        // Beyond the Wall nothing living makes a sound.
        double alive = core ? Mth.clamp((edge + 2) / 10, 0, 1) : 1;
        boolean overworld = mc.level.dimension() == Level.OVERWORLD;
        boolean other = ModList.get().isLoaded("ambientsounds");
        darkVol = on && core ? (float) Mth.clamp((10 - edge) / 16, 0, 0.8) : 0;
        boolean green = mc.level.getBiome(p.blockPosition()).value().getBaseTemperature() > 0.25F && !mc.level.isRaining();
        cricketVol = on && !other && overworld && sky && green && t > 12800 && t < 23000 ? (float) (0.30 * alive) : 0;
        windVol = on && !other && overworld && sky ? (float) (Mth.clamp((p.getY() - 66) / 90, 0.05, 0.5) * (mc.level.isRaining() ? 1.6 : 1) * Math.max(alive, 0.3)) : 0;

        mineVol = on ? 0.75F * under * (1 - 0.35F * old) : 0;
        deepVol = on ? 0.6F * old : 0;
        mineLoop = keep(mineLoop, mineVol, () -> new Loop(ModSounds.AMBIENT_MINE.get(), SoundSource.AMBIENT, null, () -> mineVol));
        deepLoop = keep(deepLoop, deepVol, () -> new Loop(ModSounds.AMBIENT_MINE_DEEP.get(), SoundSource.AMBIENT, null, () -> deepVol));

        BlockPos at = ClientState.core;
        if (core && p.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) < 32 * 32) {
            coreLoop = keep(coreLoop, coreLevel(), () -> new Loop(ModSounds.CORE_LOOP.get(), SoundSource.BLOCKS, at, Soundscape::coreLevel));
        }
        darkLoop = keep(darkLoop, darkVol, () -> new Loop(ModSounds.AMBIENT_DARK.get(), SoundSource.AMBIENT, null, () -> darkVol));
        cricketLoop = keep(cricketLoop, cricketVol, () -> new Loop(ModSounds.AMBIENT_CRICKETS.get(), SoundSource.AMBIENT, null, () -> cricketVol));
        windLoop = keep(windLoop, windVol, () -> new Loop(ModSounds.AMBIENT_WIND.get(), SoundSource.AMBIENT, null, () -> windVol));
        raysLoop = keep(raysLoop, raysLevel(), () -> new Loop(ModSounds.UI_RAYS_LOOP.get(), SoundSource.MASTER, null, Soundscape::raysLevel));
    }

    /** 0 in the open, 1 deep under the ground. */
    public static float under() {
        return under;
    }

    /** Every half a second: how much stone there is overhead. */
    private static void feelStone(Minecraft mc, LocalPlayer p) {
        BlockPos head = BlockPos.containing(p.getEyePosition());
        int over = mc.level.dimension() == Level.OVERWORLD ? Depths.overhead(mc.level, head, Heightmap.Types.MOTION_BLOCKING) : 0;
        under = Mth.clamp((over - 5) / 10F, 0, 1);
        old = under * Mth.clamp((6 - head.getY()) / 20F, 0, 1);
        underFor = Mth.clamp(underFor + (over >= 10 ? 1 : -2), 0, 40);
    }

    /** Somewhere in the passages around, never in sight: behind the player rather than in front. */
    private static void around(Minecraft mc, LocalPlayer p, SoundEvent sound, double near, double far, float volume, boolean behind) {
        double a = behind ? Math.toRadians(p.getYRot() - 90) + (RANDOM.nextDouble() - 0.5) * 2 : RANDOM.nextDouble() * Math.PI * 2;
        double d = near + RANDOM.nextDouble() * (far - near);
        mc.level.playLocalSound(p.getX() + Math.cos(a) * d, p.getEyeY() + RANDOM.nextInt(5) - 2, p.getZ() + Math.sin(a) * d,
                sound, SoundSource.AMBIENT, volume, 0.9F + RANDOM.nextFloat() * 0.2F, false);
    }

    private static void tickStone(Minecraft mc, LocalPlayer p) {
        if (under < 0.3F) {
            digging = 0;
            answerIn = -1;
            return;
        }
        if (--dripTimer <= 0) {
            dripTimer = 50 + RANDOM.nextInt(260);
            around(mc, p, ModSounds.AMBIENT_MINE_DRIP.get(), 4, 14, 0.5F, false);
        }
        if (--stoneTimer <= 0) {
            stoneTimer = 500 + RANDOM.nextInt(1100);
            around(mc, p, ModSounds.AMBIENT_MINE_STONE.get(), 8, 20, 0.6F, false);
        }
        // Rare on purpose: a sound that comes often is only noise. A little oftener below the old stone.
        if (--mineFarTimer <= 0) {
            mineFarTimer = (int) ((2000 + RANDOM.nextInt(3200)) * (1 - 0.35F * old));
            around(mc, p, ModSounds.AMBIENT_MINE_FAR.get(), 14, 26, 0.8F, true);
        }
        // Long digging, a rest, and now and then a pick somewhere else goes on.
        if (answerRest > 0) answerRest--;
        if (mc.gameMode != null && mc.gameMode.isDestroying()) digging = Math.min(400, digging + 2);
        else if (digging > 0) {
            if (digging >= 160 && answerRest == 0 && answerIn < 0 && !p.swinging) {
                digging = 0;
                answerRest = 1200;
                if (RANDOM.nextInt(4) == 0) answerIn = 24;
            } else digging--;
        }
        if (answerIn >= 0 && answerIn-- == 0) {
            answerRest = 9000;
            mineFarTimer = Math.max(mineFarTimer, 1500);
            around(mc, p, ModSounds.AMBIENT_MINE_ANSWER.get(), 16, 24, 0.9F, true);
        }
    }

    private static double raysLevel() {
        return Minecraft.getInstance().screen instanceof RaysScreen ? 0.5 : 0;
    }

    /** The Core hums louder as it grows, and louder still while it is being rekindled. */
    private static double coreLevel() {
        Minecraft mc = Minecraft.getInstance();
        if (!inCoreWorld(mc)) return 0;
        var s = mc.level.getBlockState(ClientState.core);
        int glow = s.getBlock() instanceof CoreBlock ? s.getValue(CoreBlock.GLOW) : 0;
        return glow == 0 ? 0 : ClientState.igniting ? 1.0 : 0.30 + glow * 0.12;
    }

    private static void tickOneShots(Minecraft mc, LocalPlayer p) {
        boolean core = inCoreWorld(mc);
        double edge = WorldRenderer.edgeDistance();
        tickStone(mc, p);
        // The heart answers before the head does.
        if (core && now.tension() > 55 && --heartTimer <= 0) {
            float k = (now.tension() - 55) / 45F;
            heartTimer = (int) Mth.lerp(k, 44, 20);
            p.playSound(ModSounds.PLAYER_HEARTBEAT.get(), 0.15F + 0.35F * k, 0.9F + 0.15F * k);
        }
        if (core && edge < 3 && --farTimer <= 0) {
            farTimer = 500 + RANDOM.nextInt(1100);
            double a = RANDOM.nextDouble() * Math.PI * 2, d = 12 + RANDOM.nextInt(12);
            mc.level.playLocalSound(p.getX() + Math.cos(a) * d, p.getY() + RANDOM.nextInt(5), p.getZ() + Math.sin(a) * d,
                    ModSounds.AMBIENT_DARK_FAR.get(), SoundSource.AMBIENT, 0.8F, 0.85F + RANDOM.nextFloat() * 0.25F, false);
        }
        if (core && Math.abs(edge) < 9 && mc.level.getGameTime() % 90 == 0) {
            p.playSound(ModSounds.WALL_PULSE.get(), (float) (0.45 * (1 - Math.abs(edge) / 9)), 0.9F);
        }
        if (--birdTimer <= 0) {
            birdTimer = 120 + RANDOM.nextInt(400);
            long t = mc.level.getDayTime() % 24000;
            boolean day = t < 11800 || t > 23200;
            if (day && !mc.level.isRaining() && mc.level.dimension() == Level.OVERWORLD && !(core && edge < 6) && !ModList.get().isLoaded("ambientsounds")) {
                double a = RANDOM.nextDouble() * Math.PI * 2, d = 8 + RANDOM.nextInt(12);
                int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
                int top = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                BlockPos perch = new BlockPos(x, top - 1, z);
                if (mc.level.getBlockState(perch).is(net.minecraft.tags.BlockTags.LEAVES)) {
                    mc.level.playLocalSound(x + 0.5, top, z + 0.5, ModSounds.AMBIENT_BIRD.get(), SoundSource.AMBIENT, 0.5F, 0.9F + RANDOM.nextFloat() * 0.2F, false);
                }
            }
        }
    }

    /** Vanilla music would talk over ours. */
    @SubscribeEvent
    public static void vanillaMusic(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || s.getSource() != SoundSource.MUSIC || FadedWorld.MODID.equals(s.getLocation().getNamespace())) return;
        if (ClientConfig.MUSIC.get() && (BeastCard.foe() != null || inCoreWorld(Minecraft.getInstance()))) e.setSound(null);
    }

    private Soundscape() {}
}
