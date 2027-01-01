package com.qitb.qitbcommand;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ModConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue coopCities;
    public static final ModConfigSpec.BooleanValue enableCityProtection;
    public static final ModConfigSpec.DoubleValue bossHpScalePerPlayer;
    public static final ModConfigSpec.IntValue contractCooldownMinutes;
    public static final ModConfigSpec.IntValue rerollCooldownSeconds;
    public static final ModConfigSpec.DoubleValue oceanSalvageSpawnRate;
    public static final ModConfigSpec.BooleanValue perPlayerVaultLoot;
    public static final ModConfigSpec.BooleanValue riftMiasmaEnabled;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");

        coopCities = builder
                .comment("Enable cooperative cities.")
                .define("coopCities", true);

        enableCityProtection = builder
                .comment("Enable city protection.")
                .define("enableCityProtection", false);

        bossHpScalePerPlayer = builder
                .comment("Boss HP scale per player.")
                .defineInRange("bossHpScalePerPlayer", 0.35, 0.0, 2.0);

        contractCooldownMinutes = builder
                .comment("Contract cooldown in minutes.")
                .defineInRange("contractCooldownMinutes", 3, 0, 60);

        rerollCooldownSeconds = builder
                .comment("Reroll cooldown in seconds.")
                .defineInRange("rerollCooldownSeconds", 60, 0, 600);

        oceanSalvageSpawnRate = builder
                .comment("Ocean salvage spawn rate.")
                .defineInRange("oceanSalvageSpawnRate", 1.0, 0.1, 3.0);

        perPlayerVaultLoot = builder
                .comment("Per-player vault loot.")
                .define("perPlayerVaultLoot", true);

        riftMiasmaEnabled = builder
                .comment("Depth pressure (Rift Miasma) below Y=40 in the Desolate Rifts.")
                .define("riftMiasmaEnabled", true);

        builder.pop();

        SPEC = builder.build();
    }
}
