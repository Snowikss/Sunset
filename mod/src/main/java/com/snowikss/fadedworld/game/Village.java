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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * SPOILERS. What the neighbours build together. A Keeper only gives them blocks, whichever there are; they keep those in a store, talk
 * about what the village lacks, choose the thing and the place themselves and build it in their own size.
 * Nothing here gives anything back except a place that looks lived in.
 */
public final class Village {
    static final int FIRE = 0, WELL = 1, TABLE = 2, FORGE = 3, KITCHEN = 4, MARKET = 5, GARDEN = 6, BIRDS = 7, LAUNDRY = 8, NOOK = 9, FIGURE = 10;
    private static final String[] ROLE = {"булыжник", "доски", "брёвна", "шерсть", "факелы"};
    private static final int STONE = 0, WOOD = 1, LOG = 2, CLOTH = 3, LIGHT = 4, ROLES = 5;
    /** How much of each they can keep. */
    private static final int[] STORE = {64, 64, 32, 16, 16};
    /** How many things may stand after so many ignitions. */
    private static final int[] ALLOWED = {0, 0, 3, 8, 14};
    private static final int MAX_NOOKS = 4;
    private static final Random RANDOM = new Random();

    /** A drawing from above; the first row looks at the Core. The letters are in THINGS. */
    private record Plan(String name, int stage, String... rows) {
        int width() { return rows[0].length(); }

        int depth() { return rows.length; }

        int[] cost() {
            int[] c = new int[ROLES];
            for (String row : rows) for (char ch : row.toCharArray()) if (THINGS.containsKey(ch)) for (int r = 0; r < ROLES; r++) c[r] += THINGS.get(ch).cost[r];
            return c;
        }
    }

    private record Thing(String block, int... cost) {}

    //                                                              stone, planks, logs, wool, torches
    private static final Map<Character, Thing> THINGS = Map.ofEntries(
            Map.entry('C', new Thing("fire_pit", 3, 0, 1, 0, 1)), Map.entry('s', new Thing("stump", 0, 0, 1, 0, 0)), Map.entry('b', new Thing("bench", 0, 2, 0, 0, 0)),
            Map.entry('T', new Thing("table", 0, 2, 0, 0, 0)), Map.entry('w', new Thing("well", 6, 2, 0, 0, 0)), Map.entry('o', new Thing("steps", 1, 0, 0, 0, 0)),
            Map.entry('L', new Thing("lamp", 0, 1, 0, 0, 1)), Map.entry('F', new Thing("forge", 12, 6, 0, 0, 1)), Map.entry('A', new Thing("anvil", 2, 0, 1, 0, 0)),
            Map.entry('R', new Thing("rack", 0, 2, 0, 0, 0)), Map.entry('P', new Thing("woodpile", 0, 0, 3, 0, 0)), Map.entry('M', new Thing("stall", 0, 4, 0, 2, 0)),
            Map.entry('G', new Thing("garden", 0, 2, 0, 0, 0)), Map.entry('H', new Thing("birdhouse", 0, 1, 1, 0, 0)), Map.entry('S', new Thing("clothesline", 0, 1, 0, 2, 0)),
            Map.entry('D', new Thing("signpost", 0, 2, 0, 0, 0)), Map.entry('O', new Thing("oven", 8, 0, 0, 0, 1)), Map.entry('K', new Thing("counter", 0, 4, 0, 0, 0)),
            Map.entry('B', new Thing("barrel", 0, 2, 0, 0, 0)), Map.entry('X', new Thing("statue", 14, 0, 0, 0, 2)));

    private static final Plan[] PLANS = {
            new Plan("Костёр", 2, ".sbs.", "s...s", "..C..", "s...s", ".sbs."),
            new Plan("Колодец", 2, "o.L", ".o.", "Bwo"),
            new Plan("Общий стол", 2, ".bbb.", "sTTTs", ".bbb."),
            new Plan("Кузня", 3, "..o..", "A.o.R", "P.F.B"),
            new Plan("Кухня", 2, "s.o.", "...L", "BOKK"),
            new Plan("Прилавок", 3, "D.o.L", "..o..", "B.M.s"),
            new Plan("Сад", 2, "GG.GG", ".o.o.", "GG.GG", "..b.."),
            new Plan("Птичий уголок", 2, "H.o.H", "..o..", "s.H.s"),
            new Plan("Прачечная", 2, "o..", "S.B", "..S"),
            new Plan("Лавочка под фонарём", 2, ".o.", "Lbs"),
            new Plan("Фигура", 4, "L.o.L", ".ooo.", ".oXo.", ".ooo.", "b...b"),
    };

