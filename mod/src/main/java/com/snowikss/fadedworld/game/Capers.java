package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.StoolEntity;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. Small jokes of those who live around the Core, and of the Core and the Darkness themselves. They are rare, never come during
 * an ignition, a siege or a night event, take nothing and cost nothing. Lasting facts live in WorldState.settlers ("jokes").
 */
public final class Capers {
    private static final Random RANDOM = new Random();
    /** Seconds between two jokes of the neighbours, whatever they are. */
    private static final int REST = 150;
    private static final int KEPT = 12;
    private static int rest = 60;

    static void clear() {
        rest = 60;
        mimic = null;
        WATCHED.clear();
        maker = null;
        endFuneral();
        MOURNED.clear();
        WATCHERS.clear();
    }

    static CompoundTag data(WorldState s) {
        if (!s.settlers.contains("jokes")) s.settlers.put("jokes", new CompoundTag());
        return s.settlers.getCompound("jokes");
    }

    static boolean has(Warmling w) {
        return mimic != null && mimic.w == w || maker == w || CROWD.contains(w) || WATCHERS.contains(w);
    }

    private static List<Warmling> free(Vec3 near, double dist) {
        List<Warmling> out = new ArrayList<>();
        for (Warmling w : Settlers.ALIVE) if (Friends.free(w) && w.distanceToSqr(near) < dist * dist) out.add(w);
        out.sort(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(near)));
        return out;
    }

    static void everySecond(ServerLevel level, WorldState s, long t, boolean calm) {
        if (!calm) {
            if (mimic != null) mimic.w.setShiftKeyDown(false);
            mimic = null;
            maker = null;
            endFuneral();
            MOURNED.clear();
            return;
        }
        if (rest > 0) rest--;
        funeral(level, s);
        make(level, s);
        if (mimic != null) {
            mimic.w.errand = 3;
            if (--mimic.left <= 0) endMimic(true);
        }
        if (rest > 0 || !CROWD.isEmpty() || maker != null || mimic != null) return;
        if (RANDOM.nextInt(20) == 0 && board(level, s)) return;
        if (RANDOM.nextInt(60) == 0 && statue(level, s)) return;
        if (RANDOM.nextInt(70) == 0) copy(level, s);
    }

    static void tick(ServerLevel level) {
        if (mimic != null) mimicTick(level);
    }

    // ------------------------------------------------------------------ how it came about: the board

    private static final Set<String> KNOWN = Set.of("fall", "drown", "lava", "inFire", "onFire", "cactus", "starve", "inWall", "lightningBolt", "sweetBerryBush", "freeze", "stalagmite",
            "hotFloor", "flyIntoWall", "explosion", "anvil", "fallingBlock", "magic", "mob", "player");

    /** The name of the lines about such an end. */
    static String cause(DamageSource d) {
        String id = d.getMsgId();
        if (d.getEntity() instanceof ServerPlayer) return "player";
        if (id.startsWith("explosion")) return "explosion";
        if (d.getEntity() instanceof LivingEntity) return "mob";
        return KNOWN.contains(id) ? id : "other";
    }

    /** Somebody has come to grief. The neighbours write it down. */
    static void died(ServerPlayer p, DamageSource d) {
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || s.prelude || p.level() != p.server.overworld()) return;
        note(s, p.getGameProfile().getName(), cause(d), p.server.overworld().getDayTime() / 24000 + 1);
    }

    private static void note(WorldState s, String name, String cause, long day) {
        if (!Lines.INSTANCE.has("folk.end." + cause)) cause = "other";
        CompoundTag d = data(s);
        ListTag all = d.getList("ends", Tag.TAG_COMPOUND);
        CompoundTag e = new CompoundTag();
        e.putString("text", Voices.fill(Lines.INSTANCE.pick("folk.end." + cause).text(), Map.of("name", name)));
        e.putLong("day", day);
        e.putString("name", name);
        all.add(e);
        while (all.size() > KEPT) all.remove(0);
        d.put("ends", all);
        d.putInt("endsTotal", d.getInt("endsTotal") + 1);
        s.setDirty();
    }

    /** What is pinned to the board, the newest first: "day|words". */
    static List<String> ends(WorldState s) {
        List<String> out = new ArrayList<>();
        ListTag all = data(s).getList("ends", Tag.TAG_COMPOUND);
        for (int i = all.size() - 1; i >= 0; i--) out.add(all.getCompound(i).getLong("day") + "|" + all.getCompound(i).getString("text"));
        return out;
    }

    static int endsTotal(WorldState s) {
        return data(s).getInt("endsTotal");
    }

    /** Somebody reads the board: whoever is near has something to add. */
    static void read(ServerPlayer p) {
        List<Warmling> near = free(p.position(), 12);
        if (near.isEmpty()) return;
        near.get(0).lookFor(p.getEyePosition(), 80);
        Settlers.say(near.get(0), ends(WorldState.get(p.server)).isEmpty() ? "folk.board.empty" : "folk.board.read", 1, p);
    }

    private static boolean board(ServerLevel level, WorldState s) {
        CompoundTag d = data(s);
        if (d.getBoolean("board") || d.getList("ends", Tag.TAG_COMPOUND).size() < 2 || Settlers.count(s) < 2) return false;
        return begin(level, s, ModBlocks.VILLAGE.get("board").get().defaultBlockState(), "folk.board", () -> d.putBoolean("board", true));
    }

    // ------------------------------------------------------------------ something is put up: the board, or a likeness of somebody dear

    private static Warmling maker;
    private static BlockPos place;
    private static BlockState what;
    private static String words;
    private static Runnable made;
    private static String dear = "";
    private static int work;

    private static boolean begin(ServerLevel level, WorldState s, BlockState b, String lines, Runnable done) {
        List<Warmling> who = free(Vec3.atCenterOf(s.corePos), 40);
        BlockPos at = who.isEmpty() ? null : Settlers.homeSpot(level, s);
        if (at == null) return false;
        Direction f = Direction.getNearest(s.corePos.getX() - at.getX(), 0, s.corePos.getZ() - at.getZ());
        maker = who.get(RANDOM.nextInt(who.size()));
        place = at;
        what = b.setValue(VillagePieceBlock.FACING, f.getAxis().isVertical() ? Direction.NORTH : f);
        words = lines;
        made = done;
        work = 40;
        rest = REST;
        Settlers.say(maker, lines + ".begin", 2);
        return true;
    }

    private static void make(ServerLevel level, WorldState s) {
        if (maker == null) return;
        if (maker.isRemoved() || maker.sulk > 0 || maker.isArmed() || --work <= 0 || !level.isLoaded(place)) {
            maker = null;
            return;
        }
        maker.errand = 3;
        maker.lookFor(Vec3.atCenterOf(place), 30);
        Vec3 stand = Vec3.atBottomCenterOf(place.relative(what.getValue(VillagePieceBlock.FACING)));
        if (work > 9) {
            if (maker.distanceToSqr(stand) > 2.4) {
                Settlers.walk(maker, stand, 1.3);
                return;
            }
            work = 9;
        }
        maker.getNavigation().stop();
        maker.setMood(Warmling.BUILD, 30);
        level.playSound(null, place, words.equals("folk.mud") ? net.minecraft.sounds.SoundEvents.MUD_PLACE : SettlerSounds.build(), SoundSource.BLOCKS, 0.6F, 1.2F);
        level.sendParticles(ParticleTypes.POOF, place.getX() + 0.5, place.getY() + 0.3, place.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.01);
        if (work > 2) return;
        // Somebody may have built here meanwhile.
        BlockState there = level.getBlockState(place);
        Warmling w = maker;
        maker = null;
        if (!there.isAir() && !there.canBeReplaced() || Settlers.looksBuilt(level, place)) return;
        level.setBlock(place, what, 3);
        made.run();
        s.setDirty();
        w.setMood(Warmling.JOY, 90);
        ServerPlayer p = Settlers.nearestTo(level, place, 24);
        w.errand = 5;
        if (p != null) w.lookFor(p.getEyePosition(), 100);
        Lines.Line l = Lines.INSTANCE.pick(words + ".done");
        Settlers.speak(w, Voices.fill(l.text(), Map.of("name", dear.isEmpty() ? "Хранитель" : dear)), l.ticks() + 20);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, place.getX() + 0.5, place.getY() + 1, place.getZ() + 0.5, 14, 0.5, 0.6, 0.5, 0);
    }

    /** Of whoever is dear enough and has none yet. One in five days at most. */
    private static boolean statue(ServerLevel level, WorldState s) {
        CompoundTag d = data(s);
        long day = level.getDayTime() / 24000 + 1;
        if (day < d.getLong("mudDay")) return false;
        ServerPlayer p = Settlers.nearestTo(level, s.corePos, 40);
        if (p == null || Friends.level(s, p.getUUID()) < 45) return false;
        CompoundTag had = d.getCompound("mud");
        String id = p.getStringUUID();
        if (had.getBoolean(id)) return false;
        dear = p.getGameProfile().getName();
        return begin(level, s, ModBlocks.VILLAGE.get("mud_keeper").get().defaultBlockState(), "folk.mud", () -> {
            had.putBoolean(id, true);
            d.put("mud", had);
            d.putLong("mudDay", day + 5);
        });
    }

    // ------------------------------------------------------------------ one copies a Keeper behind their back

    private record Move(boolean crouch, boolean jump, boolean swing, float yaw) {}

    private static final class Mimic {
        final Warmling w;
        final UUID of;
        final ArrayDeque<Move> moves = new ArrayDeque<>();
        int left = 35, seen, caught;
        boolean ground = true, swung;

        Mimic(Warmling w, UUID of) {
            this.w = w;
            this.of = of;
        }
    }

    /** Ticks by which it lags behind. */
    private static final int LAG = 7;
    private static Mimic mimic;
    private static final Map<UUID, Long> WATCHED = new HashMap<>();

    private static void copy(ServerLevel level, WorldState s) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isPassenger() || WATCHED.getOrDefault(p.getUUID(), 0L) > level.getGameTime()) continue;
            List<Warmling> who = free(p.position(), 14);
            if (who.isEmpty() || Border.distToCenter(s, p.position()) > CoreManager.safeRadius(s, s.radius)) continue;
            startMimic(level, who.get(0), p);
            return;
        }
    }

    private static void startMimic(ServerLevel level, Warmling w, ServerPlayer p) {
        mimic = new Mimic(w, p.getUUID());
        WATCHED.put(p.getUUID(), level.getGameTime() + 20 * 60 * 12);
        rest = REST;
        w.setMood(Warmling.CALM, 0);
        w.errand = 3;
    }

    private static void mimicTick(ServerLevel level) {
        Mimic m = mimic;
        Warmling w = m.w;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(m.of);
        if (w.isRemoved() || w.sulk > 0 || p == null || p.level() != level || p.isPassenger() || p.distanceToSqr(w) > 20 * 20) {
            endMimic(false);
            return;
        }
        boolean up = m.ground && !p.onGround() && p.getY() > p.yo + 0.05;
        m.ground = p.onGround();
        boolean swing = p.swinging && !m.swung;
        m.swung = p.swinging;
        m.moves.add(new Move(p.isShiftKeyDown(), up, swing, p.getYRot()));
        Move now = m.moves.size() > LAG ? m.moves.poll() : null;

        // Looked at, it stands there as if nothing had happened.
        Vec3 to = w.position().add(0, 0.5, 0).subtract(p.getEyePosition());
        boolean looked = to.normalize().dot(p.getViewVector(1)) > 0.93 && p.hasLineOfSight(w);
        m.seen = looked ? m.seen + 1 : 0;
        if (m.seen > 6) {
            w.getNavigation().stop();
            w.setShiftKeyDown(false);
            w.lookFor(w.position().add(Math.sin(w.getId()) * 3, 5, Math.cos(w.getId()) * 3), 20);
            if (m.seen == 30) {
                m.caught++;
                Settlers.say(w, "folk.mim.caught", 2, p);
                if (m.caught >= 3) endMimic(true);
            }
            return;
        }
        if (now == null) return;
        w.setShiftKeyDown(now.crouch);
        if (now.jump && w.onGround()) w.setDeltaMovement(w.getDeltaMovement().add(0, 0.38, 0));
        if (now.swing) w.swing(InteractionHand.MAIN_HAND);
        Vec3 behind = p.position().subtract(Vec3.directionFromRotation(0, p.getYRot()).scale(2.4));
        if (w.distanceToSqr(behind) > 2.2) {
            if (w.tickCount % 8 == 0) Settlers.walk(w, behind, p.isSprinting() ? 1.9 : 1.5);
        } else {
            w.getNavigation().stop();
            w.setYRot(now.yaw);
            w.setYBodyRot(now.yaw);
            Vec3 ahead = w.getEyePosition().add(Vec3.directionFromRotation(p.getXRot(), now.yaw).scale(4));
            w.lookFor(ahead, 4);
        }
    }

    private static void endMimic(boolean glad) {
        Warmling w = mimic.w;
        mimic = null;
        if (w.isRemoved()) return;
        w.setShiftKeyDown(false);
        if (!glad) return;
        w.errand = 3;
        w.setMood(Warmling.JOY, 50);
        SettlerSounds.happy(w, 0.6F);
        Settlers.say(w, "folk.mim.end", 2);
    }

    // ------------------------------------------------------------------ the funeral of somebody who is alive

    private static final List<Warmling> CROWD = new ArrayList<>();
    /** Who woke at the Core just now, and for how many seconds there is still a chance to start. */
    private static final Map<UUID, Integer> MOURNED = new HashMap<>();
    private static StoolEntity mound;
    private static UUID late;
    private static int stage, left, noticed;
    private static String lateName = "";

    /** A Keeper stands at the Core again after a death. */
    static void returned(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || s.prelude) return;
        long day = p.serverLevel().getDayTime() / 24000 + 1;
        CompoundTag d = data(s);
        if (day < d.getLong("funeralDay")) return;
        MOURNED.put(p.getUUID(), 12);
    }

    private static void endFuneral() {
        for (Warmling w : CROWD) if (!w.isRemoved()) w.setMood(Warmling.CALM, 0);
        CROWD.clear();
        if (mound != null && !mound.isRemoved()) {
            if (mound.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.WHITE_ASH, mound.getX(), mound.getY() + 0.3, mound.getZ(), 50, 0.4, 0.3, 0.4, 0.03);
            mound.discard();
        }
        mound = null;
        late = null;
        stage = 0;
    }

    private static void funeral(ServerLevel level, WorldState s) {
        if (CROWD.isEmpty()) {
            for (var it = MOURNED.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
                if (p != null && p.level() == level && p.isAlive() && p.distanceToSqr(Vec3.atCenterOf(s.corePos)) < 20 * 20 && mourn(level, s, p)) {
                    data(s).putLong("funeralDay", level.getDayTime() / 24000 + 3);
                    s.setDirty();
                    MOURNED.clear();
                    return;
                }
                e.setValue(e.getValue() - 1);
                if (e.getValue() <= 0) it.remove();
            }
            return;
        }
        CROWD.removeIf(w -> w.isRemoved() || w.isArmed() || w.sulk > 0);
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(late);
        if (CROWD.size() < 2 || p == null || p.level() != level || mound == null || mound.isRemoved() || --left <= 0) {
            endFuneral();
            return;
        }
        Vec3 at = mound.position();
        for (Warmling w : CROWD) w.errand = 3;
        if (stage == 1) {
            for (int i = 0; i < CROWD.size(); i++) {
                Warmling w = CROWD.get(i);
                Vec3 spot = ring(at, i);
                w.lookFor(at.add(0, 0.3, 0), 30);
                if (w.distanceToSqr(spot) > 2) Settlers.walk(w, spot, 1.3);
                else {
                    w.getNavigation().stop();
                    w.setYBodyRot((float) Math.toDegrees(Math.atan2(at.z - w.getZ(), at.x - w.getX())) - 90);
                    w.setMood(i % 3 == 2 ? Warmling.SULK : Warmling.SORRY, 40);
                }
            }
            if (left % 5 == 0) {
                Warmling w = CROWD.get(RANDOM.nextInt(CROWD.size()));
                Lines.Line l = Lines.INSTANCE.pick("folk.fun.word");
                Settlers.speak(w, Voices.fill(l.text(), Map.of("name", lateName)), l.ticks());
            }
            if (left % 7 == 0) SettlerSounds.upset(CROWD.get(0), 0.3F);
            // The late one comes to see what is going on. Long enough, and somebody turns round anyway.
            double d = p.distanceToSqr(at);
            if (d < 5 * 5 || left < 12 && d < 24 * 24) {
                stage = 2;
                noticed = 3;
                Warmling w = nearestOf(p.position());
                w.setMood(Warmling.WONDER, 70);
                w.lookFor(p.getEyePosition(), 70);
                w.setYBodyRot((float) Math.toDegrees(Math.atan2(p.getZ() - w.getZ(), p.getX() - w.getX())) - 90);
                Settlers.speak(w, "…", 50);
            }
            return;
        }
        if (stage != 2) return;
        if (noticed-- > 0) {
            if (noticed == 1) for (Warmling w : CROWD) {
                w.lookFor(p.getEyePosition(), 50);
                w.setMood(Warmling.WONDER, 50);
            }
            return;
        }
        Warmling first = nearestOf(p.position());
        Settlers.say(first, "folk.fun.alive", 2, p);
        for (Warmling w : CROWD) {
            w.setMood(Warmling.JOY, 70);
            w.errand = 4;
            SettlerSounds.upset(w, 0.5F);
            Settlers.flee(level, s, w, p, 1.9);
        }
        List<Warmling> ran = new ArrayList<>(CROWD);
        endFuneral();
        for (Warmling w : ran) w.setMood(Warmling.JOY, 70);
        // One comes back: the carrot was good.
        Scheduler.later(150, () -> {
            if (!Friends.free(first) || p.hasDisconnected() || p.distanceToSqr(first) > 30 * 30) return;
            first.errand = 7;
            Settlers.walk(first, p.position(), 1.4);
            Scheduler.later(70, () -> {
                if (first.isRemoved() || p.hasDisconnected() || p.distanceToSqr(first) > 10 * 10) return;
                first.getNavigation().stop();
                first.lookFor(p.getEyePosition(), 60);
                Settlers.say(first, "folk.fun.carrot", 2, p);
                Settlers.give(level, first, p, new ItemStack(Items.GOLDEN_CARROT));
                Friends.warm(s, p.getUUID(), 2);
            });
        });
    }

    private static Vec3 ring(Vec3 at, int i) {
        double a = i / (double) Math.max(3, CROWD.size()) * Math.PI * 2 + 0.4;
        return at.add(Math.cos(a) * 1.75, 0, Math.sin(a) * 1.75);
    }

    private static Warmling nearestOf(Vec3 at) {
        Warmling best = CROWD.get(0);
        for (Warmling w : CROWD) if (w.distanceToSqr(at) < best.distanceToSqr(at)) best = w;
        return best;
    }

    private static boolean mourn(ServerLevel level, WorldState s, ServerPlayer p) {
        List<Warmling> who = free(Vec3.atCenterOf(s.corePos), 64);
        if (who.size() < 3) return false;
        BlockPos at = null;
        for (int i = 0; i < 20 && at == null; i++) {
            BlockPos q = Settlers.openSpot(level, s, 6, 11, 3);
            if (q != null && p.distanceToSqr(Vec3.atCenterOf(q)) > 36 && Math.abs(q.getY() - p.getY()) < 5) at = q;
        }
        return at != null && mournAt(level, who, p, Vec3.atBottomCenterOf(at));
    }

    private static boolean mournAt(ServerLevel level, List<Warmling> who, ServerPlayer p, Vec3 at) {
        StoolEntity e = ModEntities.STOOL.get().create(level);
        if (e == null) return false;
        e.setShape(StoolEntity.MOUND);
        e.put(at, RANDOM.nextInt(4) * 90 + 20);
        level.addFreshEntity(e);
        mound = e;
        late = p.getUUID();
        lateName = p.getGameProfile().getName();
        stage = 1;
        left = 38;
        CROWD.addAll(who.subList(0, Math.min(6, who.size())));
        // The late one has only just opened the eyes: all are already in their places.
        for (int i = 0; i < CROWD.size(); i++) {
            Vec3 q = ring(at, i);
            BlockPos b = BlockPos.containing(q);
            Warmling w = CROWD.get(i);
            w.stopHop();
            w.getNavigation().stop();
            w.errand = 3;
            if (level.noCollision(w.getType().getAABB(q.x, q.y, q.z)) && !level.getBlockState(b.below()).getCollisionShape(level, b.below()).isEmpty()) w.setPos(q.x, q.y, q.z);
        }
        rest = REST;
        return true;
    }

    // ------------------------------------------------------------------ hidden: somebody watches over a sleeper

    private static final List<Warmling> WATCHERS = new ArrayList<>();

    static void asleep(ServerPlayer p, BlockPos bed) {
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || s.prelude || !s.phase.calm() || NightEvents.isActive() || p.level() != p.server.overworld() || Settlers.count(s) < 2
                || Friends.level(s, p.getUUID()) < 30 || RANDOM.nextInt(4) != 0 || !WATCHERS.isEmpty()) return;
        if (Border.distToCenter(s, Vec3.atCenterOf(bed)) > CoreManager.safeRadius(s, s.radius)) return;
        ServerLevel level = p.serverLevel();
        Scheduler.later(45, () -> {
            if (!p.isSleeping()) return;
            List<Vec3> spots = new ArrayList<>();
            for (BlockPos q : BlockPos.betweenClosed(bed.offset(-2, 0, -2), bed.offset(2, 0, 2)))
                if (Guests.free(level, q) && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) spots.add(Vec3.atBottomCenterOf(q));
            if (spots.size() < 2) return;
            spots.sort(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(Vec3.atCenterOf(bed))));
            for (int k = 0; k < Settlers.KINDS && WATCHERS.size() < 2; k++) {
                if (!Settlers.awake(s, k)) continue;
                Warmling w = Settlers.ALIVE[k] != null && !Settlers.ALIVE[k].isRemoved() ? Settlers.ALIVE[k] : Settlers.comeOut(level, s, k);
                if (w == null || w.isArmed()) continue;
                Vec3 at = spots.get(WATCHERS.size());
                w.stopHop();
                w.getNavigation().stop();
                w.setPos(at.x, at.y, at.z);
                w.errand = 14;
                w.lookFor(Vec3.atCenterOf(bed), 240);
                w.setMood(Warmling.WAIT, 200);
                WATCHERS.add(w);
            }
            if (WATCHERS.size() == 2) {
                Warmling a = WATCHERS.get(0), b = WATCHERS.get(1);
                Scheduler.later(12, () -> Settlers.say(a, "folk.bed.a", 2, p));
                Scheduler.later(62, () -> Settlers.say(b, "folk.bed.b", 2, p));
                Scheduler.later(110, () -> {
                    if (!a.isRemoved()) Settlers.say(a, "folk.bed.c", 2, p);
                });
            }
            Scheduler.later(165, () -> {
                for (Warmling w : WATCHERS) if (!w.isRemoved()) Settlers.vanish(level, w, 3);
                WATCHERS.clear();
            });
        });
    }

    // ------------------------------------------------------------------ the Core takes offence

    private static final Map<UUID, int[]> POKES = new HashMap<>();
    private static UUID offender;
    private static long offendedUntil;

    /** Struck, or offered rubbish. The third time within a minute is too much, once a day. */
    static void poke(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || s.prelude || !s.phase.calm() || NightEvents.isActive()) return;
        long now = p.serverLevel().getGameTime(), day = p.serverLevel().getDayTime() / 24000 + 1;
        if (now < offendedUntil) return;
        int[] k = POKES.computeIfAbsent(p.getUUID(), u -> new int[2]);
        int second = (int) (now / 20);
        k[0] = second - k[1] > 60 ? 1 : k[0] + 1;
        k[1] = second;
        if (k[0] < 3 || data(s).getLong("offended") == day) return;
        k[0] = 0;
        data(s).putLong("offended", day);
        s.setDirty();
        offender = p.getUUID();
        offendedUntil = now + 20 * 150;
        puff(p.serverLevel(), s);
        Voices.say(p.server, Lines.INSTANCE.pick("joke.core.offended"), List.of(p), null);
    }

    private static void puff(ServerLevel level, WorldState s) {
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, s.corePos.getX() + 0.5, s.corePos.getY() + 2.5, s.corePos.getZ() + 0.5, 6, 0.4, 0.3, 0.4, 0.01);
        level.playSound(null, s.corePos, ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 0.8F, 0.6F);
    }

    static boolean offendedBy(ServerPlayer p) {
        return p.getUUID().equals(offender) && p.serverLevel().getGameTime() < offendedUntil;
    }

    /** A touch of the Core while it sulks. True when the touch was all about that. Nothing else is ever held up by it. */
    static boolean touch(ServerPlayer p, ItemStack held) {
        if (!offendedBy(p)) return false;
        WorldState s = WorldState.get(p.server);
        if (held.is(ItemTags.SMALL_FLOWERS)) {
            if (!p.isCreative()) held.shrink(1);
            forgive(p, s, "joke.core.flower");
            return true;
        }
        if (held.isEmpty()) {
            p.displayClientMessage(LightFolk.quiet("Ядро делает вид, что никого рядом нет. Может, цветок?"), true);
            puff(p.serverLevel(), s);
        }
        return false;
    }

    private static void forgive(ServerPlayer p, WorldState s, String words) {
        offender = null;
        offendedUntil = 0;
        p.serverLevel().sendParticles(ParticleTypes.HEART, s.corePos.getX() + 0.5, s.corePos.getY() + 3, s.corePos.getZ() + 0.5, 5, 0.6, 0.4, 0.6, 0);
        Voices.say(p.server, Lines.INSTANCE.pick(words), List.of(p), null);
    }

    // ------------------------------------------------------------------ the Darkness has a go at somebody

    private static final Map<UUID, Integer> WHISPER_IN = new HashMap<>();

    /** Every second, also with no neighbours about. */
    static void world(MinecraftServer server, WorldState s) {
        if (s.corePos == null || s.prelude || !s.phase.calm() || NightEvents.isActive()) return;
        long now = server.overworld().getGameTime();
        if (offender != null && now >= offendedUntil) {
            ServerPlayer p = server.getPlayerList().getPlayer(offender);
            offender = null;
            if (p != null && p.level() == server.overworld() && p.distanceToSqr(Vec3.atCenterOf(s.corePos)) < 30 * 30) Voices.say(server, Lines.INSTANCE.pick("joke.core.passed"), List.of(p), null);
        }
        for (ServerPlayer p : server.overworld().players()) {
            int wait = WHISPER_IN.getOrDefault(p.getUUID(), 15 * 60 + RANDOM.nextInt(20 * 60));
            if (wait > 0) {
                WHISPER_IN.put(p.getUUID(), wait - 1);
                continue;
            }
            // Never while it is serious.
            if (!p.isAlive() || p.isSpectator() || Rescue.isFallen(p.getUUID()) || p.getHealth() < p.getMaxHealth() * 0.6F || p.tickCount - p.getLastHurtByMobTimestamp() < 400
                    || p.tickCount - p.getLastHurtMobTimestamp() < 400 || Horde.around(server.overworld(), p, 24) > 0) continue;
            whisper(p, s);
            WHISPER_IN.put(p.getUUID(), 45 * 60 + RANDOM.nextInt(40 * 60));
        }
    }

    /** Preferably about something that is true. */
    static void whisper(ServerPlayer p, WorldState s) {
        int stones = p.getInventory().countItem(Items.COBBLESTONE) + p.getInventory().countItem(Items.COBBLED_DEEPSLATE);
        List<String> fit = new ArrayList<>();
        fit.add("any");
        if (stones >= 100) fit.add("stone");
        if (p.getFoodData().getFoodLevel() < 10) fit.add("food");
        if (p.serverLevel().isNight()) fit.add("night");
        if (Border.distToCenter(s, p.position()) > s.radius) fit.add("out");
        String key = "joke.dark." + fit.get(fit.size() == 1 ? 0 : 1 + RANDOM.nextInt(fit.size() - 1));
        Voices.say(p.server, Lines.INSTANCE.pick(key), List.of(p), Map.of("name", p.getGameProfile().getName(), "n", String.valueOf(stones)));
    }

    // ------------------------------------------------------------------ tests

    private static final String[] WORDS = {"folk.board.begin", "folk.board.done", "folk.board.read", "folk.board.empty", "folk.mud.begin", "folk.mud.done", "folk.mim.caught", "folk.mim.end",
            "folk.fun.word", "folk.fun.alive", "folk.fun.carrot", "folk.bed.a", "folk.bed.b", "folk.bed.c", "folk.sneeze", "joke.core.offended", "joke.core.flower", "joke.core.passed",
            "joke.dark.any", "joke.dark.stone", "joke.dark.food", "joke.dark.night", "joke.dark.out", "folk.end.other", "folk.chop.ask", "folk.chop.yes", "folk.chop.no", "folk.chop.walk", "folk.chop.end",
            "folk.din.ask", "folk.din.askall", "folk.din.yes", "folk.din.no", "folk.din.you", "folk.din.both", "folk.din.bye", "folk.fire.ask", "folk.fire.come", "folk.fire.tale"};

    /** For tests: lines that are asked for but not written. */
    public static List<String> missing() {
        List<String> out = new ArrayList<>();
        for (String k : WORDS) if (!Lines.INSTANCE.has(k)) out.add(k);
        for (String k : KNOWN) if (!Lines.INSTANCE.has("folk.end." + k)) out.add("folk.end." + k);
        return out;
    }

    public static void testNotes(WorldState s, String name) {
        data(s).remove("ends");
        int day = 2;
        for (String k : List.of("drown", "mob", "starve", "lava", "inWall", "cactus", "fall")) note(s, name, k, day += 1);
    }

    /** The scene of the funeral at a given place, whoever is alive takes part. */
    public static boolean testFuneral(ServerLevel level, ServerPlayer p, Vec3 at) {
        endFuneral();
        List<Warmling> who = free(at, 64);
        return who.size() >= 3 && mournAt(level, who, p, at);
    }

    public static String testState() {
        return "funeral " + stage + " with " + CROWD.size() + ", mimic " + (mimic != null);
    }

    public static boolean testMimic(ServerLevel level, ServerPlayer p) {
        List<Warmling> who = free(p.position(), 64);
        if (who.isEmpty()) return false;
        startMimic(level, who.get(0), p);
        return true;
    }

    private Capers() {}
}
