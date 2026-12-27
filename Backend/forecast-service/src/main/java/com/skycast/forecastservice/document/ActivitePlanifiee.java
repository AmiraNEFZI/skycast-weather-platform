package com.skycast.forecastservice.document;

import com.skycast.forecastservice.enums.StatutModeration;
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

    /** Heure de début de l'activité (0-23) */
    private Integer heureDebut;

    /** Durée en heures (1-24) */
    private Integer dureeHeures;

    /** Verdict calculé par MS3 */
    private VerdictActivite verdict;

    /** Explication courte du verdict */
    private String resume;

    /** Commentaire facultatif (280 car. max) */
    private String commentaire;

    // ══════════════════════════════════════════════════════════════════════════
    // CHAMPS DE MODÉRATION ADMINISTRATIVE
    // ══════════════════════════════════════════════════════════════════════════

    /** Statut de modération (NORMAL par défaut) */
    @Builder.Default
    private StatutModeration statutModeration = StatutModeration.NORMAL;

    /** Note administrative laissée par un modérateur */
    private String noteAdministrative;

    /** ID de l'administrateur qui a laissé la note */
    private String adminModerateur;

    /** Date de la dernière action de modération */
    private LocalDateTime dateModerationAdmin;

    // ══════════════════════════════════════════════════════════════════════════

    /** Géré automatiquement par le serveur */
    private LocalDateTime creeLe;

    /** Géré automatiquement par le serveur */
    private LocalDateTime modifieLe;
}