    private record Piece(BlockPos at, char what, Direction front) {}

    private static int wait;
    private static Warmling builder;
    private static boolean hammering;

    // ------------------------------------------------------------------ state

    private static CompoundTag data(WorldState s) {
        if (!s.settlers.contains("village")) s.settlers.put("village", new CompoundTag());
        return s.settlers.getCompound("village");
    }

    /** Everything that stands: which plan, where, turned which way. */
    private static ListTag standing(WorldState s) {
        ListTag l = data(s).getList("standing", Tag.TAG_COMPOUND);
        data(s).put("standing", l);
        return l;
    }

    private static int count(WorldState s, int plan) {
        int n = 0;
        for (Tag t : standing(s)) if (((CompoundTag) t).getInt("plan") == plan) n++;
        return n;
    }

    /** What is being built or is about to be, -1 = nothing yet. */
    private static int plan(WorldState s) {
        return data(s).contains("plan") ? data(s).getInt("plan") : -1;
    }

    private static boolean open(WorldState s) {
        return standing(s).size() < ALLOWED[Math.min(s.stage, ALLOWED.length - 1)] && Settlers.count(s) > 0;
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
        for (Tag t : standing(s)) if (((CompoundTag) t).getInt("plan") == plan) return BlockPos.of(((CompoundTag) t).getLong("at"));
        return null;
    }

    static List<BlockPos> allBuilt(WorldState s) {
        List<BlockPos> out = new ArrayList<>();
        for (Tag t : standing(s)) out.add(BlockPos.of(((CompoundTag) t).getLong("at")));
        return out;
    }

    /** Stumps and benches of the thing in the middle of which this is: feet of somebody who sits there. Only those that are still in place. */
    static List<Vec3> seats(ServerLevel level, WorldState s, BlockPos middle) {
        List<Vec3> out = new ArrayList<>();
        for (BlockPos q : placesOf(level, s, middle, "sb")) out.add(new Vec3(q.getX() + 0.5, q.getY() + 5 / 16.0, q.getZ() + 0.5));
        return out;
    }

    /** The boards of the table, or the thing itself when it has none. */
    static List<Vec3> tops(ServerLevel level, WorldState s, BlockPos middle) {
        List<Vec3> out = new ArrayList<>();
        for (BlockPos q : placesOf(level, s, middle, "T")) out.add(Vec3.atBottomCenterOf(q));
        return out.isEmpty() ? List.of(Vec3.atBottomCenterOf(middle)) : out;
    }

    /** Where something can be cooked, the best first. */
    static List<BlockPos> stoves(ServerLevel level, WorldState s) {
        List<BlockPos> out = new ArrayList<>();
        if (built(s, KITCHEN) != null) out.addAll(placesOf(level, s, built(s, KITCHEN), "O"));
        if (built(s, FIRE) != null) out.addAll(placesOf(level, s, built(s, FIRE), "C"));
        return out;
    }

    static List<BlockPos> beds(ServerLevel level, WorldState s) {
        return built(s, GARDEN) == null ? List.of() : placesOf(level, s, built(s, GARDEN), "G");
    }

    /** Roofs of the bird houses. */
    static List<Vec3> perches(ServerLevel level, WorldState s) {
        List<Vec3> out = new ArrayList<>();
        BlockPos at = built(s, BIRDS);
        if (at != null) for (BlockPos q : placesOf(level, s, at, "H")) out.add(new Vec3(q.getX() + 0.5, q.getY() + 23.3 / 16, q.getZ() + 0.5));
        return out;
    }

