package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.WorldRenderer;
import com.snowikss.fadedworld.client.model.CoreShape;
import com.snowikss.fadedworld.game.DarknessBlock;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Small life of the ordinary world inside the light, and what drifts through the air beyond it. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class WorldParticles {

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.dimension() != Level.OVERWORLD) return;
        double amount = ClientConfig.PARTICLE_AMOUNT.get() * switch (mc.options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.15;
        };
        if (amount <= 0) return;
        double edge = WorldRenderer.edgeDistance();
        RandomSource r = mc.level.random;
        if (ClientState.hasCore && edge < 14) darkness(mc.level, mc.player, r, amount, edge);
        if (ClientState.hasCore && edge > -4) coreLight(mc.level, mc.player, r, amount);
        if (ClientConfig.WORLD_PARTICLES.get()) ordinary(mc.level, mc.player, r, amount);
    }

    private static boolean lit(double x, double z) {
        if (!ClientState.hasCore) return true;
        double dx = x - ClientState.core.getX() - 0.5, dz = z - ClientState.core.getZ() - 0.5;
        double rr = ClientState.shownRadius - 2;
        return dx * dx + dz * dz < rr * rr;
    }

    private static int count(RandomSource r, double expected) {
        int n = (int) expected;
        return n + (r.nextDouble() < expected - n ? 1 : 0);
    }

    private static void ordinary(ClientLevel level, LocalPlayer p, RandomSource r, double amount) {
        long t = level.getDayTime() % 24000;
        boolean rain = level.isRaining();
        boolean warm = level.getBiome(p.blockPosition()).value().getBaseTemperature() > 0.15F;
        // Fireflies over the grass from dusk till dawn.
        if (warm && !rain && t > 12600 && t < 23000) {
            for (int i = count(r, 0.35 * amount); i > 0; i--) {
                int x = p.getBlockX() + r.nextInt(41) - 20, z = p.getBlockZ() + r.nextInt(41) - 20;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - p.getY()) > 12 || !lit(x, z)) continue;
                BlockPos at = new BlockPos(x, y, z);
                if (!level.getBlockState(at.below()).is(BlockTags.DIRT) || level.getBrightness(LightLayer.BLOCK, at) > 9) continue;
                level.addParticle(ModParticles.FIREFLY.get(), x + r.nextDouble(), y + 0.4 + r.nextDouble() * 1.8, z + r.nextDouble(), 0, 0, 0);
            }
        }
        // Pollen in the sun.
        if (warm && !rain && t > 500 && t < 11500) {
            for (int i = count(r, 0.5 * amount); i > 0; i--) {
                double x = p.getX() + (r.nextDouble() - 0.5) * 24, y = p.getY() + r.nextDouble() * 7, z = p.getZ() + (r.nextDouble() - 0.5) * 24;
                BlockPos at = BlockPos.containing(x, y, z);
                if (!lit(x, z) || !level.canSeeSky(at) || !level.getBlockState(at).isAir()) continue;
                level.addParticle(ModParticles.LIGHT_MOTE.get(), x, y, z, 0.01, -0.004, 0.006);
            }
        }
        // Morning mist over low ground and water.
        if (!rain && (t > 22600 || t < 1600)) {
            for (int i = count(r, 0.30 * amount); i > 0; i--) {
                int x = p.getBlockX() + r.nextInt(57) - 28, z = p.getBlockZ() + r.nextInt(57) - 28;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y > level.getSeaLevel() + 12 || Math.abs(y - p.getY()) > 16) continue;
                level.addParticle(ModParticles.MIST.get(), x + 0.5, y + 0.6, z + 0.5, 0.008, 0, 0.004);
            }
        }
        if (ModList.get().isLoaded("fallingleaves")) return;
        for (int i = count(r, 5 * amount); i > 0; i--) {
            BlockPos at = p.blockPosition().offset(r.nextInt(33) - 16, r.nextInt(16) - 2, r.nextInt(33) - 16);
            BlockState s = level.getBlockState(at);
            if (!s.is(BlockTags.LEAVES) || com.snowikss.fadedworld.game.Blight.is(s) || !level.getBlockState(at.below()).isAir() || r.nextInt(level.isRaining() ? 2 : 5) != 0) continue;
            level.addParticle(ModParticles.LEAF.get(), at.getX() + r.nextDouble(), at.getY() - 0.1, at.getZ() + r.nextDouble(), 0.01, -0.02, 0.01);
        }
    }

    /** Specks of light rise around the Core, more with every ignition. */
    private static void coreLight(ClientLevel level, LocalPlayer p, RandomSource r, double amount) {
        BlockPos c = ClientState.core;
        if (p.distanceToSqr(c.getX(), c.getY(), c.getZ()) > 40 * 40 || Soundscape.phase().ordinal() < 2) return;
        double n = (0.12 + ClientState.stage * 0.08) * (ClientState.igniting ? 5 : 1) * amount;
        for (int i = count(r, n); i > 0; i--) {
            double a = r.nextDouble() * Math.PI * 2, d = 1 + r.nextDouble() * (3 + ClientState.stage);
            double x = c.getX() + 0.5 + Math.cos(a) * d, z = c.getZ() + 0.5 + Math.sin(a) * d;
            if (ClientState.igniting) {
                // Drawn inward and up while the light is being gathered.
                level.addParticle(ModParticles.LIGHT_MOTE.get(), x, c.getY() + r.nextDouble() * 1.5, z, -Math.cos(a) * d * 0.045, 0.01 + CoreShape.center(Math.min(4, ClientState.stage), 0) * 0.03, -Math.sin(a) * d * 0.045);
            } else {
                level.addParticle(ModParticles.LIGHT_MOTE.get(), x, c.getY() + r.nextDouble() * 1.5, z, 0, 0.01 + r.nextDouble() * 0.015, 0);
            }
        }
    }

    private static void darkness(ClientLevel level, LocalPlayer p, RandomSource r, double amount, double edge) {
        double cx = ClientState.core.getX() + 0.5, cz = ClientState.core.getZ() + 0.5;
        // Wisps licking at the Wall.
        if (Math.abs(edge) < 14) {
            double base = Math.atan2(p.getZ() - cz, p.getX() - cx);
            for (int i = count(r, 1.2 * amount); i > 0; i--) {
                double a = base + (r.nextDouble() - 0.5) * Math.min(2.5, 26 / Math.max(6, ClientState.shownRadius));
                double d = ClientState.shownRadius + r.nextDouble() * 1.5;
                level.addParticle(ModParticles.DARK_WISP.get(), cx + Math.cos(a) * d, p.getY() + r.nextDouble() * 5 - 1, cz + Math.sin(a) * d,
                        -Math.cos(a) * 0.02, 0.01, -Math.sin(a) * 0.02);
            }
        }
        if (edge > 0) return;
        // Beyond it: ash in the air and Darkness rising from tainted ground.
        for (int i = count(r, 1.4 * amount); i > 0; i--) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.ASH, p.getX() + (r.nextDouble() - 0.5) * 20, p.getY() + r.nextDouble() * 8, p.getZ() + (r.nextDouble() - 0.5) * 20, 0, 0, 0);
        }
        for (int i = count(r, 6 * amount); i > 0; i--) {
            int x = p.getBlockX() + r.nextInt(33) - 16, z = p.getBlockZ() + r.nextInt(33) - 16;
            int y = Mth.clamp(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), p.getBlockY() - 8, p.getBlockY() + 8);
            BlockPos ground = new BlockPos(x, y - 1, z);
            BlockState under = level.getBlockState(ground);
            if (!(under.getBlock() instanceof DarknessBlock) && !(com.snowikss.fadedworld.game.Blight.is(under) && r.nextInt(4) == 0)) continue;
            level.addParticle(ModParticles.DARK_WISP.get(), x + r.nextDouble(), y + 0.1, z + r.nextDouble(), 0, 0.012, 0);
        }
    }

    private WorldParticles() {}
}
