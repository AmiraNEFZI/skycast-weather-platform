package com.ms1.ms1.repository;

import com.ms1.ms1.model.AlertStatus;
import com.ms1.ms1.model.CityAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CityAlertRepository extends JpaRepository<CityAlert, Long> {

    /** Active alerts for a city, most recent first, for {@code GET /cities/{cityId}/alerts}. */
    List<CityAlert> findByCityIdAndStatusOrderByOccurredAtDesc(Long cityId, AlertStatus status);
}
