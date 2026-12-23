package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Small half-ruined buildings around the Core with loot that gets better farther out.
 * Sites are fixed per world (seed + Core position); a ruin is built once its area is loaded.
 */
public final class Ruins {

    public enum Kind { CAMP, HUT, WELL, TOWER }

    public record Site(int index, double dist, Kind kind, int tier, String note) {}

    /** Chapter 1 sites, plus a few farther ones for later. */
    public static List<Site> sites() {
        List<Site> s = new ArrayList<>();
        s.add(new Site(0, 25, Kind.CAMP, 0, ""));
        s.add(new Site(1, 41, Kind.HUT, 1, "note.1"));
        s.add(new Site(2, 58, Kind.WELL, 1, ""));
        s.add(new Site(3, 70, Kind.HUT, 2, "note.2"));
        s.add(new Site(4, 98, Kind.TOWER, 2, "note.3"));
        s.add(new Site(5, 116, Kind.CAMP, 2, ""));
        s.add(new Site(6, 150, Kind.HUT, 3, "note.4"));
        s.add(new Site(7, 190, Kind.TOWER, 3, ""));
        return s;
    }

    public static BlockPos position(ServerLevel level, WorldState state, Site site) {
        double golden = Math.PI * (3 - Math.sqrt(5));
        double base = DarknessWorldgen.hash(level.getSeed(), state.anchor().getX(), 7, state.anchor().getZ()) * Math.PI * 2;
        double a = base + site.index * golden * 1.3;
        int x = (int) Math.floor(state.anchor().getX() + Math.cos(a) * site.dist);
        int z = (int) Math.floor(state.anchor().getZ() + Math.sin(a) * site.dist);
        return new BlockPos(x, 0, z);
    }

    public static void tryBuild(ServerLevel level, WorldState state) {
        for (Site site : sites()) {
            if (state.builtRuins.contains(site.index)) continue;
            BlockPos p = position(level, state, site);
            if (!level.hasChunkAt(p.offset(-8, 0, -8)) || !level.hasChunkAt(p.offset(8, 0, 8))
                    || !level.hasChunkAt(p.offset(-8, 0, 8)) || !level.hasChunkAt(p.offset(8, 0, -8))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
            BlockPos origin = new BlockPos(p.getX(), y, p.getZ());
            Random rnd = new Random(level.getSeed() ^ (site.index * 7919L));
            try {
                switch (site.kind) {
                    case CAMP -> buildCamp(level, origin, rnd, site);
                    case HUT -> buildHut(level, origin, rnd, site);
                    case WELL -> buildWell(level, origin, rnd, site);
                    case TOWER -> buildTower(level, origin, rnd, site);
                }
                FadedWorld.LOGGER.info("Built ruin {} ({}) at {}", site.index, site.kind, origin);
            } catch (Exception e) {
                FadedWorld.LOGGER.error("Ruin {} failed", site.index, e);
            }
            state.builtRuins.add(site.index);
            Holds.data(level).mended.add(site.index);
            Holds.data(level).setDirty();
            state.setDirty();
        }
    }

    // ---------------------------------------------------------------- builders

    private static void set(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 2);
    }

