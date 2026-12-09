package dev.alienshift.shift;

public enum ShiftPhase {
    /** Human form. The device may be recharging. */
    IDLE,
    /** Transformation sequence is playing; the player is invulnerable. */
    TRANSFORMING,
    /** In a form; the form timer is running down. */
    TRANSFORMED,
    /** Revert sequence is playing (timeout or manual). */
    REVERTING
}
