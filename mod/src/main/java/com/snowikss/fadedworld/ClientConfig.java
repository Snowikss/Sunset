package com.snowikss.fadedworld;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-player settings: config/fadedworld-client.toml. Everything here can be switched off on a weak computer. */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue MUSIC;
    public static final ForgeConfigSpec.BooleanValue AMBIENT_SOUNDS;
    public static final ForgeConfigSpec.BooleanValue SKY;
    public static final ForgeConfigSpec.BooleanValue GLOW;
    public static final ForgeConfigSpec.BooleanValue PARTNER_THREAD;
    public static final ForgeConfigSpec.BooleanValue WORLD_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue COMPASS;
    public static final ForgeConfigSpec.BooleanValue WALL_DETAIL;
    public static final ForgeConfigSpec.BooleanValue SOFT_SCARES;
    public static final ForgeConfigSpec.BooleanValue WARNED;
    public static final ForgeConfigSpec.DoubleValue DARK_OUTSIDE;
    public static final ForgeConfigSpec.DoubleValue PARTICLE_AMOUNT;
    public static final ForgeConfigSpec.DoubleValue SCREEN_SHAKE;
    public static final ForgeConfigSpec.DoubleValue SCREEN_TINT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("sound");
        MUSIC = b.comment("The modpack's own music instead of the vanilla one (volume: the Music slider).").define("music", true);
        AMBIENT_SOUNDS = b.comment("Wind, night grass, birds and the voice of the Darkness (volume: the Ambient slider).").define("ambientSounds", true);
        b.pop();
        b.push("visuals");
        SKY = b.comment("Smoky sky by day, dark sky beyond the Wall, northern lights and falling stars above the light.").define("sky", true);
        GLOW = b.comment("Glow and rays of light around the Core.").define("glow", true);
        PARTNER_THREAD = b.comment("Thread of light between partners: for a few seconds when you meet, and beyond the Wall when you drift apart.").define("partnerThread", true);
        WORLD_PARTICLES = b.comment("Fireflies, falling leaves, pollen and morning mist.").define("worldParticles", true);
        COMPASS = b.comment("Compass left of the hotbar (also a button on the quest screen).").define("compass", true);
        WALL_DETAIL = b.comment("Moving smoke on the Wall of Darkness when you stand near it. Off: a plain dark curtain.").define("wallDetail", true);
        DARK_OUTSIDE = b.comment("How dark it is beyond the Wall, where there is no sun. 1 is full darkness, 0 leaves the land as bright as inside.").defineInRange("darkOutside", 1.0, 0.0, 1.0);
        PARTICLE_AMOUNT = b.comment("Amount of the mod's ambient particles: 0.5 is half, 0 is none.").defineInRange("particleAmount", 1.0, 0.0, 2.0);
        SCREEN_SHAKE = b.comment("Camera shake strength. 0 turns it off.").defineInRange("screenShake", 1.0, 0.0, 2.0);
        SOFT_SCARES = b.comment("Softer jump scares: no face on the whole screen and a much quieter sound. Also a button on the warning of the main menu.").define("softScares", false);
        WARNED = b.comment("The warning about scary things has been shown.").define("warned", false);
        SCREEN_TINT = b.comment("Strength of screen flashes, vignette and tint. 0 turns them off (photosensitivity).").defineInRange("screenTint", 1.0, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    private ClientConfig() {}
}
