package com.snowikss.fadedworld.entity;
public class SurveyorEntity { public static final int REST = 0, MEASURE = 1, LISTEN = 2, WRITE = 3, TALK = 4, ACTS = 5; public int act; public int getId() { return 0; } public float amount(int i, float p) { return i == act ? 1 : 0; } }
