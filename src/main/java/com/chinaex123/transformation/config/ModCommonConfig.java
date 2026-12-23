package com.chinaex123.transformation.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ModCommonConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_COSTS;
    public static final ModConfigSpec.BooleanValue REQUIRE_KILL_TO_UNLOCK;
    public static final ModConfigSpec.BooleanValue GHOST_EFFECT_ENABLED;

    static {
        BUILDER.comment("形变配置").push("morphConfig");

        ENABLE_COSTS = BUILDER
                .comment("是否启用在数据包 JSON 中配置的形变代价")
                .comment("Whether morph costs configured in datapack JSON are charged.")
                .define("enableCosts", true);
        REQUIRE_KILL_TO_UNLOCK = BUILDER
                .comment("是否需要先击杀该生物才能解锁对应形变，设为 false 则解锁全部已定义的形变")
                .comment("Whether a morph must be unlocked by killing the creature first. Set false to unlock every defined morph.")
                .define("requireKillToUnlock", true);
        GHOST_EFFECT_ENABLED = BUILDER
                .comment("击杀生物时是否播放半透明灵魂飘向击杀者的特效")
                .comment("Whether killing a creature plays the translucent soul drifting into the killer effect.")
                .define("ghostEffectEnabled", true);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }
}
