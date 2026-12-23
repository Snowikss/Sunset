package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the Darkness lantern can do in hand. It never strikes and never burns: it hides and it keeps.
 * Held use: the holder dissolves, shadows lose them even up close. Sneak + use: back to where the holder stood six seconds ago.
 * Both are paid with the same fire that opens the Wall, and the last of it is always left for the way home.
 */
public final class DarkLanternArts {
    /** Fire is counted in seconds beyond the Wall. */
    public static final int HIDE_COST = 2, STEP_COST = 15, SPARE = 20;
    /** Ticks: until dissolved; how far back the trail goes; how often it is written down; rest after a step. */
    private static final int DISSOLVE = 10, TRAIL = 120, EVERY = 5, REST = 60;
    private static final double NEAR = 3, FAR = 64;

    public record Step(ResourceKey<Level> dim, long at, Vec3 pos, float yaw) {}

    /** The client keeps a trail of its own to show where the step leads; in single player both live in one process. */
    private static final Map<UUID, Deque<Step>> TRAILS = new HashMap<>(), CLIENT_TRAILS = new HashMap<>();
    private static final Map<UUID, Long> HIDDEN = new HashMap<>();

    public static int fire(ItemStack s) {
        return s.getMaxDamage() - s.getDamageValue();
    }

    /** Whether there is enough fire for this and still some for the way home. */
    public static boolean affords(ItemStack s, int cost) {
        return fire(s) - cost >= SPARE;
    }

