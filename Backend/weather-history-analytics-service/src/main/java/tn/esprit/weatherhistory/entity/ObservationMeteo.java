package tn.esprit.weatherhistory.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "observation_meteo",
       uniqueConstraints = @UniqueConstraint(name = "uq_ville_date", columnNames = {"ville_id", "date_observation"}),
       indexes = {
           @Index(name = "idx_observation_ville_date", columnList = "ville_id, date_observation"),
           @Index(name = "idx_observation_date", columnList = "date_observation")
       })
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ObservationMeteo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ville_id", nullable = false, length = 20)
    private String villeId;

    @Column(name = "ville_nom", length = 120)
    private String villeNom;

    @Column(name = "date_observation", nullable = false)
    private LocalDate dateObservation;

    @Column(name = "temp_min")
    private Double tempMin;

    @Column(name = "temp_max")
    private Double tempMax;

    @Column(name = "temp_moy")
    private Double tempMoy;

    @Column(name = "precipitation_mm")
    private Double precipitationMm;

    @Column(name = "vent_max_kmh")
    private Double ventMaxKmh;

    @Column(name = "humidite_pct")
    private Double humiditePct;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 30)
    private SourceDonnees source;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum SourceDonnees {
        MANUEL,      // Saisie manuelle par admin
        OPEN_METEO,  // Import depuis Open-Meteo Archive
        MS3          // Import depuis forecast-service (MS3)
    }
}
