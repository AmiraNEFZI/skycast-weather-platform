-- MS1 read model of city alerts published by MS5 (notification-alert-service).
-- MS1 owns this table; MS5 remains the source of truth for alerts.
-- alert_id is MS5's identifier (not generated here) so duplicate deliveries are idempotent.

CREATE TABLE city_alerts (
    alert_id     BIGINT PRIMARY KEY,
    city_id      BIGINT NOT NULL,
    alert_type   VARCHAR(80),
    severity     VARCHAR(40),
    title        VARCHAR(200),
    message      TEXT,
    status       VARCHAR(20) NOT NULL,
    reason       VARCHAR(500),
    occurred_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_city_alerts_city FOREIGN KEY (city_id) REFERENCES cities (id) ON DELETE CASCADE,
    CONSTRAINT ck_city_alerts_status CHECK (status IN ('ACTIVE', 'CANCELLED'))
);

CREATE INDEX idx_city_alerts_city_status ON city_alerts (city_id, status);
