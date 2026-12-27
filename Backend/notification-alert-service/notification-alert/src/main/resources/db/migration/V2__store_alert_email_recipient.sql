ALTER TABLE abonnements_alertes
    ADD COLUMN IF NOT EXISTS courriel_destinataire VARCHAR(320);
