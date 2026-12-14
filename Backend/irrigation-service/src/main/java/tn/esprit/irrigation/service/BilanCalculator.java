package tn.esprit.irrigation.service;

import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.Stade;
import tn.esprit.irrigation.enums.TypeSol;

/** Calculs agronomiques purs (méthode FAO-56 simplifiée) : aucune dépendance Spring, facilement testable. */
public final class BilanCalculator {

    private BilanCalculator() {}

    public record Resultat(Stade stade, double kc, double etcMm, double drainageMm,
                           double reserveMm, int tauxRemplissage, Double autonomieJours) {}

    public static int dureeCycle(Culture c) {
        return c.getDureeInitialeJ() + c.getDureeDevJ() + c.getDureeMilieuJ() + c.getDureeFinJ();
    }

    /** Réserve utile RU (mm) = capacité du sol (mm/m) × profondeur des racines (m). */
    public static double reserveUtileMm(TypeSol sol, Culture c) {
        return r2(sol.getCapacite() * c.getProfondeurRacinesM());
    }

    /** Seuil de stress (mm) = (1 - p) × RU. */
    public static double seuilMm(Culture c, double ru) {
        return r2((1.0 - c.getFractionStress()) * ru);
    }

    /** jourIndex = jours écoulés depuis le semis (0 le jour du semis). */
    public static Stade stade(Culture c, long jourIndex) {
        long i = c.getDureeInitialeJ();
        long d = i + c.getDureeDevJ();
        long m = d + c.getDureeMilieuJ();
        if (jourIndex < i) return Stade.INITIAL;
        if (jourIndex < d) return Stade.DEVELOPPEMENT;
        if (jourIndex < m) return Stade.MILIEU;
        return Stade.FIN;
    }

    /** Kc interpolé linéairement en DEVELOPPEMENT (kcInitial → kcMilieu) et en FIN (kcMilieu → kcFin). */
    public static double kc(Culture c, long jourIndex) {
        long i = c.getDureeInitialeJ();
        long d = i + c.getDureeDevJ();
        long m = d + c.getDureeMilieuJ();
        switch (stade(c, jourIndex)) {
            case INITIAL: return c.getKcInitial();
            case DEVELOPPEMENT:
                return c.getKcInitial() + (c.getKcMilieu() - c.getKcInitial()) * (jourIndex - i) / (double) c.getDureeDevJ();
            case MILIEU: return c.getKcMilieu();
            default: {
                double frac = Math.min(1.0, (jourIndex - m) / (double) c.getDureeFinJ());
                return c.getKcMilieu() + (c.getKcFin() - c.getKcMilieu()) * frac;
            }
        }
    }

    /** reserve = min(RU, max(0, reservePrecedente + pluie + irrigation - ETc)) ; drainage = excédent au-delà de RU. */
    public static Resultat calculerJour(Culture c, double ru, double reservePrecedenteMm, long jourIndex,
                                        double et0Mm, double pluieMm, double irrigationMm) {
        double kc = kc(c, jourIndex);
        double etc = et0Mm * kc;
        double brut = reservePrecedenteMm + pluieMm + irrigationMm - etc;
        double drainage = Math.max(0.0, brut - ru);
        double reserve = Math.min(ru, Math.max(0.0, brut));
        int taux = (int) Math.round(reserve / ru * 100.0);
        double seuil = (1.0 - c.getFractionStress()) * ru;
        Double autonomie = etc > 0 ? Math.max(0.0, (reserve - seuil) / etc) : null;
        return new Resultat(stade(c, jourIndex), r2(kc), r2(etc), r2(drainage), r2(reserve), taux,
                autonomie == null ? null : r1(autonomie));
    }

    /** mm → m³ : volume = mm × hectares × 10 ÷ rendement. */
    public static double volumeM3(double mm, double surfaceHa, ModeIrrigation mode) {
        return r1(mm * surfaceHa * 10.0 / mode.getRendement());
    }

    /** m³ → mm reçus par la plante (inverse). */
    public static double quantiteMm(double volumeM3, double surfaceHa, ModeIrrigation mode) {
        return r2(volumeM3 * mode.getRendement() / (surfaceHa * 10.0));
    }

    /** Durée de pompage (h) = volume ÷ débit. */
    public static double dureeHeures(double volumeM3, double debitPompeM3h) {
        return r1(volumeM3 / debitPompeM3h);
    }

    public static double r1(double x) { return Math.round(x * 10.0) / 10.0; }
    public static double r2(double x) { return Math.round(x * 100.0) / 100.0; }
}
