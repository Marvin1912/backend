package com.marvin.workout.repository;

import java.util.UUID;

/**
 * Identifies the exercise of a plan or workout that sets belong to.
 *
 * @param parentId         the plan or workout id
 * @param exercisePosition the position of the exercise
 */
record SetOwner(UUID parentId, int exercisePosition) {
}
