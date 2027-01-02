package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.client.model.WispFace;
import com.snowikss.fadedworld.client.model.WispHue;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.EmberWisp;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * How the small light behaves by itself: it watches its Keeper work, takes part in a fight, feels a lair and finds
 * itself something to do in quiet moments. It never stays between the Keeper's eyes and what they work on or fight.
 */
public final class WispMoods {
    private static final Random RANDOM = new Random();
    /** Ticks after the last blow while the Keeper still counts as working or fighting. */
    private static final int WORK = 50, FIGHT = 70;
    /** Digging: so long by the block, then so long at its own business. */
    private static final int VISIT = 70, AWAY = 110;

    /** Ticks of a Keeper standing still: then it is bored, then it falls asleep. */
    private static final int BORING = 700, SLEEPY = 1500;

    private enum Idle { SHOULDER, INSPECT, WATCH, LOOP, STARE }

    /** What is on its mind. Lives as long as the light itself. */
    public static final class Mind {
        BlockPos work;
        boolean wood;
        int workUntil = -1, workFrom, side = 1, hop, dodgeUntil;
        LivingEntity foe;
        int foeUntil = -1, foeFrom, foeCried = -1000;
        Vec3 lair;
        double lairHeard = Double.MAX_VALUE;
        final Set<BlockPos> lairsTold = new HashSet<>();
        Idle idle = Idle.SHOULDER;
        int idleUntil;
        Vec3 spot, spotLook;
        /** Ores it has already told of, so that it does not repeat itself. */
        final java.util.ArrayDeque<BlockPos> told = new java.util.ArrayDeque<>();
        LivingEntity friend;
        /** Whom its Keeper looks at or talks to, and until when it keeps aside for them. */
        LivingEntity company;
        int companyUntil = -1;
        double angle = Double.NaN;
        /** Where its Keeper was a tick ago and how fast they go, blocks a tick. */
        Vec3 step;
        double stride;
        /** Ticks its Keeper has not stirred. */
        public int still;
        private float yaw;
        /** A passing feeling and until when it lasts. */
        private int moment, momentUntil = -1;
        /** Being stroked: how it answers, until when, how often lately. */
        private int petKind = -1, petUntil = -1, petFrom, pets;
        /** Until when it burns low for the hand. */
        private int softUntil = -1;
        /** 0..1, how much the Darkness around frightens it; when it last told of it. */
        double fear;
        private int fearTold = -10000;
        /** A small scene of its own: where it is then, until when. */
        private Vec3 stage;
        private int stageUntil = -1, jealousAt = -10000;
        /** It stayed at the Wall, its Keeper is out there. */
        boolean away;
        /** In a fight: it hangs at the side of the foe, not behind the Keeper's back; until when that is settled. */
        boolean flank;
        int flankUntil = -1;
        /** Since when it is running at the foe, -1 when it is not. */
        int ramFrom = -1;
        /** When it last asked not to go there, last pushed, and when it will next beg to go out. */
        private int asked = -10000, pushed = -10000, begAt = -1;
        /** 0..1, how strongly it feels a lair right now. */
        public float scent;
    }

    // ------------------------------------------------------------------ what happens to its Keeper

    /** The Keeper struck a block. */
    public static void struck(ServerPlayer p, BlockPos at) {
        EmberWisp w = Companions.wispOf(p);
        if (w == null) return;
        Mind m = w.mind;
        int t = w.tickCount;
        BlockState s = p.level().getBlockState(at);
        if (t > m.workUntil || m.wood != s.is(BlockTags.LOGS)) m.workFrom = t;
        else if (s.is(Tags.Blocks.ORES) && !at.equals(m.work)) m.workFrom = t; // ore is always worth a look
        m.work = at.immutable();
        m.wood = s.is(BlockTags.LOGS);
        m.workUntil = t + WORK;
    }

    /** The block gave way. */
    public static void broke(ServerPlayer p, BlockPos at, boolean ore) {
        EmberWisp w = Companions.wispOf(p);
        if (w == null || !at.equals(w.mind.work)) return;
        w.mind.hop = ore ? 24 : 10;
        if (ore) {
            w.chirp(1.6F);
            moment(w, WispFace.PROUD, 40);
        }
    }

    /** The Keeper was hurt by somebody, or hurts somebody. */
    public static void fight(ServerPlayer p, LivingEntity foe) {
        EmberWisp w = Companions.wispOf(p);
        if (w == null || foe == p || foe instanceof Player) return;
        Mind m = w.mind;
        if (w.tickCount > m.foeUntil || m.foe != foe) m.foeFrom = w.tickCount;
        m.foe = foe;
        m.foeUntil = w.tickCount + FIGHT;
        if (w.tickCount - m.foeCried > 160) {
            m.foeCried = w.tickCount;
            w.chirp(0.7F);
        }
    }

    /** Shows a feeling for a while, over whatever else is on its mind. */
    static void moment(EmberWisp w, int feeling, int ticks) {
        w.mind.moment = feeling;
        w.mind.momentUntil = w.tickCount + ticks;
    }

    /** A hand held out to it: it comes up to the face and answers, each time in another way. Too much of it, and it sulks. */
    static final int HOT = 0, SOFT = 1, MITT = 2;

