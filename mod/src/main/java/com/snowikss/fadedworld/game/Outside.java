package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.SurveyorEntity;
import com.snowikss.fadedworld.entity.WonderEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * SPOILERS. What one can do beyond the Wall besides fighting: the Surveyor who lives there, the plumb that pulls towards
 * buried things, and the cast, the door and the well that stand in somebody's way for a while.
 * Lasting facts live in WorldState.outside, by player.
 */
public final class Outside {
    private static final Random RANDOM = new Random();
    /** Seconds beyond the Wall before something is met, the first time and later. */
    private static final int FIRST_WONDER = 20, NEXT_WONDER = 110;
    private static final int SURVEYOR_AGAIN = 180;
    private static SurveyorEntity surveyor;
    private static int surveyorIn = 30;
    private static final List<WonderEntity> WONDERS = new ArrayList<>();

    static void clear() {
        surveyor = null;
        surveyorIn = 30;
        WONDERS.clear();
    }

    /** Before the world is saved: nothing of this is saved, so its light must not be either. */
    static void stopping() {
        if (surveyor != null) surveyor.discard();
        WONDERS.forEach(WonderEntity::discard);
        clear();
    }

    static CompoundTag of(ServerPlayer p) {
        CompoundTag all = WorldState.get(p.server).outside;
        String id = p.getStringUUID();
        if (!all.contains(id)) all.put(id, new CompoundTag());
        WorldState.get(p.server).setDirty();
        return all.getCompound(id);
    }

    // ------------------------------------------------------------------ who comes when

