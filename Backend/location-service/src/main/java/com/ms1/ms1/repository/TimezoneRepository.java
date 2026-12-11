package com.ms1.ms1.repository;

import com.ms1.ms1.model.Timezone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TimezoneRepository extends JpaRepository<Timezone, Long> {

    Optional<Timezone> findByIanaName(String ianaName);
}
