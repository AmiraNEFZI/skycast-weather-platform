package com.skycast.forecastservice.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Paramètres de synchronisation automatique des prévisions pour une ville.
 * Une seule configuration est autorisée par ville (index unique villeId).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "configurations_synchronisation")
public class ConfigurationSynchronisation {

    @Id
    private String id;

    /** Identifiant de la ville dans MS1 – unique par ville */
    @Indexed(unique = true)
    private String villeId;

    /** Synchronisation activée (true par défaut) */
    private Boolean active;

    /** Intervalle entre deux synchronisations en heures [1 ; 24], 3 h par défaut */
    private Integer frequenceHeures;

    /** Nombre de jours de prévision à récupérer [1 ; 7], 7 par d��faut */
    private Integer joursPrevision;

    /** Date et heure de la dernière synchronisation */
    private LocalDateTime derniereSynchro;

    /** SUCCES ou ECHEC */
    private String statutDerniereSynchro;

    /** sub Keycloak du dernier admin ayant modifié la configuration */
    private String modifiePar;
}
