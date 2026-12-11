-- MS1 Location & Geocoding Service - initial schema
-- Ids are BIGINT identity columns (stable ids exposed to MS4 as locationId).

CREATE TABLE timezones (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    iana_name   VARCHAR(100) NOT NULL,
    CONSTRAINT uk_timezones_iana_name UNIQUE (iana_name)
);

CREATE TABLE countries (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    -- ISO 3166-1 alpha-2 code (e.g. TN). VARCHAR(2) + check, so Hibernate schema validation matches the entity.
    iso_code    VARCHAR(2),
    CONSTRAINT uk_countries_iso_code UNIQUE (iso_code),
    CONSTRAINT ck_countries_iso_code_length CHECK (iso_code IS NULL OR char_length(iso_code) = 2)
);

CREATE TABLE cities (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(150) NOT NULL,
    latitude        NUMERIC(9, 6) NOT NULL,
    longitude       NUMERIC(9, 6) NOT NULL,
    country_id      BIGINT NOT NULL,
    timezone_id     BIGINT NOT NULL,
    -- Optional external identifier from Open-Meteo. Not unique: uniqueness is not guaranteed by the source.
    open_meteo_id   BIGINT,
    CONSTRAINT fk_cities_country  FOREIGN KEY (country_id)  REFERENCES countries (id),
    CONSTRAINT fk_cities_timezone FOREIGN KEY (timezone_id) REFERENCES timezones (id),
    CONSTRAINT ck_cities_latitude  CHECK (latitude  BETWEEN -90  AND 90),
    CONSTRAINT ck_cities_longitude CHECK (longitude BETWEEN -180 AND 180)
);

-- No UNIQUE on city name alone: several countries can have a city with the same name.
CREATE INDEX idx_cities_name        ON cities (name);
CREATE INDEX idx_cities_country_id  ON cities (country_id);
CREATE INDEX idx_cities_timezone_id ON cities (timezone_id);
