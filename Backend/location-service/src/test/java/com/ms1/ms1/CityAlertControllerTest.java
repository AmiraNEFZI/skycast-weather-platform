package com.ms1.ms1;

import com.ms1.ms1.config.SecurityConfig;
import com.ms1.ms1.controller.CityAlertController;
import com.ms1.ms1.dto.CityAlertResponse;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.service.CityAlertService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer test for the public city-alert read model endpoint. */
@WebMvcTest(CityAlertController.class)
@Import(SecurityConfig.class)
class CityAlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CityAlertService cityAlertService;

    @Test
    void activeAlertsArePublicAndReturnMirroredMs5Payload() throws Exception {
        when(cityAlertService.activeForCity(6L)).thenReturn(List.of(new CityAlertResponse(
                101L, 6L, "6", "Sfax", "HEATWAVE", "HIGH",
                "Canicule", "Temperatures > 40 C",
                Instant.parse("2026-12-26T10:00:00Z"), "ACTIVE")));

        mockMvc.perform(get("/cities/6/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertId").value(101))
                .andExpect(jsonPath("$[0].cityId").value(6))
                .andExpect(jsonPath("$[0].villeId").value("6"))
                .andExpect(jsonPath("$[0].cityName").value("Sfax"))
                .andExpect(jsonPath("$[0].alertType").value("HEATWAVE"))
                .andExpect(jsonPath("$[0].severity").value("HIGH"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }

    @Test
    void unknownCityReturns404ProblemDetail() throws Exception {
        when(cityAlertService.activeForCity(999L)).thenThrow(new CityNotFoundException(999L));

        mockMvc.perform(get("/cities/999/alerts"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
