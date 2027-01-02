package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/** One small thing of the village (tools/models/village.py). Its wood and stone are those that were given for it. */
public class VillagePieceBlock extends HorizontalDirectionalBlock {
    public enum Wood implements StringRepresentable {
        OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The closest look for any planks or log, those of other mods too. */
        static Wood of(String id) {
            if (id.contains("dark_oak")) return DARK_OAK;
            for (Wood w : values()) if (id.contains(w.getSerializedName())) return w;
            return id.contains("crimson") ? MANGROVE : id.contains("warped") ? SPRUCE : id.contains("bamboo") ? BIRCH : OAK;
        }
    }

    public enum Stone implements StringRepresentable {
        COBBLE, BRICKS, DEEPSLATE, SAND, CLAY;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Stone of(String id) {
            if (id.contains("deepslate") || id.contains("blackstone") || id.contains("basalt") || id.contains("nether")) return DEEPSLATE;
            if (id.contains("sand") || id.contains("end_stone") || id.contains("quartz")) return SAND;
            if (id.endsWith(":bricks") || id.contains("terracotta") || id.contains("granite") || id.contains("mud")) return CLAY;
            return id.contains("bricks") || id.contains("smooth") || id.contains("polished") ? BRICKS : COBBLE;
        }
    }

    public static final EnumProperty<Wood> WOOD = EnumProperty.create("wood", Wood.class);
    public static final EnumProperty<Stone> STONE = EnumProperty.create("stone", Stone.class);

    /** width and height of the solid part in pixels; 0 = walk through */
    private final VoxelShape shape;
    private final boolean solid;
    final double fireHeight;
    final boolean seat;

    public VillagePieceBlock(Properties p, int width, int height, boolean solid, boolean seat, double fireHeight) {
        super(p);
        double a = (16 - width) / 2.0;
        shape = Block.box(a, 0, a, 16 - a, height, 16 - a);
        this.solid = solid;
        this.seat = seat;
        this.fireHeight = fireHeight;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WOOD, Wood.SPRUCE).setValue(STONE, Stone.COBBLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, WOOD, STONE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** Stumps and benches are for everybody. */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState s, Level level, BlockPos pos, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        if (!seat || hand != net.minecraft.world.InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty() || p.isSecondaryUseActive() || p.isPassenger()) return net.minecraft.world.InteractionResult.PASS;
        if (p instanceof net.minecraft.server.level.ServerPlayer sp && !Together.sitDown(sp, pos, s)) return net.minecraft.world.InteractionResult.PASS;
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return solid ? shape : net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState s, Mirror m) {
        return s.rotate(m.getRotation(s.getValue(FACING)));
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
        if (fireHeight <= 0) return;
        double x = pos.getX() + 0.5, y = pos.getY() + fireHeight, z = pos.getZ() + 0.5;
        if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, x + (r.nextDouble() - 0.5) * 0.3, y + 0.2, z + (r.nextDouble() - 0.5) * 0.3, 0, 0.03, 0);
        if (r.nextInt(5) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, x + (r.nextDouble() - 0.5) * 0.4, Math.min(y, pos.getY() + 0.45), z + (r.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
        if (r.nextInt(14) == 0) level.playLocalSound(x, y, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.4F, 1.1F + r.nextFloat() * 0.3F, false);
    }
}
