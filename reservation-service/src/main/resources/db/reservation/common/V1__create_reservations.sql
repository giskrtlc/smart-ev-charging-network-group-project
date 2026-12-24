CREATE TABLE reservations (
    id                  UUID                     PRIMARY KEY,
    user_id             UUID                     NOT NULL,
    charging_point_id   BIGINT                   NOT NULL,
    station_id          BIGINT                   NOT NULL,
    station_name        VARCHAR(120)             NOT NULL,
    point_code          VARCHAR(20)              NOT NULL,
    connector_type      VARCHAR(20)              NOT NULL,
    power_kw            NUMERIC(6, 1)            NOT NULL,
    price_per_kwh       NUMERIC(8, 2)            NOT NULL,
    currency            VARCHAR(3)               NOT NULL,
    start_time          TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time            TIMESTAMP WITH TIME ZONE NOT NULL,
    status              VARCHAR(20)              NOT NULL,
    charging_started_at TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    version             BIGINT                   NOT NULL,
    CONSTRAINT ck_reservation_window CHECK (end_time > start_time)
);

CREATE INDEX ix_reservations_user ON reservations (user_id);
CREATE INDEX ix_reservations_point_time ON reservations (charging_point_id, start_time);
