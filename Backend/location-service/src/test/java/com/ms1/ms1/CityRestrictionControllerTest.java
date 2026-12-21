package com.ms1.ms1;

import com.ms1.ms1.client.IrrigationClient;
import com.ms1.ms1.config.SecurityConfig;
import com.ms1.ms1.controller.CityRestrictionController;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.service.CityService;
import com.ms1.ms1.service.IrrigationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer test for the MS2-backed restrictions endpoint and its error translation. */
@WebMvcTest(CityRestrictionController.class)
@Import({SecurityConfig.class, IrrigationService.class})
class CityRestrictionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CityService cityService;

    @MockitoBean
    private IrrigationClient irrigationClient;

    @Test
    void unknownCityReturns404ProblemDetail() throws Exception {
        when(cityService.getById(99L)).thenThrow(new CityNotFoundException(99L));

        mockMvc.perform(get("/cities/99/restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void ms2UnavailableReturns503ProblemDetail() throws Exception {
        when(cityService.getById(6L)).thenReturn(null);
        when(irrigationClient.activeRestrictions("6"))
                .thenThrow(new IllegalStateException("No instances available for irrigation-service"));

        mockMvc.perform(get("/cities/6/restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(HttpStatus.SERVICE_UNAVAILABLE.value()))
                .andExpect(jsonPath("$.detail")
                        .value("Irrigation service is currently unavailable. Please try again later."));
    }
}
