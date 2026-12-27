package com.snowikss.fadedworld.entity;
public class FaunaEntity { public static final String[] NAME = {"woolback", "stout", "strider", "palehorn", "burrower"}; public float graze; public int getId() { return 0; } public boolean onGround() { return true; } public boolean isShorn() { return false; } public float grazeAmount(float p) { return graze; } }
