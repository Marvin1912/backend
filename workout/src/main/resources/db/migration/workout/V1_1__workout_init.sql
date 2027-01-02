CREATE SCHEMA IF NOT EXISTS workout;
CREATE SEQUENCE workout.revision_seq;

CREATE TABLE workout.exercise_image (
    id UUID PRIMARY KEY,
    content BYTEA NOT NULL,
    content_type VARCHAR(100) NOT NULL
);
CREATE TABLE workout.exercise (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    note VARCHAR(1000),
    image_id UUID,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    revision BIGINT NOT NULL UNIQUE
);
CREATE TABLE workout.plan (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    position INT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    revision BIGINT NOT NULL UNIQUE
);
CREATE TABLE workout.plan_exercise (
    plan_id UUID NOT NULL REFERENCES workout.plan (id) ON DELETE CASCADE,
    position INT NOT NULL,
    exercise_id UUID NOT NULL,
    PRIMARY KEY (plan_id, position)
);
CREATE TABLE workout.plan_set (
    plan_id UUID NOT NULL,
    exercise_position INT NOT NULL,
    position INT NOT NULL,
    target_reps INT NOT NULL,
    target_weight_kg NUMERIC(6, 2),
    PRIMARY KEY (plan_id, exercise_position, position),
    FOREIGN KEY (plan_id, exercise_position) REFERENCES workout.plan_exercise (plan_id, position) ON DELETE CASCADE
);
CREATE TABLE workout.workout (
    id UUID PRIMARY KEY,
    plan_id UUID,
    plan_name VARCHAR(120) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    revision BIGINT NOT NULL UNIQUE
);
CREATE TABLE workout.workout_exercise (
    workout_id UUID NOT NULL REFERENCES workout.workout (id) ON DELETE CASCADE,
    position INT NOT NULL,
    exercise_id UUID NOT NULL,
    exercise_name VARCHAR(120) NOT NULL,
    PRIMARY KEY (workout_id, position)
);
CREATE TABLE workout.workout_set (
    workout_id UUID NOT NULL,
    exercise_position INT NOT NULL,
    position INT NOT NULL,
    reps INT NOT NULL,
    weight_kg NUMERIC(6, 2),
    PRIMARY KEY (workout_id, exercise_position, position),
    FOREIGN KEY (workout_id, exercise_position) REFERENCES workout.workout_exercise (workout_id, position) ON DELETE CASCADE
);
