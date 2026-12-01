package com.trolmastercard.sexmod;

import net.neoforged.neoforge.common.ModConfigSpec;

/** The original config/sexmod.json keys, as a NeoForge common config (config/sexmod.toml). */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue GENERATE_HOUSES = BUILDER
            .comment("Generate the girls' houses in the overworld (original: shouldGenBuildings)")
            .define("shouldGenBuildings", true);
    public static final ModConfigSpec.BooleanValue LOAD_OTHER_SKINS = BUILDER
            .comment("Load other players' skins for custom models (original: shouldLoadOtherSkins)")
            .define("shouldLoadOtherSkins", false);
    public static final ModConfigSpec.BooleanValue ALLOW_FLYING = BUILDER
            .comment("Allow flying for transformed players (original: allowFlying)")
            .define("allowFlying", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private static final ModConfigSpec.Builder CLIENT_BUILDER = new ModConfigSpec.Builder();

    /** Galath's futa bones are drawn (original: the /futa command and its sexmod/futa flag; this client only). */
    public static final ModConfigSpec.BooleanValue FUTA = CLIENT_BUILDER
            .comment("Draw Galath's futa bones on this client (original: /futa true|false)")
            .define("futa", true);

    public static final ModConfigSpec CLIENT_SPEC = CLIENT_BUILDER.build();

    private Config() {}
}
