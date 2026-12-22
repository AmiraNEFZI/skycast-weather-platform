package com.ms1.ms1.service;

import com.ms1.ms1.client.IrrigationClient;
import com.ms1.ms1.dto.RestrictionResponse;
import com.ms1.ms1.exception.RemoteServiceException;
import feign.FeignException;
import feign.codec.DecodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Synchronous (OpenFeign + Eureka) communication with MS2, Amira's {@code irrigation-service}.
 */
@Service
public class IrrigationService {

    private static final Logger log = LoggerFactory.getLogger(IrrigationService.class);

    private final CityService cityService;
    private final IrrigationClient irrigationClient;

    public IrrigationService(CityService cityService, IrrigationClient irrigationClient) {
        this.cityService = cityService;
        this.irrigationClient = irrigationClient;
    }

    /**
     * Returns the active watering restrictions for a city.
     *
     * <p>The city is first validated locally ({@code 404} when unknown in MS1), then MS2 is called
     * synchronously with the contract city identifier as numeric text (e.g. {@code "6"}). Remote
     * failures are translated to contract error statuses instead of leaking Feign exceptions.</p>
     */
    public List<RestrictionResponse> findActiveRestrictions(Long cityId) {
        cityService.getById(cityId); // throws CityNotFoundException (404) for an unknown city
        String villeId = String.valueOf(cityId);
        try {
            List<RestrictionResponse> restrictions = irrigationClient.activeRestrictions(villeId);
            return restrictions == null ? List.of() : restrictions;
        } catch (DecodeException ex) {
            log.warn("MS2 irrigation-service returned an unreadable response for villeId={}: {}",
                    villeId, ex.getMessage());
            throw new RemoteServiceException(HttpStatus.BAD_GATEWAY,
                    "Irrigation service returned an unreadable response", ex);
        } catch (FeignException ex) {
            int status = ex.status();
            log.warn("MS2 irrigation-service call failed for villeId={} with status {}: {}",
                    villeId, status, ex.getMessage());
            if (status == 404) {
                throw new RemoteServiceException(HttpStatus.NOT_FOUND,
                        "Irrigation resource not found for city " + cityId, ex);
            }
            if (status == 409) {
                throw new RemoteServiceException(HttpStatus.CONFLICT,
                        "Irrigation service reported a conflict for city " + cityId, ex);
            }
            if (status == 401 || status == 403) {
                HttpStatus mapped = status == 401 ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN;
                throw new RemoteServiceException(mapped,
                        "Irrigation service refused the request", ex);
            }
            throw new RemoteServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Irrigation service is currently unavailable. Please try again later.", ex);
        } catch (RuntimeException ex) {
            // e.g. no irrigation-service instance registered in Eureka or an I/O failure
            log.warn("MS2 irrigation-service unavailable for villeId={}: {}", villeId, ex.getMessage());
            throw new RemoteServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Irrigation service is currently unavailable. Please try again later.", ex);
        }
    }
}
