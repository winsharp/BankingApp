-- Bank console application - PostgreSQL schema
-- Run this once against an empty database before starting the app with db.type=postgres.

CREATE TABLE IF NOT EXISTS customers (
    id            SERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    email         VARCHAR(150) NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS accounts (
    id          SERIAL PRIMARY KEY,
    customer_id INTEGER        NOT NULL REFERENCES customers(id),
    type        VARCHAR(20)    NOT NULL CHECK (type IN ('CHECKING', 'SAVINGS')),
    balance     NUMERIC(19, 2) NOT NULL DEFAULT 0.00 CHECK (balance >= 0),
    status      VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'CLOSED')),
    created_at  TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_accounts_customer_id ON accounts(customer_id);

CREATE TABLE IF NOT EXISTS transactions (
    id                 SERIAL PRIMARY KEY,
    account_id         INTEGER        NOT NULL REFERENCES accounts(id),
    related_account_id INTEGER        REFERENCES accounts(id),
    type               VARCHAR(20)    NOT NULL CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER_IN', 'TRANSFER_OUT')),
    amount             NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    resulting_balance  NUMERIC(19, 2) NOT NULL,
    "timestamp"        TIMESTAMP      NOT NULL DEFAULT now(),
    description        VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_transactions_account_id ON transactions(account_id);
CREATE INDEX IF NOT EXISTS idx_transactions_timestamp ON transactions("timestamp");
