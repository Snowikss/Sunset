package com.snowikss.fadedworld.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** What moves on the houses of the Light's village (tools/models/candlehouses.py, drawn at scale 2): the flame on the candle,
 * the sign over the door, lamps and threads of glass. */
public final class CandleHouse {
    /** The parts have to lie in their rest pose. alarm 0..1: the village is awake, the flames stand high. */
    public static void live(ModelPart root, float t, float alarm) {
        ModelPart house = child(root, "house");
        if (house == null) return;                           // nothing on it moves
        ModelPart candle = child(house, "candle");
        if (candle != null) flame(candle.getChild("wick").getChild("flame"), t, alarm);
        for (int i = 0; i < 8; i++) {
            ModelPart thread = child(house, "thread" + i);
            if (thread == null) break;
            thread.xRot += 0.10F * Mth.sin(t * 0.06F + i * 1.1F);
            thread.zRot += 0.07F * Mth.sin(t * 0.05F + i * 0.7F);
            thread.getChild("glass" + i).yRot += t * 0.02F * (i % 2 == 0 ? 1 : -1);
        }
        ModelPart turn = child(house, "turn");
        if (turn != null) turn.yRot += t * 0.035F;             // the lamp of a beacon looks round
        for (int i = 0; i < 3; i++) {                          // the hoops round the heart of the village
            ModelPart halo = child(house, "halo" + i);
            if (halo == null) break;
            halo.yRot += t * (i == 0 ? 0.016F : i == 1 ? -0.024F : 0.035F) * (1 + alarm);
            halo.xRot += 0.12F * Mth.sin(t * 0.021F + i * 2);
        }
        for (int i = 0; i < 8; i++) {
            ModelPart cloth = child(house, "cloth" + i), bee = child(house, "bee" + i);
            if (cloth != null) {                               // washing on the line
                cloth.xRot += 0.16F + 0.15F * Mth.sin(t * 0.07F - i * 0.9F) + 0.05F * Mth.sin(t * 0.19F + i);
                cloth.yRot += 0.05F * Mth.sin(t * 0.09F + i);
            }
            if (bee != null) {
                bee.yRot += t * (0.09F + 0.02F * i) * (i % 2 == 0 ? 1 : -1);
                bee.y += 1.3F * Mth.sin(t * 0.13F + i * 2.1F);
            }
        }
        root.getAllParts().forEach(p -> {
            ModelPart sign = child(p, "sign"), lamp = child(p, "lamp_door"), vane = child(p, "vane");
            for (int i = 0; i < 8; i++) {
                ModelPart hang = child(p, "hang" + i);
                if (hang != null) { hang.xRot += 0.08F * Mth.sin(t * 0.075F + i * 1.3F); hang.zRot += 0.08F * Mth.sin(t * 0.06F + i * 0.8F); }
            }
            if (sign != null) sign.zRot += 0.10F * Mth.sin(t * 0.07F) + 0.04F * Mth.sin(t * 0.16F + 1);
            if (lamp != null) { lamp.xRot += 0.07F * Mth.sin(t * 0.08F + 2); lamp.zRot += 0.05F * Mth.sin(t * 0.065F); }
            if (vane != null) vane.yRot += 0.5F * Mth.sin(t * 0.018F) + 0.12F * Mth.sin(t * 0.07F);
        });
    }

    public static void flame(ModelPart flame, float t, float alarm) {
        float flick = 0.05F * Mth.sin(t * 0.45F) + 0.05F * Mth.sin(t * 0.77F + 2);
        ModelPart mid = flame.getChild("flame_mid"), tip = mid.getChild("flame_tip");
        flame.yScale = 1 + flick + 0.8F * alarm;
        flame.xScale = flame.zScale = 1 - 0.5F * flick + 0.25F * alarm;
        flame.zRot += 0.06F * Mth.sin(t * 0.13F);
        flame.xRot += 0.05F * Mth.sin(t * 0.10F + 1);
        mid.zRot += 0.12F * Mth.sin(t * 0.19F - 0.8F);
        mid.xRot += 0.07F * Mth.sin(t * 0.16F);
        tip.zRot += 0.18F * Mth.sin(t * 0.26F - 1.6F);
    }

    private static ModelPart child(ModelPart p, String name) {
        return p.hasChild(name) ? p.getChild(name) : null;
    }

    private CandleHouse() {}
}
