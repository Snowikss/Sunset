package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * SPOILERS. Small things that happen between the big nights, by day as well: one every several minutes while someone is online.
 * They come from a shuffled deck, so all of them turn up before any repeats much. Ignoring one costs little or nothing.
 */
public final class Happenings {
    private static final Random RANDOM = new Random();

    enum Kind { NONE, CRACK, STAR, STRAY, STEPS, BREATH, WIND }

    /** What was left behind by those who lived here before. */
    private static final String[] SCRAPS = {
            "Если читаешь это, значит, огонь ещё горит.",
            "Сегодня снова считал шаги до края. Их стало меньше.",
            "Хлеб спрятал под камнем. Под каким, забыл.",
            "Не спи спиной к Стене.",
            "Она поёт, когда думает, что мы спим.",
            "Мы сажали здесь яблони. Помню запах.",
            "Обещал вернуться до темноты.",
            "Кто-то ходит моими следами. Шаг в шаг.",
            "Оставляю тебе то, что не донёс сам.",
            "Утро было. Честное слово, было."
    };

    private static final int CRACK_HOLD = 12, STAR_FALL = 44;

    static Kind active = Kind.NONE;
    private static final List<Kind> DECK = new ArrayList<>();
    private static Kind last = Kind.NONE;
    private static int wait = 240;
    private static boolean testing;
    private static Consumer<Boolean> then;
    private static boolean success;

    private static BlockPos spot;
    private static Vec3 at;
    private static int age, left, held;
    private static double height, fleeX, fleeZ;
    private static int flee;
    private static DarkMonster thief;
    private static final List<int[]> PATH = new ArrayList<>();
    private static final List<Vec3> PRINTS = new ArrayList<>();
    private static int step;
    private static final Map<UUID, Vec3> STOOD = new HashMap<>();
    private static final Map<UUID, Integer> NOISE = new HashMap<>();
    private static final Map<UUID, Boolean> LISTENED = new HashMap<>();

    public static void clear() {
        reset();
        DECK.clear();
        last = Kind.NONE;
        wait = 240;
    }

    private static void reset() {
        active = Kind.NONE;
        spot = null;
        at = null;
        thief = null;
        age = left = held = flee = step = 0;
        then = null;
        success = false;
        PATH.clear();
        PRINTS.clear();
        STOOD.clear();
        NOISE.clear();
        LISTENED.clear();
    }

