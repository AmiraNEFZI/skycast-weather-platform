package com.ms1.ms1.service;

import com.ms1.ms1.client.IrrigationClient;
import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.RestrictionResponse;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.exception.RemoteServiceException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import feign.codec.DecodeException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IrrigationServiceTest {

    private final CityService cityService = mock(CityService.class);
    private final IrrigationClient irrigationClient = mock(IrrigationClient.class);
    private final IrrigationService service = new IrrigationService(cityService, irrigationClient);

    private static CityResponse sfax() {
        return new CityResponse(6L, "sfax", "Sfax",
                new BigDecimal("34.7406"), new BigDecimal("10.7603"),
                1L, "TN", "Tunisie", 1L, "Africa/Tunis", 2467454L);
    }

    private static Request request() {
        return Request.create(Request.HttpMethod.GET,
                "http://irrigation-service/api/irrigation/restrictions/actives?villeId=6",
                Map.of(), null, StandardCharsets.UTF_8, null);
    }

    private static FeignException feignStatus(int status) {
        Request request = request();
        Response response = Response.builder()
                .status(status)
                .reason("error")
                .request(request)
                .headers(Map.of())
                .build();
        return FeignException.errorStatus("IrrigationClient#activeRestrictions", response);
    }

    @Test
    void callsMs2WithNumericCityIdAsTextAndReturnsRestrictions() {
        when(cityService.getById(6L)).thenReturn(sfax());
        List<RestrictionResponse> restrictions = List.of(new RestrictionResponse(
                5L, "6", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                "Secheresse", "admin-user", "ACTIVE"));
        when(irrigationClient.activeRestrictions("6")).thenReturn(restrictions);

        List<RestrictionResponse> result = service.findActiveRestrictions(6L);

        assertThat(result).isEqualTo(restrictions);
        verify(cityService).getById(6L);
        verify(irrigationClient).activeRestrictions("6");
    }

    @Test
    void nullRemoteListIsReturnedAsEmptyList() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6")).thenReturn(null);

        assertThat(service.findActiveRestrictions(6L)).isEmpty();
    }

    @Test
    void unknownCityThrows404WithoutCallingMs2() {
        when(cityService.getById(99L)).thenThrow(new CityNotFoundException(99L));

        assertThatThrownBy(() -> service.findActiveRestrictions(99L))
                .isInstanceOf(CityNotFoundException.class);
        verifyNoInteractions(irrigationClient);
    }

    @Test
    void remoteNotFoundIsTranslatedTo404() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6")).thenThrow(feignStatus(404));

        assertThatThrownBy(() -> service.findActiveRestrictions(6L))
                .isInstanceOfSatisfying(RemoteServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void remoteConflictIsTranslatedTo409() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6")).thenThrow(feignStatus(409));

        assertThatThrownBy(() -> service.findActiveRestrictions(6L))
                .isInstanceOfSatisfying(RemoteServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void remoteUnauthorizedIsTranslatedTo401() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6")).thenThrow(feignStatus(401));

        assertThatThrownBy(() -> service.findActiveRestrictions(6L))
                .isInstanceOfSatisfying(RemoteServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void unreadableRemoteResponseIsTranslatedTo502() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6"))
                .thenThrow(new DecodeException(200, "bad json", request(), new RuntimeException("decode")));

        assertThatThrownBy(() -> service.findActiveRestrictions(6L))
                .isInstanceOfSatisfying(RemoteServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void remoteServerErrorIsTranslatedTo503() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6")).thenThrow(feignStatus(500));

        assertThatThrownBy(() -> service.findActiveRestrictions(6L))
                .isInstanceOfSatisfying(RemoteServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void noEurekaInstanceIsTranslatedTo503() {
        when(cityService.getById(6L)).thenReturn(sfax());
        when(irrigationClient.activeRestrictions("6"))
                .thenThrow(new IllegalStateException("No instances available for irrigation-service"));

        assertThatThrownBy(() -> service.findActiveRestrictions(6L))
                .isInstanceOfSatisfying(RemoteServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
