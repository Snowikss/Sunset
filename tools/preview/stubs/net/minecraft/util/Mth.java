package net.minecraft.util;
public class Mth {
    public static final float HALF_PI = (float) (Math.PI / 2);
    public static final float PI = (float) Math.PI, TWO_PI = PI * 2, DEG_TO_RAD = PI / 180;
    public static float sqrt(float a) { return (float) Math.sqrt(a); }
    public static float sin(float a) { return (float) Math.sin(a); }
    public static float cos(float a) { return (float) Math.cos(a); }
    public static int floor(float a) { return (int) Math.floor(a); }
    public static float lerp(float k, float a, float b) { return a + k * (b - a); }
    public static float wrapDegrees(float v) { v %= 360; return v >= 180 ? v - 360 : v < -180 ? v + 360 : v; }
    public static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
}
