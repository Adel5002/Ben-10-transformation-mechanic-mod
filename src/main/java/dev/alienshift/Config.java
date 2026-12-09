package dev.alienshift;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Timings follow the reference breakdown in docs/reference-analysis.md.
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue TRANSFORM_TICKS = BUILDER
            .comment("Length of the gameplay transformation sequence, in ticks (20 ticks = 1 s).")
            .defineInRange("transformTicks", 40, 10, 200);

    public static final ModConfigSpec.BooleanValue CINEMATIC_MODE = BUILDER
            .comment("Use the long camera-driven transformation sequence (about 5-6 s) instead of the gameplay one.")
            .define("cinematicMode", false);

    public static final ModConfigSpec.IntValue FORM_DURATION_TICKS = BUILDER
            .comment("How long a form lasts before the device times out, in ticks.")
            .defineInRange("formDurationTicks", 20 * 60 * 5, 20 * 10, 20 * 60 * 60);

    public static final ModConfigSpec.IntValue WARNING_TICKS = BUILDER
            .comment("How long before timing out the device starts blinking and beeping, in ticks.")
            .defineInRange("warningTicks", 200, 20, 1200);

    public static final ModConfigSpec.IntValue REVERT_TICKS = BUILDER
            .comment("Length of the timeout revert sequence (red flash), in ticks.")
            .defineInRange("revertTicks", 20, 5, 100);

    public static final ModConfigSpec.IntValue RECHARGE_TICKS = BUILDER
            .comment("Device recharge time after a timeout, in ticks.")
            .defineInRange("rechargeTicks", 20 * 60, 0, 20 * 60 * 30);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
