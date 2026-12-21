package tn.esprit.irrigation.service;

import org.junit.jupiter.api.Test;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.Stade;
import tn.esprit.irrigation.enums.TypeSol;

import static org.junit.jupiter.api.Assertions.*;

class BilanCalculatorTest {

    private Culture createTomate() {
        Culture tomate = new Culture();
        tomate.setNom("Tomate");
        tomate.setKcInitial(0.6);
        tomate.setKcMilieu(1.15);
        tomate.setKcFin(0.8);
        tomate.setDureeInitialeJ(30);
        tomate.setDureeDevJ(40);
        tomate.setDureeMilieuJ(40);
        tomate.setDureeFinJ(25);
        tomate.setProfondeurRacinesM(0.7);
        tomate.setFractionStress(0.5);
        return tomate;
    }

    @Test
    void testReserveUtileMm() {
        Culture tomate = createTomate();
        double ru = BilanCalculator.reserveUtileMm(TypeSol.SABLEUX, tomate);
        assertEquals(42.0, ru, 0.01, "RU = 60 × 0.7 = 42");
    }

    @Test
    void testSeuilMm() {
        Culture tomate = createTomate();
        double ru = 42.0;
        double seuil = BilanCalculator.seuilMm(tomate, ru);
        assertEquals(21.0, seuil, 0.01, "Seuil = (1 - 0.5) × 42 = 21");
    }

    @Test
    void testStade() {
        Culture tomate = createTomate();
        assertEquals(Stade.INITIAL, BilanCalculator.stade(tomate, 29));
        assertEquals(Stade.DEVELOPPEMENT, BilanCalculator.stade(tomate, 30));
        assertEquals(Stade.MILIEU, BilanCalculator.stade(tomate, 70));
        assertEquals(Stade.MILIEU, BilanCalculator.stade(tomate, 80));
        assertEquals(Stade.FIN, BilanCalculator.stade(tomate, 110));
    }

    @Test
    void testKcMilieu() {
        Culture tomate = createTomate();
        double kc = BilanCalculator.kc(tomate, 80);
        assertEquals(1.15, kc, 0.01, "Kc au jour 80 (MILIEU) = 1.15");
    }

    @Test
    void testKcInterpoleDeveloppement() {
        Culture tomate = createTomate();
        // Jour 35 : 5 jours après le début du développement (jour 30), durée dev = 40
        // kc = 0.6 + (1.15 - 0.6) × 5/40 = 0.6 + 0.55 × 0.125 = 0.66875 ≈ 0.67
        double kc = BilanCalculator.kc(tomate, 35);
        assertEquals(0.67, kc, 0.01, "Kc interpolé au jour 35");
    }

    @Test
    void testCalculerJourSansDebordement() {
        Culture tomate = createTomate();
        double ru = 42.0;
        
        // Jour 80, stade MILIEU, kc = 1.15
        // ETc = 5.5 × 1.15 = 6.325 ≈ 6.33
        // Reserve = 42 + 0 + 0 - 6.33 = 35.67
        BilanCalculator.Resultat r1 = BilanCalculator.calculerJour(tomate, ru, 42.0, 80, 5.5, 0, 0);
        assertEquals(Stade.MILIEU, r1.stade());
        assertEquals(1.15, r1.kc(), 0.01);
        assertEquals(6.33, r1.etcMm(), 0.01);
        assertEquals(0.0, r1.drainageMm(), 0.01);
        assertEquals(35.67, r1.reserveMm(), 0.02);
        assertEquals(85, r1.tauxRemplissage());

        // Jour suivant : ET0 = 6.0
        // ETc = 6.0 × 1.15 = 6.9
        // Reserve = 35.67 + 0 + 0 - 6.9 = 28.77
        BilanCalculator.Resultat r2 = BilanCalculator.calculerJour(tomate, ru, 35.67, 81, 6.0, 0, 0);
        assertEquals(28.77, r2.reserveMm(), 0.02);

        // Jour suivant : ET0 = 6.5
        // ETc = 6.5 × 1.15 = 7.475 ≈ 7.48
        // Reserve = 28.77 + 0 + 0 - 7.48 = 21.29 ≈ 21.30
        BilanCalculator.Resultat r3 = BilanCalculator.calculerJour(tomate, ru, 28.77, 82, 6.5, 0, 0);
        assertEquals(21.30, r3.reserveMm(), 0.02);

        // Jour suivant : ET0 = 4.46
        // ETc = 4.46 × 1.15 = 5.129 ≈ 5.13
        // Reserve = 21.30 + 0 + 0 - 5.13 = 16.17
        BilanCalculator.Resultat r4 = BilanCalculator.calculerJour(tomate, ru, 21.30, 83, 4.46, 0, 0);
        assertEquals(16.17, r4.reserveMm(), 0.02);
    }

    @Test
    void testCalculerJourAvecDebordement() {
        Culture tomate = createTomate();
        double ru = 42.0;
        
        // Reserve = 40, ET0 = 3, pluie = 20, irrigation = 0
        // ETc = 3 × 1.15 = 3.45
        // Brut = 40 + 20 + 0 - 3.45 = 56.55
        // Drainage = 56.55 - 42 = 14.55
        // Reserve = 42
        BilanCalculator.Resultat r = BilanCalculator.calculerJour(tomate, ru, 40.0, 80, 3.0, 20.0, 0);
        assertEquals(42.0, r.reserveMm(), 0.01);
        assertEquals(14.55, r.drainageMm(), 0.02);
        assertEquals(100, r.tauxRemplissage());
    }

    @Test
    void testBesoinIrrigation() {
        Culture tomate = createTomate();
        double ru = 42.0;
        double reserveActuelle = 16.17;
        
        // Besoin = RU - reserve = 42 - 16.17 = 25.83 mm
        double besoinMm = ru - reserveActuelle;
        assertEquals(25.83, besoinMm, 0.01);

        // Volume = 25.83 × 0.5 ha × 10 / 0.9 = 143.5 m³
        double volumeM3 = BilanCalculator.volumeM3(besoinMm, 0.5, ModeIrrigation.GOUTTE);
        assertEquals(143.5, volumeM3, 0.1);

        // Durée = 143.5 / 30 = 4.78 ≈ 4.8 h
        double dureeH = BilanCalculator.dureeHeures(volumeM3, 30.0);
        assertEquals(4.8, dureeH, 0.1);
    }

    @Test
    void testQuantiteMmInverse() {
        // Si on applique 143.5 m³ sur 0.5 ha avec GOUTTE (rendement 0.9)
        // quantiteMm = 143.5 × 0.9 / (0.5 × 10) = 129.15 / 5 = 25.83 mm
        double quantiteMm = BilanCalculator.quantiteMm(143.5, 0.5, ModeIrrigation.GOUTTE);
        assertEquals(25.83, quantiteMm, 0.02);
    }

    @Test
    void testDureeCycle() {
        Culture tomate = createTomate();
        int duree = BilanCalculator.dureeCycle(tomate);
        assertEquals(135, duree, "30 + 40 + 40 + 25 = 135");
    }
}
