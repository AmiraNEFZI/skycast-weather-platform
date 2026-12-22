package com.ms1.ms1.repository;

import com.ms1.ms1.model.City;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CityRepository extends JpaRepository<City, Long> {

    /** Finds a city previously stored from Open-Meteo, so repeated searches update instead of duplicating. */
    Optional<City> findByOpenMeteoId(Long openMeteoId);

    /** Finds a city by its stable String identifier (used by MS2/MS3, e.g. {@code sfax}). */
    Optional<City> findByVilleId(String villeId);

    boolean existsByVilleId(String villeId);

    /** Local catalogue search used by {@code GET /cities?name=}. */
    List<City> findTop20ByNameContainingIgnoreCaseOrderByNameAsc(String name);

    /** Admin paginated search. */
    Page<City> findByNameContainingIgnoreCase(String name, Pageable pageable);

    /** Duplicate detection: several countries may have a city with the same name. */
    Optional<City> findByCountryIdAndNameIgnoreCase(Long countryId, String name);

    long countByCountryId(Long countryId);

    long countByTimezoneId(Long timezoneId);
}
