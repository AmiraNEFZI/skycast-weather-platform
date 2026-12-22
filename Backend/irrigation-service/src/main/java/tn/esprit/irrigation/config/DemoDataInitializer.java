package tn.esprit.irrigation.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Irrigation;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.entity.RestrictionIrrigation;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.enums.TypeSol;
import tn.esprit.irrigation.repository.CultureRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.repository.RestrictionIrrigationRepository;
import tn.esprit.irrigation.service.BilanCalculator;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Initialisation automatique de données de démonstration au démarrage de MS2.
 * Idempotent (marqueur [DEMO]) : peut être relancé sans créer de doublons.
 * Désactivable via irrigation.seed.enabled=false.
 */
@Component
@Order(2)  // Après DataInitializer (cultures)
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "irrigation.seed.enabled", havingValue = "true")
public class DemoDataInitializer implements CommandLineRunner {

    private final ParcelleRepository parcelleRepository;
    private final IrrigationRepository irrigationRepository;
    private final RestrictionIrrigationRepository restrictionRepository;
    private final CultureRepository cultureRepository;

    @org.springframework.beans.factory.annotation.Value("${irrigation.seed.owner-id}")
    private String ownerId;

    @org.springframework.beans.factory.annotation.Value("${irrigation.seed.owner-name}")
    private String ownerName;

    @org.springframework.beans.factory.annotation.Value("${irrigation.seed.city-ids}")
    private String cityIdsStr;

    @Override
    public void run(String... args) {
        try {
            log.info("Initialisation des données de démonstration...");

            // Parser les IDs des villes
            List<String> cityIds = Arrays.asList(cityIdsStr.split(","));
            if (cityIds.size() < 4) {
                log.warn("Moins de 4 city-ids configurés, les villes seront répétées cycliquement");
            }

            int parcellesCreees = 0;
            int irrigationsCreees = 0;
            int restrictionsCreees = 0;

            // Créer les 4 parcelles de démo
            parcellesCreees += creerParcelleDemoSiNecessaire(
                    "[DEMO] Tomates – Tunis", "Tomate", 
                    getCityId(cityIds, 0), "Tunis",
                    36.8065, 10.1815, 2.5, 35, 
                    ModeIrrigation.GOUTTE, 20.0, TypeSol.LIMONEUX
            );
            
            parcellesCreees += creerParcelleDemoSiNecessaire(
                    "[DEMO] Pommes de terre – Sousse", "Pomme de terre",
                    getCityId(cityIds, 1), "Sousse",
                    35.8256, 10.6084, 1.8, 30,
                    ModeIrrigation.ASPERSION, 25.0, TypeSol.SABLEUX
            );
            
            parcellesCreees += creerParcelleDemoSiNecessaire(
                    "[DEMO] Maïs – Sfax", "Maïs",
                    getCityId(cityIds, 2), "Sfax",
                    34.7406, 10.7603, 4.0, 45,
                    ModeIrrigation.GRAVITAIRE, 30.0, TypeSol.ARGILEUX
            );
            
            parcellesCreees += creerParcelleDemoSiNecessaire(
                    "[DEMO] Blé – Monastir", "Blé",
                    getCityId(cityIds, 3), "Monastir",
                    35.777, 10.8262, 3.0, 50,
                    ModeIrrigation.ASPERSION, 22.0, TypeSol.LIMONEUX
            );

            // Créer les irrigations pour chaque parcelle [DEMO]
            List<Parcelle> parcellesDemo = parcelleRepository.findAll().stream()
                    .filter(p -> p.getNom().startsWith("[DEMO]"))
                    .toList();

            for (Parcelle parcelle : parcellesDemo) {
                irrigationsCreees += creerIrrigationsSiNecessaire(parcelle);
            }

            // Créer les 2 restrictions
            restrictionsCreees += creerRestrictionSiNecessaire(
                    "[DEMO] Restriction préventive – Tunis",
                    getCityId(cityIds, 0), "Tunis",
                    LocalDate.now().minusDays(1),
                    LocalDate.now().plusDays(3)
            );

            restrictionsCreees += creerRestrictionSiNecessaire(
                    "[DEMO] Ancienne restriction – Sousse",
                    getCityId(cityIds, 1), "Sousse",
                    LocalDate.now().minusDays(20),
                    LocalDate.now().minusDays(15)
            );

            log.info("Données démo : {} parcelle(s), {} irrigation(s), {} restriction(s) créée(s)",
                    parcellesCreees, irrigationsCreees, restrictionsCreees);

        } catch (Exception e) {
            log.warn("Erreur lors de l'initialisation des données de démonstration (non bloquant) : {}", 
                    e.getMessage());
        }
    }

    private String getCityId(List<String> cityIds, int index) {
        return cityIds.get(index % cityIds.size()).trim();
    }

