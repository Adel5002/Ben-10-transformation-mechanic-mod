package dev.alienshift;

import dev.alienshift.shift.ShiftTimings;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config (per world, synced to clients so their prediction matches).
 * Defaults follow the reference breakdown in docs/reference-analysis.md.
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue TRANSFORM_TICKS = BUILDER
            .comment("Length of the gameplay transformation sequence, in ticks (20 ticks = 1 s).")
            .defineInRange("transformTicks", 50, 10, 200);

    public static final ModConfigSpec.BooleanValue CINEMATIC_MODE = BUILDER
            .comment("Use the long camera-driven transformation sequence (about 5-6 s) instead of the gameplay one. Not implemented yet.")
            .define("cinematicMode", false);

    public static final ModConfigSpec.IntValue FORM_DURATION_TICKS = BUILDER
            .comment("How long a form lasts before the device times out, in ticks.")
            .defineInRange("formDurationTicks", 20 * 60 * 5, 20 * 10, 20 * 60 * 60);

    public static final ModConfigSpec.IntValue WARNING_TICKS = BUILDER
            .comment("How long before timing out the device starts blinking and beeping, in ticks.")
            .defineInRange("warningTicks", 200, 20, 1200);

    public static final ModConfigSpec.IntValue FAST_WARNING_TICKS = BUILDER
            .comment("Last stretch of the warning where blinking and beeping speed up, in ticks.")
            .defineInRange("fastWarningTicks", 60, 0, 1200);

    public static final ModConfigSpec.IntValue REVERT_TICKS = BUILDER
            .comment("Length of the revert sequence (device blink, burst, flood), in ticks.")
            .defineInRange("revertTicks", 46, 10, 100);

    public static final ModConfigSpec.IntValue RECHARGE_TICKS = BUILDER
            .comment("Device recharge time after timing out, in ticks.")
            .defineInRange("rechargeTicks", 20 * 60, 0, 20 * 60 * 30);

    public static final ModConfigSpec.IntValue MANUAL_RECHARGE_TICKS = BUILDER
            .comment("Device recharge time after reverting on purpose, in ticks.")
            .defineInRange("manualRechargeTicks", 20 * 15, 0, 20 * 60 * 30);

    public static final ModConfigSpec.IntValue STUN_TICKS = BUILDER
            .comment("How long the player is dazed after timing out, in ticks.")
            .defineInRange("stunTicks", 20, 0, 200);

    static final ModConfigSpec SPEC = BUILDER.build();

    private static ShiftTimings cached;
    private static int cachedKey;

    /** Current timings; falls back to defaults before the server config is loaded. */
    public static ShiftTimings timings() {
        if (!SPEC.isLoaded()) return ShiftTimings.DEFAULT;
        int key = java.util.Objects.hash(TRANSFORM_TICKS.get(), FORM_DURATION_TICKS.get(), WARNING_TICKS.get(),
                FAST_WARNING_TICKS.get(), REVERT_TICKS.get(), RECHARGE_TICKS.get(), MANUAL_RECHARGE_TICKS.get());
        if (cached == null || key != cachedKey) {
            cached = new ShiftTimings(TRANSFORM_TICKS.get(), FORM_DURATION_TICKS.get(), WARNING_TICKS.get(),
                    FAST_WARNING_TICKS.get(), REVERT_TICKS.get(), RECHARGE_TICKS.get(), MANUAL_RECHARGE_TICKS.get());
            cachedKey = key;
        }
        return cached;
    }

    public static int stunTicks() {
        return SPEC.isLoaded() ? STUN_TICKS.get() : 20;
    }

    private Config() {}
}
