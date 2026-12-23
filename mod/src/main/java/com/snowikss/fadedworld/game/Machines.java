package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Core machines: the Light Drill works inside the safe zone and draws ordinary ores out of the ground,
 * the Shadow Mill works in the dim ring between the safe zone and the Wall and grinds what the shadows leave behind.
 * Both feed on the Core: the brighter it is, the faster they work. They keep working while nobody is online
 * (slower), and when the server was off they catch up for a few hours. They never touch Core Keys.
 */
public final class Machines {
    public static final String LIGHT = "light";
    public static final String SHADOW = "shadow";

    /** One thing a machine can make. mod = a material of this world (slower), "mix" = half and half. */
    public record Mode(String id, String label, int minStage, double perMinute, boolean mod, Supplier<Item> item) {}

    private static final List<Mode> LIGHT_MODES = List.of(
            new Mode("cobble", "Булыжник", 2, 8, false, () -> Items.COBBLESTONE),
            new Mode("coal", "Уголь", 2, 2, false, () -> Items.COAL),
            new Mode("iron", "Сырое железо", 2, 1.2, false, () -> Items.RAW_IRON),
            new Mode("copper", "Сырая медь", 3, 2, false, () -> Items.RAW_COPPER),
            new Mode("gold", "Сырое золото", 4, 0.6, false, () -> Items.RAW_GOLD),
            new Mode("redstone", "Редстоун", 4, 2, false, () -> Items.REDSTONE),
            new Mode("resin", "Светлая смола", 3, 0.6, true, () -> ModItems.LUMEN_RESIN.get()),
            new Mode("lapis", "Лазурит", 5, 1.5, false, () -> Items.LAPIS_LAZULI),
            new Mode("light_shard", "Осколок Света", 5, 0.3, true, () -> ModItems.LIGHT_SHARD.get()),
            new Mode("diamond", "Алмаз", 7, 0.08, false, () -> Items.DIAMOND));

    private static final List<Mode> SHADOW_MODES = List.of(
            new Mode("bone", "Кости", 3, 2, false, () -> Items.BONE),
            new Mode("string", "Нить", 3, 2, false, () -> Items.STRING),
            new Mode("flesh", "Гнилая плоть", 3, 3, false, () -> Items.ROTTEN_FLESH),
            new Mode("gunpowder", "Порох", 3, 1, false, () -> Items.GUNPOWDER),
            new Mode("thread", "Пепельная нить", 3, 0.6, true, () -> ModItems.ASH_THREAD.get()),
            new Mode("eye", "Паучий глаз", 4, 1, false, () -> Items.SPIDER_EYE),
            new Mode("slime", "Слизь", 5, 0.6, false, () -> Items.SLIME_BALL),
            new Mode("dark_shard", "Осколок Тьмы", 5, 0.3, true, () -> ModItems.DARK_SHARD.get()),
            new Mode("pearl", "Жемчуг Края", 6, 0.15, false, () -> Items.ENDER_PEARL));

    public static final String DUSK = "dusk";
    public static final String STAR = "star";
    public static final String ECHO = "echo";

    private static final List<Mode> DUSK_MODES = List.of(
            new Mode("dust", "Сумеречная пыль", 3, 1.0, true, () -> ModItems.DUSK_DUST.get()));
    private static final List<Mode> STAR_MODES = List.of(
            new Mode("star_glass", "Звёздное стекло", 5, 0.12, true, () -> ModItems.STAR_GLASS.get()),
            new Mode("glowstone", "Светящаяся пыль", 5, 1.5, false, () -> Items.GLOWSTONE_DUST));
    private static final List<Mode> ECHO_MODES = List.of(
            new Mode("echo", "Эхо-кристалл", 6, 0.06, true, () -> ModItems.ECHO_CRYSTAL.get()),
            new Mode("amethyst", "Осколок аметиста", 6, 1.5, false, () -> Items.AMETHYST_SHARD));

    /** Not a mode: a Drill and a Mill that hum in tune leave this behind on their own. */
    private static final Mode DUST = DUSK_MODES.get(0);
    /** From this many ignitions a machine can split its work between a vanilla resource and a material of this world. */
    public static final int MIX_STAGE = 5;
    public static final int MAX_LEVEL = 4;

