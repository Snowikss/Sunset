package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.network.FadePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Raids: once the town hall stands, everybody puts a hand on the stone at the gate, and the village behind the barrier is another one each time.
 * A number of things has to be carried out before the time is up. What is earned raises the level of all players together, the level gives three skills.
 * The numbers without Minecraft are in {@link RaidPlan}.
 */
final class Raids {
    static final Spot GATE = HomeLand.GATE;
    private static final int GATHER = 20 * 5;

    private static final Set<UUID> HANDS = new HashSet<>();
    /** When the raid begins (0 = nobody waits) and when it is over (0 = none runs). */
    private static long begins, ends;
    private static int need, got;
    private static boolean loud;
    /** Until when somebody is not seen, or is not burnt; when each of the three skills can be used again. */
    private static final Map<UUID, Long> HIDDEN = new HashMap<>(), COOL = new HashMap<>();
    private static final Map<UUID, long[]> READY = new HashMap<>();

    static void clear() {
        HANDS.clear();
        HIDDEN.clear();
        COOL.clear();
        READY.clear();
        WHY.clear();
        begins = ends = 0;
        loud = false;
    }

    static boolean running() {
        return ends != 0;
    }

    /** The gate in its ring of stone: asleep, and awake once the house has its first part. */
    static void build(ServerLevel level, boolean awake) {
        int now = awake ? CandleHouseBlock.GATE : CandleHouseBlock.GATE_ASLEEP;
        Models.place(level, now, awake ? CandleHouseBlock.GATE_ASLEEP : CandleHouseBlock.GATE, GATE, net.minecraft.core.Direction.NORTH);
    }

    private static boolean stone(BlockPos p) {
        return p.equals(new BlockPos(GATE.x(), 64 + GATE.y(), GATE.z())) || Models.part(CandleHouseBlock.GATE, GATE, net.minecraft.core.Direction.NORTH, p);
    }

    static String hint(Act1State s, ServerPlayer p, BlockPos pos) {
        if (memory(pos)) return shardLeft(s) ? "ПКМ: вспомнить" : "";
        if (Act1.away() || !stone(pos)) return "";
        return !Hall.gate(s) ? "Врата спят: нужна первая часть ратуши" : running() ? "Вылазка уже идёт" : HANDS.contains(p.getUUID()) ? "ПКМ: передумать" : "ПКМ: на вылазку " + (s.raids + 1);
    }

    /** A hand on the stone. True if the click was for this. */
    static boolean use(ServerPlayer p, BlockPos pos) {
        Act1State s = Act1State.get(p.server);
        if (memory(pos)) {
            remember(p, s);
            return true;
        }
        if (Act1.away() || !stone(pos)) return false;
        if (!Hall.gate(s) || running()) return true;
        ServerLevel level = p.serverLevel();
        if (!HANDS.remove(p.getUUID())) HANDS.add(p.getUUID());
        level.playSound(null, pos, com.snowikss.fadedworld.registry.ModSounds.act1("gate_touch"), SoundSource.BLOCKS, 1, HANDS.contains(p.getUUID()) ? 1 : 0.8F);
        long all = players(level), ready = level.players().stream().filter(o -> HANDS.contains(o.getUUID())).count();
        begins = ready > 0 && ready == all ? level.getGameTime() + GATHER : 0;
        if (begins != 0) {
            s.hard = RaidPlan.hard(s.won);
            s.seed = level.getRandom().nextInt(1 << 30) + 1;
            s.setDirty();
            Act1.prepare(level.getServer(), s);
        } else Act1.unprepare(level.getServer());
        for (ServerPlayer o : level.players()) {
            if (begins != 0) Act1.say(o, "Врата открываются. Через пять секунд вы будете на той стороне.", ChatFormatting.LIGHT_PURPLE);
            else if (ready > 0) Act1.say(o, p.getGameProfile().getName() + " зовёт на вылазку: " + ready + " из " + all + ". Положи руку на камень врат.", ChatFormatting.LIGHT_PURPLE);
            else Act1.say(o, "Вылазка отложена.", ChatFormatting.GRAY);
        }
        return true;
    }

