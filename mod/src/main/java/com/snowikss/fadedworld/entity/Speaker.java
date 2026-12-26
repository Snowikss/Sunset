package com.snowikss.fadedworld.entity;

import net.minecraft.world.item.ItemStack;

/** An entity whose words are drawn over its head and who may wait for one of two answers. See client/Speech and client/Choices. */
public interface Speaker {
    /** What it says now, empty if nothing. */
    String speech();

    /** Which question it asks, 0 for none: a row of Choices.SIGN and Choices.WORD. */
    int choice();

    /** One of the two answers was given. */
    default void answer(net.minecraft.server.level.ServerPlayer p, boolean first) {}

    /** A thing shown over the head: the words are drawn above it. */
    default ItemStack icon() {
        return ItemStack.EMPTY;
    }
}
