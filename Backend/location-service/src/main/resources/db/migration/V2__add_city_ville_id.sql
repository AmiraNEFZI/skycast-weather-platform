-- MS1: add the String identifier used by MS2/MS3 (example: "sfax").
-- Existing rows are backfilled from their name so the column can be made NOT NULL.

ALTER TABLE cities ADD COLUMN ville_id VARCHAR(120);

WITH base AS (
    SELECT id,
           COALESCE(
               NULLIF(trim(both '-' from lower(regexp_replace(name, '[^a-zA-Z0-9]+', '-', 'g'))), ''),
               'city'
           ) AS slug
    FROM cities
),
numbered AS (
    SELECT id, slug, row_number() OVER (PARTITION BY slug ORDER BY id) AS rn
    FROM base
)
UPDATE cities c
SET ville_id = CASE WHEN n.rn = 1 THEN n.slug ELSE n.slug || '-' || c.id END
FROM numbered n
WHERE c.id = n.id;

ALTER TABLE cities ALTER COLUMN ville_id SET NOT NULL;
ALTER TABLE cities ADD CONSTRAINT uk_cities_ville_id UNIQUE (ville_id);
