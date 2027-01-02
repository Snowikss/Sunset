package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.StoolEntity;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** SPOILERS. What a Keeper and the neighbours do side by side: a tree, an evening at the fire, a dinner. A no is always fine. */
public final class Together {
    private static final Random RANDOM = new Random();

    static void clear() {
        endChop();
        asker = null;
        askedFor = null;
        called = null;
        FED.clear();
        bearer = null;
        stool = null;
        for (StoolEntity e : STOOLS) e.over = true;
        STOOLS.clear();
        INVITED.clear();
        REFUSED.clear();
    }

    static boolean has(Warmling w) {
        return w == helper || w == asker || w == bearer;
    }

    private static Warmling nearest(Vec3 at, double dist) {
        Warmling best = null;
        double b = dist * dist;
        for (Warmling w : Settlers.ALIVE) if (Friends.free(w) && w.distanceToSqr(at) < b) {
            b = w.distanceToSqr(at);
            best = w;
        }
        return best;
    }

    private static boolean here(ServerLevel level, ServerPlayer p) {
        return p != null && !p.hasDisconnected() && p.isAlive() && !p.isSpectator() && p.level() == level && !Rescue.isFallen(p.getUUID());
    }

    private static boolean home(WorldState s, Vec3 at) {
        return Border.distToCenter(s, at) < CoreManager.safeRadius(s, s.radius);
    }

    static void everySecond(ServerLevel level, WorldState s, boolean calm, BlockPos circle) {
        fire(level, s, circle);
        if (!calm) {
            endChop();
            if (asker != null) asker.setChoice(Warmling.NOTHING);
            asker = null;
            return;
        }
        chop(level, s);
        dinner(level, s);
    }

