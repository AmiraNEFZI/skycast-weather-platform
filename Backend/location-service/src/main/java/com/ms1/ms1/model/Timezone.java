package com.ms1.ms1.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Named {@code Timezone} (not {@code TimeZone}) to avoid clashing with {@link java.util.TimeZone}.
 */
@Entity
@Table(name = "timezones")
public class Timezone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "iana_name", nullable = false, unique = true, length = 100)
    private String ianaName;

    protected Timezone() {
        // required by JPA
    }

    public Timezone(String name, String ianaName) {
        this.name = name;
        this.ianaName = ianaName;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getIanaName() { return ianaName; }
    public void setIanaName(String ianaName) { this.ianaName = ianaName; }
}