    private static long players(ServerLevel level) {
        return level.players().stream().filter(o -> !o.isSpectator()).count();
    }

    static void tick(ServerLevel level, Act1State s) {
        long now = level.getGameTime();
        if (begins != 0) {
            // whoever came or went meanwhile is asked too
            if (level.players().stream().anyMatch(o -> !o.isSpectator() && !HANDS.contains(o.getUUID()))) {
                begins = 0;
                Act1.unprepare(level.getServer());
                return;
            }
            level.sendParticles(ModParticles.DARK_WISP.get(), GATE.x() + 0.5, 65.5 + GATE.y(), GATE.z() + 0.5, 8, 0.8, 1, 0.2, 0.02);
            if (now >= begins) begin(level, s);
        } else if (running() && now >= ends) over(level, s, false);
    }

    static void begin(ServerLevel level, Act1State s) {
        HANDS.clear();
        begins = 0;
        s.raids++;
        if (s.seed == 0) {
            s.hard = RaidPlan.hard(s.won);
            s.seed = level.getRandom().nextInt(1 << 30) + 1;
        }
        s.setDirty();
        loud = false;
        got = 0;
        need = RaidPlan.need(s.hard, (int) players(level));
        MinecraftServer server = level.getServer();
        ends = level.getGameTime() + RaidPlan.seconds(s.hard) * 20L;
        for (ServerPlayer p : level.players()) Net.to(p, new FadePacket(1.0F, 6));
        level.playSound(null, new BlockPos(GATE.x(), 65 + GATE.y(), GATE.z()), com.snowikss.fadedworld.registry.ModSounds.act1("gate_open"), SoundSource.BLOCKS, 1, 1);
        Act1.setOut(level, s);
        com.snowikss.fadedworld.game.Scheduler.later(24, () -> {
            for (ServerPlayer p : here(server)) {
                Net.to(p, new FadePacket(0.0F, 25));
                Act1.say(p, "Вылазка " + s.raids + ". Принесите к разлому " + need + " припасов, пока время не вышло. Кого поймают, тот потеряет " + RaidPlan.CAUGHT + " секунд на всех.", ChatFormatting.LIGHT_PURPLE);
            }
        });
    }

    private static List<ServerPlayer> here(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(p -> Act1.isHere(p.level())).toList();
    }

    static void brought(ServerLevel level, int things) {
        if (!running()) return;
        got += things;
        if (got >= need) over(level, Act1State.get(level.getServer()), true);
    }

    static void caught() {
        if (running()) ends = Math.max(1, ends - RaidPlan.CAUGHT * 20L);
    }

    static void alarm() {
        loud = true;
    }

