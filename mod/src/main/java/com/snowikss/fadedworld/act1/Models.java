package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The big drawn things of the Darkness's land: one block that carries the look high above, and unseen walls where the thing is solid (houses/NAME.txt). */
final class Models {
    private static final Map<Integer, Set<Spot>> SOLID = new HashMap<>();

    private static Set<Spot> solid(int kind) {
        return SOLID.computeIfAbsent(kind, k -> {
            Set<Spot> out = new HashSet<>();
            String file = "/assets/fadedworld/houses/" + CandleHouseBlock.NAMES[k] + ".txt";
            try (InputStream in = Models.class.getResourceAsStream(file)) {
                if (in == null) throw new IOException("no " + file);
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                    String[] n = line.trim().split("\\s+");
                    if (n.length == 3) out.add(new Spot(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2])));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return out;
        });
    }

    /** Its front looks north as it was made. */
    private static Spot turned(Spot s, Spot at, Direction front) {
        int x = s.x(), z = s.z();
        return switch (front) {
            case SOUTH -> new Spot(at.x() - x, at.y() + s.y(), at.z() - z);
            case EAST -> new Spot(at.x() - z, at.y() + s.y(), at.z() + x);
            case WEST -> new Spot(at.x() + z, at.y() + s.y(), at.z() - x);
            default -> new Spot(at.x() + x, at.y() + s.y(), at.z() + z);
        };
    }

    private static BlockPos pos(Spot s) {
        return new BlockPos(s.x(), 64 + s.y(), s.z());
    }

    /** Puts it there in place of what may stand there (`was`, -1 = nothing). `at`: the middle of its foot. */
    static void place(ServerLevel level, int kind, int was, Spot at, Direction front) {
        Set<Spot> now = new HashSet<>();
        for (Spot s : solid(kind)) now.add(turned(s, at, front));
        if (was >= 0) for (Spot s : solid(was)) {
            Spot t = turned(s, at, front);
            if (!now.contains(t) && level.getBlockState(pos(t)).is(ModBlocks.CANDLE_WALL.get())) level.setBlock(pos(t), Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        BlockState wall = ModBlocks.CANDLE_WALL.get().defaultBlockState();
        for (Spot s : now) if (level.getBlockState(pos(s)) != wall) level.setBlock(pos(s), wall, 2 | 16);
        level.setBlock(pos(at).above(CandleHouseBlock.height(kind)), Act1.thing(kind).setValue(CandleHouseBlock.FACING, front).setValue(CandleHouseBlock.LIT, kind == CandleHouseBlock.BEACON || kind == CandleHouseBlock.DUSK_LAMP), 2 | 16);
    }

    /** Whether this block belongs to the thing that stands there. */
    static boolean part(int kind, Spot at, Direction front, BlockPos p) {
        for (Spot s : solid(kind)) if (pos(turned(s, at, front)).equals(p)) return true;
        return false;
    }

    private Models() {}
}
