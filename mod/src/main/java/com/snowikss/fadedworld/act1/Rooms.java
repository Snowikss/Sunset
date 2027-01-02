package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.RoomPlan.Piece;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The houses of the Light from within, on a raid: cupboards to search and to hide in, locked chests and their keys, small things to carry off, things that make a noise. */
final class Rooms {
    private static final int GROUND = 64, FLAGS = 2 | 16;

    private record Search(Piece piece, long from, long until) {}

    private static final List<Piece> ALL = new ArrayList<>();
    private static final Map<BlockPos, Piece> AT = new HashMap<>();
    private static final Set<Piece> OPEN = new HashSet<>(), USED = new HashSet<>();
    /** Houses whose key has been found, and whose chest has been opened with it. */
    private static final Set<Integer> KEYS = new HashSet<>(), UNLOCKED = new HashSet<>();
    private static final Map<UUID, Search> SEARCH = new HashMap<>();
    private static RaidLand land;
    private static int seed;

    static void clear() {
        land = null;
        ALL.clear();
        AT.clear();
        OPEN.clear();
        USED.clear();
        KEYS.clear();
        UNLOCKED.clear();
        SEARCH.clear();
    }

    private static BlockPos at(Spot c) {
        return new BlockPos(c.x(), GROUND + land.height(c.x(), c.z()) + c.y(), c.z());
    }

    private static Vec3 foot(Piece p) {
        return new Vec3(p.x(), GROUND + land.height(p.cell().x(), p.cell().z()) + p.y(), p.z());
    }

    private static void put(ServerLevel level, Piece p, int kind) {
        BlockPos b = at(p.cell());
        level.setBlock(b, Act1.thing(kind).setValue(CandleHouseBlock.FACING, Direction.fromDelta(p.fx(), 0, p.fz())), FLAGS);
        if (level.getBlockEntity(b) instanceof CandleHouseBlock.Body body) body.shift(p.x() - p.cell().x() - 0.5, p.y() - p.cell().y(), p.z() - p.cell().z() - 0.5);
    }

    /** Furnishes the houses of a land that has just been set. */
    static void furnish(ServerLevel level, RaidLand now, int number) {
        clear();
        land = now;
        seed = number;
        for (int i = 0; i < land.houses.size(); i++) {
            Act1Map.Home h = land.houses.get(i);
            level.setBlock(new BlockPos(h.x(), GROUND + land.height(h.x(), h.z()) + CandleHouseBlock.height(CandleHouseBlock.ROOM), h.z()), Act1.thing(CandleHouseBlock.ROOM + i % 3).setValue(CandleHouseBlock.FACING, Direction.fromDelta(h.dx(), 0, h.dz())), FLAGS);
            for (Piece p : RoomPlan.pieces(i, i % 3, h)) {
                BlockPos b = at(p.cell());
                if (p.is("wardrobe") || p.is("dresser")) {
                    put(level, p, p.is("wardrobe") ? CandleHouseBlock.WARDROBE : CandleHouseBlock.DRESSER);
                    for (int y = 0; y < (p.is("wardrobe") ? 3 : 1); y++) AT.put(b.above(y), p);
                } else if (p.is("loot")) {
                    if (!RoomPlan.there(seed, p)) continue;
                    put(level, p, CandleHouseBlock.TRINKET + RoomPlan.trinket(seed, p));
                    AT.put(b, p);
                } else if (p.is("chest")) {
                    if (Act1.chest(b) == null) continue;
                    AT.put(b, p);
                }
                ALL.add(p);
            }
        }
    }

    /** Where the front of a chest looks that stands in a house; null = it stands outside. */
    static Direction front(Spot s) {
        if (land == null) return null;
        Piece p = AT.get(new BlockPos(s.x(), GROUND + s.y(), s.z()));
        return p == null ? null : Direction.fromDelta(p.fx(), 0, p.fz());
    }

    // ------------------------------------------------------------------ the hand

    private static boolean locked(Piece chest) {
        return RoomPlan.locked(seed, chest) && !UNLOCKED.contains(chest.house());
    }

