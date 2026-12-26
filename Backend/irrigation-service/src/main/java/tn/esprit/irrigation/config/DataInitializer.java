package tn.esprit.irrigation.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.repository.CultureRepository;

@Component
@Order(1)  // Exécuté en premier : les cultures doivent exister avant le seeder de démo
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final CultureRepository cultureRepository;

    @Override
    public void run(String... args) {
        if (cultureRepository.count() == 0) {
            log.info("Initialisation des cultures de départ...");
            
            // Tomate: 0.6, 1.15, 0.8 ; 30, 40, 40, 25 ; racines 0.7 ; p 0.5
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
            cultureRepository.save(tomate);
            
            // Pomme de terre: 0.5, 1.15, 0.75 ; 25, 30, 45, 30 ; 0.5 ; 0.35
            Culture pommeDeTerre = new Culture();
            pommeDeTerre.setNom("Pomme de terre");
            pommeDeTerre.setKcInitial(0.5);
            pommeDeTerre.setKcMilieu(1.15);
            pommeDeTerre.setKcFin(0.75);
            pommeDeTerre.setDureeInitialeJ(25);
            pommeDeTerre.setDureeDevJ(30);
            pommeDeTerre.setDureeMilieuJ(45);
            pommeDeTerre.setDureeFinJ(30);
            pommeDeTerre.setProfondeurRacinesM(0.5);
            pommeDeTerre.setFractionStress(0.35);
            cultureRepository.save(pommeDeTerre);
            
            // Maïs: 0.3, 1.2, 0.6 ; 30, 50, 60, 40 ; 0.8 ; 0.55
            Culture mais = new Culture();
            mais.setNom("Maïs");
            mais.setKcInitial(0.3);
            mais.setKcMilieu(1.2);
            mais.setKcFin(0.6);
            mais.setDureeInitialeJ(30);
            mais.setDureeDevJ(50);
            mais.setDureeMilieuJ(60);
            mais.setDureeFinJ(40);
            mais.setProfondeurRacinesM(0.8);
            mais.setFractionStress(0.55);
            cultureRepository.save(mais);
            
            // Blé: 0.3, 1.15, 0.25 ; 20, 25, 60, 30 ; 1.0 ; 0.55
            Culture ble = new Culture();
            ble.setNom("Blé");
            ble.setKcInitial(0.3);
            ble.setKcMilieu(1.15);
            ble.setKcFin(0.25);
            ble.setDureeInitialeJ(20);
            ble.setDureeDevJ(25);
            ble.setDureeMilieuJ(60);
            ble.setDureeFinJ(30);
            ble.setProfondeurRacinesM(1.0);
            ble.setFractionStress(0.55);
            cultureRepository.save(ble);
            
            log.info("4 cultures initialisées avec succès");
        }
    }
}
