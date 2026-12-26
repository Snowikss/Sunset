package com.snowikss.fadedworld.entity;
public class UmbraEntity { public static final int REST = 0, GIVE = 1, LISTEN = 2; public int act; public int getId() { return 0; } public float amount(int i, float p) { return i == act ? 1 : 0; } public float gone(float p) { return 0; } }
