package com.ms1.ms1;

import com.ms1.ms1.config.SecurityConfig;
import com.ms1.ms1.controller.CityRestrictionReadModelController;
import com.ms1.ms1.dto.CityRestrictionResponse;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.service.CityRestrictionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer test for the asynchronous MS2 -> MS1 restriction read model endpoints. */
@WebMvcTest(CityRestrictionReadModelController.class)
@Import(SecurityConfig.class)
class CityRestrictionReadModelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CityRestrictionService cityRestrictionService;

    private static CityRestrictionResponse response() {
        return new CityRestrictionResponse(
                42L, 6L, "6", "Sfax",
                LocalDate.of(2026, 12, 27), LocalDate.of(2026, 12, 31),
                "Sécheresse", "ACTIVE", Instant.parse("2026-12-26T10:00:00Z"));
    }

    @Test
    void cityRestrictionsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/cities/6/irrigation-restrictions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cityRestrictionsReturnMirroredMs2PayloadForUserRole() throws Exception {
        when(cityRestrictionService.forCity(6L)).thenReturn(List.of(response()));

        mockMvc.perform(get("/cities/6/irrigation-restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].restrictionId").value(42))
                .andExpect(jsonPath("$[0].cityId").value(6))
                .andExpect(jsonPath("$[0].villeId").value("6"))
                .andExpect(jsonPath("$[0].cityName").value("Sfax"))
                .andExpect(jsonPath("$[0].dateDebut").value("2026-12-27"))
                .andExpect(jsonPath("$[0].dateFin").value("2026-12-31"))
                .andExpect(jsonPath("$[0].motif").value("Sécheresse"))
                .andExpect(jsonPath("$[0].statut").value("ACTIVE"))
                .andExpect(jsonPath("$[0].occurredAt").value("2026-12-26T10:00:00Z"));
    }

    @Test
    void unknownCityReturns404ProblemDetail() throws Exception {
        when(cityRestrictionService.forCity(999L)).thenThrow(new CityNotFoundException(999L));

        mockMvc.perform(get("/cities/999/irrigation-restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void allRestrictionsRequireAuthenticationAndAreAvailableToAdmin() throws Exception {
        mockMvc.perform(get("/locations/restrictions"))
                .andExpect(status().isUnauthorized());

        when(cityRestrictionService.listAll()).thenReturn(List.of(response()));

        mockMvc.perform(get("/locations/restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].restrictionId").value(42))
                .andExpect(jsonPath("$[0].cityName").value("Sfax"));
    }
}
