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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Prévision météo d'une ville pour une journée entière.
 * Index unique (villeId + date) pour éviter les doublons.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "previsions_quotidiennes")
@CompoundIndex(name = "ville_date_unique", def = "{'villeId': 1, 'date': 1}", unique = true)
public class PrevisionQuotidienne {

    @Id
    private String id;

    /** Identifiant de la ville dans MS1 */
    private String villeId;

    /** Jour concerné par la prévision */
    private LocalDate date;

    /** Température minimale du jour en °C */
    private Double temperatureMin;

    /** Température maximale du jour en °C */
    private Double temperatureMax;

    /** Probabilité maximale de pluie du jour en % – null si non renseignée */
    private Integer probabilitePluie;

    /** Condition météo de la journée */
    private ConditionMeteo condition;

    /** Origine : OPEN_METEO ou MANUELLE */
    private SourcePrevision source;

    /** sub Keycloak de l'admin auteur/correcteur – vide si OPEN_METEO */
    private String modifiePar;

    /** Date de la dernière modification */
    private LocalDateTime modifieLe;
}
