package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.UmbraEntity;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEffects;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * SPOILERS. The Darkness in person: when she comes, what she asks for and what she pays with. She never asks for more Darkness,
 * never punishes and never says whom to believe. By player in WorldState.umbra.
 */
public final class Umbra {
    private static final Random RANDOM = new Random();
    /** Seconds beyond the Wall before the first visit, between visits, and when something is done. */
    private static final int FIRST = 60, NEXT = 300, SOON = 15;
    private static final int TASKS_A_DAY = 3, FAVOUR = 10 * 60 * 20;
    /** Choices over her head: rows of client/Choices. */
    private static final int TAKE = 6, PAY = 7;

    private static final int BRING = 0, STAND = 1, WALK = 2, SHADOWS = 3, PLANT = 4;
    private static final String[] KIND = {"bring", "stand", "walk", "shadows", "plant"};
    private static final int[] GOAL = {0, 60, 35, 3, 3};

    private record Thing(String key, Supplier<Item> item, int count) {}

    private static final List<Thing> THINGS = List.of(
            new Thing("bread", () -> Items.BREAD, 3), new Thing("book", () -> Items.BOOK, 1), new Thing("glass_bottle", () -> Items.GLASS_BOTTLE, 3),
            new Thing("candle", () -> Items.CANDLE, 2), new Thing("apple", () -> Items.APPLE, 3), new Thing("feather", () -> Items.FEATHER, 4),
            new Thing("paper", () -> Items.PAPER, 6), new Thing("smoldering_ember", ModItems.SMOLDERING_EMBER, 3), new Thing("light_shard", ModItems.LIGHT_SHARD, 2));

    private static final Map<UUID, UmbraEntity> HERE = new HashMap<>();
    /** Until when she is in the middle of a sentence and does not listen. */
    private static final Map<UUID, Long> SPEAKS = new HashMap<>();
    private static final Map<UUID, Long> STRUCK = new HashMap<>();
    private static final Map<UUID, Vec3> STOOD = new HashMap<>();

    static void clear() {
        HERE.clear();
        SPEAKS.clear();
        STRUCK.clear();
        STOOD.clear();
    }

    /** Before the world is saved: she is not saved. */
    static void stopping() {
        HERE.values().forEach(UmbraEntity::discard);
        clear();
    }

    private static CompoundTag of(MinecraftServer server, UUID id) {
        WorldState state = WorldState.get(server);
        if (!state.umbra.contains(id.toString())) state.umbra.put(id.toString(), new CompoundTag());
        state.setDirty();
        return state.umbra.getCompound(id.toString());
    }

    private static CompoundTag of(ServerPlayer p) {
        return of(p.server, p.getUUID());
    }

    // ------------------------------------------------------------------ light and dark

    /** Inside the protected circle. */
    static boolean lit(MinecraftServer server, Vec3 at) {
        WorldState s = WorldState.get(server);
        return s.corePos != null && !s.prelude && Border.distToCenter(s, at) <= s.radius;
    }

    static boolean lit(ServerPlayer p) {
        return p.level() == p.server.overworld() && lit(p.server, p.position());
    }

    static boolean dark(ServerLevel level, Vec3 at) {
        WorldState s = WorldState.get(level.getServer());
        return level == level.getServer().overworld() && s.corePos != null && !s.prelude && Border.distToCenter(s, at) > s.radius + 0.5;
    }

    // ------------------------------------------------------------------ when she comes

