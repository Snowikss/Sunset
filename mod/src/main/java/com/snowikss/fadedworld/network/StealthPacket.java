package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Act 1, five times a second while the player is there. notice: 0..1, the one who sees best; mood: 0 calm, 1 somebody wonders, 2 alarm, 3 on guard;
 * toward: where the one who notices stands, degrees of the world, NaN for nobody; budget: 0..1 of the time in the light; hint: what a click would do;
 * raid, raidPart: the line about the raid and its bar; skills: seconds until each of the three, -1 = not learnt;
 * burn: seconds left in this light; task, tx, tz: what to do now and where.
 */
public record StealthPacket(float notice, int mood, int seconds, float toward, float budget, int light, boolean inside, int carried, int most, int stock, int goal, int land, int landGoal, int hall, String hint,
                            int burn, String task, float tx, float tz, String raid, float raidPart, int[] skills) {
    public static void encode(StealthPacket p, FriendlyByteBuf buf) {
        buf.writeFloat(p.notice);
        buf.writeByte(p.mood);
        buf.writeVarInt(p.seconds);
        buf.writeFloat(p.toward);
        buf.writeFloat(p.budget);
        buf.writeByte(p.light);
        buf.writeBoolean(p.inside);
        buf.writeVarInt(p.carried);
        buf.writeVarInt(p.most);
        buf.writeVarInt(p.stock);
        buf.writeVarInt(p.goal);
        buf.writeVarInt(p.land);
        buf.writeVarInt(p.landGoal);
        buf.writeVarInt(p.hall);
        buf.writeUtf(p.hint, 128);
        buf.writeVarInt(p.burn);
        buf.writeUtf(p.task, 128);
        buf.writeFloat(p.tx);
        buf.writeFloat(p.tz);
        buf.writeUtf(p.raid, 128);
        buf.writeFloat(p.raidPart);
        buf.writeVarIntArray(p.skills);
    }

    public static StealthPacket decode(FriendlyByteBuf buf) {
        return new StealthPacket(buf.readFloat(), buf.readByte(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readBoolean(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(128),
                buf.readVarInt(), buf.readUtf(128), buf.readFloat(), buf.readFloat(), buf.readUtf(128), buf.readFloat(), buf.readVarIntArray(8));
    }

    public static void handle(StealthPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.act1.StealthHud.onPacket(p));
    }
}
