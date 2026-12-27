package com.snowikss.fadedworld;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Server config: lives in world/serverconfig/fadedworld-server.toml (defaults from defaultconfigs/). All numbers are first guesses. */
public final class Config {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue MIN_PLAYERS_TO_START;
    public static final ForgeConfigSpec.IntValue START_COUNTDOWN_SECONDS;
    public static final ForgeConfigSpec.BooleanValue PRELUDE;
    public static final ForgeConfigSpec.IntValue QUESTION_WINDOW_SECONDS;

    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> STAGE_RADII;
    public static final ForgeConfigSpec.DoubleValue BASE_COST;
    public static final ForgeConfigSpec.DoubleValue COST_GROWTH;
    public static final ForgeConfigSpec.DoubleValue SAFE_ZONE_FRACTION;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> KEY_STAGES;
    public static final ForgeConfigSpec.IntValue CITADEL_STAGE;
    public static final ForgeConfigSpec.DoubleValue DEED_COST;
    public static final ForgeConfigSpec.DoubleValue KEY_SAFE_BONUS;
    public static final ForgeConfigSpec.IntValue KEY_SITE_BEYOND;
    public static final ForgeConfigSpec.ConfigValue<String> DISCORD_WEBHOOK;
    public static final ForgeConfigSpec.BooleanValue DISCORD_IGNITION;
    public static final ForgeConfigSpec.BooleanValue DISCORD_SEALS;
    public static final ForgeConfigSpec.BooleanValue DISCORD_FALLS;
    public static final ForgeConfigSpec.IntValue RETURN_BONUS_DAYS;
    public static final ForgeConfigSpec.DoubleValue RETURN_BONUS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> IGNITION_MINUTES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> IGNITION_PLAYER_SCALE;
    public static final ForgeConfigSpec.DoubleValue BORDER_GROWTH_PER_TICK;

    public static final ForgeConfigSpec.IntValue ACTIVE_DAYS;
    public static final ForgeConfigSpec.DoubleValue MIN_SHARE_OF_EQUAL;
    public static final ForgeConfigSpec.DoubleValue COVER_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue SOLO_SEAL_HOURS;
    public static final ForgeConfigSpec.DoubleValue HUNGER_PER_REPEAT;
    public static final ForgeConfigSpec.DoubleValue FAMILIAR_TASK_CHANCE;
    public static final ForgeConfigSpec.DoubleValue SPECIAL_EMBER_VALUE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> TASK_POOL;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> TRADES;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DARKNESS_DENSITY;
    public static final ForgeConfigSpec.IntValue DARKNESS_CHUNKS_PER_TICK;
    public static final ForgeConfigSpec.DoubleValue CLEANSE_EMBER_CHANCE;

    public static final ForgeConfigSpec.DoubleValue FEAR_LEVEL;
    public static final ForgeConfigSpec.BooleanValue AMBUSHES;
    public static final ForgeConfigSpec.BooleanValue DARKNESS_LEARNS;
    public static final ForgeConfigSpec.BooleanValue NIGHT_EVENTS;
    public static final ForgeConfigSpec.DoubleValue HAPPENING_MINUTES;
    public static final ForgeConfigSpec.DoubleValue TALE_MINUTES;
    public static final ForgeConfigSpec.BooleanValue IGNITION_MEMORY;
    public static final ForgeConfigSpec.BooleanValue CITADELS;
    public static final ForgeConfigSpec.BooleanValue FINALE;
    public static final ForgeConfigSpec.BooleanValue HOLDS;
    public static final ForgeConfigSpec.BooleanValue FALSE_LIGHTS;
    public static final ForgeConfigSpec.BooleanValue QUIET;
    public static final ForgeConfigSpec.BooleanValue BLIGHT;
    public static final ForgeConfigSpec.BooleanValue CORE_LIFE;
    public static final ForgeConfigSpec.BooleanValue LIFE_HUNT;
    public static final ForgeConfigSpec.BooleanValue LIFE_MISCHIEF;
    public static final ForgeConfigSpec.IntValue TENSION_THRESHOLD;
    public static final ForgeConfigSpec.IntValue FEAR_COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue WAVE_INTERVAL_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> WAVE_PLAYER_SCALE;
    public static final ForgeConfigSpec.IntValue IGNITION_KILL_SECONDS;
    public static final ForgeConfigSpec.DoubleValue IGNITION_KILL_CAP;
    public static final ForgeConfigSpec.IntValue IGNITION_CHARGE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue IGNITION_FUEL_CAP;
    public static final ForgeConfigSpec.BooleanValue WALL_SHADOWS;
    public static final ForgeConfigSpec.IntValue WALL_SHADOWS_CAP;
    public static final ForgeConfigSpec.IntValue WALL_SHADOWS_NIGHT;
    public static final ForgeConfigSpec.IntValue WALL_SHADOWS_DAY;

