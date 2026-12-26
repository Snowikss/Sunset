package com.snowikss.fadedworld.entity;

public class KnockerEntity {
    public float lean, knock;
    public boolean lit = true;
    public boolean lampLit() { return lit; }
    public float leanAmount(float p) { return lean; }
    public float knockAmount(float p) { return knock; }
    public int getId() { return 0; }
}