    private static void foundation(ServerLevel l, BlockPos o, int half, Random rnd, BlockState a, BlockState b) {
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                BlockPos f = o.offset(dx, -1, dz);
                set(l, f, rnd.nextFloat() < 0.7 ? a : b);
                for (int d = 2; d <= 4; d++) {
                    BlockPos under = o.offset(dx, -d, dz);
                    if (l.getBlockState(under).isAir() || !l.getFluidState(under).isEmpty()) set(l, under, Blocks.DIRT.defaultBlockState());
                }
                for (int dy = 0; dy <= 6; dy++) set(l, o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void chest(ServerLevel l, BlockPos p, Direction facing, Site site, Random rnd) {
        LootChests.place(l, p, facing, table(site), rnd.nextLong());
        if (!site.note.isEmpty()) {
            ItemStack book = note(site.note);
            if (book != null) LootChests.lectern(l, p, book);
        }
    }

    private static ResourceLocation table(Site site) {
        return FadedWorld.id("chests/ruin_t" + site.tier);
    }

    /** The chest of a built ruin that is not Lootr's: laid by an older build, or null. */
    private static BlockPos oldChest(ServerLevel l, BlockPos at) {
        for (int cx = at.getX() - 4 >> 4; cx <= at.getX() + 4 >> 4; cx++) for (int cz = at.getZ() - 4 >> 4; cz <= at.getZ() + 4 >> 4; cz++) {
            for (BlockPos b : l.getChunk(cx, cz).getBlockEntitiesPos()) {
                if (Math.abs(b.getX() - at.getX()) <= 3 && Math.abs(b.getZ() - at.getZ()) <= 3 && l.getBlockState(b).is(Blocks.CHEST)
                        && Math.abs(b.getY() - l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ())) < 9) return b.immutable();
            }
        }
        return null;
    }

    /**
     * Ruins of older builds: a chest with a note had its loot rolled at once, so the first Keeper took everything. An empty or untouched
     * chest becomes a Lootr one in place; if something lies in it, it stays as it is and a new one appears beside it.
     */
    static void mend(ServerLevel l, WorldState state, Holds.Data d) {
        for (Site site : sites()) {
            if (d.mended.contains(site.index) || !state.builtRuins.contains(site.index)) continue;
            BlockPos at = position(l, state, site);
            boolean there = true;
            for (int x = -4; x <= 4; x += 8) for (int z = -4; z <= 4; z += 8) there &= l.getChunkSource().hasChunk(at.getX() + x >> 4, at.getZ() + z >> 4);
            if (!there) continue;
            d.mended.add(site.index);
            d.setDirty();
            BlockPos old = oldChest(l, at);
            if (old == null || !(l.getBlockEntity(old) instanceof RandomizableContainerBlockEntity c)) continue;
            Direction face = l.getBlockState(old).getValue(ChestBlock.FACING);
            // isEmpty() would roll the loot, so ask about the table first
            if (LootChests.unrolled(c) || c.isEmpty()) {
                LootChests.place(l, old, face, table(site), l.random.nextLong());
                FadedWorld.LOGGER.info("Ruin {}: the chest at {} is now for everyone", site.index, old);
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos b = old.relative(side);
                if (!l.getBlockState(b).isAir() || !l.getBlockState(b.below()).isFaceSturdy(l, b.below(), Direction.UP)) continue;
                LootChests.place(l, b, face, table(site), l.random.nextLong());
                FadedWorld.LOGGER.info("Ruin {}: a chest for everyone at {}", site.index, b);
                break;
            }
        }
    }

    /** For the server test: a chest somebody has emptied gives again, a used one stays and gets a neighbour. */
    static String chestReport(ServerLevel l, WorldState state) {
        Holds.Data probe = new Holds.Data();
        Site site = sites().get(1);
        BlockPos at = position(l, state, site);
        for (int x = -8; x <= 8; x += 8) for (int z = -8; z <= 8; z += 8) l.getChunk(at.getX() + x >> 4, at.getZ() + z >> 4);
        tryBuild(l, state);
        BlockPos o = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(1, 0, 1));
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-3, o.getY() - 6, -3), at.offset(3, o.getY() + 6, 3))) {
            if (l.getBlockEntity(b) instanceof RandomizableContainerBlockEntity) l.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos spot = new BlockPos(at.getX(), o.getY(), at.getZ());
        for (int x = -1; x <= 1; x++) {
            l.setBlock(spot.offset(x, -1, 0), Blocks.STONE.defaultBlockState(), 2);
            l.setBlock(spot.offset(x, 0, 0), Blocks.AIR.defaultBlockState(), 2);
        }
        l.setBlock(spot, Blocks.CHEST.defaultBlockState(), 2);
        mend(l, state, probe);
        boolean empty = l.getBlockEntity(spot) != null && LootChests.unrolled(l.getBlockEntity(spot));
        l.setBlock(spot, Blocks.AIR.defaultBlockState(), 2);
        l.setBlock(spot, Blocks.CHEST.defaultBlockState(), 2);
        if (l.getBlockEntity(spot) instanceof RandomizableContainerBlockEntity c) c.setItem(3, new ItemStack(Items.APPLE));
        probe.mended.clear();
        mend(l, state, probe);
        boolean kept = l.getBlockEntity(spot) instanceof RandomizableContainerBlockEntity c && c.getItem(3).is(Items.APPLE), beside = false;
        for (Direction side : Direction.Plane.HORIZONTAL) beside |= l.getBlockEntity(spot.relative(side)) != null && LootChests.unrolled(l.getBlockEntity(spot.relative(side)));
        return "old ruins refilled " + empty + ", used kept " + kept + ", beside " + beside;
    }

    private static ItemStack note(String key) {
        if (!Lines.INSTANCE.has(key)) return null;
        Lines.Line line = Lines.INSTANCE.pick(key);
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        var tag = book.getOrCreateTag();
        tag.putString("title", line.event().isEmpty() ? "Записка" : line.event());
        tag.putString("author", line.to().isEmpty() ? "?" : line.to());
        ListTag pages = new ListTag();
        for (String page : line.text().split("\\|\\|")) {
            pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page.trim()))));
        }
        tag.put("pages", pages);
        tag.putBoolean("resolved", true);
        return book;
    }

    private static void buildCamp(ServerLevel l, BlockPos o, Random rnd, Site site) {
        foundation(l, o, 2, rnd, Blocks.COARSE_DIRT.defaultBlockState(), Blocks.GRAVEL.defaultBlockState());
        set(l, o, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        set(l, o.offset(-2, 0, 1), Blocks.WHITE_CARPET.defaultBlockState());
        set(l, o.offset(-2, 0, 0), Blocks.WHITE_CARPET.defaultBlockState());
        set(l, o.offset(2, 0, -1), Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        set(l, o.offset(-1, 0, -2), Blocks.SPRUCE_FENCE.defaultBlockState());
        set(l, o.offset(-1, 1, -2), Blocks.SPRUCE_FENCE.defaultBlockState());
        set(l, o.offset(1, 0, -2), Blocks.SPRUCE_FENCE.defaultBlockState());
        set(l, o.offset(1, 1, -2), Blocks.SPRUCE_FENCE.defaultBlockState());
        if (rnd.nextBoolean()) set(l, o.offset(0, 2, -2), Blocks.SPRUCE_SLAB.defaultBlockState());
        set(l, o.offset(2, 0, 1), Blocks.BARREL.defaultBlockState());
        chest(l, o.offset(1, 0, 2), Direction.NORTH, site, rnd);
        if (rnd.nextBoolean()) set(l, o.offset(-2, 0, -2), Blocks.COBWEB.defaultBlockState());
    }

    private static void buildHut(ServerLevel l, BlockPos o, Random rnd, Site site) {
        boolean stone = site.tier >= 2;
        BlockState wall = stone ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState wall2 = stone ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
        BlockState corner = stone ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        foundation(l, o, 3, rnd, Blocks.COBBLESTONE.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        float[] keep = {0.9F, 0.65F, 0.4F, 0.15F};
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                if (!edge) continue;
                if (dz == 3 && dx == 0) continue; // doorway
                boolean isCorner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                for (int dy = 0; dy < 4; dy++) {
                    if (rnd.nextFloat() > keep[dy] && !(isCorner && dy < 2)) break;
                    set(l, o.offset(dx, dy, dz), isCorner ? corner : (rnd.nextFloat() < 0.7 ? wall : wall2));
                }
            }
        }
        for (int i = 0; i < 6; i++) {
            int dx = rnd.nextInt(5) - 2, dz = rnd.nextInt(5) - 2;
            set(l, o.offset(dx, 3, dz), Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        set(l, o.offset(2, 3, 2), Blocks.AIR.defaultBlockState());
        set(l, o.offset(-2, 0, 2), Blocks.CRAFTING_TABLE.defaultBlockState());
        set(l, o.offset(2, 0, 2), Blocks.COBWEB.defaultBlockState());
        set(l, o.offset(-2, 2, -2), Blocks.COBWEB.defaultBlockState());
        set(l, o.offset(0, 0, -1), Blocks.SPRUCE_STAIRS.defaultBlockState());
        chest(l, o.offset(-2, 0, -2), Direction.SOUTH, site, rnd);
    }

    private static void buildWell(ServerLevel l, BlockPos o, Random rnd, Site site) {
        foundation(l, o, 2, rnd, Blocks.COBBLESTONE.defaultBlockState(), Blocks.GRAVEL.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    for (int d = 1; d <= 4; d++) set(l, o.offset(0, -d, 0), Blocks.WATER.defaultBlockState());
                    continue;
                }
                set(l, o.offset(dx, -1, dz), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                if (rnd.nextFloat() < 0.8) set(l, o.offset(dx, 0, dz), Blocks.COBBLESTONE_WALL.defaultBlockState());
            }
        }
        set(l, o.offset(-1, 1, -1), Blocks.OAK_FENCE.defaultBlockState());
        set(l, o.offset(1, 1, 1), Blocks.OAK_FENCE.defaultBlockState());
        if (rnd.nextBoolean()) set(l, o.offset(1, 1, -1), Blocks.OAK_FENCE.defaultBlockState());
        set(l, o.offset(-1, 2, -1), Blocks.OAK_SLAB.defaultBlockState());
        set(l, o.offset(0, 2, 0), Blocks.OAK_SLAB.defaultBlockState());
        set(l, o.offset(1, 2, 1), Blocks.OAK_SLAB.defaultBlockState());
        chest(l, o.offset(2, 0, 2), Direction.WEST, site, rnd);
        set(l, o.offset(-2, 0, 2), Blocks.CAULDRON.defaultBlockState());
    }

    private static void buildTower(ServerLevel l, BlockPos o, Random rnd, Site site) {
        foundation(l, o, 3, rnd, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
        int height = 7;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r < 2.4 || r > 3.4) continue;
                if (dz == 3 && dx == 0) continue;
                int h = height - rnd.nextInt(height);
                for (int dy = 0; dy < h; dy++) {
                    float f = rnd.nextFloat();
                    set(l, o.offset(dx, dy, dz), f < 0.5 ? Blocks.STONE_BRICKS.defaultBlockState()
                            : f < 0.8 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            set(l, o.offset(rnd.nextInt(5) - 2, 0, rnd.nextInt(5) - 2), rnd.nextBoolean()
                    ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState());
        }
        for (int dy = 0; dy < 4; dy++) {
            set(l, o.offset(0, dy, -2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        set(l, o.offset(0, 0, -3), Blocks.STONE_BRICKS.defaultBlockState());
        set(l, o.offset(0, 1, -3), Blocks.STONE_BRICKS.defaultBlockState());
        set(l, o.offset(0, 2, -3), Blocks.STONE_BRICKS.defaultBlockState());
        set(l, o.offset(0, 3, -3), Blocks.STONE_BRICKS.defaultBlockState());
        set(l, o, Blocks.AIR.defaultBlockState());
        chest(l, o.offset(1, 0, 1), Direction.NORTH, site, rnd);
        set(l, o.offset(-1, 1, 1), Blocks.COBWEB.defaultBlockState());
    }

    private Ruins() {}
}
