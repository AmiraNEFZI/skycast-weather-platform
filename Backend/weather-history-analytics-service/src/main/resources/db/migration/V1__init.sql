-- Migration initiale MS7 : Weather History & Climate Analytics Service
-- Tables : observation_meteo, import_log

-- Table principale des observations météorologiques historiques
CREATE TABLE observation_meteo (
    id BIGSERIAL PRIMARY KEY,
    ville_id VARCHAR(20) NOT NULL,
    ville_nom VARCHAR(120),
    date_observation DATE NOT NULL,
    temp_min DOUBLE PRECISION,
    temp_max DOUBLE PRECISION,
    temp_moy DOUBLE PRECISION,
    precipitation_mm DOUBLE PRECISION CHECK (precipitation_mm >= 0),
    vent_max_kmh DOUBLE PRECISION CHECK (vent_max_kmh >= 0),
    humidite_pct DOUBLE PRECISION CHECK (humidite_pct >= 0 AND humidite_pct <= 100),
    source VARCHAR(30) NOT NULL CHECK (source IN ('MANUEL', 'OPEN_METEO', 'MS3')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ville_date UNIQUE (ville_id, date_observation)
);

-- Index pour optimiser les recherches par ville et période
CREATE INDEX idx_observation_ville_date ON observation_meteo(ville_id, date_observation);

-- Index pour les recherches par date seule
CREATE INDEX idx_observation_date ON observation_meteo(date_observation);

-- Table de journal des imports (traçabilité)
CREATE TABLE import_log (
    id BIGSERIAL PRIMARY KEY,
    ville_id VARCHAR(20) NOT NULL,
    date_debut DATE NOT NULL,
    date_fin DATE NOT NULL,
    nb_lignes INTEGER NOT NULL DEFAULT 0,
    statut VARCHAR(20) NOT NULL CHECK (statut IN ('SUCCESS', 'PARTIAL', 'FAILED')),
    message TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Index pour rechercher les imports par ville
CREATE INDEX idx_import_log_ville ON import_log(ville_id);

-- Index pour rechercher les imports par statut
CREATE INDEX idx_import_log_statut ON import_log(statut);

-- Commentaires pour la documentation
COMMENT ON TABLE observation_meteo IS 'Observations météorologiques historiques par ville et date';
COMMENT ON COLUMN observation_meteo.ville_id IS 'Identifiant MS1 (cityId en texte, ex: "6")';
COMMENT ON COLUMN observation_meteo.source IS 'Source des données : MANUEL (admin), OPEN_METEO (import), MS3 (forecast-service)';
COMMENT ON CONSTRAINT uq_ville_date ON observation_meteo IS 'Une seule observation par ville et par date';

COMMENT ON TABLE import_log IS 'Journal des imports historiques depuis Open-Meteo Archive';
COMMENT ON COLUMN import_log.statut IS 'SUCCESS (toutes les lignes), PARTIAL (certaines lignes), FAILED (aucune ligne)';