    private static List<BlockPos> placesOf(ServerLevel level, WorldState s, BlockPos middle, String what) {
        List<BlockPos> out = new ArrayList<>();
        for (Tag t : standing(s)) {
            CompoundTag c = (CompoundTag) t;
            if (c.getLong("at") != middle.asLong()) continue;
            for (Piece p : pieces(PLANS[c.getInt("plan")], middle, Direction.from2DDataValue(c.getInt("front"))))
                if (what.indexOf(p.what) >= 0 && level.isLoaded(p.at) && level.getBlockState(p.at).is(block(p.what))) out.add(p.at);
        }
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

    private static int lacks(WorldState s, int plan) {
        int n = 0;
        int[] c = PLANS[plan].cost();
        for (int r = 0; r < ROLES; r++) n += Math.max(0, c[r] - stock(s, r).size());
        return n;
    }

    /** Do they still have something to dream of. */
    static boolean gathering(WorldState s) {
        return !building(s) && open(s) && dream(s) >= 0;
    }

    /** What the next thing still needs, as a request to every Keeper. */
    static void quest(List<Quests.Quest> out, ServerPlayer p, WorldState s) {
        if (plan(s) >= 0 || !gathering(s)) return;
        int dream = dream(s);
        List<Quests.Need> needs = needs(s, dream, p);
        if (needs.isEmpty()) return;
        Warmling near = null;
        for (Warmling w : Settlers.ALIVE) if (w != null && !w.isRemoved() && (near == null || w.distanceToSqr(p) < near.distanceToSqr(p))) near = w;
        BlockPos at = near == null ? s.corePos : near.blockPosition();
        out.add(new Quests.Quest("village", Quests.REQUEST, Quests.VILLAGE, Items.AIR, "Мечтают: " + PLANS[dream].name, "Отдай любому из них, что найдётся.", needs,
                near == null ? "Сейчас все по домам" : "", Vec3.atCenterOf(at), 0));
    }

    private static List<Quests.Need> needs(WorldState s, int plan, Player p) {
        net.minecraft.world.item.Item[] look = {Items.COBBLESTONE, Items.OAK_PLANKS, Items.OAK_LOG, Items.WHITE_WOOL, Items.TORCH};
        int[] c = PLANS[plan].cost(), bag = new int[ROLES];
        if (p != null) for (ItemStack i : p.getInventory().items) if (roleOf(i) >= 0) bag[roleOf(i)] += i.getCount();
        List<Quests.Need> out = new ArrayList<>();
        for (int r = 0; r < ROLES; r++) {
            int lack = c[r] - stock(s, r).size();
            if (lack > 0) out.add(new Quests.Need(look[r], ROLE[r], bag[r], lack));
        }
        return out;
    }

    /** Every plan asks for something nameable. */
    static String questTest(WorldState s) {
        int n = 0;
        for (Plan plan : PLANS) {
            int sum = 0;
            for (int c : plan.cost()) sum += c;
            if (sum > 0) n++;
        }
        return "plans " + n;
    }

    /** The line somebody says when they think of what the village lacks. */
    static String wish(WorldState s) {
        return "folk.v" + (plan(s) >= 0 ? plan(s) : dream(s)) + ".want";
    }

    /** Takes any building blocks into the store while there is room. Returns true if anything was taken. */
    static boolean accept(ServerPlayer p, WorldState s, ItemStack stack) {
        int role = roleOf(stack);
        if (role < 0 || Settlers.count(s) == 0 || (!open(s) && !building(s))) return false;
        // One armful at a time: a whole stack only when the hand is lowered.
        int n = Math.min(p.isShiftKeyDown() ? stack.getCount() : Math.min(16, stack.getCount()), STORE[role] - stock(s, role).size());
        if (n <= 0) return false;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        for (int i = 0; i < n; i++) stock(s, role).add(StringTag.valueOf(id));
        if (!p.isCreative()) stack.shrink(n);
        // They look at what they have got soon after, not in the same breath.
        long soon = p.serverLevel().getGameTime() + 160;
        if (data(s).getLong("think") > soon) data(s).putLong("think", soon);
        s.setDirty();
        p.serverLevel().playSound(null, p.blockPosition(), SettlerSounds.build(), SoundSource.NEUTRAL, 0.7F, 1.3F);
        status(p, s);
        return true;
    }

    static void status(ServerPlayer p, WorldState s) {
        StringBuilder b = new StringBuilder("Кладовая");
        for (int r = 0; r < ROLES; r++) if (!stock(s, r).isEmpty()) b.append(" · ").append(ROLE[r]).append(' ').append(stock(s, r).size());
        int plan = plan(s), dream = plan >= 0 ? plan : open(s) ? dream(s) : -1;
        if (plan >= 0) b.append(" · строят: ").append(PLANS[plan].name);
        else if (dream >= 0) {
            b.append(" · мечтают: ").append(PLANS[dream].name);
            int[] c = PLANS[dream].cost();
            StringBuilder no = new StringBuilder();
            for (int r = 0; r < ROLES; r++) if (c[r] > stock(s, r).size()) no.append(no.isEmpty() ? "" : ", ").append(ROLE[r]).append(' ').append(c[r] - stock(s, r).size());
            if (!no.isEmpty()) b.append(" (ещё ").append(no).append(')');
        }
        p.displayClientMessage(Component.literal(b.toString()).withStyle(ChatFormatting.GOLD), true);
        BlockPos at = site(s);
        if (at != null && plan >= 0 && !building(s)) outline(p, s, at);
    }

    // ------------------------------------------------------------------ what does the village lack

    /** How much they want this now: who is awake, what already stands, what has happened, and the mood of the day. Below zero = not at all. */
    private static int need(WorldState s, int plan) {
        int n = count(s, plan), all = standing(s).size();
        if (PLANS[plan].stage > s.stage || n >= (plan == NOOK ? MAX_NOOKS : 1)) return -1;
        int want = switch (plan) {
            case FIRE -> 110;
            case WELL -> Settlers.awake(s, Settlers.RAIN) ? 75 : 55;
            case TABLE -> 60;
            case KITCHEN -> (count(s, TABLE) > 0 ? 65 : 25) + (Settlers.awake(s, Settlers.BREAD) ? 15 : 0);
            case FORGE -> data(s).getBoolean("fought") ? 100 : 30;
            case GARDEN -> Settlers.awake(s, Settlers.FLOWERS) ? 55 : 35;
            case BIRDS -> Settlers.awake(s, Settlers.BIRDS) ? 60 : -1;
            case LAUNDRY -> count(s, WELL) > 0 ? 45 : 20;
            case MARKET -> 40;
            case NOOK -> all >= 3 ? 22 - 5 * n : -1;
            default -> all >= 6 ? 50 : -1;
        };
        if (want < 0) return -1;
        long day = data(s).getLong("day");
        return want + (int) Math.floorMod(new Random(day * 31 + plan * 7919L + s.corePos.asLong()).nextInt(), 30);
    }

    private static int dream(WorldState s) {
        return choose(s, false);
    }

    private static int choose(WorldState s, boolean affordable) {
        int best = -1, top = 0;
        for (int i = 0; i < PLANS.length; i++) {
            int n = need(s, i);
            if (n > top && (!affordable || lacks(s, i) == 0)) {
                top = n;
                best = i;
            }
        }
        return best;
    }

    /** A fight at the Core: from now on a forge does not look like a silly idea. */
    static void afterFight(WorldState s) {
        if (data(s).getBoolean("fought")) return;
        data(s).putBoolean("fought", true);
        s.setDirty();
    }

    /** What the new thing should stand next to. */
    private static BlockPos neighbour(WorldState s, int plan) {
        BlockPos b = switch (plan) {
            case KITCHEN -> built(s, TABLE);
            case TABLE -> built(s, KITCHEN) != null ? built(s, KITCHEN) : built(s, FIRE);
            case LAUNDRY, GARDEN -> built(s, WELL);
            case BIRDS -> built(s, GARDEN);
            case MARKET, WELL -> built(s, FIRE);
            default -> null;
        };
        if (b != null) return b;
        List<BlockPos> all = allBuilt(s);
        if (plan == FIRE || all.isEmpty()) return s.corePos;
        return all.get(plan == NOOK ? RANDOM.nextInt(all.size()) : 0);
    }

    /** Shows the giver how much room the thing will take. */
    private static void outline(ServerPlayer p, WorldState s, BlockPos at) {
        Plan plan = PLANS[plan(s)];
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
            for (int y = 0; y < 2; y++) if (!soft(level, g.above(y))) return false;
        }
        return true;
    }

