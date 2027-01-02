package com.marvin.workout.dto;

/** Outcome of a single change sent by a client. */
public enum SyncStatus {
    /** The change is stored. */
    APPLIED,
    /** A newer state is already stored. */
    STALE,
    /** The change is invalid or could not be stored. */
    REJECTED
}
