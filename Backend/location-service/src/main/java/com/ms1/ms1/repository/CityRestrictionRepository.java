package com.ms1.ms1.repository;

import com.ms1.ms1.model.CityRestriction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CityRestrictionRepository extends JpaRepository<CityRestriction, Long> {

    /** Non-deleted restrictions for a city, ordered by start date, for the city read endpoint. */
    List<CityRestriction> findByCityIdAndDeletedFalseOrderByDateDebutAsc(Long cityId);

    /** All non-deleted restrictions known to MS1, for the global read model endpoint. */
    List<CityRestriction> findByDeletedFalseOrderByCityIdAscDateDebutAsc();
}