    // ------------------------------------------------------------------ choosing

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (testing || state.corePos == null || server.getPlayerList().getPlayers().isEmpty()) return;
        ServerLevel level = server.overworld();
        if (active != Kind.NONE) {
            second(server, state, level);
            return;
        }
        double minutes = Config.HAPPENING_MINUTES.get();
        if (minutes <= 0 || !state.phase.calm() || NightEvents.isActive() || Tale.underway(state) || --wait > 0) return;
        if (DECK.isEmpty()) {
            DECK.addAll(List.of(Kind.CRACK, Kind.CRACK, Kind.STAR, Kind.STRAY, Kind.BREATH, Kind.WIND));
            Collections.shuffle(DECK, RANDOM);
        }
        for (int i = 0; i < DECK.size(); i++) {
            Kind k = DECK.get(i);
            if (k == last && DECK.stream().anyMatch(o -> o != last)) continue;
            if (!start(server, state, level, k, null)) continue;
            DECK.remove(i);
            last = k;
            wait = (int) (minutes * 60 * (0.7 + RANDOM.nextDouble() * 0.6));
            return;
        }
        wait = 45;      // everybody is deep underground or far away: try again soon
    }

    private static boolean start(MinecraftServer server, WorldState state, ServerLevel level, Kind k, BlockPos here) {
        if (!testing && here == null && k != Kind.BREATH && !anybodyOutside(level, state)) return false;
        double r = state.radius;
        boolean ok = switch (k) {
            case CRACK -> startCrack(server, state, level, here != null ? here : wildSpot(level, state, r * 0.4, r * 0.85));
            case STAR -> startStar(server, state, level, here != null ? here : wildSpot(level, state, Math.min(8, r * 0.4), Math.min(70, r * 0.9)));
            case STRAY -> startStray(server, state, here != null ? here : Settlers.openSpot(level, state, Math.min(45, r * 0.75), Math.min(60, r * 0.92), 40));
            case STEPS -> startSteps(server, state, level, here != null ? here : wildSpot(level, state, Math.min(30, r * 0.5), Math.min(50, r * 0.88)));
            case BREATH -> startBreath(server, level);
            case WIND -> startWind(server);
            default -> false;
        };
        if (ok) active = k;
        else reset();
        return ok;
    }

    /** Someone is in the light and under the sky, or near enough to it to come out. */
    private static boolean anybodyOutside(ServerLevel level, WorldState state) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive() || Rescue.isFallen(p.getUUID()) || Border.distToCenter(state, p.position()) > state.radius + 4) continue;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ());
            if (top - p.getY() < 12) return true;
        }
        return false;
    }

    /** Open ground that nobody has built on. */
    static BlockPos wildSpot(ServerLevel level, WorldState state, double min, double max) {
        for (int i = 0; i < 24; i++) {
            BlockPos q = Settlers.openSpot(level, state, min, max, 12);
            if (q == null) continue;
            boolean wild = !Settlers.looksBuilt(level, q.below());
            for (BlockPos b : BlockPos.betweenClosed(q.offset(-1, -1, -1), q.offset(1, 0, 1))) {
                if (!wild) break;
                wild = Settlers.isWild(level, b);
            }
            if (wild) return q;
        }
        return null;
    }

    // ------------------------------------------------------------------ small helpers

    private static void say(MinecraftServer server, String voice, String text) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Voices.sayTo(p, voice, text, Math.max(80, text.length() * 3));
    }

    private static void tell(MinecraftServer server, String text, ChatFormatting color) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(Component.literal(text).withStyle(color));
    }

    /** The same, and a click shows the way. */
    private static void tellWay(MinecraftServer server, String text, ChatFormatting color, String id) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(Component.literal(text).withStyle(color).append(Quests.way(id)));
    }

    private static void hint(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    private static List<ServerPlayer> near(ServerLevel level, Vec3 c, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.isAlive() && !Rescue.isFallen(p.getUUID()) && p.distanceToSqr(c) < r * r) out.add(p);
        }
        return out;
    }

    private static void show(ServerLevel level, ParticleOptions what, double x, double y, double z, int n, double spread, double speed) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) < 128 * 128) level.sendParticles(p, what, true, x, y, z, n, spread, spread, spread, speed);
        }
    }

    private static void drop(ServerLevel level, BlockPos p, Item item, int n) {
        if (!testing && n > 0) Block.popResource(level, p, new ItemStack(item, n));
    }

    private static void calm(WorldState state, ServerPlayer p, double by) {
        PlayerRecord r = state.player(p.getUUID());
        r.concern = Math.max(0, Math.min(100, r.concern - by));
        state.setDirty();
    }

    private static int ground(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    private static void end(ServerLevel level, WorldState state) {
        if (active == Kind.CRACK && spot != null) NightEvents.removeEventBlock(level, state, spot);
        Consumer<Boolean> next = then;
        boolean ok = success;
        reset();
        if (next != null) next.accept(ok);
    }

    /** Where it is, when this one is going on and can already be found; null otherwise. */
    static Vec3 at(Kind k) {
        if (active != k || testing) return null;
        return switch (k) {
            case CRACK -> spot == null ? null : Vec3.atCenterOf(spot);
            case STAR -> step > 0 ? null : at;
            case STRAY -> at;
            case STEPS -> {
                if (PATH.isEmpty()) yield null;
                if (step >= PATH.size()) yield Vec3.atCenterOf(spot);
                int[] n = PATH.get(step);
                yield new Vec3(n[0] / 100.0, spot.getY(), n[1] / 100.0);
            }
            default -> null;
        };
    }

    static int secondsLeft() {
        return Math.max(1, left);
    }

    static boolean idle() {
        return active == Kind.NONE;
    }

    /** One part of a longer story: it lasts longer, and the story is told whether the Keepers managed. */
    static boolean chain(MinecraftServer server, Kind k, BlockPos here, Consumer<Boolean> next) {
        WorldState state = WorldState.get(server);
        if (active != Kind.NONE || state.corePos == null || !start(server, state, server.overworld(), k, here)) return false;
        then = next;
        left = Math.max(left, k == Kind.STAR ? 420 : 1200);
        return true;
    }

    // ------------------------------------------------------------------ running

    private static void second(MinecraftServer server, WorldState state, ServerLevel level) {
        age++;
        left--;
        switch (active) {
            case CRACK -> crackSecond(server, state, level);
            case STAR -> starSecond(server, state, level);
            case STRAY -> {
                if (left <= 0) {
                    show(level, ModParticles.LIGHT_MOTE.get(), at.x, at.y, at.z, 6, 0.2, 0.01);
                    end(level, state);
                }
            }
            case STEPS -> stepsSecond(level, state);
            case BREATH -> breathSecond(server, state, level);
            case WIND -> windSecond(server, state, level);
            default -> { }
        }
    }

    public static void tick(MinecraftServer server) {
        if (active == Kind.NONE || testing || server.getPlayerList().getPlayers().isEmpty()) return;
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return;
        tick(server, state, server.overworld());
    }

    private static void tick(MinecraftServer server, WorldState state, ServerLevel level) {
        switch (active) {
            case STAR -> fall(server, state, level);
            case STRAY -> strayTick(server, state, level);
            case STEPS -> stepsTick(level);
            case BREATH -> listen(level);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ a small crack in the ground

    private static boolean startCrack(MinecraftServer server, WorldState state, ServerLevel level, BlockPos p) {
        if (p == null) return false;
        level.setBlock(p, ModBlocks.RIFT.get().defaultBlockState().setValue(EventBlocks.Rift.SMALL, true), 3);
        state.eventBlocks.add(p.asLong());
        state.setDirty();
        spot = p;
        left = 300;
        Ambience.fx(level, FxPacket.Kind.DARK_WAVE, p, 8, 64);
        level.playSound(null, p, ModSounds.AMBUSH_BURST.get(), SoundSource.HOSTILE, 3.0F, 0.8F);
        say(server, "narrator", "Земля снова не выдержала. Трещина небольшая. Пока.");
        tellWay(server, "Небольшая трещина открылась с " + NightEvents.dir(state.corePos, p) + ", в " + (int) Math.sqrt(state.corePos.distSqr(p))
                + " бл. от Ядра: над ней тонкий фиолетовый столб света. Постойте рядом " + CRACK_HOLD + " секунд, вдвоём быстрее.", ChatFormatting.AQUA, "crack");
        return true;
    }

    private static void crackSecond(MinecraftServer server, WorldState state, ServerLevel level) {
        Vec3 c = Vec3.atCenterOf(spot);
        show(level, ParticleTypes.REVERSE_PORTAL, c.x, c.y + 3, c.z, 6, 0.15, 0.03);
        show(level, ModParticles.DARK_WISP.get(), c.x, c.y + 6, c.z, 3, 0.3, 0.01);
        List<ServerPlayer> here = near(level, c, 3.5);
        if (!here.isEmpty() || testing) {
            int before = held;
            held += Math.max(1, Math.min(2, here.size())) + Callings.quicker(here);
            EventBlocks.Rift.seal(level, spot, held, CRACK_HOLD);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), c.x, c.y + 0.6, c.z, 3, 0.3, 0.3, 0.3, 0.02);
            for (ServerPlayer p : here) hint(p, "Трещина закрывается: " + Math.min(held, CRACK_HOLD) + "/" + CRACK_HOLD, ChatFormatting.AQUA);
            // Something hears it halfway, but only once the Keepers have some strength.
            if (!testing && state.stage >= 1 && before < CRACK_HOLD / 2 && held >= CRACK_HOLD / 2) {
                FightBar.add("crack", "Трещина", FearDirector.spawnNear(level, state, here.get(0), ModEntities.WHISPERER.get(), 0, 0.4), spot);
            }
        }
        if (held >= CRACK_HOLD) {
            BlockPos p = spot;
            level.playSound(null, p, ModSounds.EVENT_RIFT_CLOSE.get(), SoundSource.BLOCKS, 1.0F, 1.1F);
            Ambience.fx(level, FxPacket.Kind.LIGHT_RING, p, 7, 64);
            end(level, state);
            drop(level, p, ModItems.LIGHT_SHARD.get(), 1);
            drop(level, p, ModItems.SMOLDERING_EMBER.get(), RANDOM.nextInt(2) + 1);
            tell(server, "Трещина закрыта.", ChatFormatting.AQUA);
        } else if (left <= 0) {
            state.darkSeconds += 300;
            state.setDirty();
            end(level, state);
            tell(server, "Трещина сомкнулась сама. Что-то успело уйти в неё.", ChatFormatting.GRAY);
        }
    }

    // ------------------------------------------------------------------ a falling spark

    private static boolean startStar(MinecraftServer server, WorldState state, ServerLevel level, BlockPos p) {
        if (p == null) return false;
        spot = p;
        at = Vec3.atCenterOf(p);
        left = 210;
        step = STAR_FALL;
        height = RANDOM.nextDouble() * Math.PI * 2;      // the side it comes from
        Ambience.all(server, ModSounds.AMBIENT_DARK_FAR.get(), SoundSource.AMBIENT, 0.8F, 1.6F);
        return true;
    }

    private static void fall(MinecraftServer server, WorldState state, ServerLevel level) {
        if (step <= 0) return;
        step--;
        double k = step / (double) STAR_FALL;
        for (int i = 0; i < 3; i++) {
            double q = k + i / 3.0 / STAR_FALL;
            double x = at.x + Math.cos(height) * 45 * q, y = at.y + 60 * q, z = at.z + Math.sin(height) * 45 * q;
            show(level, ParticleTypes.END_ROD, x, y, z, 2, 0.08, 0.01);
            show(level, ParticleTypes.FLAME, x, y, z, 3, 0.12, 0.01);
        }
        if (step > 0) return;
        level.playSound(null, spot, ModSounds.ITEM_FLASH.get(), SoundSource.AMBIENT, 4.0F, 0.7F);
        show(level, ParticleTypes.FLAME, at.x, at.y, at.z, 40, 0.3, 0.12);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, spot, 10, 96);
        Ambience.fx(level, FxPacket.Kind.RUMBLE, spot, 0.5F, 32);
        say(server, "core", "Искра. Ещё одна уцелела. Найдите её, пока не остыла.");
        tellWay(server, "С неба упала искра, к " + toward(state.corePos, spot) + " от Ядра. Над ней видно свет. Она остывает.", ChatFormatting.GOLD, "star");
    }

    private static void starSecond(MinecraftServer server, WorldState state, ServerLevel level) {
        if (step > 0) return;
        starGlow(level, at, Math.min(1, left / 210.0));
        // At night somebody else comes for it, after a head start for the Keepers.
        if (left == 150 && then == null && state.stage >= 1 && NightEvents.isNight(level) && !testing) {
            List<ServerPlayer> all = near(level, at, 96);
            if (!all.isEmpty()) thief = FearDirector.spawnNear(level, state, all.get(0), ModEntities.WHISPERER.get(), 0, 1.2);
        }
        if (thief != null && thief.isAlive()) {
            if (thief.getTarget() == null) thief.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
            if (thief.distanceToSqr(at) < 2.5 * 2.5) {
                show(level, ParticleTypes.SQUID_INK, at.x, at.y, at.z, 20, 0.3, 0.03);
                level.playSound(null, spot, ModSounds.WHISPER.get(), SoundSource.HOSTILE, 1.5F, 0.8F);
                tell(server, "Кто-то накрыл искру собой. Свет погас.", ChatFormatting.GRAY);
                end(level, state);
                return;
            }
        }
        List<ServerPlayer> here = near(level, at, 2.2);
        if (!here.isEmpty() || testing) {
            BlockPos p = spot;
            int n = left > 105 ? 3 : 2;
            level.playSound(null, p, ModSounds.CORE_SPECIAL.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
            show(level, ModParticles.LIGHT_MOTE.get(), at.x, at.y, at.z, 30, 0.4, 0.05);
            for (ServerPlayer o : here) hint(o, n == 3 ? "Ещё горячая." : "Чуть тёплая, но живая.", ChatFormatting.GOLD);
            drop(level, p, ModItems.SMOLDERING_EMBER.get(), n);
            drop(level, p, ModItems.LIGHT_SHARD.get(), RANDOM.nextInt(2));
            success = true;
            end(level, state);
        } else if (left <= 0) {
            show(level, ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 0.2, 0.01);
            end(level, state);
        }
    }

    /** The light over a fallen spark; it sinks as the spark cools. */
    public static void starGlow(ServerLevel level, Vec3 c, double heat) {
        int tall = (int) Math.round(3 + 19 * Math.max(0, heat));
        for (int y = 0; y < tall; y += 2) show(level, ParticleTypes.END_ROD, c.x, c.y + y, c.z, 1, 0.05, 0.002);
        show(level, ParticleTypes.FLAME, c.x, c.y - 0.2, c.z, 8, 0.18, 0.01);
        show(level, ModParticles.LIGHT_MOTE.get(), c.x, c.y + 0.4, c.z, 6, 0.6, 0.02);
    }

    static String toward(BlockPos from, BlockPos to) {
        String[] d = {"северу", "северо-востоку", "востоку", "юго-востоку", "югу", "юго-западу", "западу", "северо-западу"};
        double deg = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        return d[Math.floorMod((int) Math.round(deg / 45.0), 8)];
    }

    // ------------------------------------------------------------------ a little light that has lost its way

    private static boolean startStray(MinecraftServer server, WorldState state, BlockPos p) {
        if (p == null) return false;
        at = Vec3.atCenterOf(p).add(0, 0.7, 0);
        height = at.y;
        left = 300;
        say(server, "core", "Там, у края, кто-то маленький. Заблудился. Приведите его ко мне.");
        tellWay(server, "Огонёк заблудился к " + toward(state.corePos, p) + " от Ядра. Подойдите спокойно, и он пойдёт следом. Бега он боится.", ChatFormatting.YELLOW, "stray");
        return true;
    }

    private static void strayTick(MinecraftServer server, WorldState state, ServerLevel level) {
        age++;
        Vec3 core = Vec3.atCenterOf(state.corePos);
        double vx = 0, vz = 0;
        ServerPlayer friend = null;
        for (ServerPlayer p : near(level, at, 9)) if (friend == null || p.distanceToSqr(at) < friend.distanceToSqr(at)) friend = p;
        if (testing) {
            Vec3 d = core.subtract(at).multiply(1, 0, 1).normalize();
            vx = d.x * 0.2;
            vz = d.z * 0.2;
        } else if (flee > 0) {
            flee--;
            vx = fleeX * 0.22;
            vz = fleeZ * 0.22;
        } else if (friend != null) {
            Vec3 d = friend.position().subtract(at).multiply(1, 0, 1);
            double dist = d.length();
            if (friend.isSprinting() && dist < 5) {
                Vec3 away = dist < 0.1 ? new Vec3(1, 0, 0) : d.scale(-1 / dist);
                fleeX = away.x;
                fleeZ = away.z;
                flee = 25;
                level.playSound(null, BlockPos.containing(at), ModSounds.WISP_CHIRP.get(), SoundSource.NEUTRAL, 0.8F, 1.7F);
                hint(friend, "Огонёк испугался бега.", ChatFormatting.GRAY);
            } else if (dist > 1.8) {
                vx = d.x / dist * 0.21;
                vz = d.z / dist * 0.21;
                if (age % 80 == 0) level.playSound(null, BlockPos.containing(at), ModSounds.WISP_CHIRP.get(), SoundSource.NEUTRAL, 0.6F, 1.4F);
            }
        } else {
            vx = Math.cos(age / 40.0) * 0.03;
            vz = Math.sin(age / 40.0) * 0.03;
        }
        double nx = at.x + vx, nz = at.z + vz;
        double r = Math.hypot(nx - core.x, nz - core.z);
        if (r > state.radius - 2) {            // never into the Wall
            nx = core.x + (nx - core.x) / r * (state.radius - 2);
            nz = core.z + (nz - core.z) / r * (state.radius - 2);
        }
        if (level.hasChunkAt(BlockPos.containing(nx, at.y, nz))) height += (ground(level, nx, nz) + 1.2 - height) * 0.12;
        at = new Vec3(nx, height + Math.sin(age / 9.0) * 0.12, nz);
        if (age % 2 == 0) {
            show(level, ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.02, 0.001);
            show(level, ModParticles.LIGHT_MOTE.get(), at.x, at.y, at.z, 2, 0.1, 0.01);
        }
        if (Math.hypot(at.x - core.x, at.z - core.z) > 4) return;
        level.playSound(null, state.corePos, ModSounds.CORE_FEED.get(), SoundSource.BLOCKS, 1.0F, 1.3F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, state.corePos, 8, 64);
        say(server, "core", "Дома. Он дома. Спасибо, что не торопили.");
        BlockPos out = state.corePos.relative(net.minecraft.core.Direction.SOUTH, 2);
        for (ServerPlayer p : near(level, core, 14)) {
            calm(state, p, 15);
            drop(level, out, ModItems.SMOLDERING_EMBER.get(), 2);
        }
        end(level, state);
    }

    // ------------------------------------------------------------------ footprints of nobody

    private static boolean startSteps(MinecraftServer server, WorldState state, ServerLevel level, BlockPos p) {
        if (p == null) return false;
        spot = p;
        left = 360;
        Vec3 core = Vec3.atCenterOf(state.corePos), d = Vec3.atCenterOf(p).subtract(core).multiply(1, 0, 1);
        double len = d.length();
        if (len < 6) return false;
        Vec3 u = d.scale(1 / len), side = new Vec3(-u.z, 0, u.x);
        double bend = (RANDOM.nextDouble() - 0.5) * len * 0.35;
        for (double t = 4; t <= len; t += 0.8) {
            double sway = Math.sin(t / len * Math.PI) * bend;
            PATH.add(new int[]{(int) Math.round((core.x + u.x * t + side.x * sway) * 100), (int) Math.round((core.z + u.z * t + side.z * sway) * 100)});
        }
        say(server, "narrator", "Слышите? Шаги у Ядра. Но никто не встал.");
        tellWay(server, "От Ядра к " + toward(state.corePos, p) + " тянутся чужие следы. Они ждут, пока за ними пойдут.", ChatFormatting.GRAY, "steps");
        return true;
    }

    private static void stepsTick(ServerLevel level) {
        if (step >= PATH.size() || !testing && level.getGameTime() % 7 != 0) return;
        int[] n = PATH.get(step);
        double x = n[0] / 100.0, z = n[1] / 100.0;
        if (!level.hasChunkAt(BlockPos.containing(x, 64, z))) return;
        Vec3 next = new Vec3(x, ground(level, x, z) + 0.08, z);
        if (!testing && near(level, next, 9).isEmpty()) return;        // it waits for whoever follows
        step++;
        PRINTS.add(next);
        while (PRINTS.size() > 16) PRINTS.remove(0);
        BlockPos under = BlockPos.containing(x, next.y - 0.5, z);
        level.playSound(null, under, level.getBlockState(under).getSoundType().getStepSound(), SoundSource.AMBIENT, 0.5F, 0.8F);
        show(level, ParticleTypes.SOUL_FIRE_FLAME, x, next.y, z, 2, 0.05, 0.0);
    }

    private static void stepsSecond(ServerLevel level, WorldState state) {
        if (PRINTS.isEmpty() && !PATH.isEmpty()) {
            int[] f = PATH.get(0);
            show(level, ParticleTypes.SOUL_FIRE_FLAME, f[0] / 100.0, ground(level, f[0] / 100.0, f[1] / 100.0) + 0.2, f[1] / 100.0, 3, 0.1, 0.0);
        }
        for (Vec3 p : PRINTS) show(level, ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.04, 0.0);
        if (step >= PATH.size()) {
            Vec3 c = Vec3.atCenterOf(spot);
            show(level, ModParticles.LIGHT_MOTE.get(), c.x, c.y - 0.3, c.z, 4, 0.3, 0.01);
            if (then != null && !near(level, c, 5).isEmpty()) {
                success = true;
                end(level, state);
                return;
            }
            boolean digging = testing;
            for (ServerPlayer p : near(level, c, 3)) {
                if (p.isCrouching()) digging = true;
                else hint(p, "Следы обрываются. Присядь и поищи.", ChatFormatting.GRAY);
            }
            if (digging) {
                BlockState soil = level.getBlockState(spot.below());
                level.playSound(null, spot, soil.getSoundType().getHitSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
                if (++held >= 3) {
                    unearth(level, spot);
                    end(level, state);
                    return;
                }
            }
        }
        if (left <= 0) end(level, state);
    }

    private static void unearth(ServerLevel level, BlockPos p) {
        level.playSound(null, p, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1.0F, 0.7F);
        switch (RANDOM.nextInt(4)) {
            case 0 -> drop(level, p, ModItems.DARK_SHARD.get(), 2);
            case 1 -> drop(level, p, ModItems.LIGHT_SHARD.get(), 2);
            case 2 -> drop(level, p, ModItems.SMOKED_MEAT.get(), 3);
            default -> drop(level, p, ModItems.SMOLDERING_EMBER.get(), 3);
        }
        if (!testing) Block.popResource(level, p, scrap());
    }

    static ItemStack scrap() {
        ItemStack s = new ItemStack(Items.PAPER);
        s.setHoverName(Component.literal("Обрывок").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        CompoundTag display = s.getOrCreateTagElement("display");
        ListTag lore = new ListTag();
        lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(SCRAPS[RANDOM.nextInt(SCRAPS.length)]).withStyle(ChatFormatting.GRAY))));
        display.put("Lore", lore);
        return s;
    }

    // ------------------------------------------------------------------ the Darkness listens

    private static boolean startBreath(MinecraftServer server, ServerLevel level) {
        for (ServerPlayer p : level.players()) if (excused(level, p)) return false;      // not in the middle of a fight
        left = 13;
        Ambience.fx(level, FxPacket.Kind.HUSH, server.overworld().getSharedSpawnPos(), 13, 0);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            LISTENED.put(p.getUUID(), true);
            p.sendSystemMessage(Component.literal("Стало слишком тихо. Кажется, Тьма прислушивается. Замри.").withStyle(ChatFormatting.DARK_PURPLE));
        }
        return testing || !LISTENED.isEmpty();
    }

    /** It is not fair to ask somebody to stand still who is being bitten, is falling or swims. */
    private static boolean excused(ServerLevel level, ServerPlayer p) {
        return p.isInWater() || p.isInLava() || p.isOnFire() || p.isPassenger() || p.hurtTime > 0 || Rescue.isFallen(p.getUUID())
                || !level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(8)).isEmpty();
    }

    private static void listen(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            Vec3 now = p.position(), before = STOOD.put(p.getUUID(), now);
            if (age < 4 || before == null || !LISTENED.getOrDefault(p.getUUID(), false)) continue;
            double dx = now.x - before.x, dz = now.z - before.z;
            if (dx * dx + dz * dz > 0.03 * 0.03 || p.swinging) NOISE.merge(p.getUUID(), 1, Integer::sum);
        }
    }

    private static void breathSecond(MinecraftServer server, WorldState state, ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            UUID id = p.getUUID();
            if (!LISTENED.getOrDefault(id, false)) continue;
            if (excused(level, p)) {
                LISTENED.put(id, false);
                continue;
            }
            hint(p, age < 4 ? "Замри..." : "Не шевелись. " + Math.max(1, left), ChatFormatting.DARK_PURPLE);
            if (age >= 4 && age % 2 == 0) p.playNotifySound(ModSounds.PLAYER_HEARTBEAT.get(), SoundSource.PLAYERS, 0.7F, 0.9F);
            if (NOISE.getOrDefault(id, 0) <= 8) continue;
            LISTENED.put(id, false);
            p.playNotifySound(ModSounds.WHISPER.get(), SoundSource.HOSTILE, 1.0F, 0.7F);
            hint(p, "Она услышала.", ChatFormatting.DARK_PURPLE);
            calm(state, p, -4);
            if (state.stage >= 1 && Border.distToCenter(state, p.position()) < state.radius + 10) {
                DarkMonster m = FearDirector.spawnNear(level, state, p, ModEntities.WHISPERER.get(), 0, 0.5);
                if (m != null) m.setWary(true);
            }
        }
        if (left > 0) return;
        for (ServerPlayer p : level.players()) {
            if (!LISTENED.getOrDefault(p.getUUID(), false)) continue;
            calm(state, p, 8);
            hint(p, "Прошла мимо.", ChatFormatting.GRAY);
            level.sendParticles(p, ModParticles.DARK_WISP.get(), true, p.getX(), p.getY() + 1, p.getZ(), 20, 1.2, 0.6, 1.2, 0.02);
            ItemStack gift = new ItemStack(ModItems.DARK_SHARD.get());
            if (!p.getInventory().add(gift)) p.drop(gift, false);
        }
        end(level, state);
    }

    // ------------------------------------------------------------------ a warm wind

    private static boolean startWind(MinecraftServer server) {
        left = 150;
        Ambience.all(server, ModSounds.AMBIENT_WIND.get(), SoundSource.AMBIENT, 1.0F, 1.1F);
        say(server, "core", "Сегодня мне легче дышать. Возьмите немного тепла, пока оно есть.");
        tell(server, "Тёплый ветер от Ядра. Пока он дует, в круге света работается легче и всё растёт быстрее.", ChatFormatting.GOLD);
        return true;
    }

    private static void windSecond(MinecraftServer server, WorldState state, ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || Border.distToCenter(state, p.position()) > state.radius) continue;
            if (age % 5 == 1) {
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 160, 0, true, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 0, true, false, true));
                calm(state, p, 0.7);
            }
            Vec3 out = p.position().subtract(Vec3.atCenterOf(state.corePos)).multiply(1, 0, 1);
            out = out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize();
            for (int i = 0; i < 5; i++) {
                double x = p.getX() + (RANDOM.nextDouble() - 0.5) * 16, y = p.getY() + 0.5 + RANDOM.nextDouble() * 4, z = p.getZ() + (RANDOM.nextDouble() - 0.5) * 16;
                level.sendParticles(p, i == 0 ? ModParticles.LEAF.get() : ModParticles.LIGHT_MOTE.get(), false, x, y, z, 0, out.x, 0.05, out.z, 0.12);
            }
            for (int i = 0; i < 24; i++) {
                BlockPos q = p.blockPosition().offset(RANDOM.nextInt(17) - 8, RANDOM.nextInt(5) - 2, RANDOM.nextInt(17) - 8);
                BlockState b = level.getBlockState(q);
                if (b.getBlock() instanceof CropBlock) b.randomTick(level, q, level.random);
            }
        }
        if (age % 40 == 0) Ambience.all(server, ModSounds.AMBIENT_WIND.get(), SoundSource.AMBIENT, 0.8F, 1.1F);
        if (left <= 0) {
            tell(server, "Ветер стих.", ChatFormatting.GRAY);
            end(level, state);
        }
    }

    // ------------------------------------------------------------------ admin and tests

    public static boolean forceStart(MinecraftServer server, String kind, BlockPos here) {
        WorldState state = WorldState.get(server);
        if (active != Kind.NONE || state.corePos == null) return false;
        for (Kind k : Kind.values()) {
            if (k != Kind.NONE && k.name().equalsIgnoreCase(kind)) return start(server, state, server.overworld(), k, here);
        }
        return false;
    }

    public static void forceEnd(MinecraftServer server) {
        end(server.overworld(), WorldState.get(server));
    }

    /** Admin/test: every kind is started and played to its end by an invisible patient Keeper. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "Happenings: no core";
        ServerLevel level = server.overworld();
        forceEnd(server);
        StringBuilder out = new StringBuilder("Happenings:");
        int blocks = state.eventBlocks.size();
        testing = true;
        try {
            for (Kind k : Kind.values()) {
                if (k == Kind.NONE) continue;
                String how = "did not start";
                // A test world may have a sea or a village all around: then any ground near the Core will do.
                if (start(server, state, level, k, null) || start(server, state, level, k, CoreManager.findOpenGround(level, state.corePos.offset(14, 0, 0)))) {
                    int s = 0;
                    while (active != Kind.NONE && s < 400) {
                        for (int t = 0; t < 20 && active != Kind.NONE; t++) tick(server, state, level);
                        if (active != Kind.NONE) second(server, state, level);
                        s++;
                    }
                    how = active == Kind.NONE ? "ok" : "stuck";
                    // The patient Keeper must finish these, not run out of time.
                    if (s >= 200 && k != Kind.WIND) how = "too long";
                    end(level, state);
                }
                out.append(' ').append(k.name().toLowerCase(java.util.Locale.ROOT)).append(' ').append(how);
            }
        } finally {
            testing = false;
            reset();
        }
        return out.append(", blocks left ").append(state.eventBlocks.size() - blocks).toString();
    }

    private Happenings() {}
}
