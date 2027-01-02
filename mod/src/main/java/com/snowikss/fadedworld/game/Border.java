package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The Wall of Darkness: players cannot leave the Core's light, unless a burning Darkness lantern lets them through for a while. */
public final class Border {

    /** Past this many blocks beyond the Wall the player is put back inside at once. */
    private static final double HARD = 1.5;

    /** Every 4 ticks: the Wall pushes, hurts and burns the lantern. */
    public static void enforce(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        if (state.prelude) {
            prelude(server, state);
            return;
        }
        ServerLevel level = server.overworld();
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double r = state.radius;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            double dx = p.getX() - cx, dz = p.getZ() - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < r - 0.6) {
                LAST_OK.put(p.getUUID(), p.position());
                OUT.remove(p.getUUID());
                continue;
            }
            if (honestPass(state, p)) {
                LAST_OK.put(p.getUUID(), p.position());
                OUT.remove(p.getUUID());
                continue;
            }
            // A Shadow goes on their own breath first, so the lantern's fire is kept for later.
            if (Callings.walks(p) || LightItems.darkLanternPass(p, d > r)) {
                LAST_OK.put(p.getUUID(), p.position());
                OUT.remove(p.getUUID());
                continue;
            }
            if (LightFolk.hold(state, p)) continue;
            if (d <= r) {
                LAST_OK.put(p.getUUID(), p.position());
                OUT.remove(p.getUUID());
            }
            if (d > r && strandedOutside(level, state, p, cx, cz, d)) continue;
            double nx = -dx / Math.max(d, 0.001), nz = -dz / Math.max(d, 0.001);
            if (d > r && backToPlace(state, p)) {
                // handled: stepped off an open place beyond the Wall, sent back into it
            } else if (d > r + HARD) {
                snapBack(level, state, p, -nx, -nz, false);
                if (Cinema.watching(p)) continue;
            } else if (d > r) {
                p.setDeltaMovement(nx * 0.5, Math.min(p.getDeltaMovement().y, 0.1), nz * 0.5);
                p.hurtMarked = true;
            } else {
                // Still inside: only take away the outward part of the movement, so nobody shakes at the edge.
                Vec3 v = p.getDeltaMovement();
                double out = -(v.x * nx + v.z * nz);
                if (out > 0) {
                    p.setDeltaMovement(v.x + nx * out, v.y, v.z + nz * out);
                    p.hurtMarked = true;
                }
                continue;
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            if (p.tickCount % 20 < 4) {
                p.hurt(p.damageSources().magic(), 1.0F);
                level.playSound(null, BlockPos.containing(p.position()), ModSounds.WALL_PULSE.get(), SoundSource.AMBIENT, 0.8F, 0.6F);
                p.displayClientMessage(Component.literal("Тьма не пускает дальше. Пройти можно с Фонарём Тьмы (рецепт в Книге Хранителя, J).").withStyle(ChatFormatting.DARK_GRAY), true);
            }
        }
    }

    /**
     * Every tick, cheap: whoever got past the Wall in between (a sprint jump, a horse, a boat, a hit in the back)
     * is put back at once. Burning lanterns and other honest passages are respected; the lantern is not worn here.
     */
    public static void guard(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        if (state.prelude) {
            prelude(server, state);
            return;
        }
        ServerLevel level = server.overworld();
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double r = state.radius;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            double dx = p.getX() - cx, dz = p.getZ() - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d <= r || honestPass(state, p) || lanternLit(p)) {
                LAST_OK.put(p.getUUID(), p.position());
                continue;
            }
            if (LightFolk.hold(state, p)) continue;
            if (OUT.containsKey(p.getUUID())) continue; // stranded with a dead lantern: handled softly in enforce
            Vec3 ok = LAST_OK.get(p.getUUID());
            if (ok != null && distToCenter(state, ok) > r && !passAt(state, ok)) continue; // just lost the lantern out there
            if (d <= r + HARD || backToPlace(state, p)) continue;
            snapBack(level, state, p, dx / d, dz / d, false);
        }
    }

    /**
     * Before the first touch only the nine blocks around the Core exist for the players: no lantern, no damage,
     * whoever slips off (or falls, or gets pushed) is quietly put back onto a free place facing the Core.
     */
    private static void prelude(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double r = state.radius;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            double dx = p.getX() - cx, dz = p.getZ() - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            boolean low = p.getY() < state.corePos.getY() - 1.5;
            if (d > r + 0.5 || low) {
                CoreManager.toPreludeSpot(p, state);
                p.displayClientMessage(Component.literal("Вокруг только Тьма. Положи руку на Ядро (ПКМ).").withStyle(ChatFormatting.DARK_GRAY), true);
                continue;
            }
            if (d > 0.3) {
                Vec3 v = p.getDeltaMovement();
                double nx = -dx / d, nz = -dz / d;
                double out = -(v.x * nx + v.z * nz);
                if (d > r - 0.2 && out > 0) {
                    p.setDeltaMovement(v.x + nx * out, v.y, v.z + nz * out);
                    p.hurtMarked = true;
                }
            }
        }
    }

    /** Whether a point beyond the Wall may be entered by this player right now (for ender pearls and the like). */
    public static boolean mayBeAt(WorldState state, ServerPlayer p, Vec3 at) {
        if (state.corePos == null || p.isCreative() || p.isSpectator()) return true;
        if (distToCenter(state, at) <= state.radius + 0.5) return true;
        return lanternLit(p) || passAt(state, at);
    }

    /** Whether anybody may stand here without paying for it. */
    static boolean open(WorldState state, Vec3 at) {
        return passAt(state, at);
    }

    private static boolean honestPass(WorldState state, ServerPlayer p) {
        return passAt(state, p.position());
    }

    /** Places beyond the Wall that are open to anyone right now (a Root's path, a taken Citadel...). */
    private static boolean passAt(WorldState state, Vec3 at) {
        return NightEvents.allowsPassage(state, at) || Citadels.inOutpost(state, at) || Citadels.beaconLight(state, at) || Quiet.allows(state, at) || Passage.allows(at) || LightFolk.allows(at) || CoreEmbers.warms(at)
                || Holds.open(net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().overworld(), state, at);
    }

    /** Ticks since a player who was rightfully outside lost the lantern's protection. */
    private static final java.util.Map<java.util.UUID, Integer> OUT = new java.util.HashMap<>();
    private static final int GRACE = 8 * 20, WALK_BACK = 20 * 20, FAR = 48;

    /**
     * Someone who went out rightfully (a burning lantern) and lost it out there: the lantern ran out or left the
     * hotbar. First 8 s of warning with growing darkness, outward steps held back (so this opens no way out); then the
     * Wall pushes them home with a little pain; only if they are very far or stay out too long are they carried back.
     * False when this does not apply (they walked into the Wall from inside).
     */
    private static boolean strandedOutside(ServerLevel level, WorldState state, ServerPlayer p, double cx, double cz, double d) {
        java.util.UUID id = p.getUUID();
        Vec3 ok = LAST_OK.get(id);
        if (!OUT.containsKey(id) && (ok == null || distToCenter(state, ok) <= state.radius || passAt(state, ok))) return false;
        int t = OUT.merge(id, 4, Integer::sum);
        double r = state.radius;
        double nx = -(p.getX() - cx) / Math.max(d, 0.001), nz = -(p.getZ() - cz) / Math.max(d, 0.001);
        if (d > r + FAR || t > GRACE + WALK_BACK) {
            OUT.remove(id);
            snapBack(level, state, p, -nx, -nz, true);
            return true;
        }
        Vec3 v = p.getDeltaMovement();
        if (t <= GRACE) {
            double out = -(v.x * nx + v.z * nz);
            if (out > 0) {
                p.setDeltaMovement(v.x + nx * out, v.y, v.z + nz * out);
                p.hurtMarked = true;
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
            if (t > GRACE / 2) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
            int left = Math.max(1, (GRACE - t) / 20 + 1);
            p.displayClientMessage(Component.literal((Callings.is(p, Rays.Branch.SHADOW) ? "Дыхание кончилось" : "Фонарь Тьмы погас") + ". Тьма сомкнётся через " + left + " с. Назад к свету!").withStyle(ChatFormatting.DARK_PURPLE), true);
            if (t % 20 < 4) level.playSound(null, BlockPos.containing(p.position()), ModSounds.WALL_PULSE.get(), SoundSource.AMBIENT, 0.3F + t / (float) GRACE * 0.6F, 0.5F);
            return true;
        }
        p.setDeltaMovement(nx * 0.35, Math.min(v.y, 0.1), nz * 0.35);
        p.hurtMarked = true;
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        if (t % 20 < 4) {
            p.hurt(p.damageSources().magic(), 1.0F);
            level.playSound(null, BlockPos.containing(p.position()), ModSounds.WALL_PULSE.get(), SoundSource.AMBIENT, 0.8F, 0.6F);
            p.displayClientMessage(Component.literal("Тьма выталкивает тебя к свету.").withStyle(ChatFormatting.DARK_GRAY), true);
        }
        return true;
    }

    /** Where each player last stood rightfully: inside the light, in an open place, or with a burning lantern. */
    private static final java.util.Map<java.util.UUID, Vec3> LAST_OK = new java.util.HashMap<>();

    public static void forget(ServerPlayer p) {
        LAST_OK.remove(p.getUUID());
        OUT.remove(p.getUUID());
    }

    /**
     * A player who walks off the edge of an open place beyond the Wall is turned back into that place, softly,
     * not thrown to the Core: the way back to the circle stays open. False when this does not apply.
     */
    private static boolean backToPlace(WorldState state, ServerPlayer p) {
        Vec3 ok = LAST_OK.get(p.getUUID());
        if (ok == null || distToCenter(state, ok) <= state.radius || !passAt(state, ok)) return false;
        double far = ok.distanceTo(p.position());
        if (far > 6) return false;
        if (far > 2.5) {
            if (p.isPassenger()) p.stopRiding();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), ok.x, ok.y, ok.z, p.getYRot(), p.getXRot());
        } else {
            Vec3 back = ok.subtract(p.position());
            back = new Vec3(back.x, 0, back.z).normalize().scale(0.4);
            p.setDeltaMovement(back.x, Math.min(p.getDeltaMovement().y, 0.1), back.z);
        }
        p.hurtMarked = true;
        if (p.tickCount % 20 < 4) {
            p.displayClientMessage(Component.literal("Дальше Тьма не пускает. Без Фонаря Тьмы отсюда можно только назад.").withStyle(ChatFormatting.DARK_GRAY), true);
        }
        return true;
    }

    private static boolean lanternLit(ServerPlayer p) {
        return Callings.walks(p) || !LightItems.burningDarkLantern(p).isEmpty();
    }

    /**
     * Puts the player (off any mount) inside the Wall on the same side, standing still, with the Core before the eyes.
     * They come to themselves there in a scene of their own; whoever only keeps running into the Wall sees it once in a while.
     *
     * @param stranded carried back from outside, not stopped at the Wall
     */
    private static void snapBack(ServerLevel level, WorldState state, ServerPlayer p, double ox, double oz, boolean stranded) {
        if (p.isPassenger()) p.stopRiding();
        Vec3 to = shore(level, state, ox, oz);
        float yaw = (float) Math.toDegrees(Math.atan2(oz, ox)) + 90;
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.teleportTo(level, to.x, to.y, to.z, yaw, 0);
        p.hurtMarked = true;
        LAST_OK.put(p.getUUID(), to);
        String scene = Callings.is(p, Rays.Branch.SHADOW) ? "waking_breath" : stranded ? "waking_lantern" : "waking";
        if (Cinema.wake(state, p, scene, stranded)) {
            // the scene has its own dark
            p.removeEffect(MobEffects.DARKNESS);
            p.removeEffect(MobEffects.BLINDNESS);
            return;
        }
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        p.displayClientMessage(Component.literal("Тьма отбрасывает тебя назад.").withStyle(ChatFormatting.DARK_GRAY), true);
    }

    /** A place to lie on near the Wall in this direction: dry, harmless and with room above; if there is none, right at the Wall. */
    private static Vec3 shore(ServerLevel level, WorldState state, double ox, double oz) {
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5, r = state.radius;
        for (double in : new double[]{3.5, 5, 2.5, 7}) {
            if (r - in < 3) continue;
            for (int turn : new int[]{0, 1, -1, 2, -2, 4, -4}) {
                double a = Math.atan2(oz, ox) + turn * 2 / r;
                BlockPos at = top(level, cx + Math.cos(a) * (r - in), cz + Math.sin(a) * (r - in));
                BlockPos under = at.below();
                if (!level.getFluidState(under).isEmpty() || !level.getFluidState(at).isEmpty()) continue;
                if (!level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP) || level.getBlockState(under).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) continue;
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
                if (level.getBlockState(at).is(net.minecraft.tags.BlockTags.FIRE)) continue;
                return Vec3.atBottomCenterOf(at);
            }
        }
        double tr = Math.max(1, r - 2);
        return Vec3.atBottomCenterOf(top(level, cx + ox * tr, cz + oz * tr));
    }

    private static BlockPos top(ServerLevel level, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        level.getChunk(bx >> 4, bz >> 4);   // of an unloaded chunk the height is not known, and those carried from afar would fall under the world
        return new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz);
    }

    /** The same for a player; in the memory of the Core one is as close to it as can be. */
    public static double distToCenter(WorldState state, net.minecraft.world.entity.Entity e) {
        return Memory.isMemory(e.level()) || Finale.isHere(e.level()) || com.snowikss.fadedworld.act1.Act1.isHere(e.level()) ? 0 : distToCenter(state, e.position());
    }

    public static double distToCenter(WorldState state, Vec3 pos) {
        double dx = pos.x - state.corePos.getX() - 0.5, dz = pos.z - state.corePos.getZ() - 0.5;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private Border() {}
}