    private static final int BUFFER_CAP = 512;
    private static final long CATCH_UP_CAP_MS = 8L * 3600_000L;

    public static List<Mode> modes(String kind) {
        return switch (kind) {
            case LIGHT -> LIGHT_MODES;
            case SHADOW -> SHADOW_MODES;
            case DUSK -> DUSK_MODES;
            case STAR -> STAR_MODES;
            default -> ECHO_MODES;
        };
    }

    public static String title(String kind) {
        return switch (kind) {
            case LIGHT -> "Световой бур";
            case SHADOW -> "Теневая мельница";
            case DUSK -> "Сумеречный тигель";
            case STAR -> "Звёздный сборщик";
            default -> "Эхо-резонатор";
        };
    }

    public static int limit(WorldState state) {
        return 3 + state.stage / 2;
    }

    private static Mode mode(String kind, String id) {
        for (Mode m : modes(kind)) if (m.id().equals(id)) return m;
        return modes(kind).get(0);
    }

    // ------------------------------------------------------------------ placing / removing

    public static boolean canPlace(WorldState state) {
        return state.machines.getAllKeys().size() < limit(state);
    }

    public static void onPlaced(ServerLevel level, BlockPos pos, String kind) {
        WorldState state = WorldState.get(level.getServer());
        CompoundTag m = new CompoundTag();
        m.putString("kind", kind);
        m.putString("mode", modes(kind).get(0).id());
        m.putBoolean("mix", false);
        m.put("buf", new CompoundTag());
        state.machines.put(Long.toString(pos.asLong()), m);
        state.setDirty();
    }

    public static void onRemoved(ServerLevel level, BlockPos pos) {
        WorldState state = WorldState.get(level.getServer());
        String key = Long.toString(pos.asLong());
        if (!state.machines.contains(key)) return;
        CompoundTag buf = state.machines.getCompound(key).getCompound("buf");
        for (String id : buf.getAllKeys()) {
            Item item = itemOf(id);
            int n = (int) buf.getDouble(id);
            while (item != null && n > 0) {
                int c = Math.min(n, item.getMaxStackSize());
                Block.popResource(level, pos, new ItemStack(item, c));
                n -= c;
            }
        }
        state.machines.remove(key);
        state.setDirty();
    }

    private static Item itemOf(String id) {
        for (Mode m : LIGHT_MODES) if (m.id().equals(id)) return m.item().get();
        for (Mode m : SHADOW_MODES) if (m.id().equals(id)) return m.item().get();
        for (Mode m : DUSK_MODES) if (m.id().equals(id)) return m.item().get();
        for (Mode m : STAR_MODES) if (m.id().equals(id)) return m.item().get();
        for (Mode m : ECHO_MODES) if (m.id().equals(id)) return m.item().get();
        return null;
    }

    // ------------------------------------------------------------------ working

    /** Why the machine stands still, or null if it works. */
    private static String blocked(WorldState state, String kind, BlockPos pos) {
        if (state.corePos == null) return "нет Ядра";
        double d = Border.distToCenter(state, Vec3.atCenterOf(pos));
        double safe = CoreManager.safeRadius(state, state.radius);
        if (kind.equals(LIGHT) && d > safe) return "слишком далеко от Ядра (нужна безопасная зона)";
        if (kind.equals(SHADOW) && d <= safe) return "слишком светло (нужно кольцо между безопасной зоной и Стеной)";
        if (kind.equals(SHADOW) && d > state.radius) return "за Стеной Тьма забирает всё себе";
        if (kind.equals(DUSK) && Math.abs(d - safe) > 6) return "нужна граница безопасной зоны (±6 блоков)";
        if (d > state.radius) return "за Стеной Тьма забирает всё себе";
        if (kind.equals(ECHO) && pos.getY() >= 0) return "слишком мелко (нужно ниже нуля)";
        if (kind.equals(STAR) && !NightEvents.isNight(server().overworld())) return "ждёт ночи";
        if (kind.equals(STAR) && state.machines.getCompound(Long.toString(pos.asLong())).getBoolean("roofed")) return "не видит неба";
        return null;
    }

    private static MinecraftServer server() {
        return net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
    }

