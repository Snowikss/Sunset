package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Knows who is under the ground. The first time a Keeper goes down there, the Core speaks to them alone, inside their head. */
public final class Depths {
    /** This much ground overhead is a mine, not a cellar. */
    private static final int MINE = 10;
    private static final int AROUND = 16;
    /** Seconds each Keeper has been down without a break. */
    private static final Map<UUID, Integer> DOWN = new HashMap<>();

    /**
     * How many blocks of ground are overhead, 0 under the open sky. The land around counts as well, so that the floor of
     * a tall building is not a mine. Works on both sides; {@code map} has to be one that the side knows.
     */
    public static int overhead(Level level, BlockPos at, Heightmap.Types map) {
        if (level.getBrightness(LightLayer.SKY, at) > 0) return 0;
        int[] h = new int[5];
        for (int i = 0; i < 5; i++) {
            int x = at.getX() + (i == 1 ? AROUND : i == 2 ? -AROUND : 0), z = at.getZ() + (i == 3 ? AROUND : i == 4 ? -AROUND : 0);
            h[i] = level.getHeight(map, x, z) - at.getY();
        }
        int here = h[0];
        Arrays.sort(h);
        return Math.max(0, Math.min(here, h[1]));     // one side may be open: a tunnel in the face of a hill
    }

    static void everySecond(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            PlayerRecord r = state.player(id);
            if (r.mineDeep && r.mineFirst) continue;
            BlockPos head = BlockPos.containing(p.getEyePosition());
            if (p.level() != level || p.isSpectator() || p.isDeadOrDying() || overhead(level, head, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES) < MINE) {
                DOWN.remove(id);
                continue;
            }
            int s = DOWN.merge(id, 1, Integer::sum);
            // Nobody listens in the middle of a fight for the Core.
            if (state.phase == Phase.IGNITING || NightEvents.active != NightEvents.Kind.NONE) continue;
            if (!r.mineFirst) {
                if (s < 5) continue;
                r.mineFirst = true;
                DOWN.put(id, -240);          // the second word never comes right after the first
                whisper(p, "mine.first");
            } else if (s > 8 && head.getY() < 0) {
                r.mineDeep = true;
                whisper(p, "mine.deep");
            }
            state.setDirty();
        }
    }

    static void whisper(ServerPlayer p, String key) {
        Voices.say(p.server, Lines.INSTANCE.pick(key), List.of(p), Map.of("name", p.getGameProfile().getName()));
    }

    static void forget(UUID id) {
        DOWN.remove(id);
    }

    /** For a person at the console: hear both words again. */
    public static String again(ServerPlayer p) {
        PlayerRecord r = WorldState.get(p.server).player(p.getUUID());
        r.mineFirst = r.mineDeep = false;
        DOWN.remove(p.getUUID());
        whisper(p, "mine.first");
        return "Depths: the Core speaks; the first descent is counted anew";
    }

    public static String selfTest(ServerLevel level) {
        BlockPos s = level.getSharedSpawnPos();
        int top = Integer.MAX_VALUE;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) top = Math.min(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX() + x * AROUND, s.getZ() + z * AROUND));
        var map = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        int open = overhead(level, new BlockPos(s.getX(), level.getHeight(map, s.getX(), s.getZ()) + 1, s.getZ()), map);
        int down = overhead(level, new BlockPos(s.getX(), top - 40, s.getZ()), map);
        int words = 0, spoken = 0;
        for (String key : List.of("mine.first", "mine.deep")) for (Lines.Line l : Lines.INSTANCE.sequence(key)) {
            words++;
            if (VoiceIndex.find(l.voice(), l.text()) != null) spoken++;
        }
        return "Depths: open sky " + open + ", mine " + (down >= MINE) + ", words " + words + ", recorded " + spoken;
    }

    private Depths() {}
}