    /** The part of the room the eye rests on: a mirror, a pot, a bed. */
    private static Piece seen(ServerPlayer p) {
        if (!(p.pick(4.5, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        Piece best = null;
        double near = 0.75;
        for (Piece o : ALL) if (o.use()) {
            double d = foot(o).add(0, o.is("use_bed") || o.is("use_bed_high") ? 0.4 : 0.15, 0).distanceTo(hit.getLocation());
            if (d < near) {
                near = d;
                best = o;
            }
        }
        return best;
    }

    private static boolean thing(Piece p) {
        return p != null && !p.is("loot") || p != null && !USED.contains(p);
    }

    static String hint(ServerPlayer p, BlockPos pos) {
        if (land == null) return "";
        Search s = SEARCH.get(p.getUUID());
        if (s != null) return s.piece.is("wardrobe") ? "Роешься в шкафу…" : "Роешься в ящиках…";
        Piece o = AT.get(pos);
        if (o != null && thing(o)) {
            if (o.is("chest")) return locked(o) ? KEYS.contains(o.house()) ? "ПКМ: отпереть" : "Заперто. Ищи ключ или унеси целиком (Shift + ПКМ)" : "";
            if (o.is("loot")) return Act1.carried(p) >= Act1.pockets(p.server) ? "Карманы полны" : "ПКМ: " + NAMES[RoomPlan.trinket(seed, o)];
            if (!OPEN.contains(o)) return "ПКМ: обыскать";
            return o.is("wardrobe") ? "Зайди и присядь: не найдут" : "Пусто";
        }
        o = seen(p);
        if (o == null || USED.contains(o) && !o.loud()) return "";
        return "ПКМ: " + switch (o.what()) {
            case "use_bed", "use_bed_high" -> "заглянуть под подушку";
            case "use_mirror" -> "посмотреться";
            case "use_pot" -> "заглянуть в горшок";
            case "use_glass" -> "отпить";
            case "use_picture" -> "сдвинуть картину";
            case "use_stove" -> "поддуть огонь";
            case "use_chair" -> "качнуть";
            case "use_table" -> "пошарить на столе";
            case "use_toy" -> "завести";
            case "use_horn_noise" -> "дунуть, пусть сбегутся";
            case "use_bells_noise" -> "звякнуть, пусть сбегутся";
            case "use_kettle_noise" -> "засвистеть, пусть сбегутся";
            case "use_nest_noise" -> "потревожить, пусть сбегутся";
            default -> "потрогать";
        };
    }

    private static final String[] NAMES = {"взять мёд", "взять пирог", "взять яйцо", "взять подсвечник", "взять колокольчик", "взять часы", "взять зеркальце", "взять шкатулку"};

    private static void sound(ServerLevel level, Vec3 v, SoundEvent s, float loud, float high) {
        level.playSound(null, v.x, v.y, v.z, s, SoundSource.BLOCKS, loud, high);
    }

    /** True if the click was for something of a house. */
    static boolean use(ServerPlayer p, BlockPos pos) {
        if (land == null) return false;
        ServerLevel level = p.serverLevel();
        if (SEARCH.containsKey(p.getUUID())) return true;
        Piece o = AT.get(pos);
        if (o != null && thing(o)) {
            Vec3 v = foot(o);
            if (o.is("chest")) {
                if (p.isCrouching() && Act1.tear(p, Act1.chest(pos))) {
                    AT.remove(pos);
                    return true;
                }
                if (!locked(o)) return false;
                if (KEYS.contains(o.house())) {
                    UNLOCKED.add(o.house());
                    sound(level, v, SoundEvents.IRON_TRAPDOOR_OPEN, 0.5F, 1.7F);
                    Act1.say(p, "Замок щёлкнул.", ChatFormatting.LIGHT_PURPLE);
                } else sound(level, v, SoundEvents.CHEST_LOCKED, 0.6F, 1);
                return true;
            }
            if (o.is("loot")) {
                int what = RoomPlan.trinket(seed, o);
                if (!Act1.gain(p, RoomPlan.worth(what))) return true;
                if (what == 6) Talk.mirror(p);
                USED.add(o);
                AT.remove(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                sound(level, v, ModSounds.act1("take"), 0.9F, 1);
                // what can ring rings in a hasty hand
                if ((what == 4 || what == 7) && !p.isCrouching()) noise(level, o, v);
                return true;
            }
            if (OPEN.contains(o)) return true;
            long now = level.getGameTime();
            SEARCH.put(p.getUUID(), new Search(o, now, now + (o.is("wardrobe") ? 34 : 24)));
            sound(level, v, o.is("wardrobe") ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.BARREL_OPEN, 0.5F, 1.2F);
            return true;
        }
        o = seen(p);
        if (o == null) return false;
        press(p, o);
        return true;
    }

    static void press(ServerPlayer p, Piece o) {
        ServerLevel level = p.serverLevel();
        Vec3 v = foot(o);
        if (o.loud()) {
            noise(level, o, v);
            return;
        }
        if (!USED.add(o)) return;
        touch(level, o, v);
        int kind = o.is("use_bed") || o.is("use_bed_high") || o.is("use_pot") || o.is("use_picture") || o.is("use_table") ? RoomPlan.hidden(seed, o) : -1;
        if (kind >= 0 && !Act1.gain(p, kind)) USED.remove(o);
        else if (kind >= 0) sound(level, v, ModSounds.act1("take"), 0.9F, 1.1F);
    }

    private static void noise(ServerLevel level, Piece o, Vec3 v) {
        SoundEvent s = switch (o.what()) {
            case "use_horn_noise" -> SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value();
            case "use_kettle_noise" -> SoundEvents.FIRE_EXTINGUISH;
            case "use_nest_noise" -> SoundEvents.CHICKEN_HURT;
            default -> SoundEvents.BELL_BLOCK;
        };
        sound(level, v, s, 1.2F, o.is("use_nest_noise") ? 0.7F : 1.3F);
        level.sendParticles(ParticleTypes.NOTE, v.x, v.y + 0.5, v.z, 4, 0.3, 0.2, 0.3, 1);
        Act1.lure(v);
    }

    private static void touch(ServerLevel level, Piece o, Vec3 v) {
        switch (o.what()) {
            case "use_bed", "use_bed_high" -> {
                sound(level, v, SoundEvents.WOOL_PLACE, 0.6F, 0.9F);
                level.sendParticles(ParticleTypes.POOF, v.x, v.y + 0.6, v.z, 6, 0.3, 0.1, 0.3, 0.01);
            }
            case "use_mirror" -> {
                sound(level, v, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 0.7F);
                level.sendParticles(com.snowikss.fadedworld.registry.ModParticles.DARK_WISP.get(), v.x, v.y + 0.5, v.z, 14, 0.2, 0.3, 0.2, 0.01);
            }
            case "use_pot" -> sound(level, v, SoundEvents.DECORATED_POT_HIT, 0.6F, 1);
            case "use_glass" -> sound(level, v, SoundEvents.GENERIC_DRINK, 0.5F, 1.1F);
            case "use_picture" -> sound(level, v, SoundEvents.PAINTING_PLACE, 0.6F, 0.9F);
            case "use_stove" -> {
                sound(level, v, SoundEvents.FIRECHARGE_USE, 0.3F, 0.7F);
                level.sendParticles(ParticleTypes.FLAME, v.x, v.y + 0.2, v.z, 10, 0.15, 0.15, 0.15, 0.02);
            }
            case "use_chair" -> sound(level, v, SoundEvents.WOODEN_TRAPDOOR_OPEN, 0.4F, 0.7F);
            case "use_toy" -> {
                sound(level, v, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.5F, 1.4F);
                level.sendParticles(ParticleTypes.NOTE, v.x, v.y + 0.5, v.z, 3, 0.2, 0.2, 0.2, 1);
            }
            default -> sound(level, v, SoundEvents.WOOD_HIT, 0.5F, 1);
        }
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level) {
        if (land == null) return;
        long now = level.getGameTime();
        SEARCH.entrySet().removeIf(e -> {
            Search s = e.getValue();
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            Vec3 v = foot(s.piece);
            if (p == null || p.level() != level || p.position().distanceToSqr(v) > 3.2 * 3.2 || OPEN.contains(s.piece)) return true;
            if (now < s.until) {
                level.sendParticles(ParticleTypes.POOF, v.x + s.piece.fx() * 0.5, v.y + 0.8, v.z + s.piece.fz() * 0.5, 1, 0.2, 0.2, 0.2, 0);
                if ((now - s.from) % 8 < 4) sound(level, v, SoundEvents.ARMOR_EQUIP_LEATHER, 0.35F, 0.9F + level.random.nextFloat() * 0.3F);
                return false;
            }
            found(level, p, s.piece);
            return true;
        });
    }

    private static void found(ServerLevel level, ServerPlayer p, Piece o) {
        OPEN.add(o);
        put(level, o, (o.is("wardrobe") ? CandleHouseBlock.WARDROBE : CandleHouseBlock.DRESSER) + 1);
        // one can stand in an open wardrobe
        if (o.is("wardrobe") && level.getBlockState(at(o.cell()).above()).is(ModBlocks.CANDLE_WALL.get())) level.setBlock(at(o.cell()).above(), Blocks.AIR.defaultBlockState(), FLAGS);
        Piece chest = ALL.stream().filter(c -> c.is("chest") && c.house() == o.house()).findFirst().orElse(null);
        boolean key = chest != null && RoomPlan.locked(seed, chest) && RoomPlan.key(seed, chest, o);
        if (key) {
            KEYS.add(o.house());
            sound(level, foot(o), SoundEvents.CHAIN_PLACE, 0.6F, 1.6F);
            Act1.say(p, "Ключ! Он от сундука в этом доме.", ChatFormatting.LIGHT_PURPLE);
        }
        int kind = RoomPlan.inside(seed, o);
        if (kind >= 0 && Act1.gain(p, kind)) sound(level, foot(o), ModSounds.act1("take"), 0.9F, 1);
        else if (!key) Act1.say(p, kind >= 0 ? "Карманы полны." : "Тут пусто.", ChatFormatting.GRAY);
    }

    /** Somebody sits in an open wardrobe: nobody sees them there and no light reaches them. */
    static boolean hides(ServerPlayer p) {
        if (land == null || !p.isCrouching()) return false;
        Piece o = AT.get(p.blockPosition());
        return o != null && o.is("wardrobe") && OPEN.contains(o);
    }

    /** For the films: what stands in the house of this number, and where. */
    static Piece piece(int house, String what) {
        return ALL.stream().filter(p -> p.house() == house && p.is(what)).findFirst().orElse(null);
    }

    static Vec3 place(Piece p) {
        return foot(p);
    }

    static BlockPos block(Piece p) {
        return at(p.cell());
    }

    /** A house of this kind with a chest in it, a locked one if there is such. */
    static int house(int kind) {
        int out = kind;
        for (Piece p : ALL) if (p.is("chest") && p.house() % 3 == kind) {
            out = p.house();
            if (RoomPlan.locked(seed, p)) break;
        }
        return out;
    }

    private Rooms() {}
}