    public static final ForgeConfigSpec.BooleanValue WILD_SHADOWS;
    public static final ForgeConfigSpec.IntValue WILD_SHADOWS_NIGHT;
    public static final ForgeConfigSpec.IntValue WILD_SHADOWS_DAY;
    public static final ForgeConfigSpec.IntValue MINE_GUEST;
    public static final ForgeConfigSpec.DoubleValue COMPANY_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue FOE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue BOSS_LIFE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("start");
        MIN_PLAYERS_TO_START = b.comment("How many online players must be ready before the opening scene starts by itself. Admins can always use /core start.")
                .defineInRange("minPlayersToStart", 2, 1, 16);
        START_COUNTDOWN_SECONDS = b.defineInRange("countdownSeconds", 3, 0, 120);
        PRELUDE = b.comment("New worlds start on the nine blocks around the Core, in Darkness; the circle opens in the opening scene.")
                .define("prelude", true);
        QUESTION_WINDOW_SECONDS = b.comment("How long the Core waits for questions before the first evening begins.")
                .defineInRange("questionWindowSeconds", 90, 10, 1200);
        b.pop();

        b.push("ignition");
        STAGE_RADII = b.comment("Light radius after each ignition of chapter 1. The first value is the starting circle.")
                .defineList("stageRadii", List.of(18, 32, 48, 80, 128), o -> o instanceof Integer i && i > 0);
        BASE_COST = b.comment("Points needed for the first ignition with 2 active players.")
                .defineInRange("baseCost", 200.0, 1.0, 1.0E12);
        COST_GROWTH = b.comment("Each next ignition costs this many times more (12 levels at 1.25 = about x15).")
                .defineInRange("costGrowth", 1.25, 1.0, 10.0);
        SAFE_ZONE_FRACTION = b.comment("Safe zone around the Core as a share of the light radius. Darkness never grows inside it.")
                .defineInRange("safeZoneFraction", 0.6, 0.0, 1.0);
        IGNITION_MINUTES = b.comment("Real-time minutes of each ignition (one value per stage, last one repeats).")
                .defineList("ignitionMinutes", List.of(20, 25, 30, 40), o -> o instanceof Integer i && i >= 0);
        IGNITION_PLAYER_SCALE = b.comment("Ignition time multiplier by active players (1, 2, 3, 4+...; last one repeats). Fixed when the ignition starts.")
                .defineList("ignitionPlayerScale", List.of(0.5, 0.75, 0.9, 1.0), o -> o instanceof Double d && d > 0 && d <= 10);
        BORDER_GROWTH_PER_TICK = b.comment("How fast the border wave moves outward after an ignition, blocks per tick.")
                .defineInRange("borderGrowthPerTick", 0.15, 0.01, 10.0);
        b.pop();

        b.push("keys");
        KEY_STAGES = b.comment("Before these ignitions (counted from 0) the Core needs a Core Key. Found in Darkness or forged by hand.")
                .defineList("keyStages", List.of(2, 5, 8), o -> o instanceof Integer i && i >= 0);
        CITADEL_STAGE = b.comment("Before this ignition (counted from 0) one Citadel must have been retaken. -1 turns it off.")
                .defineInRange("citadelStage", 3, -1, 100);
        DEED_COST = b.comment("An ignition that asks for a deed in the Darkness (a Key or a Citadel) costs this share of its sparks.")
                .defineInRange("deedCostShare", 0.5, 0.05, 1.0);
        KEY_SAFE_BONUS = b.comment("Each inserted Key widens the safe zone by this share of the light radius (capped at 0.9).")
                .defineInRange("safeZoneBonusPerKey", 0.1, 0.0, 1.0);
        KEY_SITE_BEYOND = b.comment("How far beyond the edge of the light the Key site lies (blocks, halved when playing alone).")
                .defineInRange("siteBeyondLight", 22, 4, 500);
        b.pop();