    /** A plate over its head was pressed, or it was touched, which means yes. */
    static boolean answer(ServerPlayer p, Warmling w, boolean yes) {
        if (w == helper && chop == ASKS && p.getUUID().equals(lumberjack)) {
            w.setChoice(Warmling.NOTHING);
            Settlers.say(w, yes ? "folk.chop.yes" : "folk.chop.no", 2, p);
            SettlerSounds.happy(w, 0.5F);
            if (yes) {
                chop = HELPS;
                chopLeft = 90;
                taken = 0;
            } else {
                REFUSED.put(p.getUUID(), p.serverLevel().getGameTime() + 20 * 60 * 20);
                endChop();
            }
            return true;
        }
        if (w == asker && w.choice() == Warmling.EAT_WITH_US && guests(p.serverLevel()).contains(p)) {
            w.setChoice(Warmling.NOTHING);
            w.setMood(yes ? Warmling.JOY : Warmling.CALM, 50);
            Settlers.say(w, yes ? "folk.din.yes" : "folk.din.no", 2, p);
            if (yes) for (ServerPlayer g : guests(p.serverLevel())) Household.honour(g);
            w.errand = 3;
            asker = null;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ a tree

    private static final int RUNS = 0, ASKS = 1, HELPS = 2, MOST = 12;
    private static Warmling helper;
    private static UUID lumberjack;
    private static int chop, chopLeft, taken;
    private static BlockPos foot;
    private static final List<BlockPos> TREE = new ArrayList<>();
    /** Not before this time does anybody ask again. */
    private static final Map<UUID, Long> REFUSED = new HashMap<>();

    /** A Keeper cuts a log. Called while it still stands. */
    static void chopped(ServerPlayer p, BlockPos pos, BlockState b) {
        if (!b.is(BlockTags.LOGS) || p.isCreative()) return;
        ServerLevel level = p.serverLevel();
        WorldState s = WorldState.get(p.server);
        if (s.corePos == null || s.prelude || !s.phase.calm() || level != p.server.overworld() || helper != null && !p.getUUID().equals(lumberjack)) return;
        boolean wanted = helper != null;
        if (!wanted && (REFUSED.getOrDefault(p.getUUID(), 0L) > level.getGameTime() || !home(s, p.position()))) return;
        if (wanted && TREE.remove(pos)) return;
        List<BlockPos> tree = WildBlocks.tree(level, pos);
        if (tree == null || tree.size() < 3) return;
        if (!wanted) {
            Warmling w = nearest(p.position(), 28);
            if (w == null || RANDOM.nextInt(2) == 0) return;
            helper = w;
            lumberjack = p.getUUID();
            chop = RUNS;
            chopLeft = 15;
            w.errand = 3;
        }
        plan(tree, pos);
    }

    private static void plan(List<BlockPos> tree, BlockPos cut) {
        TREE.clear();
        TREE.addAll(tree);
        foot = TREE.get(0);
        for (BlockPos q : TREE) if (q.getY() < foot.getY()) foot = q;
        TREE.remove(cut);
    }

    private static void endChop() {
        if (helper != null && !helper.isRemoved()) {
            helper.setChoice(Warmling.NOTHING);
            helper.setMood(Warmling.CALM, 0);
        }
        helper = null;
        lumberjack = null;
        TREE.clear();
    }

    private static void chop(ServerLevel level, WorldState s) {
        if (helper == null) return;
        Warmling w = helper;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(lumberjack);
        if (w.isRemoved() || w.sulk > 0 || w.isArmed() || !here(level, p) || p.distanceToSqr(w) > 40 * 40 || !home(s, p.position())) {
            endChop();
            return;
        }
        w.errand = 3;
        if (chop < HELPS) {
            w.lookFor(p.getEyePosition(), 30);
            if (chop == RUNS) {
                if (w.distanceToSqr(p) > 3 * 3 && --chopLeft > 0) {
                    Settlers.walk(w, p.position(), 1.7);
                    return;
                }
                if (w.distanceToSqr(p) > 6 * 6) {
                    endChop();
                    return;
                }
                w.getNavigation().stop();
                chop = ASKS;
                chopLeft = 20;
                w.setChoice(Warmling.HELP);
                w.setMood(Warmling.WAIT, 20 * 20);
                Settlers.say(w, "folk.chop.ask", 2, p);
                return;
            }
            if (w.distanceToSqr(p) > 5 * 5) Settlers.walk(w, p.position(), 1.5);
            if (--chopLeft <= 0) {
                REFUSED.put(p.getUUID(), level.getGameTime() + 20 * 60 * 10);
                endChop();
            }
            return;
        }
        if (--chopLeft <= 0 || taken >= MOST) {
            REFUSED.put(p.getUUID(), level.getGameTime() + 20 * 60 * 8);
            if (taken > 0) Friends.warm(s, p.getUUID(), 3);
            endChop();
            w.errand = 4;
            w.lookFor(p.getEyePosition(), 80);
            w.setMood(Warmling.JOY, 70);
            Settlers.say(w, "folk.chop.end", 2, p);
            return;
        }
        TREE.removeIf(q -> !level.isLoaded(q) || !level.getBlockState(q).is(BlockTags.LOGS));
        if (TREE.isEmpty()) {
            w.lookFor(p.getEyePosition(), 30);
            if (w.distanceToSqr(p) > 4 * 4) Settlers.walk(w, p.position(), 1.6);
            else if (RANDOM.nextInt(12) == 0) Settlers.say(w, "folk.chop.walk", 1, p);
            return;
        }
        double dx = foot.getX() + 0.5 - w.getX(), dz = foot.getZ() + 0.5 - w.getZ();
        if (dx * dx + dz * dz > 2.2 * 2.2) {
            Settlers.walk(w, Vec3.atBottomCenterOf(foot), 1.6);
            return;
        }
        w.getNavigation().stop();
        w.lookFor(Vec3.atCenterOf(foot).add(0, 0.3, 0), 30);
        w.setYBodyRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90);
        w.setMood(Warmling.BUILD, 30);
        w.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, foot, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.7F, 1.3F);
        level.sendParticles(ParticleTypes.CRIT, foot.getX() + 0.5, w.getY() + 0.6, foot.getZ() + 0.5, 3, 0.4, 0.2, 0.4, 0.02);
        if (chopLeft % 3 != 0) return;
        // From the top down, so that nothing is left hanging for the Keeper. It falls beside the trunk.
        BlockPos q = TREE.get(0);
        for (BlockPos o : TREE) if (o.getY() > q.getY()) q = o;
        TREE.remove(q);
        BlockState log = level.getBlockState(q);
        level.levelEvent(2001, q, net.minecraft.world.level.block.Block.getId(log));
        level.removeBlock(q, false);
        for (var drop : net.minecraft.world.level.block.Block.getDrops(log, level, q, null)) net.minecraft.world.level.block.Block.popResource(level, w.blockPosition(), drop);
        taken++;
    }

    // ------------------------------------------------------------------ an evening at the fire

    private static final List<StoolEntity> STOOLS = new ArrayList<>();
    private static final Map<UUID, Long> INVITED = new HashMap<>();
    private static Warmling bearer;
    private static StoolEntity stool;
    private static Vec3 spot;
    private static UUID guest;