    static void everySecond(MinecraftServer server, WorldState state) {
        HERE.values().removeIf(UmbraEntity::isRemoved);
        if (state.corePos == null || state.prelude) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            boolean dark = dark(p.serverLevel(), p.position());
            favours(p, dark);
            if (!dark) continue;
            progress(p, state);
            CompoundTag t = of(p);
            if (p.isCreative() || HERE.containsKey(p.getUUID()) || state.phase != Phase.GATHERING || NightEvents.isActive()) continue;
            int wait = t.contains("next") ? t.getInt("next") : FIRST;
            if (wait > 0) {
                t.putInt("next", wait - 1);
                continue;
            }
            // Not over somebody's shoulder in a fight, not under the ground, not in the place that is quiet already.
            boolean busy = p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 200;
            boolean deep = p.getY() < p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) - 6;
            boolean nothing = t.getBoolean("met") && !t.contains("task") && left(p) <= 0;
            if (busy || deep || nothing || Border.distToCenter(state, p) < state.radius + 8 || Quiet.calm(state, p)) continue;
            Vec3 at = ahead(p);
            if (at == null) t.putInt("next", 10);
            else come(p, at, false);
        }
    }

    /** In front of the player and a little aside, 6 to 8 blocks away: farther off the murk would hide her. */
    private static Vec3 ahead(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        for (int i = 0; i < 24; i++) {
            double a = Math.toRadians(p.getYRot() + (RANDOM.nextDouble() - 0.5) * (70 + i * 12)), d = 5.5 + RANDOM.nextDouble() * 2.5;
            Vec3 at = Outside.ground(p.serverLevel(), p.getX() - Math.sin(a) * d, p.getZ() + Math.cos(a) * d);
            if (at != null && Math.abs(at.y - p.getY()) < 5 && Border.distToCenter(state, at) > state.radius + 3) return at;
        }
        return null;
    }

    private static UmbraEntity come(ServerPlayer p, Vec3 at, boolean called) {
        ServerLevel level = p.serverLevel();
        UmbraEntity e = ModEntities.UMBRA.get().create(level);
        if (e == null) return null;
        UmbraEntity old = HERE.remove(p.getUUID());
        if (old != null) old.discard();
        float yaw = (float) Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90;
        e.moveTo(at.x, at.y, at.z, yaw, 0);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        e.comeTo(p);
        level.addFreshEntity(e);
        HERE.put(p.getUUID(), e);
        of(p).putInt("next", NEXT);
        level.playSound(null, e.blockPosition(), ModSounds.WELL_BACK.get(), SoundSource.NEUTRAL, 0.8F, 0.6F);
        int first = 30;
        if (called) first += say(p, "umbra.called");
        SPEAKS.put(p.getUUID(), now(p) + first);
        after(p, e, first, () -> turn(p, e));
        return e;
    }

    /** Somebody crouched at a Niche. */
    static void called(ServerPlayer p, BlockPos nook) {
        UmbraEntity e = HERE.get(p.getUUID());
        if (e != null && !e.isRemoved() && !e.leaving()) return;
        if (NightEvents.isActive() || WorldState.get(p.server).phase != Phase.GATHERING) {
            p.displayClientMessage(LightFolk.quiet("Никто не отвечает. Не сейчас."), true);
            return;
        }
        Vec3 at = beside(p.serverLevel(), nook, p.position());
        if (at == null) p.displayClientMessage(LightFolk.quiet("Рядом с Нишей негде встать."), true);
        else come(p, at, true);
    }

    /** A free place on the floor two or three steps from the block, not on the player. */
    private static Vec3 beside(ServerLevel level, BlockPos b, Vec3 not) {
        for (int i = 0; i < 40; i++) {
            BlockPos q = b.offset(RANDOM.nextInt(7) - 3, 1 - i % 3, RANDOM.nextInt(7) - 3);
            Vec3 at = Vec3.atBottomCenterOf(q);
            if (at.distanceToSqr(not) < 2 * 2 || q.distManhattan(b) < 2 || !dark(level, at)) continue;
            if (!level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)) continue;
            if (free(level, q) && free(level, q.above()) && free(level, q.above(2))) return at;
        }
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
    }

    // ------------------------------------------------------------------ the talk

    private static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    /** Says one of the lines to this player; returns its length with the pause after it. */
    private static int say(ServerPlayer p, String key) {
        return say(p, Lines.INSTANCE.pick(key));
    }

    private static int say(ServerPlayer p, Lines.Line line) {
        Voices.say(p.server, line, List.of(p), null);
        return line.ticks() + 14;
    }

    private static void after(ServerPlayer p, UmbraEntity e, int ticks, Runnable what) {
        Scheduler.later(ticks, () -> {
            if (!e.isRemoved() && !e.leaving() && !p.isRemoved()) what.run();
        });
    }

    private static void busy(ServerPlayer p, int ticks) {
        SPEAKS.put(p.getUUID(), now(p) + ticks);
    }

    public static void touched(ServerPlayer p, UmbraEntity e) {
        if (!p.getUUID().equals(e.whose()) || e.choice() != 0 || now(p) < SPEAKS.getOrDefault(p.getUUID(), 0L)) return;
        turn(p, e);
    }

    /** Her turn to speak: whatever stands between her and this player now. */
    private static void turn(ServerPlayer p, UmbraEntity e) {
        CompoundTag t = of(p);
        if (!t.getBoolean("met")) {
            int ticks = 0;
            for (Lines.Line l : Lines.INSTANCE.sequence("scene.umbra.hello")) ticks += say(p, l);
            busy(p, ticks);
            e.soon(ticks + 90 * 20);
            after(p, e, Math.max(1, ticks - 60), () -> {
                if (t.getBoolean("met")) return;
                t.putBoolean("met", true);
                e.act(UmbraEntity.GIVE, 50);
                Outside.hand(p, e.position().add(0, 1.3, 0), new ItemStack(ModItems.NIGHT_NOOK.get()));
            });
            after(p, e, ticks, () -> offer(p, e));
            return;
        }
        if (!t.contains("task")) {
            offer(p, e);
            return;
        }
        CompoundTag task = t.getCompound("task");
        if (task.getInt("kind") == BRING) take(p, e, task);
        if (task.getBoolean("done")) {
            int ticks = say(p, "umbra.done");
            e.act(UmbraEntity.LISTEN, ticks + 200);
            busy(p, ticks);
            after(p, e, ticks / 2, () -> e.ask(PAY));
            return;
        }
        int ticks = say(p, "umbra.wait");
        busy(p, ticks);
        e.soon(ticks + 20 * 20);
        show(p, task);
    }

    private static int left(ServerPlayer p) {
        CompoundTag t = of(p);
        long day = p.server.overworld().getDayTime() / 24000;
        if (t.getLong("day") != day || !t.contains("today")) {
            t.putLong("day", day);
            t.putInt("today", 0);
        }
        return TASKS_A_DAY - t.getInt("today");
    }

    private static void offer(ServerPlayer p, UmbraEntity e) {
        CompoundTag t = of(p);
        if (left(p) <= 0) {
            int ticks = say(p, "umbra.enough");
            busy(p, ticks);
            e.soon(ticks);
            return;
        }
        CompoundTag o = t.getCompound("offer");
        if (o.isEmpty()) t.put("offer", o = invent(t));
        int kind = o.getInt("kind");
        int ticks = say(p, kind == BRING ? "umbra.bring." + THINGS.get(o.getInt("thing")).key : "umbra.offer." + KIND[kind]);
        busy(p, ticks);
        e.act(UmbraEntity.LISTEN, ticks + 200);
        show(p, o);
        after(p, e, ticks / 2, () -> e.ask(TAKE));
    }

    /** Not the same kind twice in a row, and not the same thing until the others were asked for. */
    private static CompoundTag invent(CompoundTag t) {
        CompoundTag o = new CompoundTag();
        int kind = t.contains("last") ? (t.getInt("last") + 1 + RANDOM.nextInt(4)) % 5 : BRING;
        t.putInt("last", kind);
        o.putInt("kind", kind);
        o.putInt("goal", GOAL[kind]);
        if (kind == BRING) {
            int n = t.contains("thing") ? (t.getInt("thing") + 1) % THINGS.size() : RANDOM.nextInt(THINGS.size());
            t.putInt("thing", n);
            o.putInt("thing", n);
            o.putInt("goal", THINGS.get(n).count);
        }
        return o;
    }

    public static void answered(ServerPlayer p, UmbraEntity e, int asked, boolean first) {
        CompoundTag t = of(p);
        if (asked == TAKE && t.contains("offer") && !t.contains("task")) {
            if (first) {
                CompoundTag task = t.getCompound("offer").copy();
                t.put("task", task);
                t.putInt("today", t.getInt("today") + 1);
                show(p, task);
            }
            t.remove("offer");
            int ticks = say(p, first ? "umbra.accept" : "umbra.refuse");
            if (first && !t.getBoolean("grow")) {
                t.putBoolean("grow", true);
                ticks += say(p, "umbra.grow");
            }
            e.act(UmbraEntity.REST, 0);
            busy(p, ticks);
            e.soon(ticks + 20);
            // Perhaps the thing is in the pockets already.
            CompoundTag task = t.getCompound("task");
            if (first && task.getInt("kind") == BRING && has(p, THINGS.get(task.getInt("thing")).item.get()) >= task.getInt("goal")) {
                e.soon(ticks + 90 * 20);
                after(p, e, ticks, () -> turn(p, e));
            }
        } else if (asked == PAY && t.getCompound("task").getBoolean("done")) {
            t.remove("task");
            e.act(UmbraEntity.GIVE, 60);
            int ticks = first ? favour(p) : things(p, e.position().add(0, 1.3, 0));
            busy(p, ticks);
            e.soon(ticks + 90 * 20);
            after(p, e, ticks, () -> offer(p, e));
        }
    }

    public static void struck(ServerPlayer p, UmbraEntity e) {
        say(p, "umbra.hit");
        e.leave();
    }

    // ------------------------------------------------------------------ what she asks for

    private static int has(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return p.getOffhandItem().is(item) ? n + p.getOffhandItem().getCount() : n;
    }

    private static void take(ServerPlayer p, UmbraEntity e, CompoundTag task) {
        Item item = THINGS.get(task.getInt("thing")).item.get();
        int want = task.getInt("goal") - task.getInt("have"), took = 0;
        List<ItemStack> all = new ArrayList<>(p.getInventory().items);
        all.add(p.getOffhandItem());
        for (ItemStack s : all) {
            // Something with a name or a history is not a thing to give away unasked.
            if (took >= want || !s.is(item) || s.hasTag()) continue;
            int n = Math.min(want - took, s.getCount());
            s.shrink(n);
            took += n;
        }
        if (took == 0) return;
        e.act(UmbraEntity.GIVE, 40);
        p.level().playSound(null, e.blockPosition(), ModSounds.WELL_DROP.get(), SoundSource.NEUTRAL, 0.5F, 0.8F);
        add(p, task, took);
    }

    private static void progress(ServerPlayer p, WorldState state) {
        CompoundTag task = of(p).getCompound("task");
        if (task.isEmpty() || task.getBoolean("done")) return;
        int kind = task.getInt("kind");
        if (kind == WALK) {
            int far = (int) (Border.distToCenter(state, p) - state.radius);
            if (far > task.getInt("have")) add(p, task, far - task.getInt("have"));
        } else if (kind == STAND) {
            Vec3 before = STOOD.put(p.getUUID(), p.position());
            if (before != null && before.distanceToSqr(p.position()) < 0.05 && !LightItems.holdsLight(p)) add(p, task, 1);
        }
    }

    private static void did(ServerPlayer p, int kind) {
        CompoundTag task = of(p).getCompound("task");
        if (!task.isEmpty() && task.getInt("kind") == kind && !task.getBoolean("done") && dark(p.serverLevel(), p.position())) add(p, task, 1);
    }

    static void shadowKilled(ServerPlayer p) {
        did(p, SHADOWS);
    }

    static void planted(ServerPlayer p, BlockPos pos, BlockState s) {
        if ((s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)) && dark(p.serverLevel(), pos.getCenter())) did(p, PLANT);
    }

    private static void add(ServerPlayer p, CompoundTag task, int n) {
        int have = Math.min(task.getInt("goal"), task.getInt("have") + n);
        task.putInt("have", have);
        WorldState.get(p.server).setDirty();
        if (have >= task.getInt("goal")) {
            task.putBoolean("done", true);
            CompoundTag t = of(p);
            t.putInt("next", Math.min(SOON, t.getInt("next")));
            if (task.getInt("kind") != BRING) {
                p.displayClientMessage(LightFolk.quiet("Сделано. Тьма это видела."), true);
                p.playNotifySound(ModSounds.WELL_BACK.get(), SoundSource.PLAYERS, 0.6F, 0.8F);
            }
        } else show(p, task);
    }

    /** What the task is, in the words of the rules: her own words are not always clear. */
    private static String words(CompoundTag task) {
        return switch (task.getInt("kind")) {
            case STAND -> "постоять во тьме без света в руках, секунд";
            case WALK -> "отойти от Стены, блоков";
            case SHADOWS -> "уложить теней за Стеной";
            case PLANT -> "посадить цветов или саженцев за Стеной";
            default -> "принести: " + new ItemStack(THINGS.get(task.getInt("thing")).item.get()).getHoverName().getString();
        };
    }

    private static void show(ServerPlayer p, CompoundTag task) {
        p.displayClientMessage(LightFolk.quiet("Просьба Тьмы: " + words(task) + " " + task.getInt("have") + "/" + task.getInt("goal")), true);
    }

    // ------------------------------------------------------------------ what she pays with

    private static final Map<String, Supplier<MobEffect>> FAVOURS = new java.util.LinkedHashMap<>();

    static {
        FAVOURS.put("unseen", ModEffects.UNSEEN);
        FAVOURS.put("untwisted", ModEffects.UNTWISTED);
        FAVOURS.put("her_eyes", ModEffects.HER_EYES);
    }

    /** One that is not in force now, if there is one. */
    private static int favour(ServerPlayer p) {
        List<String> free = new ArrayList<>();
        FAVOURS.forEach((k, e) -> {
            if (!p.hasEffect(e.get())) free.add(k);
        });
        List<String> from = free.isEmpty() ? new ArrayList<>(FAVOURS.keySet()) : free;
        String k = from.get(RANDOM.nextInt(from.size()));
        p.addEffect(new MobEffectInstance(FAVOURS.get(k).get(), FAVOUR, 0, false, false, true));
        STRUCK.remove(p.getUUID());
        p.serverLevel().sendParticles(ModParticles.DARK_WISP.get(), p.getX(), p.getY() + 1, p.getZ(), 24, 0.4, 0.7, 0.4, 0.01);
        return say(p, "umbra." + k);
    }

    private static int things(ServerPlayer p, Vec3 from) {
        Outside.hand(p, from, new ItemStack(ModItems.MIDNIGHT.get(), 2));
        Outside.hand(p, from, new ItemStack(ModItems.HUSH_SILK.get(), 1 + RANDOM.nextInt(2)));
        LightFolk.gift(p, "umbra", from);
        return say(p, "umbra.things");
    }

    /** Their time runs only beyond the Wall. */
    private static void favours(ServerPlayer p, boolean dark) {
        if (!dark) for (Supplier<MobEffect> s : FAVOURS.values()) {
            MobEffectInstance i = p.getEffect(s.get());
            if (i != null && i.getDuration() < FAVOUR) p.addEffect(new MobEffectInstance(s.get(), i.getDuration() + 20, 0, false, false, true));
        }
        if (!dark) return;
        MobEffectInstance eyes = p.getEffect(ModEffects.HER_EYES.get()), sight = p.getEffect(MobEffects.NIGHT_VISION);
        if (eyes != null && (sight == null || sight.getDuration() < 240)) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, false, false, false));
        if (p.hasEffect(ModEffects.UNSEEN.get())) for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), m -> m.getTarget() == p && blind(m, p))) m.setTarget(null);
    }

    /** This one does not know the player now. Whoever is hit remembers for a while; the great beasts and what comes at night to the Core do not care. */
    static boolean blind(LivingEntity m, Player p) {
        return m instanceof Enemy && m.getMaxHealth() <= 100 && p instanceof ServerPlayer sp && sp.hasEffect(ModEffects.UNSEEN.get()) && !NightEvents.isActive()
                && now(sp) - STRUCK.getOrDefault(sp.getUUID(), -1000L) > 300 && dark(sp.serverLevel(), sp.position());
    }

    static void hit(ServerPlayer p) {
        STRUCK.put(p.getUUID(), now(p));
    }

    // ------------------------------------------------------------------ what is kept in the dark

    /**
     * A thing of the night has been brought into the light: it lies in its owner's Niche again. "more" waits there until the Niche
     * is opened, so an open one cannot overwrite it.
     */
    static void slip(ServerPlayer p, ItemStack s) {
        if (s.isEmpty()) return;
        keep(of(p), s);
        s.setCount(0);
        p.displayClientMessage(LightFolk.quiet("Осталось во тьме. Ищи в Нише."), true);
        p.playNotifySound(ModSounds.WELL_DROP.get(), SoundSource.PLAYERS, 0.4F, 0.7F);
    }

    private static void keep(CompoundTag t, ItemStack s) {
        ListTag more = t.getList("more", Tag.TAG_COMPOUND);
        more.add(s.save(new CompoundTag()));
        t.put("more", more);
    }

    private static final int SLOTS = 27;

    /** The store of this player with everything that came back put into the free places. */
    private static SimpleContainer store(CompoundTag t) {
        SimpleContainer c = new SimpleContainer(SLOTS);
        for (Tag i : t.getList("slots", Tag.TAG_COMPOUND)) {
            CompoundTag s = (CompoundTag) i;
            c.setItem(s.getByte("slot"), ItemStack.of(s));
        }
        ListTag still = new ListTag();
        for (Tag i : t.getList("more", Tag.TAG_COMPOUND)) {
            ItemStack rest = c.addItem(ItemStack.of((CompoundTag) i));
            if (!rest.isEmpty()) still.add(rest.save(new CompoundTag()));
        }
        t.put("more", still);
        save(t, c);
        return c;
    }

    private static void save(CompoundTag t, SimpleContainer c) {
        ListTag all = new ListTag();
        for (int i = 0; i < SLOTS; i++) if (!c.getItem(i).isEmpty()) {
            CompoundTag s = c.getItem(i).save(new CompoundTag());
            s.putByte("slot", (byte) i);
            all.add(s);
        }
        t.put("slots", all);
    }

    static void open(ServerPlayer p, BlockPos nook) {
        CompoundTag t = of(p);
        SimpleContainer c = store(t);
        c.addListener(x -> {
            save(t, c);
            WorldState.get(p.server).setDirty();
        });
        p.level().playSound(null, nook, ModSounds.WELL_DROP.get(), SoundSource.BLOCKS, 0.4F, 0.7F);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x3, id, inv, c, 3) {
            @Override
            public boolean stillValid(Player q) {
                return q.distanceToSqr(nook.getCenter()) < 64 && q.level().getBlockState(nook).is(ModBlocks.NIGHT_NOOK.get());
            }
        }, Component.translatable("block.fadedworld.night_nook")));
    }

    // ------------------------------------------------------------------ commands and tests

    /** For the operator: she comes now. */
    public static String call(ServerPlayer p) {
        Vec3 at = ahead(p);
        if (at == null) return "Рядом нет места (нужна открытая земля за Стеной).";
        come(p, at, false);
        return "Призвано.";
    }

    /** Server test without players: the words are all there, the blocks stay in the dark and leave the light, the pool doubles, the store loses nothing. */
    public static String selfTest(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return "no core";
        ServerLevel level = server.overworld();
        List<String> keys = new ArrayList<>(List.of("scene.umbra.hello", "umbra.accept", "umbra.refuse", "umbra.wait", "umbra.done", "umbra.things", "umbra.enough", "umbra.hit", "umbra.grow", "umbra.called"));
        THINGS.forEach(t -> keys.add("umbra.bring." + t.key));
        for (int i = 1; i < KIND.length; i++) keys.add("umbra.offer." + KIND[i]);
        FAVOURS.keySet().forEach(k -> keys.add("umbra." + k));
        long mute = keys.stream().filter(k -> Lines.INSTANCE.sequence(k).isEmpty()).count();

        BlockPos in = state.corePos.atY(230), out = BlockPos.containing(state.corePos.getX() + state.radius + 6, 230, state.corePos.getZ());
        BlockState nook = ModBlocks.NIGHT_NOOK.get().defaultBlockState();
        boolean stays = false, leaves = false;
        for (BlockPos b : List.of(in, out)) {
            level.setBlock(b, nook, 2);
            nook.randomTick(level, b, level.random);
            if (b == in) leaves = level.getBlockState(b).isAir();
            else stays = level.getBlockState(b).is(nook.getBlock());
            level.removeBlock(b, false);
        }
        level.setBlock(out, ModBlocks.NIGHT_POOL.get().defaultBlockState(), 2);
        int early = 0, late = 0;
        if (level.getBlockEntity(out) instanceof NightPoolBlockEntity pool) {
            pool.put(new ItemStack(Items.IRON_INGOT, 8), NightBlocks.Pool.TIME);
            for (ItemStack s : pool.take()) early += s.getCount();
            pool.put(new ItemStack(Items.IRON_INGOT, 8), 0);
            pool.ripen();
            for (ItemStack s : pool.take()) late += s.getCount();
        }
        level.removeBlock(out, false);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(in).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);

        CompoundTag t = new CompoundTag();
        for (int i = 0; i < 40; i++) keep(t, new ItemStack(Items.IRON_SWORD));
        int kept = count(store(t));
        SimpleContainer c = store(t);
        c.clearContent();
        save(t, c);
        kept += count(store(t));
        return "Umbra: mute " + mute + ", stays in the dark " + stays + ", leaves the light " + leaves + ", pool " + early + " then " + late + ", kept " + kept;
    }

    private static int count(SimpleContainer c) {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) n += c.getItem(i).getCount();
        return n;
    }

    /** Client test with a real player in the dark: a whole deal from the first word to things that do not go into the light. */
    public static void playTest(ServerPlayer p, java.util.function.Consumer<String> report) {
        CompoundTag t = of(p);
        for (String k : new ArrayList<>(t.getAllKeys())) t.remove(k);
        t.putBoolean("met", true);
        t.putBoolean("grow", true);
        CompoundTag o = new CompoundTag();
        o.putInt("goal", 3);
        t.put("offer", o);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(Items.BREAD, 5));
        UmbraEntity e = come(p, p.position().add(0, 0, -4), false);
        answered(p, e, TAKE, true);
        turn(p, e);
        boolean paid = t.getCompound("task").getBoolean("done") && has(p, Items.BREAD) == 2;
        answered(p, e, PAY, false);
        Scheduler.later(60, () -> {
            for (var i : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(12))) {
                p.getInventory().add(i.getItem());
                i.discard();
            }
            int n = has(p, ModItems.MIDNIGHT.get());
            for (ItemStack s : p.getInventory().items) if (s.is(ModItems.MIDNIGHT.get())) slip(p, s);
            SimpleContainer c = store(t);
            report.accept("Umbra test: bread taken " + paid + ", midnight " + n + ", left in the pockets " + has(p, ModItems.MIDNIGHT.get()) + ", in the niche " + c.countItem(ModItems.MIDNIGHT.get()));
        });
    }

    private Umbra() {}
}