    private static void over(ServerLevel level, Act1State s, boolean won) {
        MinecraftServer server = level.getServer();
        com.snowikss.fadedworld.game.Scheduler.later(70, () -> here(server).forEach(p -> Net.to(p, new FadePacket(1.0F, 10))));
        com.snowikss.fadedworld.game.Scheduler.later(82, () -> {
            Act1.comeHome(server);
            here(server).forEach(p -> Net.to(p, new FadePacket(0.0F, 25)));
        });
        ends = 0;
        int had = RaidPlan.level(s.xp), plus = RaidPlan.earned(got, s.hard, won, !loud);
        s.xp += plus;
        if (won) s.won++;
        s.setDirty();
        int now = RaidPlan.level(s.xp);
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(com.snowikss.fadedworld.registry.ModSounds.act1(won ? "raid_won" : "raid_lost"), SoundSource.PLAYERS, 0.9F, 1);
            Act1.say(p, won ? "Вылазка удалась! Опыт +" + plus + (loud ? "." : ", из них за тишину " + RaidPlan.QUIET + ".") : "Время вышло, вынесено " + got + " из " + need + ". Опыт +" + plus + ".", won ? ChatFormatting.GOLD : ChatFormatting.GRAY);
            for (int i = had + 1; i <= now; i++) {
                int skill = RaidPlan.opens(i);
                Act1.say(p, "Уровень " + i + (skill < 0 ? "." : ": новое умение «" + RaidPlan.SKILLS[skill] + "», клавиша " + (skill + 1) + "."), ChatFormatting.LIGHT_PURPLE);
            }
        }
    }

    // ------------------------------------------------------------------ the three skills

    static boolean hidden(UUID id, long now) {
        return HIDDEN.getOrDefault(id, 0L) > now;
    }

    static boolean cool(UUID id, long now) {
        return COOL.getOrDefault(id, 0L) > now;
    }

    /** The moon pool: for a while no light burns. */
    static void cooled(ServerPlayer p, long until) {
        COOL.put(p.getUUID(), until);
        for (ServerPlayer o : p.serverLevel().players()) Net.to(o, com.snowikss.fadedworld.network.ArtPacket.of(p, 2, (int) (until - p.level().getGameTime()), p.position()));
    }

    static void skill(ServerPlayer p, int n) {
        if (n < 0 || n >= RaidPlan.SKILLS.length || p.isSpectator() || !p.isAlive()) return;
        Act1State s = Act1State.get(p.server);
        if (RaidPlan.level(s.xp) < RaidPlan.SKILL_AT[n]) {
            tellWhy(p, "«" + RaidPlan.SKILLS[n] + "» откроется на уровне " + RaidPlan.SKILL_AT[n] + ".");
            return;
        }
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        long[] ready = READY.computeIfAbsent(p.getUUID(), k -> new long[RaidPlan.SKILLS.length]);
        if (ready[n] > now) {
            tellWhy(p, "«" + RaidPlan.SKILLS[n] + "» отдыхает ещё " + (ready[n] - now + 19) / 20 + " с.");
            return;
        }
        if (Foes.shadowless(p.getUUID(), now)) {
            tellWhy(p, "Тень отрезана, подожди немного.");
            return;
        }
        Vec3 from = p.position();
        if (n == 1 && !dash(level, p, RaidPlan.DASH + 2 * Works.art(s, WorksPlan.FAR))) {
            tellWhy(p, "Тут некуда скользнуть.");
            return;
        }
        ready[n] = now + RaidPlan.COOLDOWN[n] * 20L * (Works.level(s, WorksPlan.POOL) >= 2 ? 2 : 3) / 3;
        int hide = (RaidPlan.HIDE + 2 * Works.art(s, WorksPlan.DEEP)) * 20;
        if (n == 0) HIDDEN.put(p.getUUID(), now + hide);
        if (n == 2) COOL.put(p.getUUID(), now + RaidPlan.COOL * 20L);
        for (ServerPlayer o : level.players()) Net.to(o, com.snowikss.fadedworld.network.ArtPacket.of(p, n, n == 0 ? hide : n == 2 ? RaidPlan.COOL * 20 : 0, from));
        level.sendParticles(ModParticles.DARK_WISP.get(), p.getX(), p.getY() + (n == 0 ? 0.3 : 1), p.getZ(), 24, 0.4, n == 0 ? 0.2 : 0.8, 0.4, 0.03);
        level.playSound(null, p.blockPosition(), com.snowikss.fadedworld.registry.ModSounds.act1(n == 0 ? "hide" : n == 1 ? "dash" : "cool"), SoundSource.PLAYERS, 0.8F, 1);
    }

    /** Why a key does nothing now: not more often than once a second. */
    private static void tellWhy(ServerPlayer p, String why) {
        long now = p.level().getGameTime();
        if (WHY.getOrDefault(p.getUUID(), 0L) > now) return;
        WHY.put(p.getUUID(), now + 20);
        Act1.say(p, why, ChatFormatting.GRAY);
    }

    private static final Map<UUID, Long> WHY = new HashMap<>();

    /** Some blocks forward at once, never through a wall and never through the barrier. */
    private static boolean dash(ServerLevel level, ServerPlayer p, double most) {
        double a = Math.toRadians(p.getYRot());
        Vec3 way = new Vec3(-Math.sin(a), 0, Math.cos(a)), from = p.position(), to = from;
        for (double d = 0.5; d <= most; d += 0.5) {
            Vec3 next = from.add(way.scale(d));
            if (!level.noCollision(p, p.getBoundingBox().move(next.subtract(from)))) break;
            if (level.clip(new ClipContext(from.add(0, 0.9, 0), next.add(0, 0.9, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) break;
            to = next;
        }
        if (to.distanceToSqr(from) < 1) return false;
        level.sendParticles(ModParticles.DARK_WISP.get(), from.x, from.y + 1, from.z, 20, 0.3, 0.7, 0.3, 0.02);
        p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        return true;
    }

    // ------------------------------------------------------------------ the place that is always there

    private static boolean memory(BlockPos p) {
        Spot m = Act1.memory();
        return p.getX() == m.x() && p.getZ() == m.z() && p.getY() >= 64 + m.y() && p.getY() <= 65 + m.y() && Act1.remembers();
    }

    /** One piece of a memory in each raid. */
    static boolean shardLeft(Act1State s) {
        return running() && s.shardRaid != s.raids && RaidPlan.site(s.shards) < RaidPlan.SHARDS.length;
    }

    private static void remember(ServerPlayer p, Act1State s) {
        if (!shardLeft(s)) return;
        int site = RaidPlan.site(s.shards);
        s.shards++;
        s.shardRaid = s.raids;
        s.xp += RaidPlan.SHARD;
        s.setDirty();
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), com.snowikss.fadedworld.registry.ModSounds.act1("shard"), SoundSource.PLAYERS, 1, 1);
        boolean whole = RaidPlan.site(s.shards) > site;
        for (ServerPlayer o : level.players()) Act1.say(o, whole ? "Воспоминание собрано. Она покажет его дома." : "Осколок воспоминания: " + RaidPlan.have(s.shards) + " из " + RaidPlan.SHARDS[site] + ".", ChatFormatting.LIGHT_PURPLE);
        if (whole) s.untold = site + 1;
    }

    /** A memory that is whole is shown to whoever comes home first, and to all who are at home with them. */
    static void tell(ServerLevel level, Act1State s) {
        if (s.untold == 0 || running() || Act1.away()) return;
        int site = s.untold - 1;
        s.untold = 0;
        s.setDirty();
        Act1Story.memory(level.players().stream().filter(p -> !Act1.inside(p.position())).toList(), site);
    }

    // ------------------------------------------------------------------ what the player is told

    /** One line for the panel, empty while there is nothing to tell. */
    static String line(Act1State s, long now) {
        if (begins != 0) return "Врата откроются через " + Math.max(0, (begins - now + 19) / 20) + " с";
        if (!running()) return s.raids == 0 ? "" : "Уровень " + RaidPlan.level(s.xp) + ", опыт " + RaidPlan.into(s.xp) + " из " + RaidPlan.cost(RaidPlan.level(s.xp));
        long left = Math.max(0, (ends - now) / 20);
        return "Вылазка " + s.raids + ": " + got + " из " + need + ", ещё " + left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
    }

    static float part(Act1State s) {
        if (running()) return Math.min(1, (float) got / need);
        return (float) RaidPlan.into(s.xp) / RaidPlan.cost(RaidPlan.level(s.xp));
    }

    /** Seconds until each skill, 0 = ready, -1 = not learnt yet, packed for the client. */
    static int[] skills(Act1State s, UUID id, long now) {
        int[] out = new int[RaidPlan.SKILLS.length];
        long[] ready = READY.get(id);
        for (int i = 0; i < out.length; i++) out[i] = RaidPlan.level(s.xp) < RaidPlan.SKILL_AT[i] ? -1 : ready == null ? 0 : (int) Math.max(0, (ready[i] - now + 19) / 20);
        return out;
    }

    private Raids() {}
}