    static void everySecond(MinecraftServer server, WorldState state) {
        if (surveyor != null && surveyor.isRemoved()) {
            surveyor = null;
            surveyorIn = SURVEYOR_AGAIN;
        }
        WONDERS.removeIf(WonderEntity::isRemoved);
        if (state.phase != Phase.GATHERING || server.getPlayerList().getPlayers().isEmpty()) return;
        ServerLevel level = server.overworld();
        if (surveyor == null && !NightEvents.isActive() && --surveyorIn <= 0) {
            surveyorIn = 20;
            ServerPlayer p = near(level, state);
            if (p != null) surveyor = bring(level, state, p);
        }
        if (surveyor != null && server.getTickCount() % 400 < 20) {
            for (ServerPlayer p : level.players()) if (!of(p).getBoolean("met") && p.distanceToSqr(surveyor) < 64 * 64) surveyor.curious();
        }
        if (server.getTickCount() % 1200 < 20) for (ServerPlayer p : level.players()) if (RANDOM.nextInt(7) == 0 && peek(level, state, p, false)) break;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || Border.distToCenter(state, p.position()) < state.radius + 5 || !surface(level, p)) continue;
            CompoundTag t = of(p);
            int wait = t.contains("wonder") ? t.getInt("wonder") : FIRST_WONDER;
            if (wait > 0) {
                t.putInt("wonder", wait - 1);
                continue;
            }
            if (wonderNear(p.position(), 60) != null || Quiet.calm(state, p)) continue;
            int kind = t.contains("last") ? (t.getInt("last") + 1 + RANDOM.nextInt(2)) % 3 : RANDOM.nextInt(3);
            if (stand(level, state, p, kind) == null) {
                t.putInt("wonder", 10);
                continue;
            }
            t.putInt("last", kind);
            t.putInt("wonder", NEXT_WONDER);
        }
    }

    private static boolean surface(ServerLevel level, ServerPlayer p) {
        return p.getY() > level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) - 6;
    }

    private static ServerPlayer near(ServerLevel level, WorldState state) {
        List<ServerPlayer> in = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.isAlive() && surface(level, p) && Border.distToCenter(state, p.position()) < state.radius + 60) in.add(p);
        return in.isEmpty() ? null : in.get(RANDOM.nextInt(in.size()));
    }

    /** Behind the Wall on the side of the player, close enough to be heard. */
    private static SurveyorEntity bring(ServerLevel level, WorldState state, ServerPlayer p) {
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5, base = Math.atan2(p.getZ() - cz, p.getX() - cx);
        for (int i = 0; i < 12; i++) {
            double a = base + (RANDOM.nextDouble() - 0.5) * (0.6 + i * 0.25), d = state.radius + 6;
            Vec3 at = ground(level, cx + Math.cos(a) * d, cz + Math.sin(a) * d);
            if (at == null) continue;
            SurveyorEntity s = ModEntities.SURVEYOR.get().create(level);
            if (s == null) return null;
            s.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(a) + 90, 0);
            level.addFreshEntity(s);
            CompoundTag t = of(p);
            if (!t.getBoolean("met")) p.displayClientMessage(LightFolk.quiet("За Стеной кто-то стучит. Мерно, будто считает."), true);
            return s;
        }
        return null;
    }

    /** The top of a column if one can stand there: loaded, dry, not the roof of something built. */
    static Vec3 ground(ServerLevel level, double x, double z) {
        BlockPos c = BlockPos.containing(x, 64, z);
        if (!level.hasChunkAt(c)) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
        BlockPos under = new BlockPos(c.getX(), y - 1, c.getZ());
        if (!level.getFluidState(under).isEmpty() || !level.getFluidState(under.above()).isEmpty() || !LightFolk.wild(level, under)) return null;
        return new Vec3(c.getX() + 0.5, y, c.getZ() + 0.5);
    }

    /** A place out there for something to be found: beyond the Wall and away from the places that are somebody's. */
    private static Vec3 spot(ServerLevel level, WorldState state, Vec3 from, float yaw, double wide, double min, double max) {
        for (int i = 0; i < 24; i++) {
            double a = Math.toRadians(yaw + (RANDOM.nextDouble() - 0.5) * (wide + i * 12)), d = min + RANDOM.nextDouble() * (max - min);
            Vec3 at = ground(level, from.x - Math.sin(a) * d, from.z + Math.cos(a) * d);
            if (at == null || Math.abs(at.y - from.y) > 14 || Border.distToCenter(state, at) < state.radius + 8) continue;
            if (Quiet.inside(state, at, 6) || Holds.near(level, BlockPos.containing(at), 6)) continue;
            return at;
        }
        return null;
    }

    static WonderEntity wonderNear(Vec3 at, double dist) {
        WonderEntity best = null;
        double b = dist * dist;
        for (WonderEntity w : WONDERS) if (!w.isRemoved() && w.distanceToSqr(at) < b) {
            b = w.distanceToSqr(at);
            best = w;
        }
        return best;
    }

    private static WonderEntity stand(ServerLevel level, WorldState state, ServerPlayer p, int kind) {
        Vec3 at = spot(level, state, p.position(), p.getYRot(), 120, 16, 30);
        if (at == null) return null;
        // The door and the well face the player; where the cast looks, there is ground to give something back.
        float yaw = (float) Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90;
        return place(level, at, kind, kind == WonderEntity.CAST ? RANDOM.nextFloat() * 360 : yaw);
    }

    public static WonderEntity place(ServerLevel level, Vec3 at, int kind, float yaw) {
        WonderEntity w = ModEntities.WONDERS.get(kind).get().create(level);
        if (w == null) return null;
        w.moveTo(at.x, at.y, at.z, yaw, 0);
        w.setYBodyRot(yaw);
        w.setYHeadRot(yaw);
        if (kind == WonderEntity.CAST) w.setPose(RANDOM.nextInt(3));
        level.addFreshEntity(w);
        WONDERS.add(w);
        return w;
    }

    /** What the eye turns to: a thing that stands there, otherwise a new one, otherwise the Surveyor. */
    static Vec3 strange(ServerPlayer p) {
        WonderEntity w = wonderNear(p.position(), 80);
        if (w == null) w = stand(p.serverLevel(), WorldState.get(p.server), p, RANDOM.nextInt(3));
        return w != null ? w.position() : surveyor != null && surveyor.distanceToSqr(p) < 80 * 80 ? surveyor.position() : null;
    }

    // ------------------------------------------------------------------ the Surveyor

    /** On the first meeting, or when it was lost. Null when the player has one. */
    public static String lendPlumb(ServerPlayer p, SurveyorEntity s) {
        CompoundTag t = of(p);
        boolean met = t.getBoolean("met");
        if (met && (holds(p) || t.getLong("plumbAt") + 6000 > p.server.overworld().getGameTime())) return null;
        t.putBoolean("met", true);
        t.putLong("plumbAt", p.server.overworld().getGameTime());
        hand(p, s.position().add(0, 1.2, 0), new ItemStack(ModItems.PLUMB.get()));
        return met ? SurveyorTalk.AGAIN : SurveyorTalk.HELLO;
    }

    private static boolean holds(ServerPlayer p) {
        for (ItemStack i : p.getInventory().items) if (i.is(ModItems.PLUMB.get())) return true;
        return p.getOffhandItem().is(ModItems.PLUMB.get());
    }

    public static String giveFind(ServerPlayer p, SurveyorEntity s, ItemStack find) {
        CompoundTag t = of(p);
        int n = t.getInt("given") + 1;
        t.putInt("given", n);
        find.shrink(1);
        LightFolk.gift(p, "surveyor", s.position().add(0, 1.2, 0));
        if (n % 3 == 0) LightFolk.ray(p, "Межевик дописал страницу");
        return n == 9 ? SurveyorTalk.NINTH : SurveyorTalk.FIND[(n - 1) % SurveyorTalk.FIND.length];
    }

    /** The number of the question it has for this player, -1 if none now: one after every third thing said. */
    public static int question(ServerPlayer p) {
        CompoundTag t = of(p);
        int asked = t.getInt("asked");
        return asked < SurveyorTalk.QUESTION.length && t.getInt("said") >= (asked + 1) * 3 ? asked : -1;
    }

    public static void answered(ServerPlayer p, int question, boolean first) {
        CompoundTag t = of(p);
        t.putInt("asked", question + 1);
        t.putBoolean("answer" + question, first);
    }

    public static String talk(ServerPlayer p) {
        CompoundTag t = of(p);
        int n = t.getInt("said");
        t.putInt("said", n + 1);
        return SurveyorTalk.TALK[n % SurveyorTalk.TALK.length];
    }

    // ------------------------------------------------------------------ at somebody's window

    /** Three days between two visits to the same Keeper. Only by day, only to somebody who is at home and looks elsewhere. */
    static boolean peek(ServerLevel level, WorldState state, ServerPlayer p, boolean now) {
        long t = level.getDayTime() % 24000, day = level.getDayTime() / 24000 + 1;
        if (!now && (t < 1000 || t > 11500 || NightEvents.isActive() || !p.isAlive() || p.isSpectator() || p.isSleeping() || of(p).getLong("peekDay") > day || !Guests.roofed(level, p.blockPosition())
                || Border.distToCenter(state, p.position()) > CoreManager.safeRadius(state, state.radius))) return false;
        if (surveyor != null && !surveyor.isRemoved() && level.getNearestPlayer(surveyor, 40) != null) return false;
        Vec3[] best = null;
        double near = 1e9;
        BlockPos c = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 3, 9))) {
            var b = level.getBlockState(q);
            if (!b.is(net.minecraftforge.common.Tags.Blocks.GLASS) && !b.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES)) continue;
            for (net.minecraft.core.Direction out : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos in = q.relative(out.getOpposite()), o = q.relative(out);
                if (!Guests.roofed(level, in) || Guests.roofed(level, o) || !level.getBlockState(in).getCollisionShape(level, in).isEmpty()) continue;
                for (int dy = 1; dy <= 2; dy++) {
                    Vec3 at = Vec3.atBottomCenterOf(o.below(dy));
                    if (stands(level, at) && unseen(p, at) && p.distanceToSqr(at) < near) {
                        near = p.distanceToSqr(at);
                        best = new Vec3[]{at, Vec3.atCenterOf(in)};
                    }
                }
            }
        }
        if (best == null) {
            Guests.House h = Guests.houseOf(level, c);
            if (h == null) return false;
            Vec3 at = Vec3.atBottomCenterOf(h.door().relative(h.out()));
            if (!stands(level, at) || !now && !unseen(p, at)) return false;
            best = new Vec3[]{at, Vec3.atCenterOf(h.door().relative(h.out().getOpposite()))};
        }
        SurveyorEntity s = ModEntities.SURVEYOR.get().create(level);
        if (s == null) return false;
        if (surveyor != null) surveyor.discard();
        s.moveTo(best[0].x, best[0].y, best[0].z, (float) Math.toDegrees(Math.atan2(best[1].z - best[0].z, best[1].x - best[0].x)) - 90, 0);
        s.peek(best[1]);
        level.addFreshEntity(s);
        surveyor = s;
        of(p).putLong("peekDay", day + 3);
        level.playSound(null, s.blockPosition(), ModSounds.SURVEYOR_WRITE.get(), SoundSource.NEUTRAL, 0.8F, 1);
        return true;
    }

    private static boolean stands(ServerLevel level, Vec3 at) {
        BlockPos under = BlockPos.containing(at).below();
        return level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP) && level.noCollision(ModEntities.SURVEYOR.get().getAABB(at.x, at.y, at.z));
    }

    private static boolean unseen(ServerPlayer p, Vec3 at) {
        Vec3 to = at.add(0, 1.6, 0).subtract(p.getEyePosition());
        return to.length() > 2.5 && to.normalize().dot(p.getViewVector(1)) < 0.45;
    }

    public static String window() {
        return SurveyorTalk.WINDOW;
    }

    /** It is sorry, and here is something for the fright. */
    public static String excuse(ServerPlayer p, SurveyorEntity s) {
        int k = RANDOM.nextInt(5);
        ItemStack gift = switch (k) {
            case 0 -> new ItemStack(net.minecraft.world.item.Items.TORCH, 8);
            case 1 -> new ItemStack(net.minecraft.world.item.Items.BREAD, 3);
            case 2 -> new ItemStack(net.minecraft.world.item.Items.ARROW, 8);
            case 3 -> new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 2);
            default -> new ItemStack(ModItems.LIGHT_SHARD.get());
        };
        Scheduler.later(30, () -> {
            if (!s.isRemoved() && !p.hasDisconnected()) hand(p, s.position().add(0, 1.4, 0), gift);
        });
        return SurveyorTalk.peek(p.getRandom(), new String[]{"факелы", "хлеб", "стрелы", "железо", "осколок Света"}[k]);
    }

    /** For the pictures: the one at the window now. */
    public static SurveyorEntity testPeek(ServerPlayer p) {
        return peek(p.serverLevel(), WorldState.get(p.server), p, true) ? surveyor : null;
    }

    // ------------------------------------------------------------------ what they give

    static void hand(ServerPlayer p, Vec3 from, ItemStack s) {
        ItemEntity e = new ItemEntity(p.serverLevel(), from.x, from.y, from.z, s);
        Vec3 to = p.position().subtract(from).multiply(1, 0, 1);
        e.setDeltaMovement(to.scale(0.09 / Math.max(1, to.length())).add(0, 0.25, 0));
        e.setTarget(p.getUUID());
        e.setDefaultPickUpDelay();
        p.serverLevel().addFreshEntity(e);
    }

    private static final String[] CAST_LINES = {
            "Ему сказали ждать здесь. Он ждал.", "Он смотрел туда каждый вечер. Потом вечера кончились.", "Он почти дошёл. Это была не та сторона.",
            "Кто-то звал его по имени. Имя осыпалось первым.", "Он закопал это, чтобы вернуться налегке.", "Он держал дверь, пока другие шли."};

    /** The shell is gone; where it looked, the ground gives back what it was looking at. */
    public static void castGives(ServerLevel level, WonderEntity w, ServerPlayer p, Vec3 look) {
        p.displayClientMessage(LightFolk.quiet(CAST_LINES[RANDOM.nextInt(CAST_LINES.length)]), true);
        Vec3 at = w.position().add(look.scale(3));
        for (double d = 11; d > 3; d--) {
            Vec3 q = ground(level, w.getX() + look.x * d, w.getZ() + look.z * d);
            if (q == null || Math.abs(q.y - w.getY()) > 6) continue;
            at = q;
            break;
        }
        for (int i = 1; i < 12; i++) level.sendParticles(ModParticles.LIGHT_MOTE.get(), w.getX() + (at.x - w.getX()) * i / 12, p.getEyeY() + (at.y - p.getEyeY()) * i / 12, w.getZ() + (at.z - w.getZ()) * i / 12, 4, 0.08, 0.08, 0.08, 0);
        Vec3 there = at.add(0, 0.6, 0);
        Scheduler.later(24, () -> {
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), there.x, there.y, there.z, 24, 0.3, 0.4, 0.3, 0.03);
            level.playSound(null, BlockPos.containing(there), ModSounds.PLUMB_FOUND.get(), SoundSource.NEUTRAL, 1, 1);
            if (!p.isRemoved()) LightFolk.gift(p, "cast", there);
        });
    }

    /** Everybody who stands at the door gets their own. */
    public static void doorGives(WonderEntity w, ServerPlayer p) {
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o.isSpectator() || o.distanceToSqr(w) > 10 * 10) continue;
            o.displayClientMessage(LightFolk.quiet("Оттуда пахнет ужином. Вам протянули что-то и не вышли."), true);
            LightFolk.gift(o, "lone_door", w.position().add(0, 1.2, 0));
            FearDirector.quiet(o.getUUID());
        }
    }

    /** What comes back for one thing. Things that are one of a kind come back as they were. */
    static List<ItemStack> wellAnswer(ItemStack in, Random r) {
        if (in.getMaxStackSize() == 1 || in.hasTag() || in.getRarity() == Rarity.EPIC || in.getItem() instanceof net.minecraft.world.item.BlockItem b && b.getBlock().asItem().getMaxStackSize() == 1) return List.of(in);
        if (in.getItem() instanceof FindItem f) return List.of(new ItemStack(ModItems.FINDS.get(FindItem.Kind.values()[(f.kind.ordinal() + 1 + r.nextInt(3)) % 4]).get()));
        Item[][] pairs = {{ModItems.DARK_SHARD.get(), ModItems.LIGHT_SHARD.get()}, {ModItems.DUSK_DUST.get(), ModItems.LUMEN_RESIN.get()}, {ModItems.STAR_GLASS.get(), ModItems.ECHO_CRYSTAL.get()}};
        for (Item[] two : pairs) for (int i = 0; i < 2; i++) if (in.is(two[i])) return List.of(new ItemStack(two[1 - i], 2));
        int k = r.nextInt(20);
        if (k < 12) return List.of(in.copyWithCount(2));
        if (k < 17) return List.of(in, new ItemStack(ModItems.FINDS.get(FindItem.Kind.values()[r.nextInt(4)]).get()));
        return List.of(in);
    }

    public static void wellGives(ServerLevel level, WonderEntity w, ServerPlayer p, ItemStack in) {
        List<ItemStack> out = wellAnswer(in, RANDOM);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), w.getX(), w.getY() + 0.9, w.getZ(), 16, 0.3, 0.2, 0.3, 0.03);
        for (ItemStack s : out) {
            if (p != null && !p.isRemoved() && p.level() == level && p.distanceToSqr(w) < 16 * 16) hand(p, w.position().add(0, 1, 0), s);
            else level.addFreshEntity(new ItemEntity(level, w.getX(), w.getY() + 1, w.getZ(), s));
        }
        if (p != null && out.size() == 1 && out.get(0) == in) p.displayClientMessage(LightFolk.quiet("Вернулось то же самое. Кажется, его там рассмотрели."), true);
    }

    // ------------------------------------------------------------------ the plumb

    /** Finds a day with the plumb, and seconds of rest after each. */
    static final int FINDS_A_DAY = 5, REST = 30;

    /** Where the cord should pull this player now. */
    static Vec3 buried(ServerPlayer p) {
        return spot(p.serverLevel(), WorldState.get(p.server), p.position(), p.getYRot(), 200, 14, 28);
    }

    /** How many are left today for this player. */
    static int left(ServerPlayer p) {
        CompoundTag t = of(p);
        long day = p.server.overworld().getDayTime() / 24000;
        if (t.getLong("day") != day || !t.contains("found")) {
            t.putLong("day", day);
            t.putInt("found", 0);
        }
        return FINDS_A_DAY - t.getInt("found");
    }

    static void dug(ServerPlayer p, Vec3 at) {
        CompoundTag t = of(p);
        t.putInt("found", t.getInt("found") + 1);
        t.putLong("rest", p.server.overworld().getGameTime() + REST * 20L);
        ServerLevel level = p.serverLevel();
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), at.x, at.y + 0.3, at.z, 16, 0.3, 0.2, 0.3, 0.03);
        level.playSound(null, BlockPos.containing(at), ModSounds.PLUMB_FOUND.get(), SoundSource.PLAYERS, 1, 1);
        LightFolk.gift(p, "plumb", at.add(0, 0.4, 0));
    }

    static boolean resting(ServerPlayer p) {
        return of(p).getLong("rest") > p.server.overworld().getGameTime();
    }

    // ------------------------------------------------------------------ commands and tests

    /** For the operator: brings one of them next to the player. */
    public static String call(ServerPlayer p, int kind) {
        WorldState state = WorldState.get(p.server);
        if (state.corePos == null) return "no core";
        if (kind < 0) {
            if (surveyor != null) surveyor.discard();
            surveyor = bring(p.serverLevel(), state, p);
            return surveyor == null ? "Рядом со Стеной нет места." : "Призвано за границей света.";
        }
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(5));
        return place(p.serverLevel(), new Vec3(at.x, p.getY(), at.z), kind, p.getYRot() + 180) == null ? "Не вышло." : "Призвано.";
    }

    /**
     * Server test without players: the Surveyor works on both sides of the Wall, the door opens to the right knocks only,
     * the well gives back, nothing is left behind.
     */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        stopping();
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        SurveyorEntity s = ModEntities.SURVEYOR.get().create(level);
        s.moveTo(cx + state.radius + 5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) (cx + state.radius + 5), (int) cz), cz, 0, 0);
        s.unattended = true;
        s.curious();
        level.addFreshEntity(s);
        // Both stand high in the air over the Wall, on glass that is taken away again.
        List<BlockPos> glass = new ArrayList<>();
        WonderEntity[] w = new WonderEntity[2];
        for (int i = 0; i < 2; i++) {
            BlockPos at = BlockPos.containing(cx + state.radius + 6, 230, cz + i * 5);
            level.setBlock(at, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 2);
            glass.add(at);
            w[i] = place(level, Vec3.atBottomCenterOf(at.above()), i == 0 ? WonderEntity.DOOR : WonderEntity.WELL, 0);
        }
        w[1].pretend(0, new ItemStack(ModItems.DARK_SHARD.get()));
        Scheduler.later(1, () -> w[0].pretend(1, ItemStack.EMPTY));
        watch(s, w, glass, 0, new int[3]);
        Random r = new Random(5);
        int doubled = 0, lost = 0;
        for (int i = 0; i < 200; i++) {
            int n = 0;
            for (ItemStack o : wellAnswer(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE), r)) n += o.getCount();
            if (n == 0) lost++;
            if (n > 1) doubled++;
        }
        ItemStack key = new ItemStack(ModItems.CORE_KEY.get());
        List<ItemStack> same = wellAnswer(key, r);
        return "Outside: test started, well lost " + lost + ", more " + (doubled > 120) + ", key kept " + (same.size() == 1 && same.get(0) == key);
    }

    /** seen: knocks answered, opened at, the shard came back. */
    private static void watch(SurveyorEntity s, WonderEntity[] w, List<BlockPos> glass, int t, int[] seen) {
        Scheduler.later(5, () -> {
            ServerLevel level = (ServerLevel) s.level();
            if (w[0].listens()) {
                // The first answer is wrong on purpose.
                w[0].pretend(seen[0] == 0 ? w[0].wanted() + 1 : w[0].wanted(), ItemStack.EMPTY);
                seen[0]++;
            }
            if (w[0].isOpen() && seen[1] == 0) seen[1] = seen[0];
            if (seen[2] == 0) for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, w[1].getBoundingBox().inflate(4, 8, 4))) {
                if (!e.getItem().is(ModItems.LIGHT_SHARD.get())) continue;
                seen[2] = e.getItem().getCount();
                e.discard();
            }
            if (t < 20 * 150) {
                watch(s, w, glass, t + 5, seen);
                return;
            }
            int kinds = 0;
            for (int i = 1; i < SurveyorEntity.TALK; i++) if (s.did[i] > 0) kinds++;
            boolean lived = !s.isRemoved();
            stopping();
            BlockPos at = s.blockPosition();
            s.discard();
            for (WonderEntity x : w) x.discard();
            glass.forEach(g -> level.removeBlock(g, false));
            boolean light = com.snowikss.fadedworld.entity.LightDweller.leftover(level, at);
            FadedWorld.LOGGER.info("Outside: surveyor alive {}, did {} kinds, outside {}, inside {}, door opened after {} answers, well gave {}, light left behind {}", lived, kinds, s.wasOut, s.wasIn, seen[1], seen[2], light);
        });
    }

    private Outside() {}
}