        b.push("discord");
        DISCORD_WEBHOOK = b.comment("Discord webhook URL for server notices (empty = off). Channel settings > Integrations > Webhooks.")
                .define("webhookUrl", "");
        DISCORD_IGNITION = b.define("notifyIgnition", true);
        DISCORD_SEALS = b.define("notifySealsNeeded", true);
        DISCORD_FALLS = b.define("notifyFalls", true);
        b.pop();

        b.push("sharing");
        RETURN_BONUS_DAYS = b.comment("A player away this many days gets the return bonus for an hour.")
                .defineInRange("returnBonusDays", 2, 1, 60);
        RETURN_BONUS = b.comment("Multiplier on that player's contributions during the return bonus.")
                .defineInRange("returnBonus", 1.5, 1.0, 10.0);
        ACTIVE_DAYS = b.comment("A player counts as active if they were online within this many days.")
                .defineInRange("activeDays", 3, 1, 60);
        MIN_SHARE_OF_EQUAL = b.comment("Personal task size as a fraction of an equal share of the ignition cost.")
                .defineInRange("minShareOfEqual", 0.6, 0.05, 1.0);
        COVER_MULTIPLIER = b.comment("Covering a partner's task costs this many times more items.")
                .defineInRange("coverMultiplier", 1.5, 1.0, 10.0);
        SOLO_SEAL_HOURS = b.comment("After this many hours since the first seal, one seal is enough.")
                .defineInRange("soloSealHours", 24, 0, 720);
        HUNGER_PER_REPEAT = b.comment("Each repeated free contribution of the same item gives this much less (0.1 = -10%).")
                .defineInRange("hungerPerRepeat", 0.1, 0.0, 0.9);
        FAMILIAR_TASK_CHANCE = b.comment("Chance that a task uses what the player already does (by their statistics).")
                .defineInRange("familiarTaskChance", 0.66, 0.0, 1.0);
        SPECIAL_EMBER_VALUE = b.comment("Points per Smoldering Ember. Embers do not count toward the personal cap.")
                .defineInRange("emberValue", 6.0, 0.0, 1.0E6);
        TASK_POOL = b.comment("Chapter 1 task pool: id_or_#tag | points per item | category | name for subtitles (genitive)")
                .defineList("taskPool", List.of(
                        "minecraft:cobblestone|1|stone|булыжника",
                        "#minecraft:logs|4|wood|брёвен",
                        "#minecraft:planks|1|wood|досок",
                        "minecraft:stick|0.5|wood|палок",
                        "minecraft:dirt|0.5|earth|земли",
                        "#minecraft:saplings|3|wood|саженцев",
                        "minecraft:wheat_seeds|1|food|семян",
                        "minecraft:apple|5|food|яблок",
                        "minecraft:flint|3|stone|кремня",
                        "minecraft:coal|5|ore|угля",
                        "minecraft:charcoal|5|ore|древесного угля",
                        "minecraft:torch|2|light|факелов",
                        "minecraft:raw_iron|12|ore|сырого железа",
                        "minecraft:rotten_flesh|2|dark|гнилой плоти",
                        "minecraft:bone|3|dark|костей"
                ), o -> o instanceof String s && s.split("\\|").length == 4);
        b.pop();

