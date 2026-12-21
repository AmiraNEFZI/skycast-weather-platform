package com.ms1.ms1;

import com.ms1.ms1.config.SecurityConfig;
import com.ms1.ms1.controller.CityController;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.service.CatalogSyncService;
import com.ms1.ms1.service.CityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer test: no PostgreSQL or Open-Meteo needed. Services are mocked.
 */
@WebMvcTest(CityController.class)
@Import(SecurityConfig.class)
class Ms1ApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CityService cityService;

    @MockitoBean
    private CatalogSyncService catalogSyncService;

    @Test
    void getUnknownCityReturnsNotFound() throws Exception {
        when(cityService.getById(99L)).thenThrow(new CityNotFoundException(99L));

        mockMvc.perform(get("/cities/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchWithTooShortNameReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/cities").param("name", "a"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nearbyWithOutOfRangeLatitudeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/cities/nearby")
                        .param("latitude", "91")
                        .param("longitude", "10.18"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nearbyWithValidCoordinatesReturnsOk() throws Exception {
        when(cityService.findNearby(anyDouble(), anyDouble(), anyDouble())).thenReturn(List.of());

        mockMvc.perform(get("/cities/nearby")
                        .param("latitude", "36.8065")
                        .param("longitude", "10.1815"))
                .andExpect(status().isOk());
    }
}