    private int creerParcelleDemoSiNecessaire(String nom, String cultureName, 
                                               String villeId, String villeNom,
                                               double latitude, double longitude,
                                               double surfaceHa, int joursSemis,
                                               ModeIrrigation modeIrrigation, double debitPompe,
                                               TypeSol typeSol) {
        try {
            // Vérifier si la parcelle existe déjà
            Optional<Parcelle> existante = parcelleRepository.findAll().stream()
                    .filter(p -> p.getNom().equals(nom))
                    .findFirst();

            if (existante.isPresent()) {
                // Parcelle existe : vérifier si le propriétaire a changé
                Parcelle p = existante.get();
                if (!p.getUserId().equals(ownerId)) {
                    p.setUserId(ownerId);
                    p.setProprietaireNom(ownerName);
                    parcelleRepository.save(p);
                    log.debug("Propriétaire mis à jour pour : {}", nom);
                }
                return 0;  // Pas de nouvelle création
            }

            // Trouver la culture
            Optional<Culture> culture = cultureRepository.findAll().stream()
                    .filter(c -> c.getNom().equalsIgnoreCase(cultureName))
                    .findFirst();

            if (culture.isEmpty()) {
                log.warn("Culture '{}' introuvable, parcelle '{}' ignorée", cultureName, nom);
                return 0;
            }

            // Calculer la réserve utile (même formule que ParcelleService)
            double reserveUtileMm = calculerReserveUtile(typeSol, culture.get().getProfondeurRacinesM());

            // Créer la parcelle
            Parcelle parcelle = new Parcelle();
            parcelle.setNom(nom);
            parcelle.setUserId(ownerId);
            parcelle.setProprietaireNom(ownerName);
            parcelle.setVilleId(villeId);
            parcelle.setVilleNom(villeNom);
            parcelle.setLatitude(latitude);
            parcelle.setLongitude(longitude);
            parcelle.setCulture(culture.get());
            parcelle.setSurfaceHa(surfaceHa);
            parcelle.setDateSemis(LocalDate.now().minusDays(joursSemis));
            parcelle.setTypeSol(typeSol);
            parcelle.setModeIrrigation(modeIrrigation);
            parcelle.setDebitPompeM3h(debitPompe);
            parcelle.setReserveUtileMm(reserveUtileMm);
            parcelle.setStatut(StatutParcelle.ACTIVE);

            parcelleRepository.save(parcelle);
            log.debug("Parcelle démo créée : {}", nom);
            return 1;

        } catch (Exception e) {
            log.warn("Erreur création parcelle '{}' : {}", nom, e.getMessage());
            return 0;
        }
    }

    private double calculerReserveUtile(TypeSol typeSol, double profondeurRacinesM) {
        // Humidité à la capacité au champ et point de flétrissement (en %)
        double thetaFC, thetaPWP;
        
        switch (typeSol) {
            case SABLEUX:
                thetaFC = 15.0;
                thetaPWP = 5.0;
                break;
            case LIMONEUX:
                thetaFC = 30.0;
                thetaPWP = 12.0;
                break;
            case ARGILEUX:
                thetaFC = 40.0;
                thetaPWP = 20.0;
                break;
            default:
                thetaFC = 25.0;
                thetaPWP = 10.0;
        }
        
        // RU (mm) = (θFC - θPWP) × profondeur racines (mm) / 100
        return (thetaFC - thetaPWP) * profondeurRacinesM * 1000.0 / 100.0;
    }

    private int creerIrrigationsSiNecessaire(Parcelle parcelle) {
        try {
            // Vérifier si la parcelle a déjà des irrigations
            if (irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(parcelle.getId()).size() > 0) {
                return 0;  // Déjà des irrigations
            }

            int count = 0;
            
            // Irrigation 1 : il y a 8 jours, 1.5h
            count += creerIrrigation(parcelle, LocalDate.now().minusDays(8), 1.5);
            
            // Irrigation 2 : il y a 5 jours, 2h
            count += creerIrrigation(parcelle, LocalDate.now().minusDays(5), 2.0);
            
            // Irrigation 3 : il y a 2 jours, 2.5h
            count += creerIrrigation(parcelle, LocalDate.now().minusDays(2), 2.5);

            return count;

        } catch (Exception e) {
            log.warn("Erreur création irrigations pour parcelle {} : {}", 
                    parcelle.getId(), e.getMessage());
            return 0;
        }
    }

    private int creerIrrigation(Parcelle parcelle, LocalDate date, double dureeH) {
        try {
            // Calculer volume et quantité (même logique que IrrigationService)
            double volumeM3 = parcelle.getDebitPompeM3h() * dureeH;
            double quantiteMm = BilanCalculator.quantiteMm(
                    volumeM3, 
                    parcelle.getSurfaceHa(), 
                    parcelle.getModeIrrigation()
            );

            Irrigation irrigation = new Irrigation();
            irrigation.setParcelle(parcelle);
            irrigation.setDateIrrigation(date);
            irrigation.setDureeH(dureeH);
            irrigation.setVolumeM3(volumeM3);
            irrigation.setQuantiteMm(quantiteMm);

            irrigationRepository.save(irrigation);
            return 1;

        } catch (Exception e) {
            log.warn("Erreur création irrigation pour date {} : {}", date, e.getMessage());
            return 0;
        }
    }

    private int creerRestrictionSiNecessaire(String motif, String villeId, String villeNom,
                                              LocalDate dateDebut, LocalDate dateFin) {
        try {
            // Vérifier si cette restriction existe déjà
            boolean existe = restrictionRepository.findAll().stream()
                    .anyMatch(r -> r.getMotif().equals(motif) && r.getVilleId().equals(villeId));

            if (existe) {
                return 0;  // Déjà existe
            }

            RestrictionIrrigation restriction = new RestrictionIrrigation();
            restriction.setVilleId(villeId);
            restriction.setVilleNom(villeNom);
            restriction.setDateDebut(dateDebut);
            restriction.setDateFin(dateFin);
            restriction.setMotif(motif);
            restriction.setCreePar("demo");

            restrictionRepository.save(restriction);
            log.debug("Restriction démo créée : {}", motif);
            return 1;

        } catch (Exception e) {
            log.warn("Erreur création restriction '{}' : {}", motif, e.getMessage());
            return 0;
        }
    }
}
