package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.BeastEntity;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.EmberBolt;
import com.snowikss.fadedworld.entity.ExtinctEntity;
import com.snowikss.fadedworld.network.CallingPacket;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.GesturePacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the four classes are: what each can do from the first minute, their key skills, and the moment of choosing.
 * The tree ({@link Rays}) only makes these stronger. The Keeper's view through the Core is in {@link KeeperWatch}.
 */
public final class Callings {
    /** Above the class (three low bits, ordinal + 1) in what every client knows about every player. */
    public static final int VEILED = 8, GROWN = 16, LIFTED = 32, TORCH = 64, WATCHING = 128, SMOKE = 256;
    /** Filled on the client by {@link CallingPacket}; {@link DarkSight} and the renderers read it. */
    public static final Map<UUID, Integer> LOOKS = new HashMap<>();

    private static final UUID PACE = UUID.fromString("5b0b8f0e-6a53-4f8c-9a0a-7a1f5f0c61d2");
    /** Blocks around the Core that are home for its Keeper, and those where it heals and strikes. */
    public static final double HOME = 16, HEARTH = 6, STRIKES = 10;
    private static final int REVEALED = 10 * 20;

    private static final class State {
        /** Game times: when the key skill is ready again, until when it works, until when a stroke has given the Shadow away, until when they are weak after the dark. */
        long ready, until, seen, weak;
        int wait = 1;
        double liftY;
        long shot;
        boolean veiled, grown, lifted, fed, smoke;
        String team = "";
        BlockPos step = BlockPos.ZERO, trod = BlockPos.ZERO;
        /** When the Grower's last seed of light flew. */
        long seed;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<Integer, Long> BLIND = new HashMap<>();
    /** Who died beyond the Wall with nobody to pick them up. */
    private static final Set<UUID> DIED_DARK = new HashSet<>();

    private static State state(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    private static PlayerRecord record(ServerPlayer p) {
        return WorldState.get(p.server).player(p.getUUID());
    }

    public static boolean is(Player p, Rays.Branch b) {
        if (!(p instanceof ServerPlayer sp)) return (LOOKS.getOrDefault(p.getUUID(), 0) & 7) == b.ordinal() + 1;
        PlayerRecord r = WorldState.get(sp.server).players.get(sp.getUUID());
        return r != null && r.rayClass.equals(b.id);
    }

    /** Client: what this player is doing right now, see the constants above. */
    public static boolean shows(Player p, int flag) {
        return (LOOKS.getOrDefault(p.getUUID(), 0) & flag) != 0;
    }

    private static boolean beyond(WorldState s, ServerPlayer p) {
        return s.corePos != null && !s.prelude && p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD && Border.distToCenter(s, p.position()) > s.radius;
    }

    /** Near the Core itself, whatever the height. */
    private static boolean nearCore(WorldState s, ServerPlayer p, double dist) {
        return s.corePos != null && p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD && p.distanceToSqr(Vec3.atCenterOf(s.corePos)) < dist * dist;
    }

    /** Where the strength of the Core reaches its Keeper: around the Core and around its ember. */
    private static boolean atHome(WorldState s, ServerPlayer p) {
        return nearCore(s, p, HOME) || CoreEmbers.warms(p.position());
    }

    private static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    private static boolean ordinary(LivingEntity m) {
        return !(m instanceof BeastEntity) && !(m instanceof ExtinctEntity);
    }

    // ------------------------------------------------------------------ the choice

    private static final Set<UUID> ASKED = new HashSet<>(), WATCHED = new HashSet<>();
    private static int patience;
    /** Ticks the opening scene waits for the slowest one. */
    private static final int PATIENCE = 180 * 20;

    /** The opening scene: the screen comes up for everybody who has no class yet. */
    static void askAll(MinecraftServer server) {
        patience = PATIENCE;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (record(p).rayClass.isEmpty()) ASKED.add(p.getUUID());
        WATCHED.addAll(ASKED);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (ASKED.contains(p.getUUID())) send(p, CallingPacket.OPEN);
        FadedWorld.LOGGER.info("The choice of classes is open for {}", ASKED.size());
    }

    /** Whether the scene still waits. */
    static boolean waiting(MinecraftServer server) {
        if (ASKED.isEmpty()) return false;
        ASKED.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        if (--patience <= 0) ASKED.clear();
        if (ASKED.isEmpty()) {
            closeAll(server);
            return false;
        }
        return true;
    }

    private static void closeAll(MinecraftServer server) {
        for (UUID id : WATCHED) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) send(p, CallingPacket.CLOSE);
        }
        WATCHED.clear();
    }

    /** A hand on the Core without a class: the same choice, for one. */
    static boolean ask(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (s.phase.ordinal() <= Phase.SCENE.ordinal() || !record(p).rayClass.isEmpty()) return false;
        Voices.sayTo(p, "core", "Выбирайте с умом: больше я дать не смогу.", 90);
        send(p, CallingPacket.OPEN);
        return true;
    }

    public static void later(ServerPlayer p) {
        ASKED.remove(p.getUUID());
        WATCHED.remove(p.getUUID());
        if (record(p).rayClass.isEmpty()) p.sendSystemMessage(Component.literal("Ядро подождёт. Положи на него руку, когда решишь, или открой древо Лучей (K).").withStyle(ChatFormatting.GRAY));
        if (ASKED.isEmpty()) closeAll(p.server);
    }

