package dev.alienshift.shift;

/** Placeholder palette until the device's own look is decided. ARGB without alpha. */
public final class ShiftColors {
    /** Main device energy colour (activation flash, manual revert). */
    public static final int ENERGY = 0x8B5CFF;
    /** Emblem / pose flash. */
    public static final int WHITE = 0xFFFFFF;
    /** Timeout warning and revert. */
    public static final int ALARM = 0xFF2A2A;

    public static float r(int rgb) { return ((rgb >> 16) & 0xFF) / 255f; }
    public static float g(int rgb) { return ((rgb >> 8) & 0xFF) / 255f; }
    public static float b(int rgb) { return (rgb & 0xFF) / 255f; }

    private ShiftColors() {}
}
