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

    public static void enforce(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        ServerLevel level = server.overworld();
        double cx = state.corePos.getX() + 0.5, cz = state.corePos.getZ() + 0.5;
        double r = state.radius;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            double dx = p.getX() - cx, dz = p.getZ() - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < r - 0.6) continue;
            if (NightEvents.allowsPassage(state, p.position()) || Citadels.inOutpost(state, p.position()) || Quiet.allows(state, p.position())) continue;
            if (LightItems.darkLanternPass(p, d > r)) {
                continue;
            }
            double nx = -dx / Math.max(d, 0.001), nz = -dz / Math.max(d, 0.001);
            if (d > r + 3) {
                double tr = Math.max(1, r - 2);
                double tx = cx + (-nx) * tr, tz = cz + (-nz) * tr;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(tx), (int) Math.floor(tz));
                double ty = Math.max(y, Math.min(p.getY(), y + 1));
                p.teleportTo(level, tx, ty, tz, p.getYRot(), p.getXRot());
            } else {
                p.setDeltaMovement(nx * 0.55, Math.max(p.getDeltaMovement().y, 0.15), nz * 0.55);
                p.hurtMarked = true;
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            if (p.tickCount % 20 < 4) {
                p.hurt(p.damageSources().magic(), 1.0F);
                level.playSound(null, BlockPos.containing(p.position()), ModSounds.WALL_PULSE.get(), SoundSource.AMBIENT, 0.8F, 0.6F);
                p.displayClientMessage(Component.literal("Тьма не пускает дальше. Пройти можно с Фонарём Тьмы (рецепт в Книге Хранителя, J).").withStyle(ChatFormatting.DARK_GRAY), true);
            }
        }
    }

    public static double distToCenter(WorldState state, Vec3 pos) {
        double dx = pos.x - state.corePos.getX() - 0.5, dz = pos.z - state.corePos.getZ() - 0.5;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private Border() {}
}
