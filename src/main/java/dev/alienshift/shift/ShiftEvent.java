package dev.alienshift.shift;

/** Things that happened during one step of the state machine. The game layer turns them into effects. */
public enum ShiftEvent {
    TRANSFORM_STARTED,
    /** First flash: the device fires. */
    ACTIVATION_FLASH,
    /** Body starts changing, spreading out from the device. */
    MORPH_STARTED,
    /** Body change finished: white flash and emblem. */
    EMBLEM_FLASH,
    /** Sequence over, the form is fully applied and its timer starts. */
    TRANSFORM_COMPLETED,
    /** Device beep while the form is about to run out. */
    WARNING_BEEP,
    REVERT_STARTED,
    /** Under the revert flash: the form is swapped back to the human. */
    FORM_REMOVED,
    REVERT_COMPLETED,
    RECHARGED
}
