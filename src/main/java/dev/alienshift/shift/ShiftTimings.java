package dev.alienshift.shift;

/**
 * All timings in ticks. Key moments are fractions of the sequence length.
 *
 * <p>Transformation: the device lights up, energy gathers at the centre of the body and grows like a
 * collapsing star, briefly implodes, bursts outward, and only then floods the screen with colour. The
 * form is swapped in while the screen is fully covered, then the flood fades.
 *
 * <p>Revert: the device blinks fast, then the same burst and flood play, and the human is swapped back in.
 */
public record ShiftTimings(
        int transformTicks,
        int formDurationTicks,
        int warningTicks,
        int fastWarningTicks,
        int revertTicks,
        int rechargeTicks,
        int manualRechargeTicks) {

    public static final ShiftTimings DEFAULT = new ShiftTimings(50, 20 * 60 * 5, 200, 60, 46, 20 * 60, 20 * 15);

    public ShiftTimings {
        if (transformTicks < 10) throw new IllegalArgumentException("transformTicks < 10");
        if (revertTicks < 10) throw new IllegalArgumentException("revertTicks < 10");
        if (formDurationTicks < 1) throw new IllegalArgumentException("formDurationTicks < 1");
    }

    /** Timeline of one burst sequence, in ticks from its start. */
    public record Burst(int length, int chargeStart, int burst, int fillPeak, int swap, int fadeStart) {}

    public Burst transform() {
        int n = transformTicks;
        return new Burst(n, at(n, 0.10f), at(n, 0.58f), at(n, 0.76f), at(n, 0.78f), at(n, 0.86f));
    }

    public Burst revert() {
        int n = revertTicks;
        return new Burst(n, at(n, 0.22f), at(n, 0.62f), at(n, 0.78f), at(n, 0.80f), at(n, 0.85f));
    }

    /** Beep interval for the given remaining form time, or 0 when not warning yet. */
    public int beepInterval(int formTicksLeft) {
        if (formTicksLeft > warningTicks) return 0;
        return formTicksLeft <= fastWarningTicks ? 8 : 20;
    }

    private static int at(int length, float fraction) {
        return Math.max(1, Math.min(length - 1, Math.round(length * fraction)));
    }
}
