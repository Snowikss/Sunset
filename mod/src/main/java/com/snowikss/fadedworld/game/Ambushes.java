package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Ambushes: in caves and ruins beyond the safe zone the Darkness sometimes waits inside the stone.
 * There is always a tell first (cracking, dust, animals running away). A Light lantern held close burns it out
 * early for a small reward; otherwise the stone rots into Darkness and shadows burst out.
 */
public final class Ambushes {
    private static final Random RANDOM = new Random();
    public static final int WARN_SECONDS = 12;

    private static final class Ambush {
        final BlockPos pos;
        final UUID target;
        int left = WARN_SECONDS;

        Ambush(BlockPos pos, UUID target) {
            this.pos = pos;
            this.target = target;
        }
    }

    private static final List<Ambush> ACTIVE = new ArrayList<>();
    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

    public static void clear() {
        ACTIVE.clear();
        COOLDOWN.clear();
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative() || Rescue.isFallen(p.getUUID())) continue;
            int cd = COOLDOWN.merge(p.getUUID(), -1, Integer::sum);
            if (cd > 0) continue;
            if (Quiet.calm(state, p) || Border.distToCenter(state, p.position()) < CoreManager.safeRadius(state, state.radius)) continue;
            boolean underground = !level.canSeeSky(p.blockPosition()) && p.getY() < level.getSeaLevel() - 4;
            boolean inRuin = nearRuin(level, state, p);
            if (!underground && !inRuin) continue;
            double chance = (underground ? 1 / 200.0 : 1 / 260.0) * (1 + DarknessGrowth.stage(state) * 0.2);
            if (RANDOM.nextDouble() > chance) continue;
            BlockPos spot = findSpot(level, p);
            if (spot == null) continue;
            ACTIVE.add(new Ambush(spot, p.getUUID()));
            COOLDOWN.put(p.getUUID(), 300 + RANDOM.nextInt(300));
        }
        for (var it = ACTIVE.iterator(); it.hasNext(); ) {
            Ambush a = it.next();
            if (!level.isLoaded(a.pos)) {
                it.remove();
                continue;
            }
            if (burnedOut(level, a)) {
                it.remove();
                continue;
            }
            a.left--;
            tell(level, a);
            if (a.left <= 0) {
                burst(level, state, a);
                it.remove();
            }
        }
    }

    private static boolean nearRuin(ServerLevel level, WorldState state, ServerPlayer p) {
        for (Ruins.Site s : Ruins.sites()) {
            if (!state.builtRuins.contains(s.index())) continue;
            BlockPos r = Ruins.position(level, state, s);
            double dx = r.getX() - p.getX(), dz = r.getZ() - p.getZ();
            if (dx * dx + dz * dz < 12 * 12) return true;
        }
        return false;
    }

    private static boolean stoneLike(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE)
                || s.is(Blocks.STONE_BRICKS) || s.is(Blocks.CRACKED_STONE_BRICKS) || s.is(Blocks.DIRT);
    }

    private static BlockPos findSpot(ServerLevel level, ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        for (int attempt = 0; attempt < 16; attempt++) {
            double d = 8 + RANDOM.nextInt(6);
            double a = (RANDOM.nextDouble() - 0.5) * 1.6;
            double x = p.getX() + (look.x * Math.cos(a) - look.z * Math.sin(a)) * d;
            double z = p.getZ() + (look.x * Math.sin(a) + look.z * Math.cos(a)) * d;
            for (int dy = -2; dy <= 3; dy++) {
                BlockPos q = BlockPos.containing(x, p.getY() + dy, z);
                if (stoneLike(level.getBlockState(q)) && level.getBlockState(q.above()).isAir()) return q;
                if (stoneLike(level.getBlockState(q)) && level.getBlockState(q.below()).isAir()) return q;
            }
        }
        return null;
    }

    private static void tell(ServerLevel level, Ambush a) {
        BlockState s = level.getBlockState(a.pos);
        Vec3 c = Vec3.atCenterOf(a.pos);
        int strength = WARN_SECONDS - a.left;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), c.x, c.y + 0.4, c.z, 4 + strength, 0.6, 0.4, 0.6, 0.05);
        level.sendParticles(ParticleTypes.ASH, c.x, c.y + 0.8, c.z, 6, 0.8, 0.5, 0.8, 0.0);
        if (a.left % 3 == 0) level.playSound(null, a.pos, ModSounds.AMBUSH_CRACK.get(), SoundSource.HOSTILE, 0.5F + strength * 0.05F, 0.9F + strength * 0.01F);
        if (a.left == WARN_SECONDS - 1) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(a.target);
            if (p != null) p.displayClientMessage(Component.literal("Где-то рядом трескается камень...").withStyle(ChatFormatting.DARK_GRAY), true);
            for (Animal an : level.getEntitiesOfClass(Animal.class, new AABB(a.pos).inflate(12))) {
                Vec3 away = an.position().subtract(c).normalize().scale(6);
                an.getNavigation().moveTo(an.getX() + away.x, an.getY(), an.getZ() + away.z, 1.6);
            }
        }
    }

    private static boolean burnedOut(ServerLevel level, Ambush a) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(Vec3.atCenterOf(a.pos)) > 5 * 5) continue;
            ItemStack s = p.getMainHandItem().getItem() instanceof LightLanternItem ? p.getMainHandItem()
                    : p.getOffhandItem().getItem() instanceof LightLanternItem ? p.getOffhandItem() : ItemStack.EMPTY;
            if (s.isEmpty() || LightLanternItem.charge(s) <= 0) continue;
            LightLanternItem.useCharge(s, 3);
            Vec3 c = Vec3.atCenterOf(a.pos);
            level.sendParticles(ModParticles.LIGHT_MOTE.get(), c.x, c.y + 0.5, c.z, 30, 0.5, 0.5, 0.5, 0.05);
            level.playSound(null, a.pos, ModSounds.DARK_BURN.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
            Block.popResource(level, a.pos.above(), new ItemStack(ModItems.SMOLDERING_EMBER.get(), 1 + RANDOM.nextInt(2)));
            if (RANDOM.nextInt(3) == 0) Block.popResource(level, a.pos.above(), new ItemStack(ModItems.DARK_SHARD.get()));
            p.displayClientMessage(Component.literal("Ты выжег засаду прежде, чем она проснулась.").withStyle(ChatFormatting.GOLD), true);
            return true;
        }
        return false;
    }

    private static void burst(ServerLevel level, WorldState state, Ambush a) {
        // The stone rots into Darkness around the spot.
        var shaded = ModBlocks.SHADED_STONE.get().defaultBlockState();
        for (BlockPos q : BlockPos.betweenClosed(a.pos.offset(-3, -2, -3), a.pos.offset(3, 2, 3))) {
            if (q.distSqr(a.pos) > 9 || RANDOM.nextFloat() < 0.35F) continue;
            BlockState s = level.getBlockState(q);
            if (stoneLike(s)) level.setBlock(q, shaded, 3);
        }
        level.destroyBlock(a.pos, false);
        level.playSound(null, a.pos, ModSounds.AMBUSH_BURST.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.RUMBLE, a.pos, 1.0F, 32);
        Vec3 c = Vec3.atCenterOf(a.pos);
        level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y + 0.5, c.z, 40, 1.2, 0.8, 1.2, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 40, 0.6, 0.6, 0.6, 0.05);
        boolean solo = CoreManager.activePlayers(level.getServer(), state).size() <= 1;
        if (RANDOM.nextBoolean()) spawn(level, state, a.pos, ModEntities.WEEPER.get());
        else spawn(level, state, a.pos, ModEntities.WHISPERER.get());
        if (!solo && RANDOM.nextBoolean()) spawn(level, state, a.pos, ModEntities.WHISPERER.get());
    }

    private static <T extends DarkMonster> void spawn(ServerLevel level, WorldState state, BlockPos at, EntityType<T> type) {
        T m = type.create(level);
        if (m == null) return;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, RANDOM.nextFloat() * 360, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        m.applyDarknessStage(DarknessGrowth.stage(state));
        level.addFreshEntity(m);
        FightBar.add("ambush" + at.asLong(), "Засада", m, at);
    }

    private Ambushes() {}
}
