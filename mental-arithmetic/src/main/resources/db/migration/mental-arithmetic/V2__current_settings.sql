-- The current settings and the per-training copies share one table. This marker separates them.
ALTER TABLE mental_arithmetic.arithmetic_settings
    ADD COLUMN is_current BOOLEAN NOT NULL DEFAULT FALSE;

-- There is no timestamp, so the most recently written row (youngest transaction id, then highest id) is taken as the
-- latest settings the user saved or trained with. It is copied, not marked, because it may belong to a training.
WITH latest AS (
    SELECT *
    FROM mental_arithmetic.arithmetic_settings
    ORDER BY age(xmin), id DESC
    LIMIT 1
),
inserted AS (
    INSERT INTO mental_arithmetic.arithmetic_settings (difficulty, problem_count, time_limit, show_immediate_feedback,
        allow_pause, show_progress, show_timer, enable_sound, use_keypad, session_name, shuffle_problems,
        repeat_incorrect_problems, max_retries, show_correct_answer, font_size, high_contrast, is_current)
    SELECT difficulty, problem_count, time_limit, show_immediate_feedback,
        allow_pause, show_progress, show_timer, enable_sound, use_keypad, session_name, shuffle_problems,
        repeat_incorrect_problems, max_retries, show_correct_answer, font_size, high_contrast, TRUE
    FROM latest
    RETURNING id
)
INSERT INTO mental_arithmetic.settings_operations (settings_id, operation_type)
SELECT inserted.id, operation.operation_type
FROM inserted
         CROSS JOIN latest
         JOIN mental_arithmetic.settings_operations operation ON operation.settings_id = latest.id;

CREATE UNIQUE INDEX uq_arithmetic_settings_current
    ON mental_arithmetic.arithmetic_settings (is_current)
    WHERE is_current;
