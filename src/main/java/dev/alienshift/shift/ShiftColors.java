package dev.alienshift.shift;

/** Palette. RGB without alpha. */
public final class ShiftColors {
    /** Main device energy: electric blue (transformation, manual revert). */
    public static final int ENERGY = 0x2F7BFF;
    /** White-hot core of the energy burst. */
    public static final int ENERGY_CORE = 0xDCEBFF;
    /** Timeout warning and revert. */
    public static final int ALARM = 0xFF2A2A;
    /** Core of the red revert burst. */
    public static final int ALARM_CORE = 0xFFE2D6;
    public static final int WHITE = 0xFFFFFF;

    public static float r(int rgb) { return ((rgb >> 16) & 0xFF) / 255f; }
    public static float g(int rgb) { return ((rgb >> 8) & 0xFF) / 255f; }
    public static float b(int rgb) { return (rgb & 0xFF) / 255f; }

    /** Burst colour for the current sequence: red for a timeout revert, blue otherwise. */
    public static int burst(ShiftState s) {
        return s.phase() == ShiftPhase.REVERTING && s.timedOut() ? ALARM : ENERGY;
    }

    public static int burstCore(ShiftState s) {
        return s.phase() == ShiftPhase.REVERTING && s.timedOut() ? ALARM_CORE : ENERGY_CORE;
    }

    private ShiftColors() {}
}
