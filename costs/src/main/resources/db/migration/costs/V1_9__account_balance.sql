-- Closing balance of an account per day, taken from the imported bank statements.
-- The stock portfolio tracker reads this table directly: changes to its columns have to be coordinated with it.
CREATE TABLE account_balance
(
    id            BIGSERIAL PRIMARY KEY,
    account_id    TEXT           NOT NULL,
    balance_date  DATE           NOT NULL,
    amount        NUMERIC(23, 5) NOT NULL,
    currency      VARCHAR(3)     NOT NULL,
    creation_date TIMESTAMP      NOT NULL,
    last_modified TIMESTAMP      NOT NULL,
    CONSTRAINT uq_account_balance UNIQUE (account_id, balance_date)
);
