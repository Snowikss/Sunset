package com.snowikss.fadedworld.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A one-time effect: a ring of light, a shake of the camera, a tint of the screen. */
public record FxPacket(Kind kind, BlockPos pos, float strength) {
    public enum Kind {
        /** Ring of light running outward to `strength` blocks, a warm flash and a shake. */
        LIGHT_WAVE,
        /** Small ring of light around the block. */
        LIGHT_RING,
        /** Dark ring, violet tint of the screen and a shake. */
        DARK_WAVE,
        /** Red-violet pulse: the Core is hurt. */
        HURT,
        /** Shake only, weaker with distance. */
        RUMBLE,
        /** Something has noticed the player: all music and ambience stop at once for {@code strength} seconds. */
        HUSH,
        /** The Wall moves at this place for {@code strength} seconds: somebody is about to step out of it. */
        WALL_STIR,
        /** The timer of an ignition is over: for {@code strength} ticks the Core gathers strength, then comes the LIGHT_WAVE. */
        CHARGE,
        /** A moment of silence, a face over the whole screen ({@code strength}: which way it comes), black, and then the breath comes back. */
        FRIGHT,
        /** A voice says to turn round, in words number {@code strength}; it gets darker until it is too late. */
        WARN,
        /** The dark of the warning goes, {@code strength} times faster than slowly. */
        CALM
    }

    public static void encode(FxPacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.kind);
        buf.writeBlockPos(p.pos);
        buf.writeFloat(p.strength);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readEnum(Kind.class), buf.readBlockPos(), buf.readFloat());
    }

    public static void handle(FxPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.fx.ScreenFx.onFx(p));
    }
}
