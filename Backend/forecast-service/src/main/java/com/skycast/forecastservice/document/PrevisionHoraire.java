package com.skycast.forecastservice.document;

import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Prévision météo pour une ville à une heure précise.
 * Index unique (ville_id + dateHeure) pour éviter les doublons.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "previsions_horaires")
@CompoundIndex(name = "ville_dateHeure_unique", def = "{'villeId': 1, 'dateHeure': 1}", unique = true)
public class PrevisionHoraire {

    @Id
    private String id;

    /** Identifiant de la ville dans MS1 */
    private String villeId;

    /** Date et heure de la prévision */
    private LocalDateTime dateHeure;

    /** Température en °C  [-90 ; 60] */
    private Double temperature;

    /** Probabilité de pluie [0 ; 100] */
    private Integer probabilitePluie;

    /** Condition météo normalisée */
    private ConditionMeteo condition;

    /** Origine : OPEN_METEO ou MANUELLE */
    private SourcePrevision source;

    /** sub Keycloak de l'admin auteur/correcteur – vide si OPEN_METEO */
    private String modifiePar;

    /** Date de la dernière modification */
    private LocalDateTime modifieLe;
}
