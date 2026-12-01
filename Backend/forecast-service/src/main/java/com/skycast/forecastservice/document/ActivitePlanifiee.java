package com.skycast.forecastservice.document;

import com.skycast.forecastservice.enums.TypeActivite;
import com.skycast.forecastservice.enums.VerdictActivite;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Activité de plein air planifiée par un utilisateur.
 * Le verdict est calculé par MS3 à partir de la prévision quotidienne.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "activites_planifiees")
public class ActivitePlanifiee {

    @Id
    private String id;

    /** Identifiant de la ville dans MS1 */
    private String villeId;

    /** sub Keycloak de l'auteur – positionné par le serveur depuis le JWT */
    @Indexed
    private String auteurId;

    /** Intitulé de l'activité (obligatoire, 80 car. max) */
    private String titre;

    /** Nature de l'activité */
    private TypeActivite typeActivite;

    /** Jour prévu dans les 7 prochains jours */
    @Indexed
    private LocalDate dateActivite;

    /** Verdict calculé par MS3 */
    private VerdictActivite verdict;

    /** Explication courte du verdict */
    private String resume;

    /** Commentaire facultatif (280 car. max) */
    private String commentaire;

    /** Géré automatiquement par le serveur */
    private LocalDateTime creeLe;

    /** Géré automatiquement par le serveur */
    private LocalDateTime modifieLe;
}
