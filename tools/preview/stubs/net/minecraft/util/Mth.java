package net.minecraft.util;
public class Mth {
    public static final float PI = (float) Math.PI, DEG_TO_RAD = PI / 180;
    public static float sin(float a) { return (float) Math.sin(a); }
    public static float cos(float a) { return (float) Math.cos(a); }
    public static float lerp(float k, float a, float b) { return a + k * (b - a); }
}
