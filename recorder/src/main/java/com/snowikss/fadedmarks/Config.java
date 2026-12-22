package com.snowikss.fadedmarks;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.BooleanValue AUTO_RECORD;
    static final ForgeConfigSpec.IntValue PORT;
    static final ForgeConfigSpec.ConfigValue<String> PASSWORD;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        AUTO_RECORD = b.comment("Включать запись в OBS при входе в мир и выключать при выходе").define("autoRecord", true);
        PORT = b.comment("Порт сервера WebSocket в OBS. 0 = взять из настроек OBS на этом компьютере").defineInRange("obsPort", 0, 0, 65535);
        PASSWORD = b.comment("Пароль сервера WebSocket в OBS. Пусто = взять из настроек OBS на этом компьютере").define("obsPassword", "");
        SPEC = b.build();
    }

    private Config() {
    }
}
