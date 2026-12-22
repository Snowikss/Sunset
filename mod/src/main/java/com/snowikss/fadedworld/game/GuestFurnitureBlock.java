package com.snowikss.fadedworld.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/** Small furniture for small guests (tools/models/furniture.py). Planks in the hand change its wood, a dye changes its cloth; neither is used up. */
public class GuestFurnitureBlock extends HorizontalDirectionalBlock {
    public enum Cloth implements StringRepresentable {
        RED, GOLD, GREEN, BLUE, PALE, PINK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Cloth of(DyeColor c) {
            return switch (c) {
                case RED, BROWN -> RED;
                case YELLOW, ORANGE -> GOLD;
                case GREEN, LIME -> GREEN;
                case PINK, MAGENTA -> PINK;
                case WHITE, LIGHT_GRAY, GRAY -> PALE;
                default -> BLUE;
            };
        }
    }

    public static final EnumProperty<VillagePieceBlock.Wood> WOOD = VillagePieceBlock.WOOD;
    public static final EnumProperty<Cloth> CLOTH = EnumProperty.create("cloth", Cloth.class);

    private final VoxelShape shape;
    private final boolean solid;
    /** Height of the seat in pixels, 0 = not to sit on. */
    final int seat;

    public GuestFurnitureBlock(Properties p, int width, int height, boolean solid, int seat) {
        super(p);
        double a = (16 - width) / 2.0;
        shape = Block.box(a, 0, a, 16 - a, height, 16 - a);
        this.solid = solid;
        this.seat = seat;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WOOD, VillagePieceBlock.Wood.SPRUCE).setValue(CLOTH, Cloth.RED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, WOOD, CLOTH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = p.getItemInHand(hand);
        BlockState to = s;
        if (held.getItem() instanceof DyeItem dye) to = s.setValue(CLOTH, Cloth.of(dye.getDyeColor()));
        else if (held.is(ItemTags.PLANKS)) to = s.setValue(WOOD, VillagePieceBlock.Wood.of(BuiltInRegistries.ITEM.getKey(held.getItem()).toString()));
        else return InteractionResult.PASS;
        if (to != s && !level.isClientSide) {
            level.setBlock(pos, to, 3);
            level.playSound(null, pos, held.getItem() instanceof DyeItem ? SoundEvents.DYE_USE : SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return solid ? shape : Shapes.empty();
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState s, Mirror m) {
        return s.rotate(m.getRotation(s.getValue(FACING)));
    }

    /** The tea is always warm. */
    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
        if (seat == 0 && solid && shape.max(Direction.Axis.Y) < 0.5 && r.nextInt(6) == 0)
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5, 0, 0.01, 0);
    }
}
