-- Plants created before issue #318 were stored without next dates until they were watered or edited for the first time.
-- Fills only missing values, with the same calculation the application uses (PlantService).
UPDATE plants.plant
SET next_watered_date = last_watered_date + watering_frequency::integer
WHERE next_watered_date IS NULL
  AND last_watered_date IS NOT NULL
  AND watering_frequency IS NOT NULL;

-- Next fertilizing date: last fertilizing plus frequency, moved to the next watering date on or after it (at least one
-- watering interval after the last watering), and to April 15th when that falls outside April to October.
WITH snapped AS (
    SELECT id,
           CASE
               WHEN last_fertilized_date + fertilizing_frequency::integer <= last_watered_date
                   THEN last_watered_date + watering_frequency::integer
               ELSE last_watered_date
                   + (last_fertilized_date + fertilizing_frequency::integer - last_watered_date + watering_frequency - 1)
                   / watering_frequency * watering_frequency
               END AS fertilize_on
    FROM plants.plant
    WHERE next_fertilized_date IS NULL
      AND last_fertilized_date IS NOT NULL
      AND fertilizing_frequency IS NOT NULL
      AND last_watered_date IS NOT NULL
      AND watering_frequency > 0
)
UPDATE plants.plant p
SET next_fertilized_date = CASE
        WHEN EXTRACT(MONTH FROM s.fertilize_on) < 4
            THEN make_date(EXTRACT(YEAR FROM s.fertilize_on)::integer, 4, 15)
        WHEN EXTRACT(MONTH FROM s.fertilize_on) > 10
            THEN make_date(EXTRACT(YEAR FROM s.fertilize_on)::integer + 1, 4, 15)
        ELSE s.fertilize_on
    END
FROM snapped s
WHERE p.id = s.id;
