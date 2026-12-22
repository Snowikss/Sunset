package com.snowikss.fadedworld.client.ui;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Moves a slot on screen. Slot.x / Slot.y are final, and their obfuscated names differ between dev and the game,
 * so the fields are found once by probing a slot made with known coordinates. Only client-side copies of menus are moved.
 */
@OnlyIn(Dist.CLIENT)
public final class SlotMover {
    private static Field fx, fy;
    private static boolean tried;

    static void place(Slot s, int x, int y) {
        if (!tried) find();
        if (fx == null || fy == null) return;
        try {
            fx.setInt(s, x);
            fy.setInt(s, y);
        } catch (IllegalAccessException ignored) {
        }
    }

    public static boolean works() {
        if (!tried) find();
        return fx != null && fy != null;
    }

    private static void find() {
        tried = true;
        Slot probe = new Slot(new SimpleContainer(1), 0, 31337, 27182);
        for (Field f : Slot.class.getDeclaredFields()) {
            if (f.getType() != int.class || Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                int v = f.getInt(probe);
                if (v == 31337) fx = f;
                if (v == 27182) fy = f;
            } catch (Exception ignored) {
            }
        }
        if (fx != null && fy != null) {
            try {
                fx.setInt(probe, 1);
                if (probe.x != 1) fx = null;
            } catch (Exception e) {
                fx = null;
            }
        }
    }

    private SlotMover() {}
}
