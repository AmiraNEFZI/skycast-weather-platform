package tn.esprit.weatherhistory.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "import_log",
       indexes = {
           @Index(name = "idx_import_log_ville", columnList = "ville_id"),
           @Index(name = "idx_import_log_statut", columnList = "statut")
       })
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ville_id", nullable = false, length = 20)
    private String villeId;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "nb_lignes", nullable = false)
    private Integer nbLignes = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutImport statut;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public enum StatutImport {
        SUCCESS,  // Toutes les lignes importées
        PARTIAL,  // Certaines lignes importées, d'autres en erreur
        FAILED    // Aucune ligne importée (erreur API, timeout, etc.)
    }
}
