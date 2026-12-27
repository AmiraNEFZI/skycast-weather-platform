-- Ajouter Nabeul à la base de données
INSERT INTO cities (name, latitude, longitude, country_id, timezone_id, ville_id)
VALUES ('Nabeul', 36.4561, 10.7357, 1, 1, 'nabeul')
ON CONFLICT (ville_id) DO NOTHING;

-- Mettre à jour les coordonnées pour plus de précision
UPDATE cities SET latitude = 36.806500, longitude = 10.181500 WHERE ville_id = 'tunis';
UPDATE cities SET latitude = 35.825600, longitude = 10.608400 WHERE ville_id = 'sousse';
UPDATE cities SET latitude = 34.740600, longitude = 10.760300 WHERE ville_id = 'sfax';
UPDATE cities SET latitude = 36.456100, longitude = 10.735700 WHERE ville_id = 'nabeul';
