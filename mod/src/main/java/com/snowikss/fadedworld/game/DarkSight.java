package com.snowikss.fadedworld.game;

import net.minecraft.world.entity.player.Player;

/** How well a player gets along with the dark beyond the Wall. What makes the classes different here is known to both sides, see Callings. */
public final class DarkSight {
    private static final float REACH = 6;

    /** How many blocks the player sees through the murk without any light. */
    public static float reach(Player p) {
        float k = Callings.shows(p, Callings.TORCH) ? 2.5F : Callings.is(p, Rays.Branch.SHADOW) ? 1.4F : 1;
        return REACH * (p.hasEffect(com.snowikss.fadedworld.registry.ModEffects.HER_EYES.get()) ? 3 : k);
    }

    /** By how much the bubble of light around what the player carries is larger than usual. */
    public static float bubble(Player p) {
        return Callings.shows(p, Callings.TORCH) ? 1.5F : Callings.is(p, Rays.Branch.LIGHT) ? 1.15F : 1;
    }

    private DarkSight() {}
}
