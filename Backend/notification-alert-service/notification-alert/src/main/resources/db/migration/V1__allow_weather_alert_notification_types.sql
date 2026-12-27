DO $$
BEGIN
    IF to_regclass('public.notifications') IS NOT NULL THEN
        ALTER TABLE public.notifications
            DROP CONSTRAINT IF EXISTS notifications_type_check;

        ALTER TABLE public.notifications
            ADD CONSTRAINT notifications_type_check
            CHECK (type IN (
                'FAVORI_AJOUTE',
                'RESERVE_EAU_BASSE',
                'RESTRICTION_IRRIGATION',
                'BILAN_IRRIGATION_CALCULE',
                'ALERTE_AQI',
                'ALERTE_UV',
                'ALERTE_TEMPERATURE',
                'ALERTE_PROBABILITE_PLUIE'
            ));
    END IF;
END
$$;
