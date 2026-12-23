package com.ms1.ms1;

import com.ms1.ms1.config.SecurityConfig;
import com.ms1.ms1.controller.AdminCityController;
import com.ms1.ms1.controller.AdminCountryController;
import com.ms1.ms1.controller.AdminTimezoneController;
import com.ms1.ms1.controller.CityController;
import com.ms1.ms1.controller.CityRestrictionController;
import com.ms1.ms1.controller.LocationLookupController;
import com.ms1.ms1.dto.CityRequest;
import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.PageResponse;
import com.ms1.ms1.dto.RestrictionResponse;
import com.ms1.ms1.service.CatalogSyncService;
import com.ms1.ms1.service.CityService;
import com.ms1.ms1.service.CityValidationService;
import com.ms1.ms1.service.CountryService;
import com.ms1.ms1.service.IrrigationService;
import com.ms1.ms1.service.TimezoneService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Keycloak authorization rules for MS1 (no Keycloak needed: JWT post-processors).
 *
 * <ul>
 *   <li>Public catalogue/lookup GETs: 200 without token.</li>
 *   <li>Admin routes without token: 401.</li>
 *   <li>Admin routes with a valid {@code user} token: 403.</li>
 *   <li>Admin routes with an {@code admin} token: 200 / 201.</li>
 * </ul>
 */
@WebMvcTest({
        CityController.class,
        CityRestrictionController.class,
        LocationLookupController.class,
        AdminCityController.class,
        AdminCountryController.class,
        AdminTimezoneController.class
})
@Import(SecurityConfig.class)
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CityService cityService;

    @MockitoBean
    private CatalogSyncService catalogSyncService;

    @MockitoBean
    private CityValidationService cityValidationService;

    @MockitoBean
    private CountryService countryService;

    @MockitoBean
    private TimezoneService timezoneService;

    @MockitoBean
    private IrrigationService irrigationService;

    private static CityResponse sfax() {
        return new CityResponse(6L, "sfax", "Sfax",
                new BigDecimal("34.7406"), new BigDecimal("10.7603"),
                1L, "TN", "Tunisie", 1L, "Africa/Tunis", 2467454L);
    }

    @Test
    void publicCitySearchIsAllowedWithoutToken() throws Exception {
        when(catalogSyncService.search("sfax")).thenReturn(List.of(sfax()));

        mockMvc.perform(get("/cities").param("name", "sfax"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].villeId").value("sfax"));
    }

    @Test
    void publicLocationLookupIsAllowedWithoutToken() throws Exception {
        when(cityService.getByVilleId("sfax")).thenReturn(sfax());

        mockMvc.perform(get("/locations/sfax"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(6));
    }

    @Test
    void publicCityByIdIsAllowedWithoutToken() throws Exception {
        when(cityService.getById(6L)).thenReturn(sfax());

        mockMvc.perform(get("/cities/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.villeId").value("sfax"))
                .andExpect(jsonPath("$.name").value("Sfax"))
                .andExpect(jsonPath("$.cityId").doesNotExist())
                .andExpect(jsonPath("$.slug").doesNotExist());
    }

    @Test
    void nearbyIsAllowedWithoutToken() throws Exception {
        when(cityService.findNearby(any(Double.class), any(Double.class), any(Double.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/cities/nearby")
                        .param("latitude", "34.74")
                        .param("longitude", "10.76"))
                .andExpect(status().isOk());
    }

    @Test
    void cityRestrictionsWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/cities/6/restrictions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cityRestrictionsWithUserRoleReturns200() throws Exception {
        when(irrigationService.findActiveRestrictions(6L)).thenReturn(List.of(
                new RestrictionResponse(5L, "6",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                        "Secheresse", "admin-user", "ACTIVE")));

        mockMvc.perform(get("/cities/6/restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].villeId").value("6"))
                .andExpect(jsonPath("$[0].statut").value("ACTIVE"));
    }

    @Test
    void cityRestrictionsWithAdminRoleReturns200() throws Exception {
        when(irrigationService.findActiveRestrictions(6L)).thenReturn(List.of());

        mockMvc.perform(get("/cities/6/restrictions")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void adminCitiesWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/admin/cities"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCountriesWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/admin/countries"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminTimezonesWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/admin/timezones"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCitiesWithUserRoleReturns403() throws Exception {
        mockMvc.perform(get("/admin/cities")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCityCreateWithUserRoleReturns403() throws Exception {
        mockMvc.perform(post("/admin/cities")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test City","latitude":36.8,"longitude":10.1,"countryId":1,"timezoneId":1}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCountriesWithUserRoleReturns403() throws Exception {
        mockMvc.perform(get("/admin/countries")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCitiesWithAdminRoleReturns200() throws Exception {
        when(cityService.list(any(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(sfax()), 0, 20, 1, 1));

        mockMvc.perform(get("/admin/cities")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].villeId").value("sfax"));
    }

    @Test
    void adminCityCreateWithAdminRoleReturns201() throws Exception {
        when(cityService.create(any(CityRequest.class))).thenReturn(sfax());

        mockMvc.perform(post("/admin/cities")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Sfax","latitude":34.7406,"longitude":10.7603,"countryId":1,"timezoneId":1,"villeId":"sfax"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.villeId").value("sfax"));
    }

    @Test
    void adminCountriesWithAdminRoleReturns200() throws Exception {
        when(countryService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/admin/countries")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void adminTimezonesWithAdminRoleReturns200() throws Exception {
        when(timezoneService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/admin/timezones")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }
}
