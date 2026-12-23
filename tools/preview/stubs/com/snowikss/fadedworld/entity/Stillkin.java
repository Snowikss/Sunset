package com.snowikss.fadedworld.entity;
public class Stillkin { public static final int CALM = 0, TEND = 1, HIDE = 2, BOW = 3; public int pose; public int getId() { return 0; } public float pose(int which, float partial) { return which == pose ? 1 : 0; } }
