package com.ms1.ms1.repository;

import com.ms1.ms1.model.City;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CityRepository extends JpaRepository<City, Long> {

    /** Finds a city previously stored from Open-Meteo, so repeated searches update instead of duplicating. */
    Optional<City> findByOpenMeteoId(Long openMeteoId);
}
