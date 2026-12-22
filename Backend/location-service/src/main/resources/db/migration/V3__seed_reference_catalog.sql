-- MS1: small starter catalogue so the service is usable immediately after a fresh install.
-- Idempotent: rows are only inserted when their natural key does not exist yet.

INSERT INTO countries (name, iso_code)
SELECT v.name, v.iso_code
FROM (VALUES ('Tunisie', 'TN'), ('France', 'FR')) AS v(name, iso_code)
WHERE NOT EXISTS (SELECT 1 FROM countries c WHERE c.iso_code = v.iso_code);

INSERT INTO timezones (name, iana_name)
SELECT v.name, v.iana_name
FROM (VALUES ('Africa/Tunis', 'Africa/Tunis'), ('Europe/Paris', 'Europe/Paris')) AS v(name, iana_name)
WHERE NOT EXISTS (SELECT 1 FROM timezones t WHERE t.iana_name = v.iana_name);

INSERT INTO cities (name, ville_id, latitude, longitude, country_id, timezone_id)
SELECT v.name, v.ville_id, v.latitude, v.longitude, c.id, t.id
FROM (VALUES
    ('Tunis',     'tunis',     36.806500, 10.181500, 'TN', 'Africa/Tunis'),
    ('Sousse',    'sousse',    35.825600, 10.608400, 'TN', 'Africa/Tunis'),
    ('Sfax',      'sfax',      34.740600, 10.760300, 'TN', 'Africa/Tunis'),
    ('Monastir',  'monastir',  35.777000, 10.826200, 'TN', 'Africa/Tunis'),
    ('La Marsa',  'la-marsa',  36.878200, 10.324700, 'TN', 'Africa/Tunis'),
    ('Ariana',    'ariana',    36.862500, 10.195600, 'TN', 'Africa/Tunis'),
    ('Paris',     'paris',     48.856600,  2.352200, 'FR', 'Europe/Paris')
) AS v(name, ville_id, latitude, longitude, iso_code, iana_name)
JOIN countries c ON c.iso_code = v.iso_code
JOIN timezones t ON t.iana_name = v.iana_name
WHERE NOT EXISTS (SELECT 1 FROM cities x WHERE x.ville_id = v.ville_id);
