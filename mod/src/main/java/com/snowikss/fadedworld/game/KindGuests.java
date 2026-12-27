package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.HillockEntity;
import com.snowikss.fadedworld.entity.LightDweller;
import com.snowikss.fadedworld.entity.MenderEntity;
import com.snowikss.fadedworld.entity.SkyRayEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.List;

/** SPOILERS. Three kind guests, the Mender, the Hillock and the Sky Ray: when they come and what comes of it. Timers live in WorldState.lights. */
public final class KindGuests {
    public static final int PATCHES = 6, BEDS = 6;
    /** So much distortion the seam takes upon itself before the thing warps again. */
    public static final float STITCH = 20;
    private static final int THINGS = 2, THREADS = 2;
    private static final int FIRST_HILLOCK = 6 * 60, FIRST_MENDER = 14 * 60, FIRST_RAY = 18 * 60, NEXT = 55 * 60;
    private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.ALLIUM};
    private static final RandomSource RANDOM = RandomSource.create();

    private static MenderEntity mender;
    private static HillockEntity hillock;
    private static SkyRayEntity ray, young;
    /** The server test looks at them by day. */
    private static boolean testing;

    private static <T extends LightDweller> T alive(T m) {
        return m == null || m.isRemoved() ? null : m;
    }

    public static void clear() {
        mender = null;
        hillock = null;
        ray = young = null;
    }

    /** Before the world is saved: they are not saved, so the light they stand in must not be either. */
    public static void stopping() {
        for (LightDweller m : new LightDweller[]{mender, hillock, ray, young}) if (m != null) m.discard();
        clear();
    }

    // ------------------------------------------------------------------ when they come

    static void everySecond(MinecraftServer server, WorldState state) {
        mender = alive(mender);
        hillock = alive(hillock);
        ray = alive(ray);
        young = alive(young);
        if (state.corePos == null) return;
        ServerLevel level = server.overworld();
        long t = level.getDayTime() % 24000;
        if (ray != null || young != null) {
            boolean over = NightEvents.isActive() || t < 12500 || t > 23200;
            boolean onTheWay = young != null && young.step() == SkyRayEntity.Step.CARRIED && !NightEvents.isActive();
            if (over && !onTheWay && !testing) {
                if (ray != null) ray.leave();
                if (young != null) young.leave();       // by morning it has rested enough to find the way itself
            }
        }
        if (!state.phase.calm() || server.getPlayerList().getPlayers().isEmpty()) return;
        int h = count(state, "hillock", FIRST_HILLOCK), m = count(state, "mender", FIRST_MENDER), r = count(state, "ray", FIRST_RAY);
        if (NightEvents.isActive()) return;
        if (h <= 0 && hillock == null && t > 500 && t < 8500) {
            if (hillock(level, state, LightFolk.someone(level, state))) state.lights.putInt("hillock", later());
        } else if (m <= 0 && mender == null && t > 1500 && t < 10500) {
            if (mender(level, state, LightFolk.someone(level, state))) state.lights.putInt("mender", later());
        } else if (r <= 0 && ray == null && young == null && t > 13000 && t < 19500 && !level.isRaining()) {
            if (ray(level, state, LightFolk.someone(level, state))) state.lights.putInt("ray", later());
        }
    }

    private static int count(WorldState state, String key, int first) {
        int n = state.lights.contains(key) ? state.lights.getInt(key) : first;
        if (n > 0) state.lights.putInt(key, --n);
        return n;
    }

    private static int later() {
        return (int) (NEXT * (0.8 + RANDOM.nextDouble() * 0.5));
    }

    private static boolean mender(ServerLevel level, WorldState state, ServerPlayer p) {
        if (p == null || (mender = LightFolk.come(level, state, p, ModEntities.MENDER.get(), "У Стены блеснула игла.")) == null) return false;
        mender.setPatches(state.lights.getInt("patches"));
        state.lights.remove("turns");
        state.lights.remove("threads");
        state.setDirty();
        return true;
    }

    private static boolean hillock(ServerLevel level, WorldState state, ServerPlayer p) {
        if (p == null || (hillock = LightFolk.come(level, state, p, ModEntities.HILLOCK.get(), "Сквозь Стену, не торопясь, идёт кусок земли.")) == null) return false;
        hillock.setGarden((1 << state.lights.getCompound("kinds").size()) - 1);
        state.lights.remove("planters");
        state.setDirty();
        return true;
    }

    private static boolean ray(ServerLevel level, WorldState state, ServerPlayer p) {
        if (p == null) return false;
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5, base = Math.atan2(p.getZ() - cz, p.getX() - cx);
        for (int i = 0; i < 12; i++) {
            double a = base + (RANDOM.nextBoolean() ? 1 : -1) * (0.9 + RANDOM.nextDouble() * 1.4), d = Math.max(3, state.radius - 4 - RANDOM.nextInt(4));
            int x = (int) Math.floor(cx + Math.cos(a) * d), z = (int) Math.floor(cz + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) continue;
            pair(level, new Vec3(x + 0.5, y, z + 0.5), new Vec3(cx - Math.cos(a) * 30, y + 38, cz - Math.sin(a) * 30));
            for (ServerPlayer o : level.players()) o.displayClientMessage(LightFolk.quiet("Высоко над светом кто-то поёт. И кого-то зовёт."), true);
            return true;
        }
        return false;
    }

    private static void pair(ServerLevel level, Vec3 low, Vec3 high) {
        ray = put(level, ModEntities.SKY_RAY.get(), high);
        young = ModEntities.SKY_RAY.get().create(level);
        young.fallen();
        young.moveTo(low.x, low.y, low.z, RANDOM.nextInt(360), 0);
        level.addFreshEntity(young);
        ray.other = young;
        young.other = ray;
    }

    private static <T extends LightDweller> T put(ServerLevel level, EntityType<T> type, Vec3 at) {
        T m = type.create(level);
        m.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(m);
        return m;
    }

    /** For the operator and for tests. */
    public static String call(ServerPlayer p, String who) {
        WorldState state = WorldState.get(p.server);
        if (state.corePos == null) return "Ядра ещё нет.";
        stopping();
        ServerLevel level = p.server.overworld();
        boolean ok = switch (who) {
            case "mender" -> mender(level, state, p);
            case "hillock" -> hillock(level, state, p);
            case "ray" -> ray(level, state, p);
            default -> false;
        };
        return ok ? "Призвано." : "Не вышло: mender, hillock или ray, днём первые двое, ночью скат.";
    }

    // ------------------------------------------------------------------ the Mender

    private static int used(WorldState state, String key, ServerPlayer p) {
        return state.lights.getCompound(key).getInt(p.getStringUUID());
    }

    private static void use(WorldState state, String key, ServerPlayer p) {
        CompoundTag t = state.lights.getCompound(key);
        t.putInt(p.getStringUUID(), t.getInt(p.getStringUUID()) + 1);
        state.lights.put(key, t);
        state.setDirty();
    }

    /** How many things she will still mend for this one today. */
    public static int turns(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        return THINGS + used(state, "threads", p) - used(state, "turns", p);
    }

    /** Somebody gives her a thread of their own. */
    public static boolean thread(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        if (used(state, "threads", p) >= THREADS) return false;
        use(state, "threads", p);
        return true;
    }

    public static void mended(ServerPlayer p, MenderEntity m) {
        WorldState state = WorldState.get(p.server);
        use(state, "turns", p);
        int n = state.lights.getInt("patches") + 1;
        m.setPatches(n);
        if (n < PATCHES) {
            state.lights.putInt("patches", n);
            state.setDirty();
            p.displayClientMessage(LightFolk.quiet("Как новая, только со швом. А на её полотне прибавилась заплатка."), true);
            return;
        }
        state.lights.putInt("patches", 0);
        state.setDirty();
        Quests.done(p.server, "mender", "Штопальщица");
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o != p && o.distanceToSqr(m) > 32 * 32) continue;
            LightFolk.gift(o, "mender", m.position().add(0, 1.3, 0));
            LightFolk.ray(o, "полотно дошито");
            o.displayClientMessage(LightFolk.quiet("Полотно дошито. Она складывает его и уходит: там, за Стеной, кому-то холодно."), true);
        }
        m.leave();
    }

    // ------------------------------------------------------------------ the Hillock

    /** What grows around it grows as in the old days. */
    public static int grow(ServerLevel level, BlockPos at, RandomSource r) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-7, -2, -7), at.offset(7, 2, 7))) {
            BlockState s = level.getBlockState(q);
            if (!(s.getBlock() instanceof BonemealableBlock) || !(s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock || s.getBlock() instanceof SweetBerryBushBlock)) continue;
            if (r.nextInt(3) != 0) continue;
            s.randomTick(level, q.immutable(), r);
            n++;
            if (r.nextInt(3) == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.6, q.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0);
        }
        return n;
    }

    public static void calm(WorldState state, ServerPlayer p, double by) {
        PlayerRecord r = state.player(p.getUUID());
        if (r.concern <= 0) return;
        r.concern = Math.max(0, r.concern - by);
        state.setDirty();
    }

    /** A flower on bare wild grass near this height. */
    public static boolean flower(ServerLevel level, BlockPos near, RandomSource r) {
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos p = near.above(dy);
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) continue;
            level.setBlock(p, FLOWERS[r.nextInt(FLOWERS.length)].defaultBlockState(), 3);
            level.sendParticles(ModParticles.PETAL.get(), p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 5, 0.3, 0.2, 0.3, 0.01);
            return true;
        }
        return false;
    }

    private static boolean grows(ItemStack s) {
        return s.is(ItemTags.FLOWERS) || s.is(ItemTags.SAPLINGS) || s.is(Tags.Items.SEEDS) || s.is(Tags.Items.MUSHROOMS);
    }

    public static boolean plant(ServerPlayer p, HillockEntity h, ItemStack s) {
        WorldState state = WorldState.get(p.server);
        CompoundTag kinds = state.lights.getCompound("kinds");
        if (kinds.size() >= BEDS) {
            p.displayClientMessage(LightFolk.quiet("На его спине всё в цвету. Он улыбается во сне."), true);
            return false;
        }
        if (!grows(s)) {
            p.displayClientMessage(LightFolk.quiet("Он спит. Земля на его спине мягкая, и кое-где пусто."), true);
            return false;
        }
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
        if (kinds.contains(id)) {
            p.displayClientMessage(LightFolk.quiet("Такое на нём уже растёт. Найди что-нибудь другое."), true);
            return false;
        }
        if (!p.getAbilities().instabuild) s.shrink(1);
        kinds.putBoolean(id, true);
        state.lights.put("kinds", kinds);
        use(state, "planters", p);
        h.setGarden((1 << kinds.size()) - 1);
        p.displayClientMessage(LightFolk.quiet(kinds.size() >= BEDS ? "Последняя пустая грядка занята. Земля под тобой вздохнула." : "Принялось. Свободных мест ещё " + (BEDS - kinds.size()) + "."), true);
        return true;
    }

    /** It wakes up: something for everybody who has planted this time; a full garden sheds its seeds and is empty the next time. */
    public static void woke(ServerLevel level, HillockEntity h) {
        WorldState state = WorldState.get(level.getServer());
        boolean full = state.lights.getCompound("kinds").size() >= BEDS;
        for (ServerPlayer p : level.players()) {
            if (used(state, "planters", p) == 0 || p.distanceToSqr(h) > 64 * 64) continue;
            LightFolk.gift(p, "hillock", p.distanceToSqr(h) < 20 * 20 ? h.position().add(0, 2.4, 0) : p.position().add(0, 0.5, 0));
            p.displayClientMessage(LightFolk.quiet("Холм потянулся, встал и что-то тебе оставил."), true);
            if (full) LightFolk.ray(p, "сад на его спине зацвёл");
        }
        if (full) {
            state.lights.remove("kinds");
            Quests.done(level.getServer(), "hillock", "Пригорок");
            for (int i = 0, n = 0; i < 40 && n < 6; i++) if (flower(level, h.blockPosition().offset(RANDOM.nextInt(9) - 4, 0, RANDOM.nextInt(9) - 4), RANDOM)) n++;
        }
        state.lights.remove("planters");
        state.setDirty();
    }

    // ------------------------------------------------------------------ the Sky Ray

    /** The two have found each other; friend is the one who has brought the little one, or null. */
    public static void together(ServerLevel level, SkyRayEntity big, SkyRayEntity small, ServerPlayer friend) {
        Quests.done(level.getServer(), "ray", "Кто-то маленький");
        for (ServerPlayer p : level.players()) {
            if (p != friend && p.distanceToSqr(small) > 24 * 24) continue;
            LightFolk.gift(p, "sky_ray", small.position());
            LightFolk.ray(p, "малыш снова в небе");
            p.displayClientMessage(LightFolk.quiet("Он прижался к её крылу. С неба посыпались звёзды."), true);
        }
    }

    // ------------------------------------------------------------------ the diary

    static void quests(List<Quests.Quest> out, ServerPlayer p) {
        MenderEntity m = alive(mender);
        if (m != null && m.waits() && turns(p) > 0) {
            out.add(new Quests.Quest("mender", Quests.UNASKED, Quests.MENDER, Items.AIR, "Штопальщица", "Сидит у края света с иглой. Подойди с вещью в руке.", List.of(), "", Quests.round(m.position()), 0));
        }
        HillockEntity h = alive(hillock);
        if (h != null && h.rests() && WorldState.get(p.server).lights.getCompound("kinds").size() < BEDS) {
            out.add(new Quests.Quest("hillock", Quests.RIDDLE, Quests.HILLOCK, Items.AIR, "Пригорок", "Вчера этого холма здесь не было. Земля на нём мягкая, и кое-где пусто.", List.of(), "", Quests.round(h.position()), 0));
        }
        SkyRayEntity y = alive(young), r = alive(ray);
        if (y != null && r != null && (y.step() == SkyRayEntity.Step.LOST || y.step() == SkyRayEntity.Step.CARRIED)) {
            boolean lost = y.step() == SkyRayEntity.Step.LOST;
            out.add(new Quests.Quest("ray", Quests.RIDDLE, Quests.PICTURE, ModItems.STAR_GLASS.get(), "Кто-то маленький",
                    lost ? "В траве кто-то пищит. А высоко над светом его зовут." : "Он держится за того, кто его поднял. Та, что его ищет, плавает над светом.",
                    List.of(), "", Quests.round(lost ? y.position() : r.position()), 0));
        }
    }

    // ------------------------------------------------------------------ tests

    /** Server test without players: the first two walk in and settle, wheat beside the Hillock grows, the big Ray circles over the ground. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "no core";
        stopping();
        ServerLevel level = server.overworld();
        Vec3 a = spot(level, state, 2.6), b = spot(level, state, 4.1);
        testing = true;
        mender = put(level, ModEntities.MENDER.get(), a);
        hillock = put(level, ModEntities.HILLOCK.get(), b);
        pair(level, spot(level, state, 5.2), a.add(0, 30, 0));
        BlockPos field = new BlockPos(state.corePos.getX(), 230, state.corePos.getZ());
        for (int i = 0; i < 8; i++) {
            level.setBlock(field.offset(i, -1, 0), Blocks.FARMLAND.defaultBlockState(), 18);
            level.setBlock(field.offset(i, 0, 0), Blocks.WHEAT.defaultBlockState(), 18);
        }
        int asked = 0;
        for (int i = 0; i < 6; i++) asked += grow(level, field, RANDOM);
        for (int i = 0; i < 8; i++) for (int dy = 0; dy >= -1; dy--) level.setBlock(field.offset(i, dy, 0), Blocks.AIR.defaultBlockState(), 18);
        int grown = asked;
        MenderEntity m = mender;
        HillockEntity h = hillock;
        SkyRayEntity r = ray, y = young;
        Scheduler.later(20 * 45, () -> {
            double up = r.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, r.getBlockX(), r.getBlockZ());
            FadedWorld.LOGGER.info("Kind: mender waits {}, hillock rests {}, plants asked {}, ray up {}, moved {}, young lies {}", m.waits(), h.rests(), grown, Math.round(up),
                    r.position().distanceTo(a.add(0, 30, 0)) > 3, y.step() == SkyRayEntity.Step.LOST && y.isAlive());
            testing = false;
            for (LightDweller d : new LightDweller[]{m, h, r, y}) d.discard();
        });
        return "Kind: test started";
    }

    private static Vec3 spot(ServerLevel level, WorldState state, double angle) {
        double d = Math.max(3, state.radius - 3);
        int x = (int) Math.floor(state.corePos.getX() + Math.cos(angle) * d), z = (int) Math.floor(state.corePos.getZ() + Math.sin(angle) * d);
        return new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
    }

    /** For tests: a pair at given places, the big one first. */
    public static SkyRayEntity[] pairFor(ServerLevel level, Vec3 low, Vec3 high) {
        stopping();
        pair(level, low, high);
        return new SkyRayEntity[]{ray, young};
    }

    private KindGuests() {}
}
