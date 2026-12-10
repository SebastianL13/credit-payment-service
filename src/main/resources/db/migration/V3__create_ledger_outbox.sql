-- Transactional outbox: written in the same transaction as the payment, drained asynchronously.
CREATE TABLE ledger_outbox (
    id                 UUID                     NOT NULL PRIMARY KEY,
    payment_id         UUID                     NOT NULL UNIQUE REFERENCES payments (id),
    reference          VARCHAR(64)              NOT NULL,
    credit_number      VARCHAR(20)              NOT NULL,
    amount             NUMERIC(19,2)            NOT NULL,
    concepts           VARCHAR(1000)            NOT NULL,
    status             VARCHAR(10)              NOT NULL,
    attempts           INTEGER                  NOT NULL DEFAULT 0,
    next_attempt_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    last_error         VARCHAR(300),
    ledger_movement_id VARCHAR(64),
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    sent_at            TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_ledger_outbox_status CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED'))
);

CREATE INDEX ix_ledger_outbox_due ON ledger_outbox (status, next_attempt_at);
