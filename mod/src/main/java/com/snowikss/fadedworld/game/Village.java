package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * SPOILERS. What the neighbours build together out of the blocks the Keepers give them, in exactly those blocks.
 * One thing at a time, a few stacks in all; nothing here gives anything back except a place that looks lived in.
 */
public final class Village {
    static final int WELL = 0, TABLE = 1, SQUARE = 2, FORGE = 3, STAGE = 4, TOWER = 5, FIGURE = 6;
    private static final String[] ROLE = {"камень", "доски", "брёвна", "шерсть", "факелы"};
    private static final int STONE = 0, WOOD = 1, LOG = 2, CLOTH = 3, LIGHT = 4, ROLES = 5;
    /** How many things may stand after so many ignitions. */
    private static final int[] ALLOWED = {0, 1, 3, 5, 7};
    private static final Random RANDOM = new Random();

    /**
     * Layers from the ground up; the first row looks at the Core. s stone, w stone wall, h stone slab, p planks, f fence, b slab,
     * t slab in the upper half, l log, c wool, g torch, W water, F campfire.
     */
    private record Plan(String name, String[][] layers) {
        int width() { return layers[0][0].length(); }

        int depth() { return layers[0].length; }

        int[] cost() {
            int[] c = new int[ROLES];
            for (String[] l : layers) for (String row : l) for (char ch : row.toCharArray()) if (role(ch) >= 0) c[role(ch)]++;
            return c;
        }
    }

    private static final Plan[] PLANS = {
            new Plan("Колодец", new String[][]{{"sss", "sWs", "sss"}, {"f..", "...", "..f"}, {"f..", "...", "..f"}, {"bbb", "bbb", "bbb"}}),
            new Plan("Общий стол", new String[][]{{".bbb.", ".....", "ltttl", ".....", ".bbb."}, {".....", ".....", "..g..", ".....", "....."}}),
            new Plan("Площадь", new String[][]{{"l.hhh.l", ".hhhhh.", "hhhhhhh", "hhhhhhh", "hhhhhhh", ".hhhhh.", "l.hhh.l"},
                    {"f.....f", ".......", ".......", ".......", ".......", ".......", "f.....f"}, {"g.....g", ".......", ".......", ".......", ".......", ".......", "g.....g"}}),
            new Plan("Кузня", new String[][]{{"l...l", ".....", ".w...", "lsFsl"}, {"l...l", ".....", ".h...", "ls.sl"}, {"l...l", ".....", ".....", "lsssl"},
                    {"bbbbb", "bbbbb", "bbbbb", "bbsbb"}, {".....", ".....", ".....", "..s.."}}),
            new Plan("Помост", new String[][]{{"pbbbp", "bbbbb", "pbbbp", "bbbbb", "pbbbp"}, {"g...g", ".....", "l...l", ".....", "l...l"}, {".....", ".....", "l...l", ".....", "l...l"},
                    {".....", ".....", "ccccc", "bbbbb", "bbbbb"}}),
            new Plan("Птичья башня", new String[][]{{"...", ".l.", "..."}, {"...", ".l.", "..."}, {"...", ".l.", "..."}, {"...", ".l.", "..."}, {".t.", "tlt", ".t."},
                    {"f.f", "...", "f.f"}, {"bbb", "bbb", "bbb"}}),
            new Plan("Фигура", new String[][]{{"hhhhh", "hsssh", "hsssh", "hsssh", "hhhhh"}, {".....", ".....", ".s.s.", ".....", "....."}, {".....", ".....", ".sss.", ".....", "....."},
                    {".....", ".....", "wsssw", ".....", "....."}, {".....", ".sss.", ".sss.", ".sss.", "....."}, {".....", ".g.g.", ".sss.", ".sss.", "....."},
                    {".....", ".....", ".sss.", ".sss.", "....."}, {".....", ".....", "..g..", ".....", "....."}}),
    };

    private static int role(char c) {
        return switch (c) {
            case 's', 'w', 'h' -> STONE;
            case 'p', 'f', 'b', 't' -> WOOD;
            case 'l' -> LOG;
            case 'c' -> CLOTH;
            case 'g' -> LIGHT;
            default -> -1;
        };
    }

    private record Piece(BlockPos at, char what) {}

    private static int wait;

    // ------------------------------------------------------------------ state

    private static CompoundTag data(WorldState s) {
        if (!s.settlers.contains("village")) s.settlers.put("village", new CompoundTag());
        return s.settlers.getCompound("village");
    }

