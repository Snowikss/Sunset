package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.LinkedHashSet;
import java.util.Random;
import java.util.Set;

/** How the places of {@link Holds} look. o is the first free block above the floor in the middle of the place. */
class HoldBuilds {
    final ServerLevel l;
    final BlockPos o;
    final Random r;
    private final Set<BlockPos> placed = new LinkedHashSet<>();

    HoldBuilds(ServerLevel l, BlockPos o, long seed) {
        this.l = l;
        this.o = o;
        this.r = new Random(seed);
    }

    static void build(ServerLevel l, BlockPos o, Holds.Kind kind, long seed) {
        HoldBuilds b = new HoldBuilds(l, o, seed);
        switch (kind) {
            case TOLLS -> b.belfry();
            case HOUSE -> b.house();
            case LAMPS -> b.lighthouse();
            case RING -> b.ring();
        }
        b.join();
    }

    /** Fences, walls, panes and the corners of roofs take the shape of their neighbours only when asked. */
    void join() {
        for (int pass = 0; pass < 2; pass++) for (BlockPos p : placed) {
            BlockState s = l.getBlockState(p), n = Block.updateFromNeighbourShapes(s, l, p);
            if (n != s && !n.isAir()) l.setBlock(p, n, 2 | 16);
        }
    }

    void set(int x, int y, int z, BlockState s) {
        BlockPos p = o.offset(x, y, z);
        l.setBlock(p, s, 2 | 16);
        placed.add(p);
    }

    void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    Block any(Block... of) {
        return of[r.nextInt(of.length)];
    }

    private static double len(int x, int z) {
        return Math.sqrt(x * x + z * z);
    }

    static BlockState fire(boolean lit) {
        return ModBlocks.HOLD_FIRE.get().defaultBlockState().setValue(HoldFireBlock.LIT, lit);
    }

