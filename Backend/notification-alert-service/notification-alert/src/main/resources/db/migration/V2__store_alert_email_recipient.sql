DO $$
BEGIN
    IF to_regclass('public.abonnements_alertes') IS NOT NULL THEN
        ALTER TABLE public.abonnements_alertes
            ADD COLUMN IF NOT EXISTS courriel_destinataire VARCHAR(320);
    END IF;
END
$$;
