package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.TownHall.Part;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.List;

/** The town hall in the game: what stands of it, what it costs and what it gives. The plan is {@link TownHall}. */
final class Hall {
    private static final String[] GIFTS = {"врата рядом проснулись, можно на вылазку.", "в тёплом доме вы крепнете: на свету держитесь дольше.", "нашлась сумка побольше: в карманы влезает восемь припасов."};

    /** Stages that stand whole. */
    static int done(Act1State s) {
        return s.raised < 0 ? s.stage : Math.min(s.stage, TownHall.STAGES);
    }

    static boolean finished(Act1State s) {
        return s.stage >= TownHall.STAGES;
    }

    /** The gate wakes with the first part. */
    static boolean gate(Act1State s) {
        return s.stage >= 1;
    }

    /** He can lay a block now: a stage is paid for, or there is enough to pay for the next one. */
    static boolean can(Act1State s) {
        return !finished(s) && (s.raised >= 0 || s.stock >= TownHall.PRICE);
    }

    static int percent(Act1State s) {
        if (finished(s)) return 100;
        double part = s.raised < 0 ? 0 : (double) s.raised / TownHall.stage(s.stage).size();
        return (int) ((s.stage + part) * 100 / TownHall.STAGES);
    }

    static void ready(ServerLevel level, Act1State s, boolean fresh) {
        if (!fresh) return;
        for (int i = 0; i < done(s); i++) for (var e : TownHall.stage(i)) put(level, e.getKey(), e.getValue());
        if (!finished(s)) for (int i = 0; i < s.raised; i++) {
            var e = TownHall.stage(s.stage).get(i);
            put(level, e.getKey(), e.getValue());
        }
    }

    /** One more block. */
    static void work(ServerLevel level, Act1State s) {
        if (!can(s)) return;
        if (s.raised < 0) {
            s.stock -= TownHall.PRICE;
            s.raised = 0;
        }
        List<java.util.Map.Entry<Spot, Part>> plan = TownHall.stage(s.stage);
        var e = plan.get(s.raised++);
        put(level, e.getKey(), e.getValue());
        BlockPos p = at(e.getKey());
        level.sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.01);
        level.playSound(null, p, com.snowikss.fadedworld.registry.ModSounds.act1("build"), SoundSource.BLOCKS, 0.8F, 1);
        s.setDirty();
        if (s.raised < plan.size()) return;
        s.raised = -1;
        s.stage++;
        Act1.perks(s);
        level.playSound(null, p, com.snowikss.fadedworld.registry.ModSounds.act1("stage"), SoundSource.BLOCKS, 1, 1);
        for (ServerPlayer o : level.players()) Act1.say(o, "Ратуша, часть " + s.stage + " из " + TownHall.STAGES + ": " + GIFTS[s.stage - 1], ChatFormatting.LIGHT_PURPLE);
    }

    static boolean table(Act1State s, BlockPos p) {
        return table(s) && at(TownHall.TABLE).equals(p);
    }

    static boolean table(Act1State s) {
        return s.stage > 0 || s.raised > 0;
    }

    private static BlockPos at(Spot s) {
        return new BlockPos(s.x(), 64 + s.y(), s.z());
    }

    private static void put(ServerLevel level, Spot s, Part part) {
        BlockState b = switch (part) {
            case BRICK -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            case LOG -> Blocks.DARK_OAK_LOG.defaultBlockState();
            case PLANK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case GLASS -> Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
            case TILE -> Blocks.DEEPSLATE_TILES.defaultBlockState();
            case TILE_EAST -> Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case TILE_WEST -> Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
            case TABLE -> Blocks.CARTOGRAPHY_TABLE.defaultBlockState();
            case FENCE -> Blocks.DARK_OAK_FENCE.defaultBlockState();
            case SLAB -> Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            case CRYSTAL -> Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP);
            case BANNER -> Blocks.PURPLE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH);
        };
        level.setBlock(at(s), b, 2 | 16);
    }

    private Hall() {}
}