    private static double speed(MinecraftServer server, WorldState state, String kind, BlockPos pos, boolean anyoneOnline) {
        double s = (1 + 0.15 * state.stage) * Math.pow(1.4, Math.max(0, level(state, pos) - 1));
        boolean night = NightEvents.isNight(server.overworld());
        if (night && kind.equals(LIGHT)) s *= 0.6;
        if (night && kind.equals(SHADOW)) s *= 1.4;
        if (kind.equals(DUSK)) {
            long t = server.overworld().getDayTime() % 24000;
            if ((t > 11500 && t < 13500) || t > 22500 || t < 500) s *= 3;
        }
        if (!anyoneOnline) s *= 0.5;
        // A Drill and a Mill close together hum in tune.
        String other = kind.equals(LIGHT) ? SHADOW : kind.equals(SHADOW) ? LIGHT : "none";
        for (String k : state.machines.getAllKeys()) {
            CompoundTag o = state.machines.getCompound(k);
            if (o.getString("kind").equals(other) && BlockPos.of(Long.parseLong(k)).distSqr(pos) <= 64) {
                s *= 1.5;
                break;
            }
        }
        return s;
    }

    public static int level(WorldState state, BlockPos pos) {
        return Math.max(1, state.machines.getCompound(Long.toString(pos.asLong())).getInt("lvl"));
    }

    private static boolean resonates(WorldState state, String kind, BlockPos pos) {
        String other = kind.equals(LIGHT) ? SHADOW : LIGHT;
        for (String k : state.machines.getAllKeys()) {
            if (state.machines.getCompound(k).getString("kind").equals(other) && BlockPos.of(Long.parseLong(k)).distSqr(pos) <= 64) return true;
        }
        return false;
    }

