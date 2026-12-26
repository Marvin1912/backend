-- Every booking of the imported bank statements. The aggregates are calculated from all known bookings of a month,
-- so that partial and overlapping statements add up. Months imported before this table have no bookings here.
CREATE TABLE booking
(
    id                BIGSERIAL PRIMARY KEY,
    booking_key       VARCHAR(255)   NOT NULL,
    credit_debit_code VARCHAR(4)     NOT NULL,
    booking_date      DATE           NOT NULL,
    amount            NUMERIC(23, 5) NOT NULL,
    entry_info        TEXT,
    debit_name        TEXT,
    debit_iban        TEXT,
    credit_name       TEXT,
    credit_iban       TEXT,
    additional_info   TEXT,
    creation_date     TIMESTAMP      NOT NULL,
    last_modified     TIMESTAMP      NOT NULL,
    CONSTRAINT uq_booking_key UNIQUE (booking_key)
);

CREATE INDEX idx_booking_booking_date ON booking (booking_date);
