ALTER TABLE accounts
ADD COLUMN kind TEXT NOT NULL DEFAULT 'CUSTOMER' CHECK (kind IN ('CUSTOMER', 'FUNDING'));

ALTER TABLE accounts ADD CONSTRAINT accounts_customer_balance_non_negative CHECK (
    kind = 'FUNDING'
    OR balance >= 0
);

CREATE UNIQUE INDEX accounts_one_funding_per_currency ON accounts (currency)
WHERE
    kind = 'FUNDING';

INSERT INTO
    accounts (owner_name, currency, kind)
VALUES
    ('Funding account (INR)', 'INR', 'FUNDING');

CREATE TABLE transfers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind TEXT NOT NULL CHECK (kind in ('DEPOSIT', 'TRANSFER')),
    from_account_id BIGINT NOT NULL REFERENCES accounts (id),
    to_account_id BIGINT NOT NULL REFERENCES accounts (id),
    amount BIGINT NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now (),
    CHECK (from_account_id <> to_account_id)
);

CREATE TABLE ledger_entries (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transfer_id BIGINT NOT NULL REFERENCES transfers (id),
    account_id BIGINT NOT NULL REFERENCES accounts (id),
    amount BIGINT NOT NULL CHECK (amount <> 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now ()
);

CREATE INDEX ledger_entries_account_id_id ON ledger_entries (account_id, id);

CREATE INDEX ledger_entries_transfer_id ON ledger_entries (transfer_id);