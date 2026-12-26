package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Random;

/** How the big buildings of {@link Lairs} look. The door is on the side of +z; o is the middle of the hall, the first block above its floor. */
final class LairBuilds extends HoldBuilds {
    private LairBuilds(ServerLevel l, BlockPos o, long seed) {
        super(l, o, seed);
    }

    static void build(ServerLevel l, BlockPos o, Lairs.Kind kind, long seed) {
        LairBuilds b = new LairBuilds(l, o, seed);
        if (kind == Lairs.Kind.MILL) b.mill();
        else b.choir();
        b.join();
        int[][] at = CHESTS[kind.ordinal()];
        for (int i = 0; i < at.length; i++) LootChests.place(l, o.offset(at[i][0], 0, at[i][1]), Direction.from2DDataValue(at[i][2]), kind.loot(), seed + 31L * i + 1);
        LootChests.lectern(l, o.offset(kind == Lairs.Kind.MILL ? 9 : 6, 0, kind == Lairs.Kind.MILL ? 14 : 17), note(kind == Lairs.Kind.MILL
                ? "Они просили гасить лампы.\n\nМы гасили. Она всё равно приходила и садилась там, где было теплее всего.\n\nНадо было наоборот. Зажечь одну чашу и отойти. Обожжётся, упадёт, тогда и бей."
                : "Он не слышит ни шагов, ни крика.\n\nНо бронзу он слышит и бежит на звон, не разбирая дороги. Когда он заносит голову, стой за камнем. За деревом стоял Марк."));
    }

    /** x, z and where the lid looks: 0 south, 1 west, 2 north, 3 east. */
    private static final int[][][] CHESTS = {
            {{-18, -8, 3}, {-18, 0, 3}, {18, 0, 1}, {17, 8, 1}},
            {{-14, -10, 3}, {14, 0, 1}, {-14, 9, 3}, {0, -18, 0}}};

    static BlockPos[] chests(Lairs.Kind k, BlockPos o) {
        int[][] at = CHESTS[k.ordinal()];
        BlockPos[] out = new BlockPos[at.length];
        for (int i = 0; i < out.length; i++) out[i] = o.offset(at[i][0], 0, at[i][1]);
        return out;
    }

    /** Somewhere on the floor of a side room. */
    static BlockPos corner(Lairs.Kind k, BlockPos o, Random r) {
        int side = r.nextBoolean() ? 1 : -1;
        return k == Lairs.Kind.MILL ? o.offset(side * (12 + r.nextInt(7)), 0, r.nextInt(21) - 10) : o.offset(side * (10 + r.nextInt(5)), 0, r.nextInt(31) - 17);
    }

