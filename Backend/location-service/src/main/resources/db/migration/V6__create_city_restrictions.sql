-- MS1 read model of irrigation restrictions published by MS2 (irrigation-service).
-- MS1 owns this table; MS2 remains the source of truth for restrictions.
-- restriction_id is MS2's identifier (not generated here) so duplicate deliveries are idempotent.
-- Deleted restrictions are kept as tombstones (deleted = TRUE) with nullable descriptive fields.

CREATE TABLE city_restrictions (
    restriction_id BIGINT PRIMARY KEY,
    city_id        BIGINT NOT NULL,
    date_debut     DATE,
    date_fin       DATE,
    motif          VARCHAR(200),
    occurred_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    deleted        BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_city_restrictions_city FOREIGN KEY (city_id) REFERENCES cities (id) ON DELETE CASCADE,
    CONSTRAINT ck_city_restrictions_dates CHECK (deleted OR (date_debut IS NOT NULL AND date_fin IS NOT NULL)),
    CONSTRAINT ck_city_restrictions_motif CHECK (deleted OR motif IS NOT NULL)
);

CREATE INDEX idx_city_restrictions_city_deleted ON city_restrictions (city_id, deleted);