    private static void fire(ServerLevel level, WorldState s, BlockPos circle) {
        STOOLS.removeIf(StoolEntity::isRemoved);
        if (circle == null) {
            for (StoolEntity e : STOOLS) e.over = true;
            if (stool != null && stool.carrier() != null) stool.discard();
            stool = null;
            bearer = null;
            return;
        }
        Vec3 c = Vec3.atCenterOf(circle);
        long day = level.getDayTime() / 24000 + 1, sec = level.getGameTime() / 20;
        if (bearer != null) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(guest);
            if (bearer.isRemoved() || stool.isRemoved() || !here(level, p)) {
                stool.discard();
                bearer = null;
                stool = null;
            } else {
                bearer.errand = 3;
                bearer.lookFor(spot, 30);
                double dx = bearer.getX() - spot.x, dz = bearer.getZ() - spot.z;
                if (dx * dx + dz * dz > 1.5 && stool.tickCount < 240) Settlers.walk(bearer, spot, 1.4);
                else {
                    bearer.getNavigation().stop();
                    stool.put(spot, (float) Math.toDegrees(Math.atan2(c.z - spot.z, c.x - spot.x)) - 90);
                    Settlers.say(bearer, "folk.fire.come", 2, p);
                    bearer.setMood(Warmling.JOY, 40);
                    STOOLS.add(stool);
                    bearer = null;
                    stool = null;
                }
            }
        }
        for (ServerPlayer p : level.players()) {
            if (!here(level, p)) continue;
            if (p.getVehicle() instanceof StoolEntity) {
                if (p.distanceToSqr(c) > 6 * 6) continue;
                if (sec % 5 == 0) {
                    PlayerRecord r = s.player(p.getUUID());
                    if (r.concern > 0) {
                        r.concern = Math.max(0, r.concern - 0.5);
                        s.setDirty();
                    }
                }
                if (sec % 23 == 0) {
                    List<Warmling> by = new ArrayList<>();
                    for (Warmling w : Settlers.ALIVE) if (w != null && !w.isRemoved() && w.mood() == Warmling.SIT && w.speechLeft == 0 && w.distanceToSqr(p) < 64) by.add(w);
                    if (!by.isEmpty()) Settlers.say(by.get(RANDOM.nextInt(by.size())), "folk.fire.tale", 1, p);
                }
                continue;
            }
            if (bearer != null || p.isPassenger() || p.distanceToSqr(c) > 9 * 9 || INVITED.getOrDefault(p.getUUID(), 0L) == day) continue;
            Warmling w = null;
            for (Warmling o : Settlers.ALIVE) if (Friends.free(o) && o.distanceToSqr(c) < 12 * 12 && (w == null || o.distanceToSqr(p) < w.distanceToSqr(p))) w = o;
            Vec3 at = w == null ? null : place(level, circle, p);
            StoolEntity e = at == null ? null : ModEntities.STOOL.get().create(level);
            if (e == null) continue;
            INVITED.put(p.getUUID(), day);
            guest = p.getUUID();
            spot = at;
            bearer = w;
            stool = e;
            w.setMood(Warmling.CALM, 0);
            w.stopHop();
            w.errand = 3;
            e.carry(w);
            level.addFreshEntity(e);
            Settlers.say(w, "folk.fire.ask", 2, p);
        }
    }

    /** In the ring round the fire, on the side of the guest, between those who sit there. */
    private static Vec3 place(ServerLevel level, BlockPos circle, ServerPlayer p) {
        double base = Math.atan2(p.getZ() - circle.getZ() - 0.5, p.getX() - circle.getX() - 0.5);
        for (double r : new double[]{2.9, 3.6, 4.3}) for (int i = 0; i < 12; i++) {
            double a = base + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.35;
            BlockPos q = BlockPos.containing(circle.getX() + 0.5 + Math.cos(a) * r, circle.getY(), circle.getZ() + 0.5 + Math.sin(a) * r);
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos o = q.above(dy);
                if (!Guests.free(level, o) || !level.getFluidState(o).isEmpty() || !level.getBlockState(o.below()).isFaceSturdy(level, o.below(), Direction.UP)) continue;
                Vec3 at = Vec3.atBottomCenterOf(o);
                if (!level.getEntitiesOfClass(Warmling.class, new AABB(at, at).inflate(0.6, 1, 0.6)).isEmpty() || !level.getEntitiesOfClass(StoolEntity.class, new AABB(at, at).inflate(0.5, 1, 0.5)).isEmpty()) continue;
                return at;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ dinner

    private static Warmling asker;
    private static UUID askedFor;
    private static BlockPos called;
    private static int askLeft;
    private static final Set<UUID> FED = new HashSet<>();

    /** Somebody is on the way to a guest, or waits for an answer: the pot can stand a little longer. */
    static boolean asking() {
        return asker != null;
    }

    private static List<ServerPlayer> guests(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        ServerPlayer first = askedFor == null ? null : level.getServer().getPlayerList().getPlayer(askedFor);
        if (!here(level, first)) return out;
        out.add(first);
        for (ServerPlayer p : level.players()) if (p != first && out.size() < 4 && here(level, p) && p.distanceToSqr(first) < 12 * 12) out.add(p);
        return out;
    }

    private static void dinner(ServerLevel level, WorldState s) {
        BlockPos pot = Household.hearth();
        if (pot == null) {
            called = null;
            thanks(level, s);
        }
        if (asker == null) {
            if (pot == null || pot.equals(called) || !Household.cooking()) return;
            called = pot;
            if (RANDOM.nextInt(2) == 0) return;
            invite(level, s, pot);
            return;
        }
        Warmling w = asker;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(askedFor);
        if (w.isRemoved() || w.sulk > 0 || w.isArmed() || !here(level, p) || pot == null || --askLeft <= 0) {
            w.setChoice(Warmling.NOTHING);
            asker = null;
            return;
        }
        w.errand = 3;
        w.lookFor(p.getEyePosition(), 30);
        if (w.choice() == Warmling.EAT_WITH_US) {
            if (w.distanceToSqr(p) > 5 * 5) Settlers.walk(w, p.position(), 1.6);
            return;
        }
        if (w.distanceToSqr(p) > 3.2 * 3.2) {
            Settlers.walk(w, p.position(), 1.9);
            return;
        }
        w.getNavigation().stop();
        w.setChoice(Warmling.EAT_WITH_US);
        w.setMood(Warmling.WAIT, 20 * 15);
        askLeft = 15;
        Settlers.say(w, guests(level).size() > 1 ? "folk.din.askall" : "folk.din.ask", 2, p);
    }

    private static boolean invite(ServerLevel level, WorldState s, BlockPos pot) {
        ServerPlayer p = null;
        for (ServerPlayer o : level.players()) {
            if (here(level, o) && !o.isPassenger() && !o.isSleeping() && home(s, o.position()) && o.distanceToSqr(Vec3.atCenterOf(pot)) < 48 * 48
                    && (p == null || o.distanceToSqr(Vec3.atCenterOf(pot)) < p.distanceToSqr(Vec3.atCenterOf(pot)))) p = o;
        }
        Warmling w = p == null ? null : nearest(p.position(), 60);
        if (w == null) return false;
        asker = w;
        askedFor = p.getUUID();
        askLeft = 20;
        w.errand = 3;
        return true;
    }

    /** An invited guest has sat down. */
    static void fed(ServerPlayer p) {
        FED.add(p.getUUID());
    }

    /** The plates are empty. */
    private static void thanks(ServerLevel level, WorldState s) {
        if (FED.isEmpty()) return;
        for (UUID id : FED) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (!here(level, p)) continue;
            Friends.warm(s, id, 4);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 120, 0, false, false, true));
            Warmling w = nearest(p.position(), 16);
            if (w == null) continue;
            w.lookFor(p.getEyePosition(), 80);
            Settlers.say(w, "folk.din.bye", 2, p);
        }
        FED.clear();
    }

    // ------------------------------------------------------------------ seats

    /** Somebody already sits there. */
    static boolean taken(ServerLevel level, Vec3 seat) {
        for (StoolEntity e : level.getEntitiesOfClass(StoolEntity.class, new AABB(seat, seat).inflate(0.6))) if (e.isVehicle()) return true;
        return false;
    }

    /** A Keeper sits down on a stump or a bench of the village. */
    static boolean sitDown(ServerPlayer p, BlockPos pos, BlockState b) {
        ServerLevel level = p.serverLevel();
        Vec3 seat = new Vec3(pos.getX() + 0.5, pos.getY() + 5 / 16.0, pos.getZ() + 0.5);
        if (taken(level, seat) || p.distanceToSqr(seat) > 9) return false;
        for (Warmling w : level.getEntitiesOfClass(Warmling.class, new AABB(seat, seat).inflate(0.35, 0.6, 0.35))) if (w.mood() == Warmling.SIT || w.mood() == Warmling.EAT) return false;
        StoolEntity e = ModEntities.STOOL.get().create(level);
        if (e == null) return false;
        e.setShape(StoolEntity.SEAT_ONLY);
        e.put(seat, p.getYRot());
        level.addFreshEntity(e);
        return p.startRiding(e);
    }

    // ------------------------------------------------------------------ tests

    /** The invitation itself, for the pictures: the plates over its head. */
    public static boolean testInvite(ServerPlayer p) {
        Warmling w = nearest(p.position(), 60);
        if (w == null) return false;
        asker = w;
        askedFor = p.getUUID();
        askLeft = 15;
        w.errand = 20;
        w.setChoice(Warmling.EAT_WITH_US);
        w.setMood(Warmling.WAIT, 300);
        Settlers.say(w, "folk.din.ask", 2, p);
        return true;
    }

    public static boolean testAnswer(ServerPlayer p) {
        return asker != null && answer(p, asker, true);
    }

    private Together() {}
}