    private static void tooWeak(Player p) {
        if (p instanceof ServerPlayer sp) say(sp, "Огонь слишком слаб: последние " + SPARE + " с он бережёт на дорогу домой.");
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    // ---- dissolving

    public static boolean canHide(Player p, ItemStack s) {
        if (LightItems.holdsLight(p)) {
            if (p instanceof ServerPlayer sp) say(sp, "Со светом в руке не раствориться.");
            return false;
        }
        if (!affords(s, HIDE_COST)) {
            tooWeak(p);
            return false;
        }
        return true;
    }

    /** Server, every tick while the use button is held. */
    public static void hideTick(ServerPlayer p, ItemStack s, int used) {
        if (used < DISSOLVE) return;
        if (LightItems.holdsLight(p)) {
            p.stopUsingItem();
            return;
        }
        ServerLevel level = p.serverLevel();
        HIDDEN.put(p.getUUID(), level.getGameTime() + 2);
        if (used == DISSOLVE) {
            puff(level, p.position());
            level.playSound(null, p.blockPosition(), ModSounds.WHISPER.get(), SoundSource.PLAYERS, 0.35F, 0.6F);
        }
        if (used % 5 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 10, 0, true, false, false));
            loseTrack(p, null);
        }
        if ((used - DISSOLVE) % 20 == 19) {
            s.setDamageValue(s.getDamageValue() + HIDE_COST);
            if (!affords(s, HIDE_COST)) {
                p.stopUsingItem();
                tooWeak(p);
            }
        }
    }

    /** Dissolved right now: no shadow can pick this player, however close. */
    public static boolean hidden(ServerPlayer p) {
        Long until = HIDDEN.get(p.getUUID());
        return until != null && until >= p.level().getGameTime();
    }

    /** Gone for the shadows for some ticks, without the lantern. */
    static void vanish(ServerPlayer p, int ticks) {
        HIDDEN.merge(p.getUUID(), p.level().getGameTime() + ticks, Math::max);
        loseTrack(p, null);
        puff(p.serverLevel(), p.position());
    }

    /** Shadows after this player forget them; if there is a place to look at, they go and look there. */
    private static void loseTrack(ServerPlayer p, @Nullable Vec3 lookAt) {
        for (DarkMonster m : p.serverLevel().getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(40), m -> m.getTarget() == p)) {
            m.setTarget(null);
            m.setLastHurtByMob(null);
            if (lookAt != null) m.getNavigation().moveTo(lookAt.x, lookAt.y, lookAt.z, 0.8);
        }
    }

    // ---- the step back

    /** Both sides, every tick for a player who carries the lantern: writes the trail down while it is in hand. */
    public static void trail(Player p) {
        Map<UUID, Deque<Step>> all = p.level().isClientSide ? CLIENT_TRAILS : TRAILS;
        if (!inHand(p) || !p.isAlive()) {
            all.remove(p.getUUID());
            return;
        }
        long now = p.level().getGameTime();
        if (now % EVERY != 0) return;
        Deque<Step> way = all.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        write(way, p.level().dimension(), now, p.position(), p.getYRot(), (p.onGround() || p.isInWater()) && !p.isPassenger());
    }

    private static void write(Deque<Step> way, ResourceKey<Level> dim, long now, Vec3 pos, float yaw, boolean firm) {
        Step last = way.peekLast();
        if (last != null && (last.dim != dim || last.at > now || last.pos.distanceToSqr(pos) > FAR * FAR)) way.clear();
        else if (last != null && last.at == now) return;
        if (firm) way.addLast(new Step(dim, now, pos, yaw));
        while (!way.isEmpty() && way.peekFirst().at < now - TRAIL) way.removeFirst();
    }

    private static boolean inHand(Player p) {
        return p.getMainHandItem().is(ModItems.DARK_LANTERN.get()) || p.getOffhandItem().is(ModItems.DARK_LANTERN.get());
    }

    /** Where the step would lead: the oldest place on the trail that is still free to stand in, if it is far enough to matter. */
    @Nullable
    public static Step target(Player p) {
        Deque<Step> way = (p.level().isClientSide ? CLIENT_TRAILS : TRAILS).get(p.getUUID());
        if (way == null) return null;
        for (Step s : way) {
            if (s.dim != p.level().dimension()) return null;
            double d = s.pos.distanceToSqr(p.position());
            if (d < NEAR * NEAR || d > FAR * FAR) continue;
            if (p.level().getFluidState(BlockPos.containing(s.pos)).is(FluidTags.LAVA)) continue;
            if (p.level().noCollision(p, p.getBoundingBox().move(s.pos.subtract(p.position())).deflate(0.01))) return s;
        }
        return null;
    }

    public static boolean stepBack(ServerPlayer p, ItemStack s) {
        if (p.isPassenger() || Rescue.isFallen(p.getUUID())) return false;
        if (!affords(s, STEP_COST)) {
            tooWeak(p);
            return false;
        }
        Step to = target(p);
        if (to == null) {
            say(p, "Тень стоит там же, где ты. Отойди от неё хотя бы на пару шагов.");
            return false;
        }
        ServerLevel level = p.serverLevel();
        Vec3 from = p.position();
        s.setDamageValue(s.getDamageValue() + STEP_COST);
        loseTrack(p, from);
        puff(level, from);
        level.playSound(null, p.blockPosition(), ModSounds.WHISPER.get(), SoundSource.PLAYERS, 0.6F, 0.5F);
        p.teleportTo(level, to.pos.x, to.pos.y, to.pos.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        TRAILS.remove(p.getUUID());
        puff(level, to.pos);
        level.playSound(null, BlockPos.containing(to.pos), ModSounds.WHISPER.get(), SoundSource.PLAYERS, 0.4F, 0.8F);
        p.getCooldowns().addCooldown(s.getItem(), REST);
        return true;
    }

    static void puff(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.9, at.z, 14, 0.2, 0.5, 0.2, 0.01);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.9, at.z, 24, 0.25, 0.6, 0.25, 0.02);
    }

    public static void clear() {
        TRAILS.clear();
        HIDDEN.clear();
    }

    /** Client: the world was left. */
    public static void clearClient() {
        CLIENT_TRAILS.clear();
    }

    // ---- check without a player

    public static String selfTest(MinecraftServer server) {
        ServerLevel level = server.overworld();
        WorldState state = WorldState.get(server);
        BlockPos at = state.corePos != null ? state.corePos : level.getSharedSpawnPos();
        ServerPlayer p = FakePlayerFactory.getMinecraft(level);
        ItemStack kept = p.getMainHandItem();
        ItemStack s = new ItemStack(ModItems.DARK_LANTERN.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
        p.getAbilities().invulnerable = false;
        p.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 0, 0);
        DarkMonster m = ModEntities.WEEPER.get().create(level);
        if (m == null) return "Lantern: no shadow";
        m.moveTo(p.getX() + 3, p.getY(), p.getZ(), 0, 0);
        boolean before = m.canAttack(p);
        for (int used = 1; used < DISSOLVE + 20; used++) hideTick(p, s, used);
        int spent = s.getDamageValue();
        boolean during = m.canAttack(p);
        HIDDEN.clear();
        boolean after = m.canAttack(p);
        boolean full = affords(s, STEP_COST);
        s.setDamageValue(s.getMaxDamage() - SPARE - 1);
        boolean weak = affords(s, HIDE_COST) || affords(s, STEP_COST);
        Deque<Step> way = new ArrayDeque<>();
        for (int t = 0; t <= 400; t += EVERY) write(way, level.dimension(), t, new Vec3(t / 10.0, 64, 0), 0, true);
        long age = (400 - way.getFirst().at) / 20;
        write(way, level.dimension(), 405, new Vec3(500, 64, 0), 0, true);
        int torn = way.size();
        p.removeAllEffects();
        p.setItemInHand(InteractionHand.MAIN_HAND, kept);
        m.discard();
        return "Lantern: seen " + before + ", hidden " + !during + ", seen again " + after + ", spent " + spent
                + ", fire " + full + " " + weak + ", trail " + age + " s, torn " + torn;
    }

    public static List<Component> tooltip() {
        return List.of(
                Component.literal("Зажми ПКМ: раствориться. Тени теряют тебя").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.literal("  даже вплотную. Огонь тает на " + HIDE_COST + " с за секунду").withStyle(ChatFormatting.DARK_GRAY),
                Component.literal("Shift+ПКМ: вернуться туда, где ты стоял").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.literal("  " + TRAIL / 20 + " секунд назад. Стоит " + STEP_COST + " с огня").withStyle(ChatFormatting.DARK_GRAY));
    }

    private DarkLanternArts() {}
}