    static int done(WorldState s) {
        return data(s).getInt("done");
    }

    private static boolean open(WorldState s) {
        return done(s) < Math.min(PLANS.length, ALLOWED[Math.min(s.stage, ALLOWED.length - 1)]) && Settlers.count(s) > 0;
    }

    private static BlockPos site(WorldState s) {
        return data(s).contains("site") ? BlockPos.of(data(s).getLong("site")) : null;
    }

    private static Direction front(WorldState s, BlockPos at) {
        int dx = s.corePos.getX() - at.getX(), dz = s.corePos.getZ() - at.getZ();
        return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
    }

    private static ListTag stock(WorldState s, int role) {
        CompoundTag all = data(s).getCompound("stock");
        data(s).put("stock", all);
        ListTag l = all.getList("r" + role, Tag.TAG_STRING);
        all.put("r" + role, l);
        return l;
    }

    private static boolean building(WorldState s) {
        return data(s).getBoolean("building");
    }

    /** Middle of a finished thing (one block above its ground), or null. */
    static BlockPos built(WorldState s, int plan) {
        String k = "at" + plan;
        return data(s).contains(k) ? BlockPos.of(data(s).getLong(k)) : null;
    }

    /** A place on one of the two benches at the common table, or null. */
    static Vec3 bench(ServerLevel level, WorldState s, int i) {
        BlockPos at = built(s, TABLE);
        if (at == null) return null;
        BlockPos q = place(at, PLANS[TABLE], front(s, at), 1 + i % 3, 0, i % 6 < 3 ? 0 : 4);
        // Only while the bench is really there.
        return level.isLoaded(q) && level.getBlockState(q).getBlock() instanceof SlabBlock && level.getBlockState(q.above()).isAir() ? Vec3.atBottomCenterOf(q).add(0, 0.5, 0) : null;
    }

