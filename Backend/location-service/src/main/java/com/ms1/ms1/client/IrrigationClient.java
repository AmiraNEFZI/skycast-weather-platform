package com.ms1.ms1.client;

import com.ms1.ms1.dto.RestrictionResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * OpenFeign client for MS2 (Amira's {@code irrigation-service}).
 *
 * <p>The client is resolved through Eureka by service name ({@code irrigation-service}), never by a
 * hardcoded URL or port (team contract §5). The caller's Keycloak bearer token is forwarded by
 * {@link com.ms1.ms1.config.IrrigationFeignConfig} because MS2 requires a USER/ADMIN token on this
 * endpoint.</p>
 */
@FeignClient(name = "irrigation-service")
public interface IrrigationClient {

    /**
     * Active watering restrictions for a city. {@code villeId} is the numeric MS1 city id written
     * as text (team contract §4), for example {@code "6"}.
     */
    @GetMapping("/api/irrigation/restrictions/actives")
    List<RestrictionResponse> activeRestrictions(@RequestParam("villeId") String villeId);
}
