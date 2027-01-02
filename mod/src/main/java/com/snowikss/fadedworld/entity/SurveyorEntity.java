package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.Ambience;
import com.snowikss.fadedworld.game.Border;
import com.snowikss.fadedworld.game.FindItem;
import com.snowikss.fadedworld.game.NightEvents;
import com.snowikss.fadedworld.game.Outside;
import com.snowikss.fadedworld.game.SurveyorTalk;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

/**
 * SPOILERS. The Surveyor: walks along the Wall, measures it, listens to it and writes that down, mostly from the outside,
 * at times from the inside. Takes no side, fights nobody, builds nothing.
 */
public class SurveyorEntity extends LightDweller implements Speaker {
    public static final int REST = 0, MEASURE = 1, LISTEN = 2, WRITE = 3, TALK = 4, ACTS = 5;
    /** How far from the Wall it stands on either side. */
    private static final double ASIDE = 2.1;
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(SurveyorEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> SPEECH = SynchedEntityData.defineId(SurveyorEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> CHOICE = SynchedEntityData.defineId(SurveyorEntity.class, EntityDataSerializers.BYTE);

    private final float[] now = new float[ACTS], before = new float[ACTS];     // client
    private boolean inside, walking = true, leaves;
    private int actLeft, done, speechLeft, choiceLeft, walkFor, alone;
    private double angle = Double.NaN;
    private UUID asked;
    /** What it looks at through somebody's window, null when it is at its work. */
    private net.minecraft.world.phys.Vec3 view;
    private int viewLeft, caught;
    private boolean excused;
    /** For the test: how many times each thing was done, and on which sides. */
    public final int[] did = new int[ACTS];
    public boolean wasIn, wasOut, unattended;

    public SurveyorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACT, (byte) REST);
        entityData.define(SPEECH, "");
        entityData.define(CHOICE, (byte) 0);
    }

    public int act() {
        return entityData.get(ACT);
    }

    public void setAct(int a) {
        entityData.set(ACT, (byte) a);
    }

    public float amount(int a, float partial) {
        float k = Mth.lerp(partial, before[a], now[a]);
        return k * k * (3 - 2 * k);
    }

    @Override
    public String speech() {
        return entityData.get(SPEECH);
    }

    @Override
    public int choice() {
        return entityData.get(CHOICE);
    }

    public void say(String text, int ticks) {
        entityData.set(SPEECH, text);
        speechLeft = ticks;
        if (!text.isEmpty()) play(ModSounds.SURVEYOR_MUTTER.get(), 0.7F, 1);
    }

    /** Long enough to be read. */
    private void say(String text) {
        say(text, 50 + text.length() * 2);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        for (int i = 0; i < ACTS; i++) {
            before[i] = now[i];
            now[i] = Mth.clamp(now[i] + (act() == i ? 0.07F : -0.07F), 0, 1);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5);
    }

    @Override
    protected int brightness() {
        return 6;
    }

    public void leave() {
        leaves = true;
        inside = false;
        entityData.set(CHOICE, (byte) 0);
    }

    /** Goes inside as soon as it is done here: somebody has not met it yet. */
    public void curious() {
        if (!inside) done = 100;
    }

    // ------------------------------------------------------------------ what it does all day

    @Override
    protected void live(ServerLevel level, WorldState state) {
        if (speechLeft > 0 && --speechLeft == 0) entityData.set(SPEECH, "");
        if (choiceLeft > 0 && --choiceLeft == 0) entityData.set(CHOICE, (byte) 0);
        if (view != null) {
            peek();
            return;
        }
        double d = Border.distToCenter(state, position());
        if (d < state.radius) wasIn = true;
        else wasOut = true;
        if (tickCount % 20 == 0) alone = !unattended && nearest(96) == null ? alone + 1 : 0;
        if (leaves || alone > 90 || !unattended && NightEvents.isActive()) {
            setAct(REST);
            if (goOut(state, 1) || alone > 120) discard();
            return;
        }
        if (act() == TALK) {
            ServerPlayer p = nearest(9);
            if (p != null) face(p.getX(), p.getZ(), p);
            if (p == null || speechLeft == 0 && choiceLeft == 0) next(state);
            return;
        }
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        if (Double.isNaN(angle)) angle = Math.atan2(getZ() - cz, getX() - cx);
        double r = state.radius + (inside ? -ASIDE : ASIDE), tx = cx + Math.cos(angle) * r, tz = cz + Math.sin(angle) * r;
        if (walking) {
            setAct(REST);
            if (go(tx, tz, 1) || ++walkFor > 600) {
                walking = false;
                walkFor = 0;
                getNavigation().stop();
                begin(new int[]{MEASURE, MEASURE, LISTEN, WRITE}[random.nextInt(4)]);
            }
            return;
        }
        // It stands before the Wall: from outside it looks at the Core's side, from inside at the dark.
        double wall = state.radius + (inside ? 6 : -6);
        face(cx + Math.cos(angle) * wall, cz + Math.sin(angle) * wall, null);
        BlockPos spot = BlockPos.containing(cx + Math.cos(angle) * state.radius, getY() + 1.5, cz + Math.sin(angle) * state.radius);
        if (act() == MEASURE && actLeft % 52 == 20) {
            play(ModSounds.SURVEYOR_TAP.get(), 1.6F, 1);
            Ambience.fx(level, FxPacket.Kind.WALL_STIR, spot, 1.5F, 48);
        }
        if (act() == WRITE && actLeft % 60 == 40) play(ModSounds.SURVEYOR_WRITE.get(), 0.8F, 1);
        ServerPlayer near = nearest(10);
        if (near != null && speechLeft == 0 && actLeft == 60 && random.nextInt(3) == 0) say(SurveyorTalk.mutter(random, inside), 80);
        if (--actLeft <= 0) {
            // Whatever it measured it writes down.
            if (act() != WRITE && random.nextInt(3) > 0) begin(WRITE);
            else next(state);
        }
    }

