package com.snowikss.fadedworld.game;

import net.minecraft.world.entity.player.Player;

/** How well a player gets along with the dark beyond the Wall. The same for everybody so far; what makes players different belongs here. */
public final class DarkSight {
    private static final float REACH = 6;

    /** How many blocks the player sees through the murk without any light. */
    public static float reach(Player p) {
        return p.hasEffect(com.snowikss.fadedworld.registry.ModEffects.HER_EYES.get()) ? REACH * 3 : REACH;
    }

    /** By how much the bubble of light around what the player carries is larger than usual. */
    public static float bubble(Player p) {
        return 1;
    }

    private DarkSight() {}
}