    /** @param how HOT: it does not know yet how to burn low, and the hand springs back; SOFT: it burns low for the hand; MITT: no need to */
    static boolean pet(EmberWisp w, ServerPlayer p, int how) {
        Mind m = w.mind;
        int t = w.tickCount;
        if (t < m.petFrom + 8) return false;      // one click may come twice
        if (how == HOT) {
            burn(w, p);
            return true;
        }
        m.pets = t - m.petFrom < 70 ? m.pets + 1 : 1;
        m.petFrom = t;
        m.petUntil = t + 44;
        m.still = 0;
        ServerLevel l = p.serverLevel();
        double x = w.getX(), y = w.getY() + 0.3, z = w.getZ();
        String text;
        if (m.pets > 5) {
            m.petKind = 4;
            moment(w, WispFace.BORED, 60);
            w.chirp(0.6F);
            l.sendParticles(ParticleTypes.SMOKE, x, y, z, 10, 0.08, 0.08, 0.08, 0.02);
            text = "Огонёк отвернулся. Хватит уже.";
        } else {
            m.petKind = (m.petKind + 1) % 4;
            switch (m.petKind) {
                case 0 -> {
                    moment(w, WispFace.JOY, 44);
                    w.chirp(1.6F);
                    l.sendParticles(ParticleTypes.HEART, x, y + 0.15, z, 3, 0.2, 0.1, 0.2, 0);
                    text = "Огонёк жмётся к ладони.";
                }
                case 1 -> {
                    moment(w, WispFace.JOY, 44);
                    w.chirp(1.9F);
                    l.sendParticles(ParticleTypes.FLAME, x, y, z, 12, 0.1, 0.1, 0.1, 0.03);
                    text = "Огонёк крутится от радости.";
                }
                case 2 -> {
                    moment(w, WispFace.FRIGHT, 24);
                    w.chirp(1.2F);
                    l.sendParticles(ParticleTypes.LAVA, x, y, z, 5, 0.05, 0.05, 0.05, 0);
                    l.sendParticles(ParticleTypes.SMOKE, x, y, z, 8, 0.08, 0.08, 0.08, 0.03);
                    text = "Огонёк чихнул искрами.";
                }
                default -> {
                    moment(w, WispFace.PROUD, 44);
                    w.chirp(1.4F);
                    l.sendParticles(ParticleTypes.END_ROD, x, y, z, 10, 0.12, 0.12, 0.12, 0.03);
                    text = "Огонёк раздулся от важности.";
                }
            }
        }
        if (how == SOFT && m.petKind != 4) m.softUntil = m.petUntil;
        p.displayClientMessage(Component.literal(text).withStyle(m.petKind == 4 ? ChatFormatting.GRAY : ChatFormatting.GOLD), true);
        return m.petKind != 4;
    }

