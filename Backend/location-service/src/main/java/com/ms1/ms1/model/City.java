package com.ms1.ms1.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "cities", indexes = {
        @Index(name = "idx_cities_name", columnList = "name"),
        @Index(name = "idx_cities_country_id", columnList = "country_id"),
        @Index(name = "idx_cities_timezone_id", columnList = "timezone_id")
})
public class City {

    /** Stable identifier exposed to other services (MS4 stores it as locationId). */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Stable String identifier used by MS2/MS3 (for example {@code sfax}).
     * It is generated from the name and never changes when the city is renamed.
     */
    @Column(name = "ville_id", nullable = false, unique = true, length = 120)
    private String villeId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", nullable = false)
    private Country country;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "timezone_id", nullable = false)
    private Timezone timezone;

    @Column(name = "open_meteo_id")
    private Long openMeteoId;

    protected City() {
        // required by JPA
    }

    public City(String name, BigDecimal latitude, BigDecimal longitude,
                Country country, Timezone timezone, Long openMeteoId, String villeId) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.country = country;
        this.timezone = timezone;
        this.openMeteoId = openMeteoId;
        this.villeId = villeId;
    }

    public Long getId() { return id; }
    public String getVilleId() { return villeId; }
    public void setVilleId(String villeId) { this.villeId = villeId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public Country getCountry() { return country; }
    public void setCountry(Country country) { this.country = country; }
    public Timezone getTimezone() { return timezone; }
    public void setTimezone(Timezone timezone) { this.timezone = timezone; }
    public Long getOpenMeteoId() { return openMeteoId; }
    public void setOpenMeteoId(Long openMeteoId) { this.openMeteoId = openMeteoId; }
}