    private static ItemStack note(String text) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.getOrCreateTag().putString("title", "Записка");
        book.getOrCreateTag().putString("author", "?");
        ListTag pages = new ListTag();
        pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(text))));
        book.getOrCreateTag().put("pages", pages);
        book.getOrCreateTag().putBoolean("resolved", true);
        return book;
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block... of) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) set(x, y, z, any(of));
    }

    private void hollow(int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(x0, y0, z0, x1, y1, z1, Blocks.AIR);
    }

    private static BlockState top(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    /** A lamp that burns by the door; a touch while sneaking leads home. */
    private void lamp(int x, int z, Block stand) {
        set(x, 0, z, stand);
        set(x, 1, z, fire(true));
    }

    // ------------------------------------------------------------------ the mill

    private static final Block[] BRICK = {Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.GRANITE};
    private static final Block[] PIER = {Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.PACKED_MUD};
    private static final Block[] BOARDS = {Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS};
    private static final Block[] SLATE = {Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES};

    private void mill() {
        fill(-19, -1, -11, 19, -1, 11, BOARDS);
        fill(-15, -1, 12, 15, -1, 16, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.ANDESITE);
        // the hall
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) {
            boolean ex = Math.abs(x) == 11, ez = Math.abs(z) == 11;
            if (ex || ez) for (int y = 0; y <= 13; y++) {
                int along = ex ? z : x;
                boolean pier = ex && ez || Math.floorMod(along, 5) == 0 && along != 0 || y == 6 || y == 13;
                set(x, y, z, any(pier ? PIER : BRICK));
            }
            set(x, 12, z, any(Math.floorMod(z, 5) == 0 ? new Block[]{Blocks.STRIPPED_DARK_OAK_LOG} : BOARDS));
        }
        // tall windows over the wings: smoked glass, no day comes through
        for (int c : new int[]{-8, -3, 2, 7}) for (int w = 0; w <= 2; w++) for (int y = 8; y <= (w == 1 ? 11 : 10); y++) for (int s : new int[]{-11, 11}) {
            set(s, y, c + w - 1, Blocks.TINTED_GLASS);
            if (s < 0) set(c + w - 1, y, s, Blocks.TINTED_GLASS);
        }
        for (int x = -4; x <= 4; x++) for (int y = 7; y <= 13; y++) {
            double d = Math.hypot(x, y - 10);
            if (d < 2.4) set(x, y, 11, Blocks.TINTED_GLASS);
            else if (d < 3.4) set(x, y, 11, Blocks.POLISHED_GRANITE);
        }
        roof();
        wings();
        front();
        chimney();
        hallOfMill();
        for (int x = -8; x <= 8; x += 16) for (int z = 18; z <= 20; z++) set(x, -1, z, Blocks.COARSE_DIRT);
        for (int z = 17; z <= 21; z++) for (int x = -1; x <= 1; x++) if (x == 0 || r.nextInt(4) > 0) set(x, -1, z, any(Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.STONE_BRICKS));
        lamp(-3, 17, Blocks.CHISELED_STONE_BRICKS);
        lamp(3, 17, Blocks.CHISELED_STONE_BRICKS);
    }

    /** Two slopes of slate over the hall, a step of half a block each. */
    private void roof() {
        for (int z = -12; z <= 12; z++) for (int x = -12; x <= 12; x++) {
            int up = 12 - Math.abs(x), y = 13 + up / 2;
            boolean end = Math.abs(z) == 12;
            if (Math.abs(x) == 12 || up % 2 == 0) {
                set(x, y, z, Blocks.DEEPSLATE_TILE_SLAB);
                if (up > 1 && !end) set(x, y - 1, z, any(SLATE));
            } else set(x, y, z, any(SLATE));
            if (Math.abs(z) == 11) for (int g = 14; g < y; g++) set(x, g, z, any(x % 4 == 0 ? PIER : BRICK));
        }
        for (int z = -12; z <= 12; z++) set(0, 20, z, z % 4 == 0 ? Blocks.DEEPSLATE_TILE_WALL : Blocks.DEEPSLATE_TILE_SLAB);
        for (int z : new int[]{-11, 11}) for (int y = 15; y <= 17; y++) for (int x = -1; x <= 1; x++) set(x, y, z, Blocks.IRON_BARS);
    }

    private void wings() {
        for (int s : new int[]{-1, 1}) {
            for (int a = 12; a <= 19; a++) for (int z = -11; z <= 11; z++) {
                boolean end = Math.abs(z) == 11, wall = a == 19;
                int x = s * a;
                boolean way = z == 11 && (a == 13 || a == 14);
                for (int y = 0; y <= 5; y++) {
                    if (way && y <= 2) set(x, y, z, Blocks.AIR);
                    else if (wall || end) set(x, y, z, any(wall && Math.floorMod(z, 4) == 3 || y == 5 ? PIER : BRICK));
                    else if (Math.abs(z) == 4) set(x, y, z, a == 15 && y <= 1 ? Blocks.AIR : a == 15 || a == 14 && y == 2 || a == 16 && y == 2 ? Blocks.STRIPPED_SPRUCE_LOG : any(BOARDS));
                    else set(x, y, z, Blocks.AIR);
                }
                if (Math.abs(z) == 4 && a == 15) for (int y = 0; y <= 1; y++) set(x, y, z, Blocks.AIR);
                set(x, 5, z, wall || end ? any(PIER) : any(BOARDS));
                set(x, 6, z, a <= 16 ? any(SLATE) : Blocks.DEEPSLATE_TILE_SLAB);
                if (a <= 14) set(x, 7, z, a <= 12 ? any(SLATE) : Blocks.DEEPSLATE_TILE_SLAB);
            }
            for (int c : new int[]{-8, -1, 1, 8}) for (int y = 2; y <= 3; y++) for (int k = 0; k <= 1; k++) set(s * 19, y, c + (c < 0 ? -k : k), r.nextInt(4) == 0 ? Blocks.IRON_BARS : Blocks.GRAY_STAINED_GLASS_PANE);
            for (int z : new int[]{-8, 0, 8}) set(s * 15, 4, z, z == 0 ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : lantern(true));
        }
        // west: looms at the back, the dye room, bales by the way in
        for (int x = -17; x <= -13; x += 2) {
            set(x, 0, -10, Blocks.LOOM.defaultBlockState().setValue(net.minecraft.world.level.block.LoomBlock.FACING, Direction.SOUTH));
            set(x, 1, -10, Blocks.WHITE_CARPET);
            if (x != -15) set(x, 0, -6, Blocks.SPRUCE_FENCE);
            if (x != -15) set(x, 1, -6, any(Blocks.WHITE_WOOL, Blocks.LIGHT_GRAY_WOOL));
        }
        for (int[] g : new int[][]{{-12, -3}, {-12, 0}, {-12, 3}, {-17, 3}}) set(g[0], 0, g[1], Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1 + r.nextInt(3)));
        for (int[] g : new int[][]{{-12, -2}, {-12, 1}, {-17, -3}}) set(g[0], 0, g[1], Blocks.BARREL);
        for (int[] g : new int[][]{{-18, 10}, {-17, 10}, {-18, 9}, {-18, 6}, {-17, 6}, {-12, 6}, {-12, 7}}) {
            set(g[0], 0, g[1], Blocks.WHITE_WOOL);
            if (r.nextInt(3) > 0) set(g[0], 1, g[1], any(Blocks.WHITE_WOOL, Blocks.WHITE_CARPET, Blocks.LIGHT_GRAY_WOOL));
        }
        // east: the boiler, beds of those who worked at night, the office
        for (int z = -6; z <= -5; z++) set(12, 0, z, Blocks.COAL_BLOCK);
        set(13, 0, -10, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.SOUTH));
        set(12, 0, -10, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.SOUTH));
        for (int z : new int[]{-2, 2}) {
            BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
            set(13, 0, z, bed.setValue(BedBlock.PART, BedPart.FOOT));
            set(12, 0, z, bed.setValue(BedBlock.PART, BedPart.HEAD));
        }
        set(12, 0, 0, Blocks.SPRUCE_FENCE);
        set(12, 1, 0, Blocks.BROWN_CARPET);
        for (int z = 6; z <= 8; z++) for (int y = 0; y <= 2; y++) set(12, y, z, r.nextInt(5) == 0 ? Blocks.COBWEB : Blocks.BOOKSHELF);
        set(18, 0, 6, Blocks.CARTOGRAPHY_TABLE);
        for (int[] g : new int[][]{{-18, -10}, {18, 10}, {18, -3}, {-12, 10}}) set(g[0], 4, g[1], Blocks.COBWEB);
    }

    private void front() {
        for (int x = -15; x <= 15; x++) for (int z = 12; z <= 16; z++) {
            boolean wall = Math.abs(x) == 15 || z == 16;
            for (int y = 0; y <= 5; y++) set(x, y, z, !wall ? Blocks.AIR : any(Math.floorMod(x, 5) == 0 && z == 16 || Math.abs(x) == 15 && z == 16 || y == 5 ? PIER : BRICK));
            if (!wall) set(x, 5, z, any(BOARDS));
            set(x, 6, z, z <= 14 ? any(SLATE) : Blocks.DEEPSLATE_TILE_SLAB);
            if (z == 12) set(x, 7, z, Blocks.DEEPSLATE_TILE_SLAB);
        }
        for (int c : new int[]{-12, -7, 7, 12}) for (int w = -1; w <= 0; w++) for (int y = 1; y <= 3; y++) set(c + w, y, 16, r.nextInt(5) == 0 ? Blocks.IRON_BARS : Blocks.GRAY_STAINED_GLASS_PANE);
        // the gate, a stepped gable over it, and the door of the hall
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 9 - Math.abs(x) / 2 * 2; y++) if (y > 5 || Math.abs(x) >= 2) set(x, y, 16, any(Math.abs(x) == 4 || y >= 8 - Math.abs(x) / 2 * 2 ? PIER : BRICK));
        for (int x = -1; x <= 1; x++) for (int z : new int[]{11, 16}) {
            for (int y = 0; y <= 2; y++) set(x, y, z, Blocks.AIR);
            set(x, 3, z, x == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_GRANITE);
        }
        for (int z : new int[]{11, 16}) for (int x : new int[]{-2, 2}) for (int y = 0; y <= 3; y++) set(x, y, z, Blocks.POLISHED_GRANITE);
        for (int x : new int[]{-1, 0, 1}) for (int y = 6; y <= 7; y++) if (x == 0 || y == 6) set(x, y, 16, Blocks.WHITE_GLAZED_TERRACOTTA);
        for (int x : new int[]{-9, 0, 9}) set(x, 4, 14, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(-8, 0, 12, Blocks.BARREL);
        set(-9, 0, 12, Blocks.BARREL);
        set(-9, 1, 12, Blocks.WHITE_WOOL);
        set(-14, 4, 15, Blocks.COBWEB);
        set(14, 4, 12, Blocks.COBWEB);
    }

    private void chimney() {
        for (int y = 0; y <= 27; y++) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0 && y > 0) continue;
                if (y == 27 && x != 0 && z != 0) continue;
                set(16 + x, y, -9 + z, any(y % 8 == 7 || y == 26 ? PIER : BRICK));
            }
        }
        for (int k = -2; k <= 2; k++) for (int e : new int[]{-2, 2}) {
            set(16 + k, 25, -9 + e, top(Blocks.BRICK_SLAB));
            set(16 + e, 25, -9 + k, top(Blocks.BRICK_SLAB));
        }
        set(16, 25, -9, Blocks.HAY_BLOCK);
        set(16, 26, -9, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
        set(16, 0, -8, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.SOUTH));
    }

    /** Nothing stands on the floor but the four bowls; what hangs, hangs in the corners and high up. */
    private void hallOfMill() {
        hollow(-10, 0, -10, 10, 11, 10);
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            boolean lane = Math.abs(x) == 7 || Math.abs(z) == 7;
            set(x, -1, z, lane && Math.max(Math.abs(x), Math.abs(z)) == 7 ? Blocks.POLISHED_GRANITE : Math.hypot(x, z) < 2.6 ? any(Blocks.WHITE_WOOL, Blocks.BONE_BLOCK, Blocks.LIGHT_GRAY_WOOL) : any(BOARDS));
        }
        for (int x : new int[]{-7, 7}) for (int z : new int[]{-7, 7}) set(x, 0, z, ModBlocks.LURE_BOWL.get());
        // cocoons and webs
        for (int[] g : new int[][]{{-9, 9, -9}, {9, 8, -8}, {-9, 8, 8}, {8, 9, 9}, {-9, 10, 0}, {9, 10, 1}, {1, 10, -9}}) {
            for (int y = g[1]; y <= 11; y++) set(g[0], y, g[2], y == 11 ? Blocks.COBWEB : any(Blocks.WHITE_WOOL, Blocks.BONE_BLOCK));
            for (int[] e : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (r.nextInt(3) > 0) set(g[0] + e[0], g[1] == 10 ? 10 : g[1] + 1, g[2] + e[1], r.nextInt(3) == 0 ? Blocks.COBWEB : Blocks.WHITE_WOOL);
        }
        for (int k = 0; k < 46; k++) {
            int a = r.nextInt(21) - 10, side = r.nextInt(4);
            int x = side == 0 ? -10 : side == 1 ? 10 : a, z = side == 2 ? -10 : side == 3 ? 10 : a;
            int y = 7 + r.nextInt(5);
            if (l.getBlockState(o.offset(x, y, z)).isAir()) set(x, y, z, Blocks.COBWEB);
        }
    }

    // ------------------------------------------------------------------ the choir

    private static final Block[] STONE = {Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.ANDESITE, Blocks.MOSSY_STONE_BRICKS};
    private static final Block[] PALE = {Blocks.CALCITE, Blocks.CALCITE, Blocks.DIORITE, Blocks.POLISHED_DIORITE};
    private static final Block ROOF = Blocks.DARK_PRISMARINE, ROOF_STAIRS = Blocks.DARK_PRISMARINE_STAIRS, ROOF_SLAB = Blocks.DARK_PRISMARINE_SLAB;

    private void choir() {
        for (int x = -15; x <= 15; x++) for (int z = -19; z <= 20; z++) if (z < 20 || Math.abs(x) >= 9) set(x, -1, z, any(Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.ANDESITE));
        aisles();
        // the nave: the hall, and the porch behind the front wall
        for (int z = -14; z <= 19; z++) for (int x = -9; x <= 9; x++) {
            boolean ex = Math.abs(x) == 9, ez = z == -14 || z == 14 || z == 19;
            for (int y = 0; y <= 12; y++) {
                boolean rib = ex && Math.floorMod(z, 6) == 3 || ez && Math.abs(x) % 4 == 1 && z != 14 || y == 12;
                if (ex || ez) set(x, y, z, any(rib ? PALE : STONE));
                else if (y < 10) set(x, y, z, Blocks.AIR);
            }
            if (!ex && !ez) set(x, 10, z, Math.floorMod(z, 6) == 3 || x == 0 ? any(PALE) : Blocks.DARK_OAK_PLANKS);
        }
        steep();
        windows();
        towers();
        hallOfChoir();
        // doors: from outside, into the hall, from the porch to the towers
        for (int z : new int[]{14, 19}) for (int x = -2; x <= 2; x++) for (int y = 0; y <= 4; y++) {
            boolean open = Math.abs(x) <= 1 && y <= 2 || x == 0 && y == 3 && z == 19;
            set(x, y, z, open ? Blocks.AIR : any(PALE));
        }
        for (int s : new int[]{-1, 1}) for (int y = 0; y <= 2; y++) {
            set(s * 9, y, 17, Blocks.AIR);
            set(s * 9, y, 16, Blocks.AIR);
        }
        for (int x : new int[]{-5, 5}) set(x, 8, 17, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int x : new int[]{-5, 5}) set(x, 9, 17, Blocks.CHAIN);
        for (int z = 20; z <= 24; z++) for (int x = -2; x <= 2; x++) if (Math.abs(x) < 2 || r.nextInt(3) > 0) set(x, -1, z, any(Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.GRAVEL));
        lamp(-4, 21, Blocks.CHISELED_STONE_BRICKS);
        lamp(4, 21, Blocks.CHISELED_STONE_BRICKS);
    }

    /** Low aisles go round the hall on three sides, cut into chapels. */
    private void aisles() {
        for (int x = -15; x <= 15; x++) for (int z = -19; z <= 13; z++) {
            int a = Math.abs(x);
            if (a <= 9 && z >= -14) continue;
            boolean wall = a == 15 || z == -19;
            boolean part = a > 9 && (z == -5 || z == 5) || a == 9;
            for (int y = 0; y <= 5; y++) {
                boolean way = a > 9 ? a == 12 && y <= 2 : z == -16 && y <= 2;
                set(x, y, z, wall ? any(Math.floorMod(z, 5) == 0 || y == 5 ? PALE : STONE) : part ? way ? Blocks.AIR : any(STONE) : y == 5 && (a >= 14 || a <= 9) ? any(STONE) : Blocks.AIR);
            }
            if (a > 9) {
                int y = a >= 14 ? 5 : a >= 12 ? 6 : 7;
                set(x, y, z, ROOF);
                if (a == 15) set(x, 5, z, any(PALE));
                if (part && a > 9) for (int k = 5; k < y; k++) set(x, k, z, any(STONE));
                if (z == -19) for (int k = 5; k < y; k++) set(x, k, z, any(STONE));
                set(x, y + 1, z, ROOF_SLAB);
            } else set(x, 6, z, z == -19 ? ROOF_SLAB : ROOF);
        }
        // buttresses
        for (int z : new int[]{-9, -3, 3, 9}) for (int s : new int[]{-1, 1}) {
            fill(s * 16, 0, z, s * 16, 7, z, STONE);
            set(s * 16, 8, z, Blocks.STONE_BRICK_WALL);
            set(s * 16, -1, z, Blocks.STONE_BRICKS);
            for (int k = 0; k < 6; k++) set(s * (15 - k), 7 + k / 2, z, k % 2 == 0 ? stairs(Blocks.STONE_BRICK_STAIRS, s > 0 ? Direction.WEST : Direction.EAST) : Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int s : new int[]{-1, 1}) {
            for (int z : new int[]{-12, -8, -1, 1, 8}) for (int y = 2; y <= 3; y++) set(s * 15, y, z, any(Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.BLUE_STAINED_GLASS_PANE, Blocks.GRAY_STAINED_GLASS_PANE));
            for (int z : new int[]{-10, 0, 9}) set(s * 12, 5, z, lantern(true));
            for (int z : new int[]{-10, 9}) {
                set(s * 10, 0, z, Blocks.POLISHED_DIORITE);
                set(s * 10, 1, z, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            }
            // tombs
            for (int z = -1; z <= 1; z++) {
                set(s * 10, 0, z, Blocks.STONE_BRICKS);
                set(s * 10, 1, z, Blocks.POLISHED_DIORITE_SLAB);
            }
            set(s * 14, 4, -12, Blocks.COBWEB);
            set(s * 14, 0, 12, s > 0 ? Blocks.BARREL : Blocks.BOOKSHELF);
            set(s * 14, 1, 12, s > 0 ? Blocks.COBWEB : Blocks.BOOKSHELF);
            set(s * 6, 0, -18, Blocks.BOOKSHELF);
            set(s * 7, 0, -18, Blocks.BOOKSHELF);
            set(s * 6, 1, -18, Blocks.BOOKSHELF);
            set(s * 3, 4, -16, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // clappers without their bells: what was taken off the towers
        for (int[] g : new int[][]{{-3, -18}, {4, -18}, {-4, -15}}) set(g[0], 0, g[1], Blocks.ANVIL);
    }

    private void steep() {
        for (int z = -15; z <= 20; z++) for (int k = 0; k <= 10; k++) {
            int a = 10 - k, y = 12 + k;
            if (a == 0) {
                set(0, y, z, ROOF_SLAB);
                set(0, y - 1, z, ROOF);
            } else {
                set(a, y, z, stairs(ROOF_STAIRS, Direction.WEST));
                set(-a, y, z, stairs(ROOF_STAIRS, Direction.EAST));
            }
            if (z == -14 || z == 19) for (int x = -(a - 1); x <= a - 1; x++) set(x, y, z, any(STONE));
        }
        for (int z = -13; z <= 18; z += 4) set(0, 23, z, Blocks.IRON_BARS);
    }

    private void windows() {
        for (int c : new int[]{-12, -6, 0, 6}) for (int w = -1; w <= 1; w++) for (int y = 9; y <= (w == 0 ? 11 : 10); y++) for (int s : new int[]{-9, 9}) set(s, y, c + w, any(Blocks.PURPLE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.TINTED_GLASS));
        // the rose over the gate, lit from the attic behind it
        for (int x = -5; x <= 5; x++) for (int y = 6; y <= 18; y++) {
            double d = Math.hypot(x, y - 12), a = Math.atan2(y - 12, x);
            if (d < 1.2) set(x, y, 19, Blocks.YELLOW_STAINED_GLASS);
            else if (d < 4.4) set(x, y, 19, Math.floorMod((int) Math.round(a / (Math.PI / 4)), 2) == 0 ? d < 2.9 ? Blocks.ORANGE_STAINED_GLASS : Blocks.RED_STAINED_GLASS : d < 2.9 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS);
            else if (d < 5.3) set(x, y, 19, any(PALE));
        }
        for (int[] g : new int[][]{{-2, 11}, {2, 11}, {0, 13}, {-2, 14}, {2, 14}}) set(g[0], g[1], 18, Blocks.OCHRE_FROGLIGHT);
        for (int[] g : new int[][]{{-2, 9}, {2, 9}, {0, 8}}) set(g[0], g[1], 18, Blocks.OCHRE_FROGLIGHT);
    }

    /** One tower still has its spire, the other has lost it. Neither has a bell. */
    private void towers() {
        for (int s : new int[]{-1, 1}) {
            int cx = s * 12, cz = 17, h = s < 0 ? 20 : 14;
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                boolean ex = Math.abs(x) == 3, ez = Math.abs(z) == 3, post = ex && ez;
                set(cx + x, -1, cz + z, any(STONE));
                int up = s < 0 ? h : h + (int) Math.round(2 + 2 * Math.sin(x * 1.3 + z * 0.8)) - (post ? 0 : 1);
                for (int y = 0; y <= up; y++) {
                    boolean arch = !post && s < 0 && y >= 15 && y <= 18 && Math.min(Math.abs(x), Math.abs(z)) <= 1 && !(y == 18 && Math.min(Math.abs(x), Math.abs(z)) == 1);
                    boolean slit = !post && Math.min(Math.abs(x), Math.abs(z)) == 0 && y >= 8 && y <= 11;
                    if (ex || ez) set(cx + x, y, cz + z, arch ? Blocks.AIR.defaultBlockState() : slit ? Blocks.TINTED_GLASS.defaultBlockState() : any(post || y == 13 || y == 6 ? PALE : STONE).defaultBlockState());
                    else set(cx + x, y, cz + z, y == 6 || y == 14 ? Blocks.DARK_OAK_PLANKS : Blocks.AIR);
                }
            }
            for (int y = 0; y <= 2; y++) set(cx, y, 14, Blocks.AIR);
            set(cx, 5, cz, lantern(true));
            if (s > 0) for (int k = 0; k < 9; k++) set(cx - 2 + r.nextInt(5), 15, cz - 2 + r.nextInt(5), any(Blocks.STONE_BRICK_SLAB, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE));
        }
        for (int k = 0; k < 4; k++) {
            step(-12, 17, 4 - k, 21 + k * 2, ROOF_STAIRS);
            for (int x = -(3 - k); x <= 3 - k; x++) for (int z = -(3 - k); z <= 3 - k; z++) {
                boolean rim = Math.max(Math.abs(x), Math.abs(z)) == 3 - k;
                if (rim) set(-12 + x, 22 + k * 2, 17 + z, ROOF);
                if (k == 0) set(-12 + x, 21, 17 + z, Blocks.DARK_OAK_PLANKS);
            }
        }
        set(-12, 29, 17, Blocks.DARK_PRISMARINE);
        set(-12, 30, 17, Blocks.LIGHTNING_ROD);
        for (int y = 17; y <= 20; y++) set(-12, y, 17, Blocks.CHAIN);
    }

    private void hallOfChoir() {
        for (int x = -8; x <= 8; x++) for (int z = -13; z <= 13; z++) set(x, -1, z, Math.abs(x) <= 1 ? any(Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES)
                : (x + z & 1) == 0 ? any(PALE) : any(Blocks.POLISHED_ANDESITE, Blocks.ANDESITE));
        for (int x : new int[]{-5, 4}) for (int z : new int[]{-10, -4, 3, 9}) {
            for (int y = 0; y <= 9; y++) for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) set(x + a, y, z + b, y == 0 || y == 8 ? Blocks.CHISELED_STONE_BRICKS : any(STONE));
            for (int b = 0; b <= 1; b++) for (int e : new int[]{-1, 2})
                set(x + e, 9, z + b, stairs(Blocks.STONE_BRICK_STAIRS, e < 0 ? Direction.EAST : Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        }
        for (int[] g : new int[][]{{-7, -12}, {7, 0}, {-7, 12}}) set(g[0], 0, g[1], Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR).setValue(BellBlock.FACING, Direction.NORTH));
        for (int z : new int[]{-7, 0, 7}) {
            set(0, 9, z, Blocks.CHAIN);
            set(0, 8, z, lantern(true));
        }
    }
}
