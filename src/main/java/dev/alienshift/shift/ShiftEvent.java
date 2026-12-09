package dev.alienshift.shift;

/**
 * Things that happened during one step of the state machine. The game layer turns them into effects.
 * The same burst events are used by the transformation and the revert; the phase tells them apart.
 */
public enum ShiftEvent {
    TRANSFORM_STARTED,
    /** Energy starts gathering at the centre of the body. */
    CHARGE_STARTED,
    /** The gathered energy bursts outward; the screen floods with colour right after. */
    BURST,
    /** Under the full-screen flood: the form replaces the human. */
    FORM_APPLIED,
    /** Sequence over, the form timer starts. */
    TRANSFORM_COMPLETED,
    /** Device beep while the form is about to run out. */
    WARNING_BEEP,
    REVERT_STARTED,
    /** Under the full-screen flood: the human replaces the form. */
    FORM_REMOVED,
    REVERT_COMPLETED,
    RECHARGED
}
