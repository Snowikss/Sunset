package net.minecraft.client.model;
public abstract class EntityModel<T> { public float attackTime; public void prepareMobModel(T e, float a, float b, float c) {} public abstract void setupAnim(T e, float a, float b, float c, float d, float f); }
