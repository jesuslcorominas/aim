package com.jesuslcorominas.aim.core.model

/** Stage of the draw, as reported by the results source. */
enum class DrawStatus {
    /** Never checked yet. */
    UNKNOWN,

    /** The draw has not started: no number has a prize yet. */
    NOT_STARTED,

    /** Being drawn: prizes keep appearing. */
    IN_PROGRESS,

    /** Finished, with the provisional list of prizes. */
    PROVISIONAL,

    /** Finished, with the official list of prizes. */
    OFFICIAL,
}
