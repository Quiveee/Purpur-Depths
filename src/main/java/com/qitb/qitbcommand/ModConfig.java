package com.qitb.qitbcommand;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ModConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue COOP_CITIES = BUILDER
            .comment("Enable cooperative city mechanics.")
            .define("coopCities", true);

    public static final ModConfigSpec.BooleanValue ENABLE_CITY_PROTECTION = BUILDER
            .comment("Enable protection against griefing and damage in cities.")
            .define("enableCityProtection", false);

    public static final ModConfigSpec.DoubleValue BOSS_HP_SCALE_PER_PLAYER = BUILDER
            .comment("Additional boss HP multiplier per extra player.")
            .defineInRange("bossHpScalePerPlayer", 0.35, 0.0, 2.0);

    public static final ModConfigSpec.IntValue CONTRACT_COOLDOWN_MINUTES = BUILDER
            .comment("Cooldown in minutes between contracts.")
            .defineInRange("contractCooldownMinutes", 3, 0, 60);

    public static final ModConfigSpec.IntValue REROLL_COOLDOWN_SECONDS = BUILDER
            .comment("Cooldown in seconds between contract rerolls.")
            .defineInRange("rerollCooldownSeconds", 60, 0, 600);

    public static final ModConfigSpec.DoubleValue OCEAN_SALVAGE_SPAWN_RATE = BUILDER
            .comment("Multiplier for ocean salvage spawn rate.")
            .defineInRange("oceanSalvageSpawnRate", 1.0, 0.1, 3.0);

    public static final ModConfigSpec.BooleanValue PER_PLAYER_VAULT_LOOT = BUILDER
            .comment("Generate separate vault loot per player.")
            .define("perPlayerVaultLoot", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ModConfig() {
    }
}
