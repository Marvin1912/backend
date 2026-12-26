-- Weighed goods have fractional quantities (kg). Existing whole numbers are preserved.
ALTER TABLE grocery.receipt_item
    ALTER COLUMN quantity TYPE NUMERIC(10, 3);