    /** Called once a second while the chapter runs. */
    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.machines.isEmpty()) return;
        boolean online = !server.getPlayerList().getPlayers().isEmpty();
        work(server, state, 1.0, online);
        state.machinesLastMillis = System.currentTimeMillis();
        if (server.getTickCount() % 100 < 20) pushToContainers(server.overworld(), state);
    }

    /** After the server was off: catch up for up to 8 hours as if nobody was online. */
    public static void onServerStarted(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.machines.isEmpty() || state.machinesLastMillis <= 0) return;
        long away = Math.min(CATCH_UP_CAP_MS, System.currentTimeMillis() - state.machinesLastMillis);
        if (away > 60_000L) {
            work(server, state, away / 1000.0, false);
            FadedWorld.LOGGER.info("Machines caught up {} s", away / 1000);
        }
        state.machinesLastMillis = System.currentTimeMillis();
        state.setDirty();
    }

    private static void work(MinecraftServer server, WorldState state, double seconds, boolean online) {
        for (String k : state.machines.getAllKeys()) {
            CompoundTag m = state.machines.getCompound(k);
            String kind = m.getString("kind");
            BlockPos pos = BlockPos.of(Long.parseLong(k));
            if (blocked(state, kind, pos) != null) continue;
            Mode mode = mode(kind, m.getString("mode"));
            if (state.stage < mode.minStage()) continue;
            double gain = mode.perMinute() / 60.0 * seconds * speed(server, state, kind, pos, online);
            CompoundTag buf = m.getCompound("buf");
            if (kind.equals(LIGHT) && resonates(state, kind, pos)) add(buf, DUST.id(), 0.3 / 60.0 * seconds);
            if (m.getBoolean("mix") && !mode.mod()) {
                Mode modMode = modMode(kind);
                add(buf, mode.id(), gain * 0.5);
                add(buf, modMode.id(), modMode.perMinute() / 60.0 * seconds * speed(server, state, kind, pos, online) * 0.5);
            } else {
                add(buf, mode.id(), gain);
            }
            m.put("buf", buf);
        }
        state.setDirty();
    }

    private static Mode modMode(String kind) {
        for (Mode m : modes(kind)) if (m.mod()) return m;
        return modes(kind).get(0);
    }

    private static void add(CompoundTag buf, String id, double n) {
        double total = 0;
        for (String k : buf.getAllKeys()) total += buf.getDouble(k);
        if (total >= BUFFER_CAP) return;
        buf.putDouble(id, buf.getDouble(id) + Math.min(n, BUFFER_CAP - total));
    }

    /** A chest (or any container) right next to a machine gets its output, if that chunk is loaded. */
    private static void pushToContainers(ServerLevel level, WorldState state) {
        for (String k : state.machines.getAllKeys()) {
            BlockPos pos = BlockPos.of(Long.parseLong(k));
            if (!level.isLoaded(pos)) continue;
            CompoundTag mt = state.machines.getCompound(k);
            var bs = level.getBlockState(pos);
            if (bs.getBlock() instanceof MachineBlock) {       // what the model shows
                String kind = mt.getString("kind");
                boolean works = blocked(state, kind, pos) == null && state.stage >= mode(kind, mt.getString("mode")).minStage();
                var look = bs.setValue(MachineBlock.WORKING, works).setValue(MachineBlock.LEVEL, Math.min(MAX_LEVEL, level(state, pos)));
                if (look != bs) level.setBlock(pos, look, 2);
            }
            if (mt.getString("kind").equals(STAR)) mt.putBoolean("roofed", !level.canSeeSky(pos.above()));
            for (Direction dir : Direction.values()) {
                BlockEntity be = level.getBlockEntity(pos.relative(dir));
                if (be instanceof Container c) {
                    drainInto(state.machines.getCompound(k).getCompound("buf"), c);
                    state.setDirty();
                    break;
                }
            }
        }
    }

    private static void drainInto(CompoundTag buf, Container c) {
        for (String id : new ArrayList<>(buf.getAllKeys())) {
            Item item = itemOf(id);
            if (item == null) continue;
            int whole = (int) buf.getDouble(id);
            int moved = 0;
            for (int slot = 0; slot < c.getContainerSize() && moved < whole; slot++) {
                ItemStack s = c.getItem(slot);
                if (s.isEmpty()) {
                    int n = Math.min(whole - moved, item.getMaxStackSize());
                    c.setItem(slot, new ItemStack(item, n));
                    moved += n;
                } else if (s.is(item) && s.getCount() < s.getMaxStackSize()) {
                    int n = Math.min(whole - moved, s.getMaxStackSize() - s.getCount());
                    s.grow(n);
                    moved += n;
                }
            }
            if (moved > 0) {
                buf.putDouble(id, buf.getDouble(id) - moved);
                c.setChanged();
            }
        }
    }

    // ------------------------------------------------------------------ player interaction

    /** Right click: take what was made. Shift + right click: next mode. Shift + right click with a Light shard: toggle the mix. */
    public static void use(ServerPlayer p, BlockPos pos, boolean sneaking, ItemStack held) {
        WorldState state = WorldState.get(p.server);
        String key = Long.toString(pos.asLong());
        if (!state.machines.contains(key)) {
            // Placed before tracking (e.g. creative): adopt it.
            onPlaced(p.serverLevel(), pos, p.serverLevel().getBlockState(pos).getBlock() instanceof MachineBlock mb ? mb.kind() : LIGHT);
        }
        CompoundTag m = state.machines.getCompound(key);
        String kind = m.getString("kind");
        if (sneaking && (held.is(ModItems.LIGHT_SHARD.get()) || held.is(ModItems.DARK_SHARD.get()))) {
            if (state.stage < MIX_STAGE) {
                tell(p, "Смешивать машина научится позже (разжиганий: " + MIX_STAGE + ").", ChatFormatting.GRAY);
                return;
            }
            m.putBoolean("mix", !m.getBoolean("mix"));
            tell(p, m.getBoolean("mix") ? "Смесь: половина работы уходит на " + modMode(kind).label() + "." : "Смесь выключена.", ChatFormatting.GOLD);
            state.setDirty();
            return;
        }
        if (held.is(ModItems.CORE_LENS.get()) || held.is(ModItems.DAWN_PRISM.get())) {
            int lvl = Math.max(1, m.getInt("lvl"));
            boolean prism = held.is(ModItems.DAWN_PRISM.get());
            if (prism ? lvl != 3 : lvl >= 3) {
                tell(p, prism ? "Призма встаёт только в машину 3-го уровня." : "Линза больше не поможет: нужна Призма рассвета.", ChatFormatting.GRAY);
                return;
            }
            m.putInt("lvl", lvl + 1);
            if (!p.isCreative()) held.shrink(1);
            p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.05);
            tell(p, title(kind) + ": уровень " + (lvl + 1) + ".", ChatFormatting.GOLD);
            state.setDirty();
            return;
        }
        if (sneaking) {
            List<Mode> list = modes(kind);
            int i = list.indexOf(mode(kind, m.getString("mode")));
            for (int step = 1; step <= list.size(); step++) {
                Mode next = list.get((i + step) % list.size());
                if (next.minStage() <= state.stage) {
                    m.putString("mode", next.id());
                    break;
                }
            }
            state.setDirty();
            status(p, state, pos, m);
            return;
        }
        CompoundTag buf = m.getCompound("buf");
        int given = 0;
        for (String id : new ArrayList<>(buf.getAllKeys())) {
            Item item = itemOf(id);
            int n = (int) buf.getDouble(id);
            if (item == null || n <= 0) continue;
            buf.putDouble(id, buf.getDouble(id) - n);
            given += n;
            while (n > 0) {
                int c = Math.min(n, item.getMaxStackSize());
                ItemStack st = new ItemStack(item, c);
                if (!p.getInventory().add(st)) p.drop(st, false);
                n -= c;
            }
        }
        state.setDirty();
        if (given > 0) tell(p, title(kind) + ": забрано " + given + ".", ChatFormatting.GOLD);
        status(p, state, pos, m);
    }

    private static void status(ServerPlayer p, WorldState state, BlockPos pos, CompoundTag m) {
        String kind = m.getString("kind");
        Mode mode = mode(kind, m.getString("mode"));
        String why = blocked(state, kind, pos);
        double perMin = mode.perMinute() * speed(p.server, state, kind, pos, true);
        String line = title(kind) + " ур. " + level(state, pos) + " · " + mode.label() + (mode.mod() ? " (материал этого мира)" : "")
                + (m.getBoolean("mix") && !mode.mod() ? " + " + modMode(kind).label() : "")
                + " · " + (why == null ? String.format("%.1f в минуту", perMin) : "стоит: " + why);
        tell(p, line, why == null ? ChatFormatting.YELLOW : ChatFormatting.RED);
        if (state.stage < mode.minStage()) tell(p, "Этот режим откроется позже.", ChatFormatting.GRAY);
    }

    private static void tell(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    /** On login: what the machines made while you were away. */
    public static void onLogin(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        int total = 0;
        for (String k : state.machines.getAllKeys()) {
            CompoundTag buf = state.machines.getCompound(k).getCompound("buf");
            for (String id : buf.getAllKeys()) total += (int) buf.getDouble(id);
        }
        if (total > 0) {
            int t = total;
            Scheduler.later(100, () -> p.sendSystemMessage(Component.literal("Машины Ядра ждут, чтобы их опустошили: " + t + " шт.").withStyle(ChatFormatting.GOLD)));
        }
    }

    /** Admin/test: put a Drill and a Mill near the Core, run them for an hour, report what they made. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        BlockPos a = state.corePos.offset(3, 0, 0);
        double ring = (CoreManager.safeRadius(state, state.radius) + state.radius) / 2;
        BlockPos b = state.corePos.offset((int) ring, 0, 0);
        level.setBlock(a, com.snowikss.fadedworld.registry.ModBlocks.LIGHT_DRILL.get().defaultBlockState(), 3);
        level.setBlock(b, com.snowikss.fadedworld.registry.ModBlocks.SHADOW_MILL.get().defaultBlockState(), 3);
        onPlaced(level, a, LIGHT);
        onPlaced(level, b, SHADOW);
        int realStage = state.stage;
        state.stage = Math.max(realStage, 3);
        work(server, state, 3600, true);
        state.stage = realStage;
        int total = 0;
        for (String k : state.machines.getAllKeys()) {
            CompoundTag buf = state.machines.getCompound(k).getCompound("buf");
            for (String id : buf.getAllKeys()) total += (int) buf.getDouble(id);
        }
        level.removeBlock(a, false);
        level.removeBlock(b, false);
        return "Machine test: " + total + " items in 1 h, machines left: " + state.machines.size();
    }

    private Machines() {}
}