    /** Looks around for a while and takes the place that suits the thing best: the kitchen by the table, the laundry by the well. */
    private static boolean chooseSite(ServerLevel level, WorldState s, int which) {
        Plan plan = PLANS[which];
        double far = Math.max(14, Math.min(CoreManager.safeRadius(s, s.radius), 32));
        BlockPos near = neighbour(s, which), best = null;
        double bd = 1e9;
        int found = 0;
        for (int i = 0; i < 260 && found < 10; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, r = 6 + RANDOM.nextDouble() * (far - 6);
            int x = s.corePos.getX() + (int) Math.round(Math.cos(a) * r), z = s.corePos.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, s.corePos.getY(), z))) continue;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(at.getY() - s.corePos.getY()) > 8 || at.distSqr(near) >= bd || !fits(level, s, plan, at, true)) continue;
            found++;
            bd = at.distSqr(near);
            best = at;
        }
        if (best == null) return false;
        setSite(level, s, best, false);
        level.setBlock(best, ModBlocks.VILLAGE_STAKE.get().defaultBlockState().setValue(StakeBlock.PILE, 3), 3);
        return true;
    }

    private static void setSite(ServerLevel level, WorldState s, BlockPos at, boolean byKeeper) {
        data(s).putBoolean("byKeeper", byKeeper);
        data(s).putLong("start", level.getGameTime() + 700);
        data(s).putLong("site", at.asLong());
        s.setDirty();
        level.playSound(null, at, SettlerSounds.build(), SoundSource.BLOCKS, 0.8F, 1.1F);
    }

    /** A Keeper moved the stake. False = it cannot stand here. */
    static boolean onStakePlaced(ServerLevel level, BlockPos pos, Player who) {
        WorldState s = WorldState.get(level.getServer());
        String no = null;
        if (s.corePos == null || level != level.getServer().overworld() || plan(s) < 0 || building(s)) no = "Сейчас строить нечего.";
        else if (site(s) != null && level.isLoaded(site(s)) && level.getBlockState(site(s)).is(ModBlocks.VILLAGE_STAKE.get()) && !site(s).equals(pos)) no = "Место уже выбрано. Сначала убери прежний колышек.";
        else if (Border.distToCenter(s, Vec3.atCenterOf(pos)) > CoreManager.safeRadius(s, s.radius)) no = "Слишком далеко от Ядра: сюда они ходить побоятся.";
        else if (!fits(level, s, PLANS[plan(s)], pos, false)) no = "Тесно или неровно. Нужно место " + PLANS[plan(s)].width() + "×" + PLANS[plan(s)].depth() + ".";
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
        if (!dayAndCalm || Settlers.count(s) == 0) return;
        CompoundTag d = data(s);
        long now = level.getGameTime();
        if (plan(s) < 0) {
            if (now < d.getLong("think") || !open(s)) return;
            d.putLong("think", now + 1200);
            d.putLong("day", level.getDayTime() / 24000);
            s.setDirty();
            int next = choose(s, true);
            if (next < 0) return;
            d.putInt("plan", next);
            Settlers.announce("folk.v" + next + ".plan", Vec3.atCenterOf(s.corePos));
            d.putLong("nextSite", now + 120);
            return;
        }
        BlockPos at = site(s);
        if (at == null) {
            if (now < d.getLong("nextSite")) return;
            d.putLong("nextSite", now + 1200);
            s.setDirty();
            if (chooseSite(level, s, plan(s))) {
                BlockPos here = site(s);
                Warmling w = Settlers.worker(RANDOM.nextInt(Settlers.KINDS), here);
                if (w != null) Settlers.sendTo(w, Vec3.atBottomCenterOf(here), here);
                Scheduler.later(120, () -> Settlers.announce("folk.v.here", Vec3.atCenterOf(here)));
            } else if (d.getInt("tries") >= 3) {
                // No room for this one: they think of something else.
                d.remove("tries");
                d.remove("plan");
            } else d.putInt("tries", d.getInt("tries") + 1);
            return;
        }
        if (!level.isLoaded(at)) return;
        if (!building(s)) {
            if (!level.getBlockState(at).is(ModBlocks.VILLAGE_STAKE.get())) {
                // The stake was taken: they wait a day for it to be put somewhere else.
                d.remove("site");
                d.putLong("nextSite", now + 24000);
                s.setDirty();
                return;
            }
            if (now < d.getLong("start")) return;
            if (!fits(level, s, PLANS[plan(s)], at, !d.getBoolean("byKeeper"))) {
                // Somebody has built here meanwhile. They take the stake and look for another place.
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
        List<Piece> all = pieces(PLANS[plan(s)], at, front(s, at));
        int next = d.getInt("next");
        if (next >= all.size()) {
            finish(level, s, at);
            return;
        }
        Piece piece = all.get(next);
        // Who hammered, also puts it there.
        Warmling w = hammering && builder != null && !builder.isRemoved() && !builder.isArmed() ? builder : Settlers.worker(next, piece.at);
        if (w == null) return;
        if (w.distanceToSqr(Vec3.atCenterOf(piece.at)) > 5 * 5 && wait > -6) {
            Settlers.sendTo(w, Vec3.atBottomCenterOf(at), piece.at);
            return;
        }
        if (!hammering) {
            // First the hammer, then the thing.
            hammering = true;
            builder = w;
            wait = 3;
            w.getNavigation().stop();
            w.errand = 4;
            w.lookFor(Vec3.atCenterOf(piece.at), 80);
            w.setMood(Warmling.BUILD, 70);
            for (int i = 0; i < 4; i++) Scheduler.later(8 + i * 14, () -> level.playSound(null, piece.at, SettlerSounds.build(), SoundSource.BLOCKS, 0.4F, 1.7F));
            return;
        }
        hammering = false;
        wait = 2;
        if (!level.getEntitiesOfClass(Player.class, new AABB(piece.at)).isEmpty()) return;
        w.lookFor(Vec3.atCenterOf(piece.at), 40);
        w.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (next == 0) level.removeBlock(at, false);
        put(level, s, piece);
        d.putInt("next", next + 1);
        s.setDirty();
    }

    private static List<Piece> pieces(Plan plan, BlockPos at, Direction f) {
        List<Piece> out = new ArrayList<>();
        for (int z = 0; z < plan.depth(); z++) for (int x = 0; x < plan.width(); x++) {
            char c = plan.rows[z].charAt(x);
            if (!THINGS.containsKey(c)) continue;
            // Things look at the Core, benches look at the middle.
            boolean back = c == 'b' && z < plan.depth() / 2;
            out.add(new Piece(place(at, plan, f, x, 0, z), c, back ? f.getOpposite() : f));
        }
        return out;
    }

    private static Block block(char c) {
        return ModBlocks.VILLAGE.get(THINGS.get(c).block).get();
    }

    private static void put(ServerLevel level, WorldState s, Piece piece) {
        String[] ids = new String[ROLES];
        int[] cost = THINGS.get(piece.what).cost;
        for (int r = 0; r < ROLES; r++) for (int i = 0; i < cost[r] && !stock(s, r).isEmpty(); i++) {
            String id = stock(s, r).remove(0).getAsString();
            if (ids[r] == null) ids[r] = id;
        }
        if (!soft(level, piece.at)) return;
        if (soft(level, piece.at.below())) level.setBlock(piece.at.below(), Blocks.DIRT.defaultBlockState(), 3);
        BlockState bs = state(piece, ids);
        level.setBlock(piece.at, bs, 3);
        level.playSound(null, piece.at, bs.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 1.15F);
        level.sendParticles(ParticleTypes.POOF, piece.at.getX() + 0.5, piece.at.getY() + 0.5, piece.at.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
    }

    /** The thing in the wood and stone that were given for it. */
    private static BlockState state(Piece p, String... ids) {
        BlockState b = block(p.what).defaultBlockState().setValue(VillagePieceBlock.FACING, p.front);
        String wood = ids.length > WOOD && ids[WOOD] != null ? ids[WOOD] : ids.length > LOG ? ids[LOG] : null;
        if (wood != null) b = b.setValue(VillagePieceBlock.WOOD, VillagePieceBlock.Wood.of(wood));
        if (ids.length > STONE && ids[STONE] != null) b = b.setValue(VillagePieceBlock.STONE, VillagePieceBlock.Stone.of(ids[STONE]));
        return b;
    }

    private static void finish(ServerLevel level, WorldState s, BlockPos at) {
        CompoundTag d = data(s);
        int i = plan(s);
        CompoundTag t = new CompoundTag();
        t.putInt("plan", i);
        t.putLong("at", at.asLong());
        t.putInt("front", front(s, at).get2DDataValue());
        standing(s).add(t);
        for (String k : new String[]{"site", "building", "plan", "tries"}) d.remove(k);
        d.putLong("think", level.getGameTime() + 4000);
        s.setDirty();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 40, 2, 1.5, 2, 0);
        Settlers.cheer("folk.v" + i + ".done", Vec3.atCenterOf(at));
        s.addJournal("У Ядра построено: " + PLANS[i].name + ".");
    }

    // ------------------------------------------------------------------ admin / CI

    /** Puts one thing up at once from the given blocks. Returns how many of its pieces really stand. */
    public static int raise(ServerLevel level, int plan, BlockPos at, Direction front, String... ids) {
        int ok = 0;
        List<Piece> all = pieces(PLANS[plan], at, front);
        for (Piece p : all) level.setBlock(p.at, state(p, ids), 3);
        for (Piece p : all) if (level.getBlockState(p.at).equals(state(p, ids))) ok++;
        return ok;
    }

    /** One that counts as built by the neighbours. */
    static void testStand(ServerLevel level, WorldState s, int plan, BlockPos at) {
        raise(level, plan, at, Direction.SOUTH, "minecraft:cobblestone", "minecraft:spruce_planks", "minecraft:spruce_log");
        CompoundTag t = new CompoundTag();
        t.putInt("plan", plan);
        t.putLong("at", at.asLong());
        t.putInt("front", Direction.SOUTH.get2DDataValue());
        standing(s).add(t);
    }

    public static String test(ServerLevel level, WorldState s) {
        BlockPos c = s.corePos.above(70);
        StringBuilder b = new StringBuilder("Village:");
        for (int i = 0; i < PLANS.length; i++) {
            BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(4, -1, 4)).forEach(q -> level.setBlock(q, Blocks.STONE.defaultBlockState(), 2));
            Direction f = Direction.from2DDataValue(i % 4);
            int want = pieces(PLANS[i], c, f).size(), got = raise(level, i, c, f, "minecraft:stone_bricks", "minecraft:birch_planks");
            int[] cost = PLANS[i].cost();
            boolean fitsStore = true;
            for (int r = 0; r < ROLES; r++) fitsStore &= cost[r] <= STORE[r];
            b.append(' ').append(got == want && fitsStore ? "ok" : got + "/" + want);
            BlockPos.betweenClosed(c.offset(-4, 0, -4), c.offset(4, 3, 4)).forEach(q -> level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16));
        }
        BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(4, -1, 4)).forEach(q -> level.setBlock(q, Blocks.AIR.defaultBlockState(), 2));
        // With nothing in the store they only dream; with a full one they choose for themselves.
        int stage = s.stage;
        s.stage = 4;
        boolean dreams = plan(s) < 0 && dream(s) >= 0 && choose(s, true) < 0;
        String[] id = {"minecraft:cobblestone", "minecraft:oak_planks", "minecraft:oak_log", "minecraft:white_wool", "minecraft:torch"};
        for (int r = 0; r < ROLES; r++) while (stock(s, r).size() < STORE[r]) stock(s, r).add(StringTag.valueOf(id[r]));
        int chosen = choose(s, true);
        s.stage = stage;
        data(s).putInt("plan", chosen);
        int sites = 0;
        for (int i = 0; i < 10 && site(s) == null; i++) chooseSite(level, s, chosen);
        if (site(s) != null) sites++;
        else {
            // No flat wild ground in this test world: a lawn is hung above the Core instead.
            BlockPos lawn = s.corePos.above(40);
            BlockPos.betweenClosed(lawn.offset(2, -5, 2), lawn.offset(14, -1, 14)).forEach(q -> level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2));
            BlockPos at = lawn.offset(8, 0, 8);
            level.setBlock(at, ModBlocks.VILLAGE_STAKE.get().defaultBlockState(), 3);
            setSite(level, s, at, false);
        }
        data(s).putLong("start", level.getGameTime());
        // A Keeper's block on a site must make the site unfit.
        BlockPos at = site(s), q = at.offset(1, 0, 0);
        BlockState was = level.getBlockState(q);
        level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
        boolean guard = !fits(level, s, PLANS[chosen], at, true) && !fits(level, s, PLANS[chosen], at, false) && !soft(level, q);
        level.setBlock(q, was, 2);
        // The same ground turned into the roof of a dirt hut.
        BlockState under = level.getBlockState(at.below(3));
        level.setBlock(at.below(3), Blocks.AIR.defaultBlockState(), 2);
        guard &= !fits(level, s, PLANS[chosen], at, true);
        level.setBlock(at.below(3), under, 2);
        guard &= fits(level, s, PLANS[chosen], at, true);
        return b + ", dreams " + dreams + ", chose " + PLANS[chosen].name + ", sites " + sites + ", guard " + guard;
    }

    public static String report(WorldState s) {
        return "Village built: " + standing(s).size() + ", building " + building(s) + " piece " + data(s).getInt("next");
    }

    public static int plans() {
        return PLANS.length;
    }

    private Village() {}
}