    /** It stands at a window or a door and looks in. */
    public void peek(net.minecraft.world.phys.Vec3 at) {
        view = at;
        viewLeft = 20 * 60;
    }

    public boolean isPeeking() {
        return view != null && caught == 0;
    }

    private void peek() {
        if (caught > 0) {
            ServerPlayer p = nearest(12);
            if (p != null) face(p.getX(), p.getZ(), p);
            if (++caught > 150) {
                view = null;
                leave();
            }
            return;
        }
        setAct(LISTEN);
        face(view.x, view.z, null);
        ServerPlayer p = nearest(14);
        if (--viewLeft <= 0 || NightEvents.isActive()) {
            view = null;
            leave();
            return;
        }
        if (p == null) return;
        double d = p.distanceToSqr(this);
        if (d < 2.3 * 2.3 || d < 5 * 5 && hasLineOfSight(p)) {
            notice(p);
            return;
        }
        // Seen through the glass. It knows that it is seen.
        net.minecraft.world.phys.Vec3 to = getEyePosition().subtract(p.getEyePosition());
        if (!excused && viewLeft < 20 * 58 && to.normalize().dot(p.getViewVector(1)) > 0.96) {
            excused = true;
            say(Outside.window());
        }
    }

    private void notice(ServerPlayer p) {
        caught = 1;
        setDeltaMovement(0, 0.36, 0);
        setAct(TALK);
        say(Outside.excuse(p, this), 150);
    }

    private void begin(int act) {
        setAct(act);
        did[act]++;
        actLeft = act == MEASURE ? 210 : act == LISTEN ? 150 : 170;
    }

    /** A few steps along the Wall, or through it. */
    private void next(WorldState state) {
        done++;
        walking = true;
        walkFor = 0;
        setAct(REST);
        if (Double.isNaN(angle)) return;
        if (done >= (inside ? 4 : 5) + random.nextInt(3)) {
            done = 0;
            inside = !inside;
            ServerLevel level = (ServerLevel) level();
            BlockPos at = BlockPos.containing(state.corePos.getX() + 0.5 + Math.cos(angle) * state.radius, getY() + 1, state.corePos.getZ() + 0.5 + Math.sin(angle) * state.radius);
            Ambience.fx(level, FxPacket.Kind.WALL_STIR, at, 4, 64);
            return;
        }
        angle += (random.nextBoolean() ? 1 : -1) * (5 + random.nextInt(6)) / Math.max(6, state.radius);
    }

    private void face(double x, double z, Entity look) {
        float yaw = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, 5));
        yBodyRot = getYRot();
        if (look != null) getLookControl().setLookAt(look, 10, 20);
        else getLookControl().setLookAt(x, getEyeY(), z, 10, 20);
    }

    // ------------------------------------------------------------------ people

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (view != null) {
            if (caught == 0) notice(p);
            return InteractionResult.CONSUME;
        }
        if (leaves || choice() != 0) return InteractionResult.CONSUME;
        getNavigation().stop();
        boolean find = p.getMainHandItem().getItem() instanceof FindItem;
        // A click during a sentence does not swallow the next one; a gift is always taken.
        if (!find && act() == TALK && speechLeft > 30) return InteractionResult.CONSUME;
        setAct(TALK);
        if (find) {
            say(Outside.giveFind(p, this, p.getMainHandItem()));
            return InteractionResult.CONSUME;
        }
        String first = Outside.lendPlumb(p, this);
        if (first != null) {
            say(first);
            return InteractionResult.CONSUME;
        }
        int question = Outside.question(p);
        if (question >= 0) {
            say(SurveyorTalk.QUESTION[question], 400);
            showQuestion(question);
            asked = p.getUUID();
        } else say(Outside.talk(p));
        return InteractionResult.CONSUME;
    }

    /** Two plates for an answer appear over it. */
    public void showQuestion(int question) {
        entityData.set(CHOICE, (byte) (SurveyorTalk.FIRST_CHOICE + question));
        choiceLeft = 400;
    }

    /** The player pressed one of the two plates. */
    public void answer(ServerPlayer p, boolean first) {
        if (choice() == 0 || !p.getUUID().equals(asked)) return;
        int question = choice() - SurveyorTalk.FIRST_CHOICE;
        entityData.set(CHOICE, (byte) 0);
        choiceLeft = 0;
        Outside.answered(p, question, first);
        play(ModSounds.SURVEYOR_WRITE.get(), 0.8F, 1);
        say(SurveyorTalk.ANSWER[question][first ? 0 : 1]);
    }

    /** A blow does nothing, but it is noted. */
    @Override
    public boolean skipAttackInteraction(Entity by) {
        if (!level().isClientSide && by instanceof ServerPlayer && speechLeft == 0) {
            setAct(TALK);
            say(SurveyorTalk.hit(random));
        }
        return true;
    }
}