    /** From Rays: the class is chosen now. */
    static void chosen(ServerPlayer p, Rays.Branch b) {
        STATES.remove(p.getUUID());
        boolean together = ASKED.remove(p.getUUID());
        FadedWorld.LOGGER.info("Class chosen: {}, still choosing {}", b.id, ASKED.size());
        Ambience.fx(p.serverLevel(), FxPacket.Kind.LIGHT_RING, p.blockPosition(), 5, 48);
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o != p) o.sendSystemMessage(Component.literal(p.getGameProfile().getName() + ": " + b.title + ".").withStyle(b.color));
        }
        if (!together) send(p, CallingPacket.CLOSE);
        else if (ASKED.isEmpty()) closeAll(p.server);
        syncAll(p.server);
    }

    // ------------------------------------------------------------------ what the clients know

    private static int look(ServerPlayer p) {
        Rays.Branch b = Rays.Branch.of(record(p).rayClass);
        State s = state(p);
        boolean lit = s.lifted && b == Rays.Branch.KEEPER;
        return (b == null ? 0 : b.ordinal() + 1) | (s.veiled ? VEILED : 0) | (s.grown ? GROWN : 0) | (lit ? LIFTED : 0)
                | (lit && beyond(WorldState.get(p.server), p) ? TORCH : 0) | (KeeperWatch.watching(p) ? WATCHING : 0) | (s.smoke ? SMOKE : 0);
    }

    private static void send(ServerPlayer to, int screen) {
        Map<UUID, Integer> all = new HashMap<>();
        for (ServerPlayer o : to.server.getPlayerList().getPlayers()) all.put(o.getUUID(), look(o));
        State s = state(to);
        long now = to.serverLevel().getGameTime();
        PlayerRecord r = record(to);
        boolean shadow = r.rayClass.equals(Rays.Branch.SHADOW.id);
        int most = shadow ? breath(r) : 0;
        Net.to(to, new CallingPacket(all, (int) Math.max(0, s.ready - now), s.wait, (int) Math.max(0, s.until - now), most, shadow ? (int) Math.max(0, most - r.darkSpent) : 0,
                KeeperWatch.noise(to), KeeperWatch.beamLeft(to), screen, ASKED.size()));
    }

    static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, CallingPacket.KEEP);
    }

    public static void onLogin(ServerPlayer p) {
        // Whatever a crash may have left on them.
        if (p.gameMode.isSurvival()) {
            p.getAbilities().mayfly = false;
            p.onUpdateAbilities();
        }
        KeeperWatch.onLogin(p);
        syncAll(p.server);
    }

    /** The class is given back. */
    public static void forget(ServerPlayer p) {
        endKey(p, state(p));
        STATES.remove(p.getUUID());
        syncAll(p.server);
    }

    public static void onLogout(ServerPlayer p) {
        KeeperWatch.end(p, "");
        endKey(p, state(p));
        STATES.remove(p.getUUID());
        ASKED.remove(p.getUUID());
        WATCHED.remove(p.getUUID());
    }

    public static void stopping(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            KeeperWatch.end(p, "");
            endKey(p, state(p));
        }
    }

    public static void clear() {
        STATES.clear();
        BLIND.clear();
        DIED_DARK.clear();
        ASKED.clear();
        WATCHED.clear();
        KeeperWatch.clear();
        CoreEmbers.clear();
    }

    // ------------------------------------------------------------------ time

    public static void tick(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        if (s.corePos == null) return;
        int t = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Rays.Branch b = Rays.Branch.of(record(p).rayClass);
            if (b == null || p.isSpectator() || !p.isAlive()) continue;
            State st = state(p);
            keyTick(p, s, b, st);
            switch (b) {
                case SHADOW -> smoke(p, st);
                case BINDER -> growth(p, s, t);
                default -> { }
            }
            if (t % 10 == 0) pace(p, s, b, st);
        }
        KeeperWatch.tick(server);
        if (t % 20 == 7) {
            CoreEmbers.everySecond(server.overworld(), s);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!p.isSpectator()) second(p, s);
            long now = server.overworld().getGameTime();
            BLIND.values().removeIf(until -> until < now);
        }
        if (t % 10 == 3) syncAll(server);
    }

    private static void second(ServerPlayer p, WorldState s) {
        PlayerRecord r = record(p);
        Rays.Branch b = Rays.Branch.of(r.rayClass);
        State st = state(p);
        st.fed = false;
        if (b == null) return;
        weakness(p, st);
        switch (b) {
            case SHADOW -> breathe(p, s, r);
            case LIGHT -> purge(p, s, r);
            case KEEPER -> keep(p, s, r, st);
            case BINDER -> thanks(p, s, r);
        }
    }

    /** How fast each class runs where it belongs, and how slowly where it does not. */
    private static void pace(ServerPlayer p, WorldState s, Rays.Branch b, State st) {
        double want = switch (b) {
            case LIGHT -> beyond(s, p) ? -0.08 : 0;
            case SHADOW -> beyond(s, p) ? 0.10 : 0;
            case KEEPER -> atHome(s, p) ? 0.15 : 0;
            case BINDER -> onGrass(p) ? Rays.has(p, "bt") ? 0.18 : 0.12 : 0;
        };
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        AttributeModifier cur = a.getModifier(PACE);
        if (cur == null ? want == 0 : cur.getAmount() == want) return;
        if (cur != null) a.removeModifier(PACE);
        if (want != 0) a.addTransientModifier(new AttributeModifier(PACE, "fadedworld class", want, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static boolean onGrass(ServerPlayer p) {
        BlockState on = p.serverLevel().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.3, p.getZ()));
        return on.is(Blocks.GRASS_BLOCK) || on.is(Blocks.MOSS_BLOCK) || on.is(Blocks.PODZOL) || on.is(BlockTags.LEAVES);
    }

    // ------------------------------------------------------------------ Shadow

    /** Seconds beyond the Wall without a lantern. */
    static int breath(PlayerRecord r) {
        return Math.min(600, 90 + Rays.stat(r, "dark"));
    }

    /** A Shadow with breath left walks out by themselves. */
    static boolean walks(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (s.phase.ordinal() < Phase.GATHERING.ordinal() || !is(p, Rays.Branch.SHADOW)) return false;
        PlayerRecord r = record(p);
        return r.darkSpent < breath(r);
    }

    private static void breathe(ServerPlayer p, WorldState s, PlayerRecord r) {
        int most = breath(r);
        if (beyond(s, p)) {
            if (p.isCreative() || Border.open(s, p.position()) || r.darkSpent >= most) return;
            r.darkSpent = Math.min(most, r.darkSpent + 1);
            int left = (int) (most - r.darkSpent);
            boolean lantern = !LightItems.burningDarkLantern(p).isEmpty();
            if (left == 60 || left == 30 || left == 10) {
                say(p, "Дыхания во Тьме осталось на " + left + " с" + (lantern ? ", дальше поведёт фонарь." : ". Пора к свету."), ChatFormatting.DARK_PURPLE);
                p.playNotifySound(ModSounds.PLAYER_HEARTBEAT.get(), SoundSource.PLAYERS, 0.7F, 0.9F);
            } else if (left == 0 && lantern) say(p, "Своё дыхание кончилось. Дальше горит Фонарь Тьмы.", ChatFormatting.DARK_PURPLE);
            s.setDirty();
        } else if (r.darkSpent > 0) {
            r.darkSpent = Math.max(0, r.darkSpent - most / 150.0);
            s.setDirty();
        }
    }

    private static boolean hiding(ServerPlayer p, State st) {
        return p.isShiftKeyDown() && p.serverLevel().getGameTime() >= st.seen;
    }

    private static void smoke(ServerPlayer p, State st) {
        boolean on = !st.veiled && hiding(p, st) && !Rescue.isFallen(p.getUUID());
        if (on != st.smoke) {
            st.smoke = on;
            if (on) DarkLanternArts.puff(p.serverLevel(), p.position());
        }
        if (on && p.tickCount % 4 == 0) p.serverLevel().sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.25, p.getZ(), 2, 0.35, 0.08, 0.35, 0.004);
    }

    /** From how far a creature may notice this player; infinity when there is nothing special about them. */
    public static double noticed(ServerPlayer p) {
        State st = STATES.get(p.getUUID());
        if (st != null && st.veiled) return 0;
        if (!is(p, Rays.Branch.SHADOW)) return Double.MAX_VALUE;
        if (p.serverLevel().getGameTime() < state(p).seen) return Double.MAX_VALUE;
        if (p.isShiftKeyDown()) return Rays.has(p, "s4") ? 2.5 : Rays.has(p, "s1") ? 5 : 7;
        return 12;
    }

    /** From {@link DarkMonster#canAttack}. */
    public static boolean lost(LivingEntity mob, ServerPlayer p) {
        if (blinded(mob)) return true;
        double d = noticed(p);
        if (d < 1000 && mob.distanceToSqr(p) > d * d) return true;
        // While the Keeper stands over somebody who fell, burning like a torch, nothing dares to come.
        return awe(p);
    }

    private static boolean awe(ServerPlayer p) {
        State st = STATES.get(p.getUUID());
        if (st == null || !st.lifted || !beyond(WorldState.get(p.server), p)) return false;
        for (ServerPlayer o : p.serverLevel().players()) if (o != p && Rescue.isFallen(o.getUUID()) && o.distanceToSqr(p) < 16) return true;
        return false;
    }

    /** A blow gives the Shadow away. */
    private static void reveal(ServerPlayer p) {
        if (!is(p, Rays.Branch.SHADOW)) return;
        State st = state(p);
        st.seen = p.serverLevel().getGameTime() + REVEALED;
        if (st.veiled) endKey(p, st);
    }

    // ------------------------------------------------------------------ Light bearer

    private static void purge(ServerPlayer p, WorldState s, PlayerRecord r) {
        if (s.phase.ordinal() < Phase.FIRST_EVENING.ordinal() || Rescue.isFallen(p.getUUID())) return;
        ServerLevel level = p.serverLevel();
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        boolean out = beyond(s, p);
        int n = Rays.has(r, "l4") ? 12 : Rays.has(r, "l1") ? 2 : p.tickCount % 40 < 20 ? 1 : 0;
        if (n > 0) scorch(level, p.blockPosition(), 3, n, 300, false);
        // A light in that dark is seen from far away.
        if (out && !p.isCreative() && p.getRandom().nextInt(4) == 0) {
            for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(36, 12, 36), m -> m.getTarget() == null && ordinary(m) && m.canAttack(p))) {
                if (m.getSensing().hasLineOfSight(p)) m.setTarget(p);
            }
        }
    }

    /** Burns what is dark or sick in the ground for a while, nearest first. In the safe zone it does not come back. */
    static int scorch(ServerLevel level, BlockPos center, int r, int limit, int seconds, boolean wave) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(center.offset(-r, -3, -r), center.offset(r, 2, r))) {
            double dx = q.getX() - center.getX(), dz = q.getZ() - center.getZ();
            if (dx * dx + dz * dz > r * r) continue;
            BlockState b = level.getBlockState(q);
            if (clean(b) != b) found.add(q.immutable());
        }
        found.sort(java.util.Comparator.comparingDouble(q -> q.distSqr(center)));
        int n = 0;
        for (BlockPos q : found) {
            if (n >= limit) break;
            BlockState b = level.getBlockState(q);
            int i = n++;
            Scheduler.later(wave ? 1 + (int) (Math.sqrt(q.distSqr(center)) * 1.6) : 1 + i, () -> {
                if (level.getBlockState(q) != b) return;
                DarknessGrowth.burnTemporarily(level, q, b, clean(b), seconds);
                LightItems.burnFx(level, q, b, i % 6 == 0);
            });
        }
        return n;
    }

    private static BlockState clean(BlockState b) {
        return b.getBlock() instanceof DarknessBlock d ? d.cleanState() : Blight.healed(b);
    }

    /** One more second of work at a rift, now and then. */
    static int quicker(List<ServerPlayer> there) {
        for (ServerPlayer p : there) if (is(p, Rays.Branch.LIGHT) && p.getRandom().nextFloat() < 0.2F) return 1;
        return 0;
    }

    public static boolean blinded(Entity mob) {
        Long until = BLIND.get(mob.getId());
        return until != null && until >= mob.level().getGameTime();
    }

    static void blind(LivingEntity m, int ticks) {
        if (!ordinary(m) || !(m.level() instanceof ServerLevel level)) return;
        BLIND.put(m.getId(), level.getGameTime() + ticks);
        if (m instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false));
        level.sendParticles(ParticleTypes.FLASH, m.getX(), m.getEyeY(), m.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getEyeY(), m.getZ(), 12, 0.3, 0.2, 0.3, 0.06);
        level.playSound(null, m.blockPosition(), ModSounds.ITEM_FLASH.get(), SoundSource.PLAYERS, 0.5F, 1.5F);
    }

    // ------------------------------------------------------------------ Keeper of the Core

    private static void keep(ServerPlayer p, WorldState s, PlayerRecord r, State st) {
        ServerLevel level = p.serverLevel();
        if (nearCore(s, p, HEARTH) || CoreEmbers.near(p.position(), HEARTH)) effect(p, MobEffects.REGENERATION, 50, 1);
        if (nearCore(s, p, HOME)) {
            if (p.tickCount % 40 < 20 && s.phase.ordinal() >= Phase.FIRST_EVENING.ordinal()) spit(level, s);
            return;
        }
        if (beyond(s, p) || s.phase.ordinal() < Phase.GATHERING.ordinal()) return;
        // Far from the Core others feed them, all but those who have no light in them.
        for (ServerPlayer o : level.players()) {
            if (o == p || o.isSpectator() || o.distanceToSqr(p) > 144 || is(o, Rays.Branch.SHADOW) || Rescue.isFallen(o.getUUID())) continue;
            st.fed = true;
            line(level, o.position().add(0, 1.1, 0), p.position().add(0, 1.1, 0), ModParticles.LIGHT_MOTE.get(), 0.7);
            break;
        }
    }

    /** The Core throws a little fire at the nearest shadow. */
    private static void spit(ServerLevel level, WorldState s) {
        Vec3 c = Vec3.atCenterOf(s.corePos);
        DarkMonster near = null;
        for (DarkMonster m : level.getEntitiesOfClass(DarkMonster.class, new AABB(s.corePos).inflate(STRIKES), LivingEntity::isAlive)) {
            if (near == null || m.distanceToSqr(c) < near.distanceToSqr(c)) near = m;
        }
        if (near == null || near.distanceToSqr(c) > STRIKES * STRIKES) return;
        EmberBolt b = ModEntities.EMBER_BOLT.get().create(level);
        if (b == null) return;
        b.setPos(c.x, c.y + 1.1, c.z);
        b.aim(null, near, 4);
        level.addFreshEntity(b);
        level.playSound(null, s.corePos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.25F, 1.6F);
    }

    /** Whether the fire is fed one tick faster just now, from the ignition. */
    static boolean stokes(MinecraftServer server, WorldState s) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (is(p, Rays.Branch.KEEPER) && (KeeperWatch.watching(p) || !p.isSpectator() && nearCore(s, p, HOME))) return p.getRandom().nextInt(100) < (Rays.has(p, "k3") ? 35 : 20);
        }
        return false;
    }

    /** What share of an ordinary task the Core asks of this player. */
    static double share(PlayerRecord r) {
        return r.rayClass.equals(Rays.Branch.KEEPER.id) ? 0.85 : Rays.has(r, "skey") ? 1.1 : 1;
    }

    /** Percent added to how fast they lift the fallen. */
    static int rescue(ServerPlayer p) {
        return state(p).fed ? 20 : 0;
    }

    /** How much faster the dark twists what they carry. */
    static float twist(ServerPlayer p) {
        return is(p, Rays.Branch.KEEPER) && !CoreEmbers.warms(p.position()) ? 2 : 1;
    }

    /** From Rescue, when the fallen one wakes at the Core. */
    static void woke(ServerPlayer p, boolean fellInDark) {
        if (!fellInDark || !is(p, Rays.Branch.KEEPER)) return;
        int seconds = Rays.has(p, "k3") ? 15 : 40;
        if (p.server.getPlayerList().getPlayerCount() < 2) seconds /= 2;
        state(p).weak = p.serverLevel().getGameTime() + seconds * 20L;
        p.sendSystemMessage(Component.literal("Тьма выпила из тебя силы. Они вернутся через " + seconds + " с или раньше, если кто-то из своих подойдёт.").withStyle(ChatFormatting.DARK_AQUA));
    }

    private static void weakness(ServerPlayer p, State st) {
        long now = p.serverLevel().getGameTime();
        if (st.weak <= now) return;
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o == p || o.isSpectator() || o.distanceToSqr(p) > 36) continue;
            st.weak = 0;
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.removeEffect(MobEffects.WEAKNESS);
            say(p, "Ты не один. Силы вернулись.", ChatFormatting.AQUA);
            line(p.serverLevel(), o.position().add(0, 1.1, 0), p.position().add(0, 1.1, 0), ModParticles.LIGHT_MOTE.get(), 0.4);
            return;
        }
        effect(p, MobEffects.MOVEMENT_SLOWDOWN, 30, 1);
        effect(p, MobEffects.WEAKNESS, 30, 1);
    }

    /** A real death, not a fall: remembered until they stand again. */
    public static void died(ServerPlayer p) {
        endKey(p, state(p));
        if (beyond(WorldState.get(p.server), p)) DIED_DARK.add(p.getUUID());
    }

    public static void respawned(ServerPlayer p) {
        if (DIED_DARK.remove(p.getUUID())) woke(p, true);
    }

    // ------------------------------------------------------------------ Grower

    private static void growth(ServerPlayer p, WorldState s, int t) {
        ServerLevel level = p.serverLevel();
        int r = Rays.has(p, "bg") ? 9 : 6;
        // The game itself looks at three blocks of every 4096 in a tick; three times as many more around the Grower make it four times faster.
        float n = 3F * (2 * r + 1) * (2 * r + 1) * 5 * Math.max(0, level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING)) / 4096F;
        RandomSource random = level.random;
        for (; n > 0; n--) {
            if (n < 1 && random.nextFloat() >= n) break;
            BlockPos q = p.blockPosition().offset(random.nextInt(2 * r + 1) - r, random.nextInt(5) - 2, random.nextInt(2 * r + 1) - r);
            BlockState b = level.getBlockState(q);
            if (grows(b) && b.isRandomlyTicking()) {
                BlockPos over = q.above();
                BlockState top = level.getBlockState(over);
                b.randomTick(level, q, random);
                BlockState now = level.getBlockState(q);
                if (now != b || level.getBlockState(over) != top) grown(p, level, q, now);
            }
        }
        // Flowers in their footsteps, and here and there as far as the help reaches.
        if (t % 3 == 0 && p.onGround() && !p.isSpectator() && !p.isInvisible()) {
            State st = state(p);
            if (!p.blockPosition().equals(st.trod)) {
                st.trod = p.blockPosition();
                for (int i = 0; i < 2; i++) bloom(level, p.getX() + (random.nextDouble() - 0.5) * 1.8, p.getBlockY(), p.getZ() + (random.nextDouble() - 0.5) * 1.8);
            }
        }
        if (t % 16 == 0) bloom(level, p.getX() + (random.nextDouble() - 0.5) * 2 * r, p.getBlockY(), p.getZ() + (random.nextDouble() - 0.5) * 2 * r);
        // Where they walk in the dark, the ground remembers for a moment what it was.
        if (t % 3 == 0 && beyond(s, p) && p.onGround()) {
            BlockPos on = BlockPos.containing(p.getX(), p.getY() - 0.3, p.getZ());
            State st = state(p);
            if (!on.equals(st.step)) {
                st.step = on;
                revive(level, on, 25);
            }
        }
    }

    /** The Grower has to see whose work it is: a seed of light flies from them to the plant and opens there, and what is ready drops petals and sounds softly. */
    private static void grown(ServerPlayer p, ServerLevel level, BlockPos q, BlockState now) {
        double x = q.getX() + 0.5, y = q.getY() + 0.5, z = q.getZ() + 0.5;
        State st = state(p);
        long time = level.getGameTime();
        // On a big bed only some plants get a seed, the others just a few petals.
        if (time - st.seed >= 10 || time < st.seed) {
            st.seed = time;
            double fy = p.getY() + 0.9;
            level.sendParticles(ModParticles.GROW_SEED.get(), p.getX(), fy, p.getZ(), 0, x - p.getX(), y - fy, z - p.getZ(), 1);
        } else level.sendParticles(ModParticles.PETAL.get(), x, y, z, 3, 0.2, 0.2, 0.2, 0.02);
        level.sendParticles(ModParticles.GROW_MOTE.get(), x, y, z, 3, 0.25, 0.3, 0.25, 0.01);
        boolean ready = now.getBlock() instanceof CropBlock crop ? crop.isMaxAge(now) : now.is(BlockTags.LOGS);
        if (!ready) return;
        level.sendParticles(ModParticles.PETAL.get(), x, y + 0.3, z, 8, 0.2, 0.2, 0.2, 0.04);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), x, y + 0.2, z, 3, 0.25, 0.3, 0.25, 0.01);
        level.playSound(null, q, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 0.35F, 1.2F);
    }

    /** A flower that is only seen, on living ground near this height with nothing on it but grass. */
    private static void bloom(ServerLevel level, double x, int y, double z) {
        for (int dy : new int[]{0, -1, 1, -2, 2}) {
            BlockPos q = BlockPos.containing(x, y + dy, z);
            BlockState here = level.getBlockState(q);
            if (!level.getBlockState(q.below()).is(BlockTags.DIRT) || !here.isAir() && (!here.canBeReplaced() || !here.getFluidState().isEmpty())) continue;
            level.sendParticles(ModParticles.BLOOM.get(), x, q.getY(), z, 1, 0, 0, 0, 0);
            return;
        }
    }

    private static boolean grows(BlockState b) {
        Block k = b.getBlock();
        return k instanceof BonemealableBlock && !b.is(Blocks.GRASS_BLOCK) && !b.is(BlockTags.LEAVES) || k instanceof SugarCaneBlock || k instanceof CactusBlock || k instanceof NetherWartBlock;
    }

    /** Sick or dark ground turns back for a while. */
    private static boolean revive(ServerLevel level, BlockPos q, int seconds) {
        BlockState b = level.getBlockState(q), c = clean(b);
        if (c == b) return false;
        DarknessGrowth.burnTemporarily(level, q, b, c, seconds);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 1.1, q.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0);
        return true;
    }

    /** A ripe bed in the right hands sometimes gives far more than it should. */
    public static void reaped(ServerPlayer p, BlockState b, BlockPos at) {
        if (!(b.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(b) || p.isCreative() || !is(p, Rays.Branch.BINDER) || p.getRandom().nextFloat() >= 0.05F) return;
        ItemStack fruit = ItemStack.EMPTY;
        for (ItemStack s : Block.getDrops(b, p.serverLevel(), at, null)) {
            if (fruit.isEmpty() || fruit.getItem() instanceof ItemNameBlockItem && !(s.getItem() instanceof ItemNameBlockItem)) fruit = s;
        }
        if (fruit.isEmpty()) return;
        Block.popResource(p.serverLevel(), at, fruit.copyWithCount(3 + Rays.stat(p, "harvest")));
        p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0);
        p.serverLevel().playSound(null, at, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 0.7F);
    }

    /** The Core sees who looks after the little ones. At most once a day, twice for its favourite. */
    private static void thanks(ServerPlayer p, WorldState s, PlayerRecord r) {
        if (s.phase != Phase.GATHERING || !nearCore(s, p, 12) || p.tickCount < 1200 || Friends.level(s, p.getUUID()) < 12) return;
        long part = p.serverLevel().getDayTime() / (Rays.has(r, "bl") ? 12000 : 24000);
        if (r.thanksDay == part || p.getRandom().nextInt(150) != 0) return;
        r.thanksDay = part;
        s.setDirty();
        thank(p, s, Rays.has(r, "bl"));
    }

    static void thank(ServerPlayer p, WorldState s, boolean more) {
        Voices.say(p.server, Lines.INSTANCE.pick("grower.thanks"), List.of(p), Map.of("name", p.getGameProfile().getName()));
        RandomSource random = p.getRandom();
        ItemStack gift = switch (random.nextInt(5)) {
            case 0 -> new ItemStack(ModItems.HEARTH_STEW.get(), 1);
            case 1 -> new ItemStack(Items.BONE_MEAL, 8);
            case 2 -> new ItemStack(ModItems.SMOLDERING_EMBER.get(), more ? 3 : 2);
            case 3 -> new ItemStack(ModItems.LIGHT_SHARD.get(), more ? 2 : 1);
            default -> ItemStack.EMPTY;
        };
        if (gift.isEmpty()) {
            effect(p, MobEffects.DIG_SPEED, more ? 3600 : 2400, 0);
            effect(p, MobEffects.REGENERATION, 400, 0);
        } else {
            Vec3 from = Vec3.atCenterOf(s.corePos).add(0, 1.1, 0), way = p.position().subtract(from);
            var drop = new net.minecraft.world.entity.item.ItemEntity(p.serverLevel(), from.x, from.y, from.z, gift);
            drop.setDeltaMovement(way.x * 0.06, 0.28, way.z * 0.06);
            drop.setGlowingTag(true);
            p.serverLevel().addFreshEntity(drop);
        }
        p.serverLevel().playSound(null, s.corePos, ModSounds.CORE_SPECIAL.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
        line(p.serverLevel(), Vec3.atCenterOf(s.corePos), p.position().add(0, 1, 0), ModParticles.LIGHT_MOTE.get(), 0.4);
    }

    // ------------------------------------------------------------------ the key skills

    /** The key was pressed. */
    public static void key(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = record(p);
        Rays.Branch b = Rays.Branch.of(r.rayClass);
        if (KeeperWatch.watching(p)) {
            KeeperWatch.beam(p);
            return;
        }
        if (b == null || !Rays.has(r, Rays.keyOf(b)) || p.isSpectator() || !p.isAlive() || Rescue.isFallen(p.getUUID()) || s.prelude) return;
        State st = state(p);
        long now = p.serverLevel().getGameTime();
        if (st.until > now) return;
        if (st.ready > now) {
            say(p, "Ещё " + ((st.ready - now) / 20 + 1) + " с.", ChatFormatting.GRAY);
            p.playNotifySound(ModSounds.UI_RAYS_DENIED.get(), SoundSource.PLAYERS, 0.4F, 1);
            return;
        }
        boolean top = Rays.has(r, b.id.charAt(0) + "7");
        int lasts = 0, wait = 0;
        switch (b) {
            case LIGHT -> {
                smash(p, top);
                wait = top ? 60 : 90;
            }
            case SHADOW -> {
                veil(p, st);
                lasts = top ? 12 : 8;
                wait = top ? 45 : 60;
            }
            case KEEPER -> {
                boolean home = nearCore(s, p, STRIKES);
                if (!home && !beyond(s, p)) {
                    say(p, "Лук Ядра слушается только у самого Ядра.", ChatFormatting.AQUA);
                    return;
                }
                lift(p, st);
                lasts = top ? 14 : 10;
                wait = 75;
            }
            case BINDER -> {
                st.grown = true;
                overgrow(p, s);
                lasts = top ? 10 : 6;
                wait = 75;
            }
        }
        st.until = now + lasts * 20L;
        st.wait = (lasts + wait) * 20;
        st.ready = now + st.wait;
        syncAll(p.server);
    }

    private static void keyTick(ServerPlayer p, WorldState s, Rays.Branch b, State st) {
        if (!st.veiled && !st.lifted && !st.grown) return;
        if (st.until <= p.serverLevel().getGameTime() || Rescue.isFallen(p.getUUID())) {
            endKey(p, st);
            syncAll(p.server);
            return;
        }
        ServerLevel level = p.serverLevel();
        if (st.veiled) {
            if (p.tickCount % 5 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 12, 0, true, false, false));
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), m -> m.getTarget() == p)) {
                    m.setTarget(null);
                    m.setLastHurtByMob(null);
                }
            }
        }
        if (st.lifted) {
            p.fallDistance = 0;
            boolean out = beyond(s, p);
            if (!out && !nearCore(s, p, HOME)) {
                endKey(p, st);
                return;
            }
            if (p.tickCount % 2 == 0) level.sendParticles(out ? ParticleTypes.SOUL_FIRE_FLAME : ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.25, 0.05, 0.25, 0.01);
            if (p.tickCount % 10 == 0 && (!out || awe(p))) {
                for (LivingEntity m : foes(level, p.position(), 9)) {
                    if (!ordinary(m)) continue;
                    Vec3 away = m.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.32);
                    m.setDeltaMovement(m.getDeltaMovement().add(away.x, 0.06, away.z));
                    m.hurtMarked = true;
                }
            }
        }
        if (st.grown) {
            if (p.tickCount % 3 == 0) level.sendParticles(ParticleTypes.COMPOSTER, p.getX(), p.getY() + 1, p.getZ(), 2, 0.4, 0.6, 0.4, 0);
            if (p.tickCount % 10 == 0) overgrow(p, s);
        }
    }

    private static void endKey(ServerPlayer p, State st) {
        if (st.veiled) {
            st.veiled = false;
            p.removeEffect(MobEffects.INVISIBILITY);
            p.setGlowingTag(false);
            Scoreboard board = p.server.getScoreboard();
            PlayerTeam ours = board.getPlayerTeam(TEAM), old = st.team.isEmpty() ? null : board.getPlayerTeam(st.team);
            if (ours != null && board.getPlayersTeam(p.getScoreboardName()) == ours) {
                if (old != null) board.addPlayerToTeam(p.getScoreboardName(), old);
                else board.removePlayerFromTeam(p.getScoreboardName(), ours);
            }
            DarkLanternArts.puff(p.serverLevel(), p.position());
        }
        if (st.lifted) {
            st.lifted = false;
            p.fallDistance = 0;
            if (p.gameMode.isSurvival()) p.getAbilities().mayfly = false;
        }
        st.grown = false;
        st.until = 0;
    }

    private static final String TEAM = "fw_veil";

    /** Gone for everything alive; friends see a soft violet outline (its colour is the colour of the team). */
    private static void veil(ServerPlayer p, State st) {
        st.veiled = true;
        Net.toAll(new GesturePacket(p.getId(), GesturePacket.SCARF));
        Scoreboard board = p.server.getScoreboard();
        PlayerTeam team = board.getPlayerTeam(TEAM);
        if (team == null) team = board.addPlayerTeam(TEAM);
        team.setColor(ChatFormatting.DARK_PURPLE);
        team.setSeeFriendlyInvisibles(false);
        PlayerTeam now = board.getPlayersTeam(p.getScoreboardName());
        st.team = now == null || now == team ? "" : now.getName();
        board.addPlayerToTeam(p.getScoreboardName(), team);
        // The scarf comes up first.
        Scheduler.later(9, () -> {
            if (!st.veiled || p.hasDisconnected()) return;
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 12, 0, true, false, false));
            p.setGlowingTag(true);
            DarkLanternArts.puff(p.serverLevel(), p.position());
        });
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.WHISPER.get(), SoundSource.PLAYERS, 0.5F, 0.7F);
    }

    /** The lantern is put on the ground and broken: everything bad around burns, and the dirt with it. */
    private static void smash(ServerPlayer p, boolean top) {
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getViewVector(1).multiply(1, 0, 1).normalize();
        Vec3 at = p.position().add(look.scale(1.3));
        if (!level.noCollision(new AABB(at, at).inflate(0.2, 0, 0.2).expandTowards(0, 0.8, 0))) at = p.position();
        Vec3 spot = at;
        Display.ItemDisplay lamp = EntityType.ITEM_DISPLAY.create(level);
        if (lamp != null) {
            CompoundTag tag = new CompoundTag();
            tag.put("item", new ItemStack(ModItems.LIGHT_LANTERN.get()).save(new CompoundTag()));
            tag.putString("item_display", "fixed");
            CompoundTag bright = new CompoundTag();
            bright.putInt("sky", 15);
            bright.putInt("block", 15);
            tag.put("brightness", bright);
            lamp.load(tag);
            lamp.moveTo(spot.x, spot.y + 0.5, spot.z, p.getYRot(), 0);
            level.addFreshEntity(lamp);
        }
        p.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, BlockPos.containing(spot), SoundEvents.LANTERN_PLACE, SoundSource.PLAYERS, 1, 0.9F);
        Scheduler.later(9, () -> p.swing(InteractionHand.MAIN_HAND, true));
        Scheduler.later(13, () -> {
            if (lamp != null) lamp.discard();
            if (p.hasDisconnected()) return;
            BlockPos c = BlockPos.containing(spot);
            double r = top ? 13 : 10;
            float damage = top ? 24 : 16;
            level.playSound(null, c, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.8F);
            level.playSound(null, c, ModSounds.ITEM_FLASH.get(), SoundSource.PLAYERS, 1.4F, 0.8F);
            Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, c, (float) r + 2, 40);
            level.sendParticles(ParticleTypes.FLASH, spot.x, spot.y + 0.6, spot.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.FLAME, spot.x, spot.y + 0.4, spot.z, 90, 0.4, 0.3, 0.4, 0.22);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), spot.x, spot.y + 0.6, spot.z, 80, r / 3, 0.8, r / 3, 0.12);
            for (LivingEntity m : foes(level, spot, r)) {
                if (m instanceof DarkMonster d) d.onLightFlash(p, damage);
                else m.hurt(p.damageSources().indirectMagic(p, p), damage);
            }
            scorch(level, c, top ? 9 : 7, 220, 180, true);
        });
    }

    private static List<LivingEntity> foes(ServerLevel level, Vec3 at, double r) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(at) < r * r);
    }

    private static void lift(ServerPlayer p, State st) {
        st.lifted = true;
        st.liftY = p.getY() + 1;
        st.shot = 0;
        // Not told to the client: it must not think it can fly. Only so that the server does not take the floating for a cheat.
        p.getAbilities().mayfly = true;
        ServerLevel level = p.serverLevel();
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, p.blockPosition(), 9, 48);
        level.playSound(null, p.blockPosition(), ModSounds.ITEM_BEACON.get(), SoundSource.PLAYERS, 1, 1.2F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 0.2, p.getZ(), 40, 0.4, 0.1, 0.4, 0.05);
    }

    /** A shot from the bow that exists only while its Keeper hangs in the air by the Core. */
    public static void shoot(ServerPlayer p) {
        State st = STATES.get(p.getUUID());
        long now = p.serverLevel().getGameTime();
        if (st == null || !st.lifted || now - st.shot < 8 || beyond(WorldState.get(p.server), p) || Rescue.isFallen(p.getUUID())) return;
        st.shot = now;
        ServerLevel level = p.serverLevel();
        Vec3 from = p.getEyePosition(), to = from.add(p.getViewVector(1).scale(44));
        var wall = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        to = wall.getLocation();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, p, from, to, new AABB(from, to).inflate(1), e -> e instanceof LivingEntity l && l instanceof Enemy && l.isAlive(), 0.45F);
        Vec3 at = hit == null ? to : hit.getEntity().position().add(0, hit.getEntity().getBbHeight() / 2, 0);
        float damage = Rays.has(p, "k7") ? 14 : 10;
        for (LivingEntity m : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(1.5), m -> m instanceof Enemy && m.isAlive())) {
            int shielded = m.invulnerableTime;
            m.invulnerableTime = 0;
            m.hurt(p.damageSources().indirectMagic(p, p), damage);
            m.invulnerableTime = shielded;
        }
        line(level, from.add(p.getViewVector(1).scale(1.2)).add(0, -0.25, 0), at, ParticleTypes.END_ROD, 0.8);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 24, 0.7, 0.5, 0.7, 0.04);
        level.playSound(null, p.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.8F, 0.7F);
        level.playSound(null, BlockPos.containing(at), ModSounds.ITEM_FLASH.get(), SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    /** Everything that can grow around goes up, and beyond the Wall the ground itself comes back. */
    private static void overgrow(ServerPlayer p, WorldState s) {
        ServerLevel level = p.serverLevel();
        RandomSource random = level.random;
        ItemStack meal = new ItemStack(Items.BONE_MEAL, 64);
        BlockPos c = p.blockPosition();
        for (int i = 0; i < 26; i++) {
            BlockPos q = c.offset(random.nextInt(11) - 5, random.nextInt(4) - 2, random.nextInt(11) - 5);
            BlockState b = level.getBlockState(q);
            if (grows(b) && BoneMealItem.growCrop(meal, level, q)) level.levelEvent(1505, q, 0);
        }
        for (int i = 0; i < 4; i++) bloom(level, p.getX() + (random.nextDouble() - 0.5) * 11, p.getBlockY(), p.getZ() + (random.nextDouble() - 0.5) * 11);
        if (!beyond(s, p)) return;
        for (int i = 0; i < 40; i++) revive(level, c.offset(random.nextInt(9) - 4, random.nextInt(4) - 3, random.nextInt(9) - 4), 120);
    }

    // ------------------------------------------------------------------ blows

    /** What a class makes of a blow its player deals. @return the multiplier */
    public static float strikes(ServerPlayer p, LivingEntity victim, Entity direct) {
        boolean byHand = direct == p;
        // What companions do on their own does not count.
        if (byHand || direct instanceof net.minecraft.world.entity.projectile.Projectile) reveal(p);
        State st = state(p);
        if (byHand && victim instanceof Enemy && is(p, Rays.Branch.LIGHT) && p.getRandom().nextFloat() < (Rays.has(p, "lb") ? 0.18F : 0.12F)) {
            blind(victim, Rays.has(p, "l4") ? 40 : Rays.has(p, "lb") ? 30 : 20);
        }
        return st.fed && victim instanceof DarkMonster ? 1.02F : 1;
    }

    /** What it makes of a blow they take. */
    public static float suffers(ServerPlayer p, Entity by) {
        float k = 1;
        if (by instanceof LivingEntity && is(p, Rays.Branch.LIGHT) && beyond(WorldState.get(p.server), p)) k *= 0.85F;
        State st = STATES.get(p.getUUID());
        if (st != null && st.grown) {
            k *= 0.6F;
            if (by instanceof LivingEntity l && l != p && l.distanceToSqr(p) < 25) {
                l.hurt(p.damageSources().thorns(p), Rays.has(p, "bt") ? 6 : 3);
            }
        }
        return k;
    }

    // ------------------------------------------------------------------ small things

    static void effect(ServerPlayer p, MobEffect e, int ticks, int power) {
        p.addEffect(new MobEffectInstance(e, ticks, power, true, false, true));
    }

    static void line(ServerLevel level, Vec3 a, Vec3 b, ParticleOptions what, double step) {
        double d = a.distanceTo(b);
        for (double t = 0; t < d; t += step) {
            Vec3 q = a.lerp(b, t / d);
            for (ServerPlayer p : level.players()) level.sendParticles(p, what, p.distanceToSqr(q) < 96 * 96, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    // ------------------------------------------------------------------ checks without players

    /** /core admin classes */
    public static String selfTest(MinecraftServer server) {
        ServerLevel level = server.overworld();
        WorldState s = WorldState.get(server);
        ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        PlayerRecord r = s.player(p.getUUID());
        String kept = r.rayClass;
        r.rayClass = "shadow";
        p.moveTo(s.corePos.getX() + 0.5, s.corePos.getY() + 1, s.corePos.getZ() + 0.5, 0, 0);
        DarkMonster m = ModEntities.WEEPER.get().create(level);
        if (m == null) return "Classes: no shadow";
        m.moveTo(p.getX() + 9, p.getY(), p.getZ(), 0, 0);
        p.setShiftKeyDown(false);
        boolean near = lost(m, p);
        p.setShiftKeyDown(true);
        boolean crept = lost(m, p);
        reveal(p);
        boolean given = lost(m, p);
        p.setShiftKeyDown(false);
        int first = breath(r);
        r.rayClass = "light";
        blind(m, 20);
        boolean blinded = blinded(m);
        BlockPos at = s.corePos.above(12);
        BlockState was = level.getBlockState(at), sick = com.snowikss.fadedworld.registry.ModBlocks.GLOOM_GRASS.get().defaultBlockState();
        level.setBlock(at, sick, 2);
        boolean dirty = clean(level.getBlockState(at)) != level.getBlockState(at);
        boolean back = revive(level, at, 1) && level.getBlockState(at).is(Blocks.GRASS_BLOCK);
        level.setBlock(at, was, 2);
        DarknessGrowth.forgetRevert(at);
        r.rayClass = "keeper";
        double asks = share(r);
        r.rayClass = kept;
        STATES.remove(p.getUUID());
        BLIND.remove(m.getId());
        m.discard();
        return "Classes: at 9 lost " + near + ", crept " + crept + ", after a blow " + given + ", breath " + first + ", blind " + blinded + ", ground " + dirty + " " + back
                + ", keeper asked " + asks + ", ember " + CoreEmbers.selfTest(level) + ", thanks " + Lines.INSTANCE.sequence("grower.thanks").size();
    }

    private Callings() {}
}
