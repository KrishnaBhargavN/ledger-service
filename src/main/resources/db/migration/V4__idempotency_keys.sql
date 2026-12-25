CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(100) PRIMARY KEY,
    transfer_id BIGINT REFERENCES transfers (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now ()
);