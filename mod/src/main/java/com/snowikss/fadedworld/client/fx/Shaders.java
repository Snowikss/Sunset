package com.snowikss.fadedworld.client.fx;

import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/** Asks Oculus whether a shader pack is on. Shader packs brighten dark colours, so ours have to be darker for them. */
public final class Shaders {
    private static Object api;
    private static Method inUse, sunPath;
    private static boolean on;
    private static long checked;

    static {
        if (ModList.get().isLoaded("oculus")) {
            try {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = c.getMethod("getInstance").invoke(null);
                inUse = c.getMethod("isShaderPackInUse");
                sunPath = c.getMethod("getSunPathRotation");
            } catch (ReflectiveOperationException | LinkageError e) {
                com.snowikss.fadedworld.FadedWorld.LOGGER.warn("Oculus is here, but its API is not", e);
            }
        }
    }

    public static boolean on() {
        long now = System.currentTimeMillis();
        if (inUse != null && now - checked > 500) {
            checked = now;
            try {
                on = (Boolean) inUse.invoke(api);
            } catch (ReflectiveOperationException e) {
                inUse = null;
                on = false;
            }
        }
        return on;
    }

    /** How far the shader pack tilts the path of the sun, in degrees; NaN when it is unknown. */
    public static float sunPath() {
        try {
            return sunPath == null ? Float.NaN : (Float) sunPath.invoke(api);
        } catch (ReflectiveOperationException e) {
            sunPath = null;
            return Float.NaN;
        }
    }

    /** Multiplier for the dark colours of the sky, the fog and the Wall. */
    public static float dark() {
        return on() ? 0.3F : 1;
    }

    private Shaders() {}
}