    static BlockState lantern(boolean hanging) {
        return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging);
    }

    static BlockState stairs(Block b, Direction up) {
        return b.defaultBlockState().setValue(StairBlock.FACING, up);
    }

    /** One square step of a four-sided roof. */
    private void step(int half, int y, Block b) {
        step(0, 0, half, y, b);
    }

    void step(int cx, int cz, int half, int y, Block b) {
        for (int k = -half; k <= half; k++) {
            set(cx + k, y, cz - half, stairs(b, Direction.SOUTH));
            set(cx + k, y, cz + half, stairs(b, Direction.NORTH));
            if (Math.abs(k) == half) continue;
            set(cx - half, y, cz + k, stairs(b, Direction.EAST));
            set(cx + half, y, cz + k, stairs(b, Direction.WEST));
        }
    }

    private void floor(double radius, Block... of) {
        int n = (int) Math.ceil(radius);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            double d = len(x, z);
            if (d <= radius && (d < radius - 1.5 || r.nextInt(3) > 0)) set(x, -1, z, any(of));
        }
    }

    // ------------------------------------------------------------------ the belfry

    private void belfry() {
        floor(9.6, Blocks.DEEPSLATE_TILES, Blocks.COBBLED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.GRAVEL, ModBlocks.SHADED_STONE.get());
        for (int k = 3; k <= 9; k++) for (int s = -1; s <= 1; s++) for (int e : new int[]{k, -k}) {
            set(e, -1, s, any(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));
            set(s, -1, e, any(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));
        }
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            double d = len(x, z);
            if (d < 8.6 || d >= 9.7 || Math.min(Math.abs(x), Math.abs(z)) <= 2) continue;
            int h = 1 + (int) (2.2 + Math.sin(x * 0.9 + z * 0.6) * 1.3 + r.nextDouble());
            for (int y = 0; y < h; y++) set(x, y, z, any(Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));
            if (r.nextInt(3) == 0) set(x, h, z, Blocks.COBBLED_DEEPSLATE_WALL);
        }
        for (int[] g : new int[][]{{9, 3}, {9, -3}, {-9, 3}, {-9, -3}, {3, 9}, {-3, 9}, {3, -9}, {-3, -9}}) {
            int h = r.nextInt(4) == 0 ? 3 : 5;
            for (int y = 0; y < h; y++) set(g[0], y, g[1], y == h - 1 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
            if (h == 5) set(g[0], h, g[1], Math.abs(g[0]) == 9 ? lantern(false) : Blocks.LANTERN.defaultBlockState());
        }
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            boolean rim = Math.max(Math.abs(x), Math.abs(z)) == 3;
            set(x, 0, z, rim ? Blocks.DEEPSLATE_TILE_SLAB : x == 0 && z == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
        }
        for (int x : new int[]{-2, 2}) for (int z : new int[]{-2, 2}) {
            for (int y = 1; y <= 5; y++) set(x, y, z, y == 1 || y == 5 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS);
        }
        BlockState along = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        for (int k = -1; k <= 1; k++) for (int e : new int[]{-2, 2}) {
            set(k, 5, e, along.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            set(e, 5, k, along.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            if (k != 0) set(k, 4, e, stairs(Blocks.DARK_OAK_STAIRS, k < 0 ? Direction.WEST : Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
            if (k != 0) set(e, 4, k, stairs(Blocks.DARK_OAK_STAIRS, k < 0 ? Direction.NORTH : Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
        }
        for (int k = -1; k <= 1; k++) set(k, 5, 0, along.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        for (int k : new int[]{-1, 1}) set(k, 4, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(0, 4, 0, Blocks.CHAIN);
        set(0, 3, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
        step(3, 6, Blocks.DEEPSLATE_TILE_STAIRS);
        step(2, 7, Blocks.DEEPSLATE_TILE_STAIRS);
        step(1, 8, Blocks.DEEPSLATE_TILE_STAIRS);
        set(0, 8, 0, Blocks.DEEPSLATE_TILES);
        set(0, 9, 0, Blocks.DEEPSLATE_TILE_WALL);
        set(0, 10, 0, Blocks.LIGHTNING_ROD);
        // those who rang before
        for (int[] g : new int[][]{{5, 5}, {-5, 6}, {-6, -4}, {5, -6}, {6, -4}}) {
            set(g[0], 0, g[1], r.nextBoolean() ? Blocks.MOSSY_COBBLESTONE_WALL : Blocks.COBBLED_DEEPSLATE_WALL);
            set(g[0], 0, g[1] + 1, Blocks.MOSSY_COBBLESTONE_SLAB);
            set(g[0], -1, g[1] + 2, Blocks.COARSE_DIRT);
        }
    }

    // ------------------------------------------------------------------ the house

    private void house() {
        floor(9.4, ModBlocks.GLOOM_GRASS.get(), ModBlocks.GLOOM_GRASS.get(), ModBlocks.ASH_SOIL.get(), Blocks.COARSE_DIRT);
        for (int z = 5; z <= 9; z++) for (int x = -1; x <= 1; x++) if (x == 0 || r.nextInt(3) > 0) set(x, -1, z, any(Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE));
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            set(x, -1, z, any(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS));
            boolean ex = Math.abs(x) == 4, ez = Math.abs(z) == 4;
            if (!ex && !ez) continue;
            boolean post = ex && ez || Math.abs(x) == 2 && ez || Math.abs(z) == 2 && ex;
            for (int y = 0; y <= 3; y++) {
                if (x == 0 && z == 4 && y <= 1) continue;
                if (((x == 0 && z == -4) || (ex && z == 0)) && (y == 1 || y == 2)) continue;
                set(x, y, z, ex && ez ? Blocks.STRIPPED_DARK_OAK_LOG : y == 0 ? any(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS)
                        : post ? Blocks.STRIPPED_SPRUCE_LOG : any(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.OAK_PLANKS));
            }
        }
        BlockState beam = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int k = 0; k <= 5; k++) {
            int y = 4 + k, z = 5 - k;
            for (int x = -5; x <= 5; x++) {
                boolean hole = k == 2 && x == 2 || k == 1 && (x == 2 || x == 3);      // the roof has seen better days
                if (z == 0) set(x, y, 0, Blocks.DARK_OAK_SLAB);
                else {
                    if (!hole) set(x, y, z, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
                    set(x, y, -z, stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
                }
            }
            for (int g = -(z - 1); g <= z - 1; g++) for (int x : new int[]{-4, 4}) set(x, y, g, g == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS);
        }
        for (int x = -4; x <= 4; x++) for (int z : new int[]{-4, 4}) set(x, 4, z, beam);
        for (int x = -3; x <= 3; x++) set(x, 4, 0, beam);
        set(-2, 3, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(2, 3, 0, lantern(true));
        for (int y = 0; y <= 9; y++) set(3, y, -3, any(Blocks.BRICKS, Blocks.BRICKS, Blocks.GRANITE));
        set(3, 10, -3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
        set(3, 0, -2, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.WEST));
        BlockState bed = Blocks.GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(-3, 0, -2, bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(-3, 0, -3, bed.setValue(BedBlock.PART, BedPart.HEAD));
        set(-3, 0, 3, Blocks.BOOKSHELF);
        set(-3, 1, 3, Blocks.BOOKSHELF);
        set(-3, 2, 3, Blocks.POTTED_DEAD_BUSH);
        set(3, 0, 3, Blocks.CRAFTING_TABLE);
        set(3, 0, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        if (l.getBlockEntity(o.offset(3, 0, 2)) instanceof BarrelBlockEntity b) {
            b.setItem(12, new ItemStack(Items.SPRUCE_PLANKS, 32));
            b.setItem(14, new ItemStack(Items.TORCH, 6));
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) set(x, 0, z, (x + z) % 2 == 0 ? Blocks.BROWN_CARPET : Blocks.GRAY_CARPET);
        set(0, 0, 0, fire(false));
        // what is left of the garden
        for (int k = 0; k < 40; k++) {
            double a = k * Math.PI / 20;
            int x = (int) Math.round(Math.cos(a) * 8.4), z = (int) Math.round(Math.sin(a) * 8.4);
            if (Math.abs(x) <= 1 && z > 0 || r.nextInt(4) == 0) continue;
            set(x, 0, z, Blocks.SPRUCE_FENCE);
        }
        for (int[] g : new int[][]{{6, 5}, {-6, 4}, {-5, 6}, {6, -4}}) {
            set(g[0], -1, g[1], Blocks.PODZOL);
            set(g[0], 0, g[1], Blocks.DEAD_BUSH);
        }
        for (int z = -2; z <= 2; z++) if (z != 0) for (int y = 0; y < (Math.abs(z) == 2 ? 1 : 2); y++) set(-6, y, z - 1, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
    }

    // ------------------------------------------------------------------ the lighthouse

    private Block band(int y) {
        return y / 4 % 2 == 0 ? any(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS) : any(Blocks.CALCITE, Blocks.CALCITE, Blocks.DIORITE);
    }

    private void lighthouse() {
        floor(10.5, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.COBBLESTONE, ModBlocks.SHADED_STONE.get(), ModBlocks.ASH_SOIL.get());
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double d = len(x, z);
            if (d <= 3.7) set(x, -1, z, Blocks.POLISHED_ANDESITE);
            if (d > 2.6 && d <= 3.7) for (int y = 0; y <= 13; y++) {
                if (z > 0 && Math.abs(x) <= 1 && y <= (x == 0 ? 3 : 2)) continue;
                if (x != 0 && Math.abs(z) == 0 && (y == 6 || y == 10)) continue;
                set(x, y, z, band(y));
            }
            if (d > 3.7 && d <= 4.7 && !(z > 0 && Math.abs(x) <= 1)) {
                set(x, 0, z, Blocks.COBBLESTONE);
                if (r.nextInt(3) > 0) set(x, 1, z, any(Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE_WALL));
            }
            if (d <= 4.7 && !(x == 0 && z == -2)) set(x, 13, z, d > 3.7 ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS);
            if (d > 3.7 && d <= 4.7) {
                set(x, 12, z, Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                if (r.nextInt(8) > 0) set(x, 14, z, Blocks.IRON_BARS);
            }
            if (d > 1.5 && d <= 2.7 && !(x == 0 && z == -2)) for (int y = 14; y <= 16; y++) {
                boolean post = Math.abs(x) + Math.abs(z) == 3;
                if (post) set(x, y, z, Blocks.DARK_OAK_FENCE);
                else if (x == 0 && z > 0 && y < 16) continue;
                else if (r.nextInt(6) > 0) set(x, y, z, Blocks.GLASS_PANE);
            }
            if (d <= 3.7) set(x, 17, z, Blocks.WEATHERED_CUT_COPPER);
            if (d > 2.7 && d <= 3.7) set(x, 17, z, Blocks.WEATHERED_CUT_COPPER_SLAB);
            if (d <= 2.3) set(x, 18, z, Blocks.OXIDIZED_CUT_COPPER);
            if (d <= 1.1) set(x, 19, z, Blocks.WEATHERED_CUT_COPPER);
        }
        set(0, 20, 0, Blocks.LIGHTNING_ROD);
        for (int y = 0; y <= 13; y++) set(0, y, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        set(0, 14, 0, fire(false));
        set(2, 0, 0, Blocks.BARREL);
        for (int[] g : new int[][]{{3, 3}, {-3, 3}}) set(g[0], 12, g[1], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(0, 7, 2, lantern(true));
        set(0, 8, 2, Blocks.CHAIN);
        set(0, 9, 2, Blocks.SPRUCE_PLANKS);
        for (int[] g : Holds.PLINTHS) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                set(g[0] + x, -1, g[1] + z, Blocks.STONE_BRICKS);
                set(g[0] + x, 0, g[1] + z, x == 0 && z == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_SLAB);
            }
            set(g[0], 1, g[1], fire(false));
        }
        for (int[] g : new int[][]{{8, 4}, {-8, 4}, {4, -8}, {-3, -9}}) for (int y = 0; y < 1 + r.nextInt(3); y++) set(g[0], y, g[1], any(Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL));
    }

    // ------------------------------------------------------------------ the ring

    private void ring() {
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) {
            double d = len(x, z);
            if (d > 11.2) continue;
            Block b = d < 2.6 ? Blocks.POLISHED_BLACKSTONE_BRICKS : d < 5.6 ? any(ModBlocks.ASH_SOIL.get(), ModBlocks.GLOOM_GRASS.get(), Blocks.TUFF)
                    : d < 6.2 || d >= 7.9 && d < 8.6 ? Blocks.CHISELED_POLISHED_BLACKSTONE : d < 7.9 ? any(Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE)
                    : any(ModBlocks.GLOOM_GRASS.get(), ModBlocks.SHADED_STONE.get(), Blocks.TUFF);
            if (d < 10.2 || r.nextInt(3) > 0) set(x, -1, z, b);
        }
        for (int k = 0; k < 8; k++) {
            int[] f = Holds.stand(k);
            set(f[0], 0, f[1], Blocks.CHISELED_POLISHED_BLACKSTONE);
            set(f[0], 1, f[1], fire(false));
            // a gate of two stones between every two lamps
            double m = (k + 0.5) * Math.PI / 4;
            boolean fallen = r.nextInt(4) == 0;
            int[] a = {(int) Math.round(Math.cos(m - 0.14) * 10.2), (int) Math.round(Math.sin(m - 0.14) * 10.2)}, b = {(int) Math.round(Math.cos(m + 0.14) * 10.2), (int) Math.round(Math.sin(m + 0.14) * 10.2)};
            int ha = 5, hb = fallen ? 2 + r.nextInt(2) : 5;
            for (int y = 0; y < ha; y++) set(a[0], y, a[1], any(Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS));
            for (int y = 0; y < hb; y++) set(b[0], y, b[1], any(Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS));
            if (fallen) continue;
            for (int t = 0; t <= 6; t++) set((int) Math.round(a[0] + (b[0] - a[0]) * t / 6.0), 5, (int) Math.round(a[1] + (b[1] - a[1]) * t / 6.0), Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, x == 0 && z == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_SLAB);
        set(0, 1, 0, fire(false));
    }
}
