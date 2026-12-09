package dev.alienshift.shift;

/**
 * All timings in ticks. Key moments inside the transformation are derived from its total length,
 * following the phase proportions in docs/reference-analysis.md (activation, flash, morph, emblem, pose).
 */
public record ShiftTimings(
        int transformTicks,
        int formDurationTicks,
        int warningTicks,
        int fastWarningTicks,
        int revertTicks,
        int rechargeTicks,
        int manualRechargeTicks) {

    public static final ShiftTimings DEFAULT = new ShiftTimings(40, 20 * 60 * 5, 200, 60, 20, 20 * 60, 20 * 15);

    public ShiftTimings {
        if (transformTicks < 10) throw new IllegalArgumentException("transformTicks < 10");
        if (revertTicks < 5) throw new IllegalArgumentException("revertTicks < 5");
        if (formDurationTicks < 1) throw new IllegalArgumentException("formDurationTicks < 1");
    }

    /** End of the activation pose (0-8 of 40). */
    public int activationFlashTick() {
        return Math.round(transformTicks * 0.2f);
    }

    /** Body change begins (12 of 40). */
    public int morphStartTick() {
        return Math.round(transformTicks * 0.3f);
    }

    /** Body change ends and the white flash fires (30 of 40). */
    public int emblemFlashTick() {
        return Math.round(transformTicks * 0.75f);
    }

    /** Moment inside the revert when the form is swapped back, hidden by the flash peak. */
    public int revertSwapTick() {
        return Math.max(1, Math.round(revertTicks * 0.25f));
    }

    /** Beep interval for the given remaining form time, or 0 when not warning yet. */
    public int beepInterval(int formTicksLeft) {
        if (formTicksLeft > warningTicks) return 0;
        return formTicksLeft <= fastWarningTicks ? 8 : 20;
    }
}
