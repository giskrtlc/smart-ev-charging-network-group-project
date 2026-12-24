CREATE TABLE invoices (
    id                 UUID                     PRIMARY KEY,
    session_id         UUID                     NOT NULL,
    reservation_id     UUID                     NOT NULL,
    user_id            UUID                     NOT NULL,
    station_name       VARCHAR(120),
    energy_kwh         NUMERIC(10, 3)           NOT NULL,
    price_per_kwh      NUMERIC(8, 2)            NOT NULL,
    amount             NUMERIC(12, 2)           NOT NULL,
    currency           VARCHAR(3)               NOT NULL,
    status             VARCHAR(20)              NOT NULL,
    payment_reference  VARCHAR(50)              NOT NULL,
    session_started_at TIMESTAMP WITH TIME ZONE,
    session_ended_at   TIMESTAMP WITH TIME ZONE,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    -- Idempotency guarantee: one invoice per charging session.
    CONSTRAINT uk_invoice_session UNIQUE (session_id)
);

CREATE INDEX ix_invoices_user ON invoices (user_id);