    static List<BlockPos> allBuilt(WorldState s) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < PLANS.length; i++) if (built(s, i) != null) out.add(built(s, i));
        return out;
    }

    static boolean reserved(WorldState s, BlockPos q) {
        BlockPos at = site(s);
        return at != null && Math.abs(at.getX() - q.getX()) <= 5 && Math.abs(at.getZ() - q.getZ()) <= 5;
    }

    static void reset(ServerLevel level, WorldState s) {
        BlockPos at = site(s);
        if (at != null && level.getBlockState(at).is(ModBlocks.VILLAGE_STAKE.get())) level.removeBlock(at, false);
    }

    // ------------------------------------------------------------------ giving

    private static int roleOf(ItemStack s) {
        if (s.is(Items.TORCH) || s.is(Items.SOUL_TORCH)) return LIGHT;
        if (!(s.getItem() instanceof BlockItem b)) return -1;
        if (s.is(ItemTags.LOGS)) return LOG;
        if (s.is(ItemTags.PLANKS)) return WOOD;
        if (s.is(ItemTags.WOOL)) return CLOTH;
        BlockState d = b.getBlock().defaultBlockState();
        if (!"fadedworld".equals(BuiltInRegistries.BLOCK.getKey(b.getBlock()).getNamespace()) && !d.hasBlockEntity() && d.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && !d.is(Tags.Blocks.ORES) && !d.is(Tags.Blocks.STORAGE_BLOCKS) && b.getBlock().defaultDestroyTime() <= 3.5F
                && Block.isShapeFullBlock(d.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO))) return STONE;
        return -1;
    }

    static boolean isMaterial(ItemStack s) {
        return roleOf(s) >= 0;
    }

    private static int missing(WorldState s, int role) {
        return Math.max(0, PLANS[done(s)].cost()[role] - stock(s, role).size());
    }

    /** Is there something to build that waits for blocks. */
    static boolean gathering(WorldState s) {
        return open(s) && site(s) != null && !building(s);
    }

    /** Takes what is needed and not a block more. Returns true if anything was taken. */
    static boolean accept(ServerPlayer p, WorldState s, ItemStack stack) {
        int role = roleOf(stack);
        if (role < 0 || !gathering(s)) return false;
        int n = Math.min(stack.getCount(), missing(s, role));
        if (n <= 0) return false;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        for (int i = 0; i < n; i++) stock(s, role).add(StringTag.valueOf(id));
        if (!p.isCreative()) stack.shrink(n);
        s.setDirty();
        ServerLevel level = p.serverLevel();
        BlockPos at = site(s);
        level.playSound(null, p.blockPosition(), SettlerSounds.build(), SoundSource.NEUTRAL, 0.7F, 1.3F);
        int left = 0, need = 0;
        for (int r = 0; r < ROLES; r++) {
            need += PLANS[done(s)].cost()[r];
            left += missing(s, r);
        }
        BlockState bs = level.getBlockState(at);
        if (bs.is(ModBlocks.VILLAGE_STAKE.get())) level.setBlock(at, bs.setValue(StakeBlock.PILE, Math.min(3, (need - left) * 3 / Math.max(1, need))), 3);
        status(p, s);
        return true;
    }

    static void status(ServerPlayer p, WorldState s) {
        if (!gathering(s) && !building(s)) return;
        Plan plan = PLANS[done(s)];
        StringBuilder b = new StringBuilder(plan.name);
        if (building(s)) b.append(" · всё есть, строим!");
        else for (int r = 0; r < ROLES; r++) {
            int need = plan.cost()[r];
            if (need > 0) b.append(" · ").append(ROLE[r]).append(' ').append(Math.min(need, stock(s, r).size())).append('/').append(need);
        }
        p.displayClientMessage(Component.literal(b.toString()).withStyle(ChatFormatting.GOLD), true);
        BlockPos at = site(s);
        if (at != null && !building(s)) outline(p, s, at);
    }

    /** Shows the giver how much room the thing will take. */
    private static void outline(ServerPlayer p, WorldState s, BlockPos at) {
        Plan plan = PLANS[done(s)];
        Direction f = front(s, at);
        for (int x = 0; x < plan.width(); x++) for (int z = 0; z < plan.depth(); z++) {
            if (x != 0 && z != 0 && x != plan.width() - 1 && z != plan.depth() - 1) continue;
            BlockPos q = place(at, plan, f, x, 0, z);
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, q.getX() + 0.5, q.getY() + 0.2, q.getZ() + 0.5, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ the place

    private static BlockPos place(BlockPos at, Plan plan, Direction front, int x, int y, int z) {
        Rotation r = switch (front) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        return at.offset(new BlockPos(x - plan.width() / 2, y, z - plan.depth() / 2).rotate(r));
    }

    /** Only air, grass and the like may ever be replaced: whatever a Keeper has put down stays where it is. */
    private static boolean soft(ServerLevel level, BlockPos q) {
        BlockState b = level.getBlockState(q);
        return b.isAir() || b.is(ModBlocks.VILLAGE_STAKE.get()) || (b.canBeReplaced() && b.getFluidState().isEmpty());
    }

    /** Room for the whole thing and firm ground under it. A wild site also keeps clear of anything built nearby, above or just under the ground. */
    private static boolean fits(ServerLevel level, WorldState s, Plan plan, BlockPos at, boolean wild) {
        Direction f = front(s, at);
        int m = wild ? 2 : 0;
        for (int x = -m; x < plan.width() + m; x++) for (int z = -m; z < plan.depth() + m; z++) {
            boolean in = x >= 0 && z >= 0 && x < plan.width() && z < plan.depth();
            BlockPos g = place(at, plan, f, x, 0, z);
            if (!level.isLoaded(g) || g.distSqr(s.corePos) < 25) return false;
            if (wild && Settlers.looksBuilt(level, g)) return false;
            if (wild) for (int y = -3; y < 7; y++) {
                BlockState b = level.getBlockState(g.above(y));
                if (y < -1 && (b.is(Tags.Blocks.SANDSTONE) || b.is(Tags.Blocks.ORES))) continue;
                if (!Settlers.isWild(level, g.above(y)) && !b.is(ModBlocks.VILLAGE_STAKE.get())) return false;
            }
            if (!in) continue;
            BlockState under = level.getBlockState(g.below()), low = level.getBlockState(g.below(2));
            if (!under.isFaceSturdy(level, g.below(), Direction.UP) && !(soft(level, g.below()) && low.isFaceSturdy(level, g.below(2), Direction.UP))) return false;
            for (int y = 0; y < plan.layers.length; y++) if (!soft(level, g.above(y))) return false;
        }
        return true;
    }

    private static void chooseSite(ServerLevel level, WorldState s) {
        Plan plan = PLANS[done(s)];
        double far = Math.max(14, Math.min(CoreManager.safeRadius(s, s.radius), 30));
        for (int i = 0; i < 200; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, r = 8 + RANDOM.nextDouble() * (far - 8);
            int x = s.corePos.getX() + (int) Math.round(Math.cos(a) * r), z = s.corePos.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, s.corePos.getY(), z))) continue;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(at.getY() - s.corePos.getY()) > 8 || !fits(level, s, plan, at, true)) continue;
            setSite(level, s, at, false);
            level.setBlock(at, ModBlocks.VILLAGE_STAKE.get().defaultBlockState(), 3);
            Settlers.announce("folk.v" + done(s) + ".plan", Vec3.atCenterOf(at));
            return;
        }
    }

    private static void setSite(ServerLevel level, WorldState s, BlockPos at, boolean byKeeper) {
        data(s).putBoolean("byKeeper", byKeeper);
        data(s).putLong("site", at.asLong());
        s.setDirty();
        level.playSound(null, at, SettlerSounds.build(), SoundSource.BLOCKS, 0.8F, 1.1F);
    }

    /** A Keeper moved the stake. False = it cannot stand here. */
    static boolean onStakePlaced(ServerLevel level, BlockPos pos, Player who) {
        WorldState s = WorldState.get(level.getServer());
        String no = null;
        if (s.corePos == null || level != level.getServer().overworld() || !open(s) || building(s)) no = "Сейчас строить нечего.";
        else if (site(s) != null && level.isLoaded(site(s)) && level.getBlockState(site(s)).is(ModBlocks.VILLAGE_STAKE.get()) && !site(s).equals(pos)) no = "Место уже выбрано. Сначала убери прежний колышек.";
        else if (Border.distToCenter(s, Vec3.atCenterOf(pos)) > CoreManager.safeRadius(s, s.radius)) no = "Слишком далеко от Ядра: сюда они ходить побоятся.";
        else if (!fits(level, s, PLANS[done(s)], pos, false)) no = "Тесно или неровно. Нужно место " + PLANS[done(s)].width() + "×" + PLANS[done(s)].depth() + ".";
        if (no != null) {
            if (who != null) who.displayClientMessage(Component.literal(no).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        setSite(level, s, pos, true);
        Settlers.announce("folk.v.moved", Vec3.atCenterOf(pos));
        if (who instanceof ServerPlayer sp) Scheduler.later(2, () -> status(sp, s));
        return true;
    }

    // ------------------------------------------------------------------ building

    static void everySecond(ServerLevel level, WorldState s, boolean dayAndCalm) {
        if (!open(s) || !dayAndCalm) return;
        CompoundTag d = data(s);
        long now = level.getGameTime();
        BlockPos at = site(s);
        if (at == null) {
            if (!d.contains("nextSite")) d.putLong("nextSite", now + 3000);
            if (now < d.getLong("nextSite")) return;
            d.putLong("nextSite", now + 1200);
            s.setDirty();
            chooseSite(level, s);
            return;
        }
        if (!level.isLoaded(at)) return;
        if (!building(s)) {
            if (!level.getBlockState(at).is(ModBlocks.VILLAGE_STAKE.get())) {
                // The stake was taken: they wait a day for it to be put somewhere else. What was given is not lost.
                d.remove("site");
                d.putLong("nextSite", now + 24000);
                s.setDirty();
                return;
            }
            for (int r = 0; r < ROLES; r++) if (missing(s, r) > 0) return;
            if (!fits(level, s, PLANS[done(s)], at, !d.getBoolean("byKeeper"))) {
                // Somebody has built here meanwhile. They take the stake and look for another place, with everything they were given.
                level.removeBlock(at, false);
                d.remove("site");
                d.putLong("nextSite", now + 200);
                s.setDirty();
                return;
            }
            d.putBoolean("building", true);
            d.putInt("next", 0);
            s.setDirty();
            wait = 2;
            return;
        }
        if (--wait > 0) return;
        List<Piece> all = pieces(PLANS[done(s)], at, front(s, at));
        int next = d.getInt("next");
        if (next >= all.size()) {
            finish(level, s, at);
            return;
        }
        Piece piece = all.get(next);
        Warmling w = Settlers.worker(next, piece.at);
        if (w == null) return;
        if (w.distanceToSqr(Vec3.atCenterOf(piece.at)) > 5 * 5 && wait > -6) {
            Settlers.sendTo(w, Vec3.atBottomCenterOf(at), piece.at);
            return;
        }
        wait = 2;
        if (!level.getEntitiesOfClass(Player.class, new AABB(piece.at)).isEmpty()) return;
        w.lookFor(Vec3.atCenterOf(piece.at), 40);
        w.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (next == 0) level.removeBlock(at, false);
        put(level, s, piece, at.getY());
        d.putInt("next", next + 1);
        s.setDirty();
    }

    private static List<Piece> pieces(Plan plan, BlockPos at, Direction f) {
        List<Piece> out = new ArrayList<>();
        for (int y = 0; y < plan.layers.length; y++) for (int z = 0; z < plan.depth(); z++) for (int x = 0; x < plan.width(); x++) {
            char c = plan.layers[y][z].charAt(x);
            if (c != '.' && c != 'W') out.add(new Piece(place(at, plan, f, x, y, z), c));
        }
        // Water goes last, when there is something to hold it.
        for (int z = 0; z < plan.depth(); z++) for (int x = 0; x < plan.width(); x++) if (plan.layers[0][z].charAt(x) == 'W') out.add(new Piece(place(at, plan, f, x, 0, z), 'W'));
        return out;
    }

    private static void put(ServerLevel level, WorldState s, Piece piece, int ground) {
        String id = null;
        int role = role(piece.what);
        if (role >= 0) {
            ListTag l = stock(s, role);
            if (!l.isEmpty()) id = l.remove(0).getAsString();
        }
        if (!soft(level, piece.at)) return;
        if (piece.what == 'W') for (Direction side : Direction.Plane.HORIZONTAL)
            if (!level.getBlockState(piece.at.relative(side)).isFaceSturdy(level, piece.at.relative(side), side.getOpposite())) return;
        if (piece.at.getY() == ground && soft(level, piece.at.below())) level.setBlock(piece.at.below(), Blocks.DIRT.defaultBlockState(), 3);
        BlockState bs = shape(piece.what, id);
        level.setBlock(piece.at, Block.updateFromNeighbourShapes(bs, level, piece.at), 3);
        var sound = bs.getSoundType();
        level.playSound(null, piece.at, sound.getPlaceSound(), SoundSource.BLOCKS, 0.7F, 1.15F);
        level.sendParticles(ParticleTypes.POOF, piece.at.getX() + 0.5, piece.at.getY() + 0.5, piece.at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
    }

    /** Turns a given block into the needed shape of the same material: oak planks into an oak fence, bricks into a brick wall. */
    private static BlockState shape(char c, String id) {
        ResourceLocation r = id == null ? null : ResourceLocation.tryParse(id);
        Block full = r == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(r);
        if (full == Blocks.AIR) full = switch (role(c)) {
            case STONE -> Blocks.COBBLESTONE;
            case WOOD -> Blocks.OAK_PLANKS;
            case LOG -> Blocks.OAK_LOG;
            case CLOTH -> Blocks.WHITE_WOOL;
            case LIGHT -> Blocks.TORCH;
            default -> c == 'F' ? Blocks.CAMPFIRE : Blocks.WATER;
        };
        return switch (c) {
            case 'f' -> kin(full, "_fence").defaultBlockState();
            case 'w' -> kin(full, "_wall").defaultBlockState();
            case 'b', 'h' -> kin(full, "_slab").defaultBlockState();
            case 't' -> {
                BlockState b = kin(full, "_slab").defaultBlockState();
                yield b.hasProperty(SlabBlock.TYPE) ? b.setValue(SlabBlock.TYPE, SlabType.TOP) : b;
            }
            default -> full.defaultBlockState();
        };
    }

    private static Block kin(Block full, String suffix) {
        ResourceLocation r = BuiltInRegistries.BLOCK.getKey(full);
        String p = r.getPath();
        String[] stems = {p.endsWith("_planks") ? p.substring(0, p.length() - 7) : p, p.endsWith("s") ? p.substring(0, p.length() - 1) : p, p.endsWith("_block") ? p.substring(0, p.length() - 6) : p};
        for (String stem : stems) {
            ResourceLocation k = new ResourceLocation(r.getNamespace(), stem + suffix);
            if (BuiltInRegistries.BLOCK.containsKey(k)) return BuiltInRegistries.BLOCK.get(k);
        }
        return full;
    }

    private static void finish(ServerLevel level, WorldState s, BlockPos at) {
        CompoundTag d = data(s);
        int i = done(s);
        d.putLong("at" + i, at.asLong());
        d.putInt("done", i + 1);
        d.remove("site");
        d.remove("building");
        d.remove("stock");
        d.putLong("nextSite", level.getGameTime() + 6000);
        s.setDirty();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 40, 2, 1.5, 2, 0);
        level.playSound(null, at, SettlerSounds.happy(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        Settlers.cheer("folk.v" + i + ".done", Vec3.atCenterOf(at));
        s.addJournal("У Ядра построено: " + PLANS[i].name + ".");
    }

    // ------------------------------------------------------------------ admin / CI

    /** Puts one thing up at once, from default blocks (or the given ones). Returns how many of its pieces really stand. */
    public static int raise(ServerLevel level, WorldState s, int plan, BlockPos at, Direction front, String... ids) {
        int ok = 0;
        List<Piece> all = pieces(PLANS[plan], at, front);
        for (Piece p : all) {
            String id = role(p.what) >= 0 && role(p.what) < ids.length ? ids[role(p.what)] : null;
            level.setBlock(p.at, Block.updateFromNeighbourShapes(shape(p.what, id), level, p.at), 3);
        }
        for (Piece p : all) if (level.getBlockState(p.at).is(shape(p.what, role(p.what) >= 0 && role(p.what) < ids.length ? ids[role(p.what)] : null).getBlock())) ok++;
        return ok;
    }

    public static String test(ServerLevel level, WorldState s) {
        BlockPos c = s.corePos.above(70);
        StringBuilder b = new StringBuilder("Village:");
        for (int i = 0; i < PLANS.length; i++) {
            BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(4, -1, 4)).forEach(q -> level.setBlock(q, Blocks.STONE.defaultBlockState(), 2));
            Direction f = Direction.from2DDataValue(i);
            int want = pieces(PLANS[i], c, f).size(), got = raise(level, s, i, c, f, "minecraft:stone_bricks", "minecraft:spruce_planks");
            b.append(' ').append(got == want ? "ok" : got + "/" + want);
            BlockPos.betweenClosed(c.offset(-4, 0, -4), c.offset(4, 9, 4)).forEach(q -> level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16));
        }
        BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(4, -1, 4)).forEach(q -> level.setBlock(q, Blocks.AIR.defaultBlockState(), 2));
        int sites = 0;
        for (int i = 0; i < 10 && site(s) == null && open(s); i++) chooseSite(level, s);
        if (site(s) != null) sites++;
        else if (open(s)) {
            // No flat wild ground in this test world: a lawn is hung above the Core instead.
            BlockPos lawn = s.corePos.above(40);
            BlockPos.betweenClosed(lawn.offset(2, -5, 2), lawn.offset(14, -1, 14)).forEach(q -> level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2));
            BlockPos at = lawn.offset(8, 0, 8);
            level.setBlock(at, ModBlocks.VILLAGE_STAKE.get().defaultBlockState(), 3);
            setSite(level, s, at, false);
        }
        // Fills the stock so that the neighbours build the first thing by themselves while the test goes on.
        if (gathering(s)) {
            for (int r = 0; r < ROLES; r++) {
                String id = new String[]{"minecraft:cobblestone", "minecraft:oak_planks", "minecraft:oak_log", "minecraft:white_wool", "minecraft:torch"}[r];
                while (missing(s, r) > 0) stock(s, r).add(StringTag.valueOf(id));
            }
        }
        // A Keeper's block on a site must make the site unfit.
        BlockPos at = site(s);
        boolean guard = true;
        if (at != null) {
            BlockPos q = at.offset(1, 0, 1);
            BlockState was = level.getBlockState(q);
            level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            guard = !fits(level, s, PLANS[done(s)], at, true) && !fits(level, s, PLANS[done(s)], at, false) && !soft(level, q);
            level.setBlock(q, was, 2);
            // The same ground turned into the roof of a dirt hut.
            BlockState under = level.getBlockState(at.below(3));
            level.setBlock(at.below(3), Blocks.AIR.defaultBlockState(), 2);
            guard &= !fits(level, s, PLANS[done(s)], at, true);
            level.setBlock(at.below(3), under, 2);
            guard &= fits(level, s, PLANS[done(s)], at, true);
        }
        return b + ", sites " + sites + ", guard " + guard;
    }

    public static String report(WorldState s) {
        return "Village built: " + done(s) + ", building " + building(s) + " piece " + data(s).getInt("next");
    }

    private Village() {}
}