    /** Too hot: the hand springs back by itself, nobody is hurt, and it is sorry. */
    private static void burn(EmberWisp w, ServerPlayer p) {
        Mind m = w.mind;
        int t = w.tickCount;
        m.petFrom = t;
        m.petKind = 5;
        m.petUntil = t + 40;
        m.still = 0;
        moment(w, WispFace.FRIGHT, 30);
        w.chirp(0.8F);
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.LAVA, w.getX(), w.getY() + 0.3, w.getZ(), 3, 0.05, 0.05, 0.05, 0);
        l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.3, w.getZ(), 6, 0.08, 0.08, 0.08, 0.02);
        l.playSound(null, w.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.25F, 1.9F);
        p.connection.send(new ClientboundHurtAnimationPacket(p.getId(), 0));
        String[] texts = {"Горячо! Рука сама отдёрнулась.", "Ай. Огонёк виновато прижал пламя.", "Жжётся. Но он очень старается гореть тише."};
        p.displayClientMessage(Component.literal(texts[RANDOM.nextInt(texts.length)]).withStyle(ChatFormatting.YELLOW), true);
    }

    /** Before the Keeper's eyes, a little under the crosshair, so that the answer is seen. */
    private static Vec3 petted(EmberWisp w, ServerPlayer p) {
        Mind m = w.mind;
        int t = w.tickCount - m.petFrom;
        Vec3 look = p.getViewVector(1), side = new Vec3(-look.z, 0, look.x).normalize();
        Vec3 at = p.getEyePosition().add(look.scale(m.petKind == 0 ? 1.15 : 1.45)).add(0, -0.32, 0);
        w.lookAt(m.petKind == 4 ? w.position().add(look.scale(4)) : null);
        return switch (m.petKind) {
            case 0 -> at.add(side.scale(Math.sin(t * 0.45) * 0.10));
            case 1 -> at.add(side.scale(Math.cos(t * 0.5) * 0.35)).add(0, Math.sin(t * 0.5) * 0.18, 0);
            case 2 -> at.add(look.scale(t < 8 ? 0.35 : 0));
            case 4 -> at.add(side.scale(0.5));
            case 5 -> at.add(look.scale(Math.min(0.7, t * 0.12))).add(side.scale(Math.sin(t * 1.4) * 0.03)); // backs away and trembles
            default -> at.add(0, 0.06, 0);
        };
    }

    /** Its Keeper was hurt. */
    public static void hurt(ServerPlayer p) {
        EmberWisp w = Companions.wispOf(p);
        if (w == null) return;
        w.mind.still = 0;
        moment(w, WispFace.FRIGHT, 16);
    }

    /** What its face shows now. */
    static int feeling(EmberWisp w, ServerPlayer p, boolean errand) {
        Mind m = w.mind;
        int t = w.tickCount;
        if (t < m.momentUntil) return m.moment;
        if (errand) return !w.carried().isEmpty() || w.pointTicks > 0 && w.pointOre ? WispFace.PROUD : WispFace.CURIOUS;
        if (w.mood() == EmberWisp.FIGHT) return p.getHealth() < p.getMaxHealth() * 0.3F ? WispFace.FRIGHT : WispFace.ANGER;
        if (t <= m.workUntil) return m.hop > 0 ? WispFace.JOY : WispFace.CURIOUS;
        if (w.loopTicks > 0) return WispFace.JOY;
        if (m.scent > 0.2F && m.lair != null) return m.lair.distanceTo(p.position()) < 14 ? WispFace.FRIGHT : WispFace.DREAD;
        if (w.lookTicks > 10) return WispFace.JOY;
        if (m.fear > 0.3) return t % 160 < 30 ? WispFace.FRIGHT : WispFace.DREAD;
        if (Companions.tired(p) > 70) return WispFace.BORED;
        if (m.still > SLEEPY) return WispFace.SLEEP;
        if (m.still > BORING) return WispFace.BORED;
        return switch (m.idle) {
            case INSPECT, WATCH -> WispFace.CURIOUS;
            case LOOP, STARE -> WispFace.JOY;
            default -> WispFace.CALM;
        };
    }

    /** A blow meant for something behind it: it slips aside and does not stand in the way for a while. */
    public static void dodge(EmberWisp w) {
        w.mind.dodgeUntil = w.tickCount + 60;
        w.mind.side = -w.mind.side;
        w.mind.idle = Idle.SHOULDER;
        w.mind.idleUntil = w.tickCount + 60;
        moment(w, WispFace.FRIGHT, 14);
    }

    // ------------------------------------------------------------------ every tick

    /** Its own wishes, when it has no errand. Null when it only follows: then the caller decides. */
    static Vec3 wish(EmberWisp w, ServerPlayer p, ServerLevel l, boolean lookedAt) {
        Mind m = w.mind;
        int t = w.tickCount;
        m.stride += ((m.step == null ? 0 : Math.min(1, m.step.distanceTo(p.position()))) - m.stride) * 0.3;
        m.step = p.position();
        boolean stirred = m.stride > 0.02 || Math.abs(Mth.wrapDegrees(p.getYRot() - m.yaw)) > 1 || p.swinging || t <= m.foeUntil || m.scent > 0.2F;
        m.yaw = p.getYRot();
        if (stirred && m.still > SLEEPY) {      // woken up
            moment(w, WispFace.FRIGHT, 14);
            w.chirp(1.7F);
        }
        m.still = stirred ? 0 : m.still + 1;
        if (t % 20 == 3) smell(w, p, l);
        if (t % 20 == 9) dread(w, p, l);
        if (t % 10 == 5 && t > m.foeUntil - 15) notice(w, p, l);
        if (m.hop > 0) m.hop--;
        scent(w, t);

        if (m.ramFrom >= 0 && (t > m.foeUntil || m.foe == null || !m.foe.isAlive())) m.ramFrom = -1;
        if (t <= m.foeUntil) {
            if (m.foe != null && !m.foe.isAlive()) {
                m.foe = null;
                m.foeUntil = t;
                if (p.getHealth() < p.getMaxHealth() * 0.35F) faint(w, p, l);
                else {
                    w.loopTicks = 30;
                    w.chirp(1.5F);
                }
            } else if (m.foe != null && m.foe.level() == l && m.foe.distanceToSqr(p) < 16 * 16) {
                w.setMood(EmberWisp.FIGHT);
                w.lookAt(m.foe.getEyePosition());
                return fighting(w, p, l);
            }
        }
        // A hard block takes long, and only its first blow is told of.
        if (t <= m.workUntil && p.swinging && !l.getBlockState(m.work).isAir()) m.workUntil = Math.max(m.workUntil, t + 15);
        boolean working = t <= m.workUntil && m.work != null && p.getEyePosition().distanceToSqr(Vec3.atCenterOf(m.work)) < 49;
        if (working) {
            w.setMood(EmberWisp.WORK);
            if (w.loopTicks > 0) {     // no dancing before the eyes of someone at work
                m.hop = Math.max(m.hop, Math.min(24, w.loopTicks));
                w.loopTicks = 0;
            }
            if (m.wood) return chopping(w, p, l);
            int turn = (t - m.workFrom) % (VISIT + AWAY);
            if (turn < VISIT || m.hop > 12) return digging(w, p, l, turn);
            w.lookAt(turn % 60 < 42 ? Vec3.atCenterOf(m.work) : null);
            return shoulder(w, p, 1.35, -0.05);
        }
        w.setMood(t < m.dodgeUntil ? EmberWisp.WORK : EmberWisp.CALM);
        if (t < m.petUntil && t >= m.dodgeUntil) return petted(w, p);
        if (t < m.stageUntil && m.stage != null && m.stage.distanceToSqr(p.position()) < 64) {
            w.loopTicks = 0;
            if (t == m.stageUntil - 1 && m.moment == WispFace.SLEEP) {       // comes round and remembers where it is
                moment(w, WispFace.FRIGHT, 24);
                w.chirp(1.8F);
            }
            return m.stage;
        }
        if (t % 3 == 0) meet(w, p, l);
        if (t < m.companyUntil && m.company.isAlive()) {
            if (w.loopTicks > 0) w.loopTicks--;
            return aside(w, p, l);
        }
        if (w.loopTicks > 0) {
            w.loopTicks--;
            w.lookAt(null);
            return ring(p, t * 0.22, 0.95, 0.25 + Math.sin(t * 0.11) * 0.15);
        }
        if (lookedAt && t >= m.dodgeUntil) {
            w.lookAt(null);
            return null;
        }
        if (m.scent > 0.2F) return drawn(w, p);
        Vec3 own = longing(w, p, l);
        if (own != null) return own;
        if (m.fear > 0.3) return afraid(w, p);
        return idle(w, p, l);
    }

    /** How fast it goes there: calm when near, never left behind. */
    static double pace(EmberWisp w, Vec3 target) {
        double d = w.position().distanceTo(target);
        if (w.mind.ramFrom >= 0) return w.tickCount - w.mind.ramFrom < WINDUP ? 0.35 : 0.55;
        return w.mood() == EmberWisp.FIGHT || w.tickCount < w.mind.petUntil ? 0.3 : Mth.clamp(0.09 + 0.035 * d, 0.1, 0.3);
    }

    // ------------------------------------------------------------------ company

    /** Notices whom the Keeper looks at. The light itself does not hide them. */
    private static void meet(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getViewVector(1).scale(7));
        LivingEntity near = null;
        for (LivingEntity o : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(7), o -> o != w && o != p && o.isAlive() && !o.isInvisible() && !o.isSpectator())) {
            if (o.getBoundingBox().inflate(0.3).clip(eye, far).isPresent() && p.hasLineOfSight(o) && (near == null || o.distanceToSqr(p) < near.distanceToSqr(p))) near = o;
        }
        if (near == null) return;
        if (w.tickCount >= m.companyUntil) {
            // To the side where it already is.
            Vec3 way = flat(near.position().subtract(p.position()), p), me = w.position().subtract(p.position());
            m.side = way.x * me.z - way.z * me.x < 0 ? -1 : 1;
        }
        m.company = near;
        m.companyUntil = w.tickCount + 40;
        next(m, Idle.SHOULDER, w.tickCount + 60);
    }

    /** At the edge of the Keeper's sight, turned to the one they talk to. */
    private static Vec3 aside(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        int t = w.tickCount;
        w.lookAt(t % 90 < 70 ? m.company.getEyePosition() : null);
        Vec3 way = flat(m.company.position().subtract(p.position()), p);
        double ahead = Math.atan2(way.z, way.x), low = -0.05 + Math.sin(t * 0.11) * 0.06;
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? m.side : -m.side;
            Vec3 q = ring(p, ahead + s * 0.87, 1.35, low);
            if (free(l, q)) {
                m.side = s;
                m.angle = ahead + s * 0.87;
                return q;
            }
        }
        return ring(p, ahead + m.side * 1.4, 0.7, low);
    }

    /** Never inside another creature: moves the wished place out to its side. */
    static Vec3 apart(EmberWisp w, ServerPlayer p, ServerLevel l, Vec3 q) {
        for (LivingEntity o : l.getEntitiesOfClass(LivingEntity.class, new AABB(q, q).inflate(1.5), o -> o != w && o != p && o.isAlive() && !o.isSpectator())) {
            AABB b = o.getBoundingBox();
            double r = o.getBbWidth() / 2 + 0.5;
            if (q.y > b.maxY + 0.1 || q.y < b.minY - 0.6) continue;
            Vec3 off = new Vec3(q.x - o.getX(), 0, q.z - o.getZ());
            if (off.lengthSqr() >= r * r) continue;
            off = off.lengthSqr() < 0.0025 ? flat(p.position().subtract(o.position()), p).yRot(1.4F) : off.normalize();
            q = new Vec3(o.getX() + off.x * r, q.y, o.getZ() + off.z * r);
        }
        return q;
    }

    // ------------------------------------------------------------------ work

    /** Close by the block, at its side, with its face to the work. */
    private static Vec3 digging(EmberWisp w, ServerPlayer p, ServerLevel l, int turn) {
        Mind m = w.mind;
        Vec3 block = Vec3.atCenterOf(m.work), eye = p.getEyePosition();
        w.lookAt(turn > 45 && turn < 60 ? eye : block);
        Vec3 fwd = flat(block.subtract(eye), p), side = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 bob = new Vec3(0, Math.sin(w.tickCount * 0.17) * 0.05 + hop(m), 0);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? m.side : -m.side;
            for (double wide = 1.15; wide > 0.8; wide -= 0.3) {
                Vec3 q = block.add(side.scale(s * wide)).subtract(fwd.scale(0.8)).add(0, 0.2, 0);
                if (free(l, q) && clear(p, q, block)) {
                    m.side = s;
                    return q.add(bob);
                }
            }
        }
        Vec3 above = block.add(0, 1.05, 0).subtract(fwd.scale(0.6));
        if (free(l, above) && clear(p, above, block)) return above.add(bob);
        // A narrow tunnel: from beside the Keeper's head.
        return eye.add(fwd.scale(0.45)).add(side.scale(m.side * 0.42)).add(0, 0.12, 0);
    }

    /** From a few steps aside, following the tree with its eyes. */
    private static Vec3 chopping(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        int t = w.tickCount;
        Vec3 log = Vec3.atCenterOf(m.work), eye = p.getEyePosition();
        int look = (t - m.workFrom) % 140;
        w.lookAt(look > 90 && look < 115 ? log.add(0, 4, 0) : look > 60 && look < 75 ? eye : log);
        Vec3 fwd = flat(log.subtract(eye), p), side = new Vec3(-fwd.z, 0, fwd.x);
        double y = Math.max(eye.y - 0.2, Math.min(log.y, eye.y + 1.5)) + Math.sin(t * 0.09) * 0.12 + hop(m);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? m.side : -m.side;
            for (double wide = 2.2; wide > 1.1; wide -= 0.5) {
                Vec3 q = log.add(side.scale(s * wide)).add(fwd.scale(0.3)); // far enough aside, yet in sight
                q = new Vec3(q.x, y, q.z);
                if (free(l, q) && clear(p, q, log)) {
                    m.side = s;
                    return q;
                }
            }
        }
        return digging(w, p, l, 0);
    }

    private static double hop(Mind m) {
        return m.hop == 0 ? 0 : Math.abs(Math.sin(m.hop * Math.PI / 12)) * 0.28;
    }

    private static Vec3 flat(Vec3 d, ServerPlayer p) {
        Vec3 f = new Vec3(d.x, 0, d.z);
        return f.lengthSqr() < 0.09 ? Vec3.directionFromRotation(0, p.getYRot()) : f.normalize();
    }

    private static boolean free(ServerLevel l, Vec3 q) {
        BlockPos b = BlockPos.containing(q.x, q.y + 0.15, q.z);
        return !l.getBlockState(b).isSolidRender(l, b);
    }

    /** Not before the block, not under the crosshair, not in the way of the blow. */
    private static boolean clear(ServerPlayer p, Vec3 q, Vec3 block) {
        Vec3 eye = p.getEyePosition(), to = q.add(0, 0.15, 0).subtract(eye), way = block.subtract(eye);
        double along = Mth.clamp(to.dot(way) / Math.max(way.lengthSqr(), 0.01), 0, 1);
        return to.subtract(way.scale(along)).length() > 0.55 && to.length() > 0.6 && p.getViewVector(1).dot(to.normalize()) < 0.96;
    }

    // ------------------------------------------------------------------ fight

    /** Somebody near has set their eyes on the Keeper. */
    private static void notice(EmberWisp w, ServerPlayer p, ServerLevel l) {
        if (p.isCreative() || p.isSpectator()) return;
        Mob near = null;
        for (Mob o : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(10, 5, 10))) {
            if (o != w && o.isAlive() && o.getTarget() == p && (near == null || o.distanceToSqr(p) < near.distanceToSqr(p))) near = o;
        }
        if (near != null) fight(p, near);
    }

    /** Flies off and fights from there: nothing of it may flicker before the eyes of the one who strikes. */
    private static Vec3 fighting(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        if (w.hue() == WispHue.BINDER) return behind(w, p);     // it does not fight, it stays close and minds the thorns
        if (m.ramFrom >= 0) return ramming(w, p, l);
        if (w.tickCount % 5 == 2 && Companions.canRam(w, p, m.foe)) {
            m.ramFrom = w.tickCount;
            w.chirp(0.9F);
            return ramming(w, p, l);
        }
        if (w.tickCount % 5 == 0) Companions.throwBolt(w, p, m.foe);
        if (w.tickCount >= m.flankUntil) {
            m.flankUntil = w.tickCount + 15;
            m.flank = aloof(p, l, flank(w, p, m.side)) || aloof(p, l, flank(w, p, -m.side));
            if (m.flank && !aloof(p, l, flank(w, p, m.side))) m.side = -m.side;
        }
        double shake = Math.sin(w.tickCount * 1.7) * 0.04;
        return (m.flank ? flank(w, p, m.side) : behind(w, p)).add(shake, Math.sin(w.tickCount * 0.35) * 0.08, 0);
    }

    /** High at the side of the foe, the wider the farther it is. */
    private static Vec3 flank(EmberWisp w, ServerPlayer p, int side) {
        LivingEntity foe = w.mind.foe;
        Vec3 eye = p.getEyePosition(), fwd = flat(foe.position().subtract(eye), p), out = new Vec3(-fwd.z, 0, fwd.x).scale(side);
        double wide = Math.max(2.6 + foe.getBbWidth() / 2, Math.hypot(foe.getX() - eye.x, foe.getZ() - eye.z) * 0.65);
        return new Vec3(foe.getX(), Math.max(eye.y + 0.9, foe.getY() + foe.getBbHeight() * 0.6), foe.getZ()).add(out.scale(wide)).add(fwd.scale(0.4));
    }

    /** Over the shoulder, where the Keeper does not see it. */
    private static Vec3 behind(EmberWisp w, ServerPlayer p) {
        Vec3 look = flat(p.getViewVector(1), p), side = new Vec3(-look.z, 0, look.x);
        return p.getEyePosition().subtract(look.scale(1.0)).add(side.scale(w.mind.side * 0.75)).add(0, 0.4, 0);
    }

    /** Free, away from the eyes and off the line of sight. */
    private static boolean aloof(ServerPlayer p, ServerLevel l, Vec3 q) {
        Vec3 to = q.subtract(p.getEyePosition());
        return free(l, q) && to.length() > 2.2 && p.getViewVector(1).dot(to.normalize()) < 0.88
                && l.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), q, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** Ticks to draw back before the run, and the longest a run may take. */
    private static final int WINDUP = 9, RUN = 24;

    /** Draws back, then flies straight into the foe from the side. */
    private static Vec3 ramming(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        int t = w.tickCount - m.ramFrom;
        Vec3 eye = p.getEyePosition(), foe = m.foe.position().add(0, m.foe.getBbHeight() * 0.6, 0);
        Vec3 fwd = flat(foe.subtract(eye), p), side = new Vec3(-fwd.z, 0, fwd.x);
        if (t < WINDUP) return m.flank ? flank(w, p, m.side).add(side.scale(m.side * 0.7)).add(0, 0.3, 0) : eye.add(side.scale(m.side * 1.7)).subtract(fwd.scale(0.3)).add(0, 0.35, 0);
        double d = w.position().add(0, 0.15, 0).distanceTo(foe);
        l.sendParticles(EmberWisp.spark(w.hue()), w.getX(), w.getY() + 0.2, w.getZ(), 3, 0.06, 0.06, 0.06, 0.01);
        if (d < 0.9 + m.foe.getBbWidth() / 2) {
            m.ramFrom = -1;
            m.side = -m.side;
            Companions.rammed(w, p, m.foe);
        } else if (t > RUN) {
            m.ramFrom = -1;
            Companions.rest(p, "ram");
        }
        return foe.add(fwd.scale(0.3)).subtract(0, 0.15, 0);
    }

    // ------------------------------------------------------------------ what its class makes it long for

    /** Beyond the Wall without it: it waits at the edge of the light with its eyes on its Keeper. */
    static void wait(EmberWisp w, ServerPlayer p, Vec3 gate) {
        Mind m = w.mind;
        int t = w.tickCount;
        if (!m.away) {
            m.away = true;
            m.ramFrom = -1;
            w.job.clear();
            w.pointTicks = 0;
            w.chirp(0.6F);
            p.displayClientMessage(Component.literal("Огонёк остался у Стены. Он будет ждать.").withStyle(ChatFormatting.AQUA), true);
        }
        w.setMood(EmberWisp.CALM);
        w.setScent(Vec3.ZERO);
        w.lookAt(p.getEyePosition());
        w.setFeel(t % 200 < 60 ? WispFace.FRIGHT : WispFace.DREAD);
        w.setLow(0);
        w.glideTo(gate.add(0, Math.sin(t * 0.08) * 0.12, 0), 0.25);
    }

    /** Burnt out: hangs low behind the shoulder and does nothing. */
    static void burnt(EmberWisp w, ServerPlayer p) {
        w.mind.ramFrom = -1;
        w.setMood(EmberWisp.WORK);      // no click catches on it
        w.setScent(Vec3.ZERO);
        w.lookAt(w.position().add(p.getViewVector(1).scale(4)).add(0, -2, 0));
        w.setFeel(WispFace.SLEEP);
        w.setLow(0.9);
        w.glideTo(shoulder(w, p, 1.0, -0.55), 0.12);
    }

    /** The blue and the green one hold their Keeper back from the Wall, the violet one begs to go out. Null: nothing of the kind now. */
    private static Vec3 longing(EmberWisp w, ServerPlayer p, ServerLevel l) {
        int hue = w.hue(), t = w.tickCount;
        if (hue < WispHue.SHADOW || l.dimension() != Level.OVERWORLD) return null;
        Mind m = w.mind;
        WorldState s = WorldState.get(l.getServer());
        if (s.corePos == null) return null;
        Vec3 out = flat(p.position().subtract(Vec3.atCenterOf(s.corePos)), p);
        double left = s.radius - Border.distToCenter(s, p.position());
        if (hue == WispHue.SHADOW) {
            if (m.begAt < 0) m.begAt = t + 4000 + RANDOM.nextInt(5000);
            if (left < 0 || t > m.begAt + 170) {
                if (left < 0 || t > m.begAt) m.begAt = t + 7000 + RANDOM.nextInt(7000);
                return null;
            }
            if (t < m.begAt) return null;
            if (t == m.begAt || m.asked < m.begAt) {
                m.asked = t;
                w.chirp(1.5F);
                p.displayClientMessage(Component.literal("Огонёк тянет тебя к Стене: пойдём туда, а?").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            w.lookAt(t % 40 < 26 ? p.getEyePosition().add(out.scale(12)) : null);
            return ring(p, Math.atan2(out.z, out.x), 1.4 + 0.9 * Math.abs(Math.sin(t * 0.12)), -0.05);
        }
        if (left > 9 || left < 0 && hue == WispHue.KEEPER) return null;
        boolean outside = left < 0;
        // Out there the green one goes along, only now and then it cannot bear it.
        if (outside && t % 420 > 130) return null;
        if (p.getViewVector(1).multiply(1, 0, 1).dot(out) < 0.15 && !outside) return null;      // already on the way home
        if (!outside && m.stride < 0.05 && t % 500 > 160) return null;       // they only live here, near the edge
        if (t - m.asked > 1200) {
            m.asked = t;
            w.chirp(0.7F);
            p.displayClientMessage(Component.literal(outside ? "Огонёк тянет тебя обратно, к свету." : "Огонёк загородил тебе дорогу: не ходи туда.").withStyle(hue == WispHue.KEEPER ? ChatFormatting.AQUA : ChatFormatting.GREEN), true);
        }
        moment(w, WispFace.FRIGHT, 10);
        w.lookAt(null);
        Vec3 look = flat(p.getViewVector(1), p), side = new Vec3(-look.z, 0, look.x);
        if (outside) {
            if (t - m.pushed > 1800 && p.onGround() && RANDOM.nextInt(400) == 0) {
                m.pushed = t;
                p.push(-out.x * 0.5, 0.1, -out.z * 0.5);
                p.hurtMarked = true;
                w.chirp(1.7F);
                p.displayClientMessage(Component.literal("Огонёк упёрся в тебя и толкает домой.").withStyle(ChatFormatting.GREEN), true);
            }
            return ring(p, Math.atan2(-out.z, -out.x), 1.3 + 0.8 * Math.abs(Math.sin(t * 0.13)), -0.1);
        }
        w.setMood(EmberWisp.WORK);      // the hand goes through it
        // To and fro before the eyes, so that it is in the way of the look and not of the feet.
        return p.getEyePosition().add(look.scale(1.35)).add(side.scale(Math.sin(t * 0.22) * 0.55)).add(0, -0.12 + Math.abs(Math.sin(t * 0.22)) * 0.12, 0);
    }

    // ------------------------------------------------------------------ a lair

    private static void smell(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        m.lair = LairSense.nearest(l, p.position());
        if (m.lair == null) {
            m.lairHeard = Double.MAX_VALUE;
            return;
        }
        double d = m.lair.distanceTo(p.position());
        // A voice only on the way nearer: turning back is quiet, standing still too.
        if (d < m.lairHeard - 8) {
            m.lairHeard = d;
            w.chirp(1.9F - 1.3F * LairSense.strength(d));
        } else if (d > m.lairHeard + 24) {
            m.lairHeard = d;
        }
        if (m.lairsTold.add(BlockPos.containing(m.lair))) {
            p.displayClientMessage(Component.literal("Огонёк встрепенулся и тянется пламенем в одну сторону.").withStyle(ChatFormatting.GOLD), true);
        }
    }

    private static void scent(EmberWisp w, int t) {
        Mind m = w.mind;
        m.scent = m.lair == null ? 0 : Math.max(0.05F, LairSense.strength(m.lair.distanceTo(w.position())));
        if (t % 4 == 0) w.setScent(m.lair == null ? Vec3.ZERO : m.lair.subtract(w.position()).normalize().scale(m.scent));
    }

    /** Keeps to the side of the lair, the surer the nearer; at the very door it hides at the shoulder instead. */
    private static Vec3 drawn(EmberWisp w, ServerPlayer p) {
        Mind m = w.mind;
        int t = w.tickCount;
        double d = m.lair.distanceTo(p.position());
        if (d < 14) {
            w.lookAt(m.lair);
            return shoulder(w, p, 0.8, -0.2);
        }
        w.lookAt(t % 120 < 25 ? null : m.lair);
        Vec3 dir = flat(m.lair.subtract(p.position()), p);
        double swing = Math.sin(t * 0.06) * (1 - m.scent) * 1.2, a = Math.atan2(dir.z, dir.x) + swing;
        // At times it cannot hold itself and pulls ahead, then waits.
        double far = 1.35 + (t % 100 < 30 ? 0.9 * m.scent : 0);
        return ring(p, a, far, -0.5 + Math.sin(t * 0.13) * 0.06);
    }

    // ------------------------------------------------------------------ the Darkness

    /** Beyond the Wall the little one is afraid; growing up and its Ward make it braver. */
    private static void dread(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        WorldState s = WorldState.get(l.getServer());
        boolean out = s.corePos != null && l.dimension() == Level.OVERWORLD && Border.distToCenter(s, p.position()) > s.radius;
        double was = m.fear;
        m.fear = !out || w.hue() == WispHue.SHADOW ? 0 : Math.max(0.12, 1 - 0.14 * (w.wispLevel() - 1) - 0.06 * WispTree.rank(s.player(p.getUUID()), "ward"));
        int t = w.tickCount;
        if (was == 0 && m.fear > 0.3 && t - m.fearTold > 2400) {
            m.fearTold = t;
            w.chirp(0.6F);
            p.displayClientMessage(Component.literal("Огоньку страшно. Он прижался к твоему плечу.").withStyle(ChatFormatting.GOLD), true);
        }
        if (was > 0.3 && m.fear == 0 && t > m.dodgeUntil) {     // back in the light
            w.loopTicks = 24;
            w.chirp(1.6F);
        }
    }

    /** Close at the shoulder, trembling, with an eye on the dark. */
    private static Vec3 afraid(EmberWisp w, ServerPlayer p) {
        Mind m = w.mind;
        int t = w.tickCount;
        Vec3 out = p.getEyePosition().add(Vec3.directionFromRotation(0, p.getYRot() + (t / 50 % 2 == 0 ? 120 : -110)).scale(5));
        w.lookAt(t % 100 < 60 ? out : null);
        if (t % 170 == 0) w.chirp(0.7F);
        double shake = 0.02 * m.fear;
        return shoulder(w, p, 1.15 - 0.4 * m.fear, -0.05).add(Math.sin(t * 2.1) * shake, 0, Math.cos(t * 1.7) * shake);
    }

    /** How low it burns now. */
    static double low(EmberWisp w, ServerPlayer p) {
        Mind m = w.mind;
        if (w.tickCount < m.softUntil) return 0.85;
        double tired = Companions.tired(p);
        return Math.max(w.mood() == EmberWisp.FIGHT ? 0 : 0.5 * m.fear, tired > 60 ? (tired - 60) / 40 * 0.6 : 0);
    }

    // ------------------------------------------------------------------ quiet moments

    private static Vec3 ring(ServerPlayer p, double a, double r, double y) {
        return new Vec3(p.getX() + Math.cos(a) * r, p.getEyeY() + y, p.getZ() + Math.sin(a) * r);
    }

    /** Beside the Keeper. It turns with them only when they have really turned away, so one can look around at it. */
    private static Vec3 shoulder(EmberWisp w, ServerPlayer p, double r, double y) {
        Mind m = w.mind;
        double want = Math.toRadians(p.getYRot() + 90 + m.side * 62);
        if (Double.isNaN(m.angle)) m.angle = want;
        double off = Mth.wrapDegrees(Math.toDegrees(want - m.angle));
        boolean moving = m.stride > 0.05;
        if (Math.abs(off) > (moving ? 15 : 75)) m.angle += Math.toRadians(Mth.clamp(off * 0.08, -9, 9));
        int t = w.tickCount;
        double low = p.isShiftKeyDown() ? -0.5 : 0;
        return ring(p, m.angle + Math.sin(t * 0.031) * 0.18, r + Math.sin(t * 0.047) * 0.12, y + low + Math.sin(t * 0.11) * 0.1);
    }

    private static Vec3 idle(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        int t = w.tickCount;
        boolean running = m.stride > 0.17;
        if (m.still > SLEEPY) {
            // sinks low beside its Keeper and breathes out a little smoke
            w.lookAt(null);
            if (t % 50 == 0) l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.45, w.getZ(), 1, 0.02, 0.02, 0.02, 0.002);
            if (Double.isNaN(m.angle)) m.angle = 0;
            return ring(p, m.angle, 1.05, -0.85 + Math.sin(t * 0.07) * 0.03);
        }
        if (m.still > BORING) next(m, Idle.SHOULDER, t + 20);
        if (running && m.idle != Idle.SHOULDER || p.isShiftKeyDown() && m.idle != Idle.SHOULDER) next(m, Idle.SHOULDER, t + 60);
        else if (t >= m.idleUntil) think(w, p, l);
        switch (m.idle) {
            case INSPECT -> {
                if (m.spot.distanceToSqr(p.position()) > 49) m.idleUntil = t;
                w.lookAt(m.idleUntil - t < 20 ? null : m.spotLook);
                double a = t * 0.05;
                return m.spot.add(Math.cos(a) * 0.12, Math.sin(t * 0.14) * 0.06, Math.sin(a) * 0.12);
            }
            case WATCH -> {
                if (m.friend == null || !m.friend.isAlive() || m.friend.distanceToSqr(p) > 81) {
                    m.idleUntil = t;
                    break;
                }
                if (t % 3 == 0) w.lookAt(m.friend.getEyePosition());
                Vec3 from = flat(p.position().subtract(m.friend.position()), p);
                double a = Math.atan2(from.z, from.x) + m.side * (1.45 + Math.sin(t * 0.03) * 0.35), r = 0.75 + m.friend.getBbWidth() / 2; // beside them, not before their face
                return m.friend.getEyePosition().add(Math.cos(a) * r, 0.15 + Math.sin(t * 0.12) * 0.1, Math.sin(a) * r);
            }
            case LOOP -> {
                w.lookAt(null);
                if (Double.isNaN(m.angle)) m.angle = 0;
                m.angle += m.side * 0.13;
                return ring(p, m.angle, 1.4, 0.15 + Math.sin(t * 0.2) * 0.25);
            }
            case STARE -> {
                w.lookAt(null);
                return ring(p, Math.toRadians(p.getYRot() + 90 + m.side * 27), 1.5, -0.12 + Math.sin(t * 0.12) * 0.05);
            }
            default -> { }
        }
        w.lookAt(null);
        return shoulder(w, p, 1.25, 0.05);
    }

    private static void next(Mind m, Idle idle, int until) {
        m.idle = idle;
        m.idleUntil = until;
    }

    /** What to do next. Rest at the shoulder comes between any two games. */
    /** It held on until the last foe was down, and now it is its own turn to fall. */
    private static void faint(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        Vec3 look = flat(p.getViewVector(1), p);
        m.stage = p.position().add(look.scale(1.7)).add(0, 0.12, 0);
        m.stageUntil = w.tickCount + 76;
        moment(w, WispFace.SLEEP, 76);
        w.chirp(0.5F);
        w.lookAt(null);
        l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.3, w.getZ(), 10, 0.08, 0.08, 0.08, 0.01);
        p.displayClientMessage(LightFolk.quiet("Огонёк упал в обморок. Бой уже кончился, но до него дошло только сейчас."), true);
    }

    /** Somebody else is being stroked. It comes between, by pure chance. */
    static void jealous(ServerPlayer p, LivingEntity other) {
        EmberWisp w = Companions.wispOf(p);
        if (w == null || w.level() != p.level() || w.distanceToSqr(p) > 144 || w.tickCount - w.mind.jealousAt < 20 * 180 || w.tickCount <= w.mind.foeUntil) return;
        Mind m = w.mind;
        m.jealousAt = w.tickCount;
        Scheduler.later(25, () -> {
            if (w.isRemoved() || other.isRemoved() || p.hasDisconnected() || other.distanceToSqr(p) > 36) return;
            Vec3 a = p.getEyePosition(), b = other.getEyePosition();
            m.stage = a.lerp(b, 0.62).add(0, -0.05, 0);
            m.stageUntil = w.tickCount + 60;
            moment(w, WispFace.ANGER, 60);
            w.lookAt(p.getEyePosition());
            w.chirp(0.8F);
            p.displayClientMessage(LightFolk.quiet("Огонёк втиснулся между вами. Случайно, конечно."), true);
        });
    }

    /** Out of nowhere, with sparks. Whoever lives near knows what one says then. */
    static void sneeze(EmberWisp w, ServerPlayer p, ServerLevel l) {
        moment(w, WispFace.FRIGHT, 26);
        w.chirp(1.2F);
        l.sendParticles(ParticleTypes.LAVA, w.getX(), w.getY() + 0.3, w.getZ(), 4, 0.05, 0.05, 0.05, 0);
        l.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.3, w.getZ(), 8, 0.08, 0.08, 0.08, 0.03);
        com.snowikss.fadedworld.entity.Warmling near = null;
        for (var o : l.getEntitiesOfClass(com.snowikss.fadedworld.entity.Warmling.class, p.getBoundingBox().inflate(10, 4, 10)))
            if (o.speechLeft == 0 && !o.isArmed() && o.sulk == 0 && (near == null || o.distanceToSqr(w) < near.distanceToSqr(w))) near = o;
        if (near == null) return;
        var who = near;
        Scheduler.later(22, () -> {
            if (who.isRemoved() || w.isRemoved()) return;
            who.lookFor(w.position(), 50);
            Settlers.say(who, "folk.sneeze", 1, p);
        });
    }

    private static void think(EmberWisp w, ServerPlayer p, ServerLevel l) {
        Mind m = w.mind;
        int t = w.tickCount;
        if (m.idle != Idle.SHOULDER) {
            if (RANDOM.nextInt(3) == 0) m.side = -m.side;
            next(m, Idle.SHOULDER, t + 50 + RANDOM.nextInt(90));
            return;
        }
        if (RANDOM.nextInt(16) == 0) sneeze(w, p, l);
        int roll = RANDOM.nextInt(10);
        if (roll < 4 && findCurious(m, p, l)) {
            next(m, Idle.INSPECT, t + 90 + RANDOM.nextInt(60));
        } else if (roll < 7 && (m.friend = findFriend(w, p, l)) != null) {
            next(m, Idle.WATCH, t + 100 + RANDOM.nextInt(60));
        } else if (roll < 9) {
            next(m, Idle.LOOP, t + 48);
        } else {
            next(m, Idle.STARE, t + 60);
        }
        if (RANDOM.nextInt(6) == 0) w.chirp(1.3F + RANDOM.nextFloat() * 0.4F);
    }

    private static LivingEntity findFriend(EmberWisp w, ServerPlayer p, ServerLevel l) {
        List<LivingEntity> all = l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(7, 3, 7),
                o -> o != w && o != p && o.isAlive() && !o.isInvisible() && !o.isSpectator() && !(o instanceof net.minecraft.world.entity.monster.Enemy));
        return all.isEmpty() ? null : all.get(RANDOM.nextInt(all.size()));
    }

    /** A flower, a lamp, a chest: anything that is not just ground. */
    private static boolean findCurious(Mind m, ServerPlayer p, ServerLevel l) {
        BlockPos c = p.blockPosition();
        for (int i = 0; i < 60; i++) {
            BlockPos b = c.offset(RANDOM.nextInt(9) - 4, RANDOM.nextInt(4) - 1, RANDOM.nextInt(9) - 4);
            BlockState s = l.getBlockState(b);
            if (s.isAir() || !(s.is(BlockTags.FLOWERS) || s.is(BlockTags.CROPS) || s.is(BlockTags.SAPLINGS) || s.is(Tags.Blocks.ORES) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM)
                    || s.getBlock() instanceof EntityBlock || s.getLightEmission(l, b) > 0)) continue;
            Vec3 mid = Vec3.atCenterOf(b), to = flat(p.position().subtract(mid), p);
            Vec3 q = mid.add(to.scale(0.85)).add(0, 0.25, 0);
            if (!free(l, q)) q = mid.add(0, 1.0, 0);
            if (!free(l, q)) continue;
            m.spot = q;
            m.spotLook = mid;
            return true;
        }
        return false;
    }

    private WispMoods() {}
}