        b.push("trades");
        TRADES = b.comment("Barter at the Core: tab | payment id (or several, comma separated) | count | goods id | count | times a day per player | ignitions needed")
                .defineList("offers", List.of(
                        "Еда|minecraft:cobblestone,minecraft:cobbled_deepslate|16|fadedworld:ash_loaf|2|6|0",
                        "Еда|minecraft:cobblestone,minecraft:cobbled_deepslate|12|fadedworld:ember_fruit|2|4|0",
                        "Еда|minecraft:coal|4|fadedworld:baked_roots|2|4|0",
                        "Еда|minecraft:coal|8|fadedworld:hearth_stew|2|3|0",
                        "Еда|minecraft:coal|6|fadedworld:smoked_meat|2|3|1",
                        "Еда|minecraft:raw_iron,minecraft:iron_ingot|3|fadedworld:sun_comb|3|2|2",
                        "Посадки|minecraft:cobblestone,minecraft:cobbled_deepslate|12|minecraft:oak_sapling|1|3|0",
                        "Посадки|minecraft:cobblestone,minecraft:cobbled_deepslate|12|minecraft:birch_sapling|1|3|0",
                        "Посадки|minecraft:cobblestone,minecraft:cobbled_deepslate|12|minecraft:spruce_sapling|1|3|0",
                        "Посадки|minecraft:cobblestone,minecraft:cobbled_deepslate|8|minecraft:wheat_seeds|3|4|0",
                        "Посадки|minecraft:coal|4|minecraft:carrot|1|2|0",
                        "Посадки|minecraft:coal|4|minecraft:potato|1|2|0",
                        "Посадки|minecraft:coal|4|minecraft:sugar_cane|2|2|0",
                        "Посадки|minecraft:coal|4|minecraft:bone_meal|3|4|0",
                        "Припасы|minecraft:cobblestone,minecraft:cobbled_deepslate|8|minecraft:oak_log|1|16|0",
                        "Припасы|minecraft:coal|4|minecraft:spruce_log|3|4|0",
                        "Припасы|minecraft:raw_iron,minecraft:iron_ingot|4|minecraft:water_bucket|1|1|0",
                        "Припасы|minecraft:coal|4|minecraft:white_wool|1|6|0",
                        "Припасы|minecraft:coal|4|minecraft:string|2|4|0",
                        "Припасы|minecraft:cobblestone,minecraft:cobbled_deepslate|8|minecraft:sand|4|8|0",
                        "Припасы|minecraft:cobblestone,minecraft:cobbled_deepslate|8|minecraft:clay_ball|4|4|0",
                        "Припасы|minecraft:raw_iron,minecraft:iron_ingot|2|minecraft:leather|3|3|1",
                        "Живность|minecraft:raw_iron,minecraft:iron_ingot|3|minecraft:chicken_spawn_egg|1|1|0",
                        "Живность|minecraft:raw_iron,minecraft:iron_ingot|6|minecraft:cow_spawn_egg|1|1|0",
                        "Живность|minecraft:raw_iron,minecraft:iron_ingot|6|minecraft:sheep_spawn_egg|1|1|0",
                        "Живность|minecraft:raw_iron,minecraft:iron_ingot|5|minecraft:pig_spawn_egg|1|1|0"
                ), o -> o instanceof String s && s.split("\\|").length == 7);
        b.pop();

        b.push("darkness");
        DARKNESS_DENSITY = b.comment("Share of surface blocks turned into Darkness, by distance from the Core: radius:fraction, ascending.")
                .defineList("density", List.of("20:0.0", "40:0.04", "64:0.10", "128:0.18", "256:0.30", "448:0.45", "704:0.60", "1024:0.80"),
                        o -> o instanceof String s && s.contains(":"));
        DARKNESS_CHUNKS_PER_TICK = b.defineInRange("chunksPerTick", 2, 1, 32);
        CLEANSE_EMBER_CHANCE = b.comment("Chance that cleansing a Darkness block with a torch or lantern drops a Smoldering Ember.")
                .defineInRange("cleanseEmberChance", 0.3, 0.0, 1.0);
        b.pop();

