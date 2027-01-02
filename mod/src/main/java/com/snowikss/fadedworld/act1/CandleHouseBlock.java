package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Draws a whole house (kinds 0 to 2; it lies in the middle of the roof), a street lamp (3; its head), the heart (4; on top of it) or another thing of the village. */
public class CandleHouseBlock extends BaseEntityBlock {
    public static final int LAMP = 3, HEART = 4, HAY = 5, CHEST = 6, CHEST_EMPTY = 7, TREE = 8, LAUNDRY = 12, GARLAND = 13, CRATES = 15, FESTOON = 16, ROOF = 4;
    /** The things of the Darkness: a tree in three ages (TREE_HOUSE and the two after it), the homes of the shadows, the gate awake and asleep, plants and stones; and the beacon of the light, burning and out. */
    public static final int TREE_HOUSE = 17, PORTER = 20, GARDENER = 21, SCOUT = 22, GATE = 23, GATE_ASLEEP = 24, DUSK_LAMP = 25, SEAT = 33, BEACON = 37, BEACON_OUT = 38, HEARTH = 39;
    /** What is inside the houses of the light: three rooms, a wardrobe and a dresser (the next one is the open one), small things in the order of RoomPlan.TRINKETS. */
    public static final int ROOM = 40, WARDROBE = 43, DRESSER = 45, TRINKET = 47, LAST = 54;
    /** The moon pool in two ages, and a piece of the night. */
    public static final int POOL = 55, PIECE = 57;

    /** It belongs to the inside of a house of the light. */
    public static boolean inner(int kind) {
        return kind >= ROOM && kind <= LAST;
    }

    private static boolean small(int kind) {
        return kind >= TRINKET && kind <= LAST || kind == PIECE;
    }
    /** The files of each kind: houses/, textures/block and textures/entity. */
    public static final String[] NAMES = {"candle_house_tall", "candle_house_stub", "candle_house_goose", "candle_house_lamp", "candle_heart", "candle_hay", "candle_chest", "candle_chest_empty", "candle_tree", "candle_stall", "candle_hives", "candle_cart", "candle_laundry", "candle_garland", "candle_bench", "candle_crates", "candle_festoon",
            "dusk_tree0", "dusk_tree1", "dusk_tree2", "dusk_porter", "dusk_gardener", "dusk_scout", "dusk_gate", "dusk_gate_asleep", "dusk_lamp", "dusk_cap", "dusk_caps", "dusk_willow", "dusk_fir", "dusk_oak", "dusk_menhir", "dusk_blooms", "dusk_seat", "dusk_scorched", "dusk_pillar", "dusk_boat", "candle_beacon", "candle_beacon_out", "dusk_hearth",
            "candle_room_tall", "candle_room_stub", "candle_room_goose", "candle_wardrobe", "candle_wardrobe_open", "candle_dresser", "candle_dresser_open",
            "candle_loot_honey", "candle_loot_pie", "candle_loot_egg", "candle_loot_candlestick", "candle_loot_bell", "candle_loot_clock", "candle_loot_mirror", "candle_loot_musicbox",
            "dusk_pool1", "dusk_pool2", "dusk_piece"};
    private static final VoxelShape POST = Block.box(5, 0, 5, 11, 16, 11);
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, NAMES.length - 1);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public CandleHouseBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(KIND, 0).setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(KIND, FACING, LIT);
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public int getLightBlock(BlockState s, BlockGetter g, BlockPos p) {
        int kind = s.getValue(KIND);
        return kind == LAMP || kind == TREE || kind >= TREE_HOUSE || airy(kind) ? 0 : 15;
    }

    /** How high above the ground its block lies. */
    public static int height(int kind) {
        return kind == PIECE || kind == POOL || kind == POOL + 1 ? 0 : inner(kind) ? kind < WARDROBE ? 2 : 0 : kind == HEARTH ? 7 : kind >= TREE_HOUSE ? kind == DUSK_LAMP || kind == SEAT || kind == HomeLand.BLOOMS ? 0 : 8 : kind < LAMP ? ROOF : kind <= HEART ? 2 : 0;
    }

    /** It hangs between posts, its middle is empty air. */
    private static boolean airy(int kind) {
        return kind == LAUNDRY || kind == GARLAND || kind == FESTOON || kind >= TREE_HOUSE && kind != DUSK_LAMP && kind != WARDROBE && kind != DRESSER && kind != DRESSER + 1;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        int kind = s.getValue(KIND);
        if (small(kind)) return Shapes.block();
        return airy(kind) ? Shapes.empty() : kind == TREE || kind == DUSK_LAMP ? POST : Shapes.block();
    }

    /** Small things are there for the hand, not for the feet. */
    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return small(s.getValue(KIND)) ? Shapes.empty() : super.getCollisionShape(s, g, p, c);
    }

    @Override
    public float getShadeBrightness(BlockState s, BlockGetter g, BlockPos p) {
        return 1;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new Body(p, s);
    }

    /** Keeps nothing, only gives the renderer a place. */
    public static class Body extends BlockEntity {
        /** For the picture: what was seen here last, and since when it is what it is now. */
        public int seen = -1;
        public long since;
        /** How far from the middle of its block it stands. */
        public float dx, dy, dz;

        void shift(double x, double y, double z) {
            dx = (float) x;
            dy = (float) y;
            dz = (float) z;
            setChanged();
        }

        @Override
        protected void saveAdditional(net.minecraft.nbt.CompoundTag t) {
            super.saveAdditional(t);
            if (dx == 0 && dy == 0 && dz == 0) return;
            t.putFloat("dx", dx);
            t.putFloat("dy", dy);
            t.putFloat("dz", dz);
        }

        @Override
        public void load(net.minecraft.nbt.CompoundTag t) {
            super.load(t);
            dx = t.getFloat("dx");
            dy = t.getFloat("dy");
            dz = t.getFloat("dz");
        }

        @Override
        public net.minecraft.nbt.CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override
        public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
            return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
        }

        public Body(BlockPos p, BlockState s) {
            super(ModBlockEntities.CANDLE_HOUSE.get(), p, s);
        }

        /** Put there before the eyes of somebody who has been around for a while: the picture lets it grow. */
        @Override
        public void onLoad() {
            super.onLoad();
            if (level == null || !level.isClientSide) return;
            var near = level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 40, false);
            if (near == null || near.tickCount < 100) return;
            seen = getBlockState().getValue(KIND);
            since = level.getGameTime();
        }

        @Override
        public AABB getRenderBoundingBox() {
            return new AABB(worldPosition).inflate(small(getBlockState().getValue(KIND)) ? 2 : inner(getBlockState().getValue(KIND)) ? 6 : getBlockState().getValue(KIND) >= TREE_HOUSE ? 24 : getBlockState().getValue(KIND) < LAMP ? 8 : 5);
        }
    }
}