        b.push("fear");
        AMBUSHES = b.comment("Ambushes in caves and ruins beyond the safe zone (always with a warning).").define("ambushes", true);
        DARKNESS_LEARNS = b.comment("The Darkness adapts to repeated habits (and forgets when they change).").define("darknessLearns", true);
        NIGHT_EVENTS = b.comment("Night events (at most one per night, only while someone is online).").define("nightEvents", true);
        HAPPENING_MINUTES = b.comment("Small events by day and night: about one per this many minutes while someone is online. 0 turns them off.")
                .defineInRange("smallEventMinutes", 30.0, 0.0, 600.0);
        TALE_MINUTES = b.comment("A long story in several parts begins about this many minutes of play after the previous one. 0 turns it off.")
                .defineInRange("longStoryMinutes", 70.0, 0.0, 6000.0);
        IGNITION_MEMORY = b.comment("There is something to do while the Core is being rekindled. Never needed for the ignition itself.").define("ignitionStory", true);
        CITADELS = b.comment("Darkness Citadels in the world beyond the Wall.").define("citadels", true);
        FINALE = b.comment("The Epoch ends with a door beside the Core. Off: it ends with the last deed.").define("finale", true);
        HOLDS = b.comment("Places beyond the Wall that can be held against the shadows for a reward.").define("holds", true);
        FALSE_LIGHTS = b.comment("Lures in the Darkness at night.").define("falseLights", true);
        QUIET = b.comment("There is more beyond the Wall than enemies.").define("quietPlace", true);
        BLIGHT = b.comment("The land beyond the Wall is sick and heals when the light grows over it.").define("sickLand", true);
        FEAR_LEVEL = b.comment("Fear multiplier. 0 turns the fear director off, 1 is normal, 2 is twice as often.")
                .defineInRange("fearLevel", 1.0, 0.0, 5.0);
        TENSION_THRESHOLD = b.comment("Tension needed for an encounter (grows ~1 per second near the edge of the light).")
                .defineInRange("tensionThreshold", 150, 10, 100000);
        FEAR_COOLDOWN_SECONDS = b.comment("Calm time after an encounter.")
                .defineInRange("cooldownSeconds", 420, 0, 100000);
        WAVE_INTERVAL_SECONDS = b.comment("During an ignition, a shadow wave comes this often (while someone is online).")
                .defineInRange("waveEverySeconds", 95, 10, 100000);
        WAVE_PLAYER_SCALE = b.comment("Wave interval multiplier by Keepers online (1, 2, 3, 4+; last repeats). Below 1 = waves come more often.")
                .defineList("waveScaleByKeepers", List.of(1.0, 0.78, 0.7, 0.65), o -> o instanceof Double d && d > 0.1 && d <= 10);
        IGNITION_KILL_SECONDS = b.comment("Each shadow killed near the Core during an ignition cuts this many seconds off the timer.")
                .defineInRange("ignitionKillSeconds", 3, 0, 600);
        IGNITION_KILL_CAP = b.comment("Kills can cut at most this share of the ignition time.")
                .defineInRange("ignitionKillCap", 0.33, 0.0, 0.9);
        IGNITION_FUEL_CAP = b.comment("Coal, embers and Light shards given to the Core during an ignition shorten it by at most this share. 0 turns it off.")
                .defineInRange("ignitionFuelCap", 0.25, 0.0, 0.9);
        IGNITION_CHARGE_SECONDS = b.comment("When the timer ends, the closing scene goes on this long before the flash.")
                .defineInRange("ignitionSceneSeconds", 12, 0, 60);
        WALL_SHADOWS = b.comment("Shadows step out of the Wall by themselves, without an event. They keep out of the safe zone.").define("wallShadows", true);
        WALL_SHADOWS_CAP = b.comment("None come while this many shadows of any kind are already near the player.")
                .defineInRange("wallShadowsMost", 3, 1, 16);
        WALL_SHADOWS_NIGHT = b.comment("Average seconds between them at night. Alone it takes a quarter longer.")
                .defineInRange("wallShadowsNightEvery", 85, 10, 100000);
        WALL_SHADOWS_DAY = b.comment("The same by day (then only those that watch and never attack).")
                .defineInRange("wallShadowsDayEvery", 360, 10, 100000);
        WILD_SHADOWS = b.comment("Shadows find those who walk beyond the Wall, day and night.").define("wildShadows", true);
        WILD_SHADOWS_NIGHT = b.comment("Average seconds between them out there at night. Alone it takes a quarter longer.")
                .defineInRange("wildShadowsNightEvery", 65, 10, 100000);
        WILD_SHADOWS_DAY = b.comment("The same by day.").defineInRange("wildShadowsDayEvery", 120, 10, 100000);
        COMPANY_STRENGTH = b.comment("With two Keepers or more: how many shadows come to every fight, against the usual number. Alone it changes nothing.")
                .defineInRange("companyStrength", 1.0, 0.25, 4.0);
        FOE_DAMAGE = b.comment("How hard every foe hits, against the usual blow.").defineInRange("foeDamage", 1.0, 0.1, 5.0);
        BOSS_LIFE = b.comment("How much life the great ones have, against the usual: the beasts of the halls, the guardian of a Citadel, the last one.")
                .defineInRange("bossLife", 1.0, 0.1, 5.0);
        MINE_GUEST = b.comment("Minutes spent deep underground between two meetings that frighten and take half a heart at most, never the last one. 0 turns them off.")
                .defineInRange("mineGuestMinutes", 12, 0, 1000);
        b.pop();

        b.push("life");
        CORE_LIFE = b.comment("The growing Core brings life back around it. Only for company, does not change the balance.").define("coreLife", true);
        LIFE_MISCHIEF = b.comment("Every few days one of them may pull a single ripe crop out of a field. It can be caught.").define("coreLifeMischief", true);
        LIFE_HUNT = b.comment("They may now and then hunt a wild animal for themselves. Never one that a player has named, fed, led or fenced in.").define("coreLifeHunts", true);
        b.pop();

        SPEC = b.build();
    }

    private Config() {}
}
