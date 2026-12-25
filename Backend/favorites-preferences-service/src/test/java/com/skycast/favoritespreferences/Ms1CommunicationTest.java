package com.skycast.favoritespreferences;

import com.skycast.favoritespreferences.client.LocationClient;
import com.skycast.favoritespreferences.controller.FavoriteController;
import com.skycast.favoritespreferences.entity.Favorite;
import com.skycast.favoritespreferences.exception.GlobalExceptionHandler;
import com.skycast.favoritespreferences.producer.FavoriteProducer;
import com.skycast.favoritespreferences.repository.FavoriteRepository;
import com.skycast.favoritespreferences.security.JwtUtil;
import com.skycast.favoritespreferences.service.FavoriteService;
import com.skycast.favoritespreferences.service.LocationService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;
import org.springframework.cloud.commons.util.UtilAutoConfiguration;
import org.springframework.cloud.loadbalancer.config.BlockingLoadBalancerClientAutoConfiguration;
import org.springframework.cloud.loadbalancer.config.LoadBalancerAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.loadbalancer.FeignLoadBalancerAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste l'appel Feign reel MS4 -> MS1 avec un faux MS1 (petit serveur HTTP).
 * Ne demande ni Eureka, ni MS1, ni MongoDB, ni Keycloak, ni RabbitMQ.
 */
@SpringBootTest(
        classes = Ms1CommunicationTest.TestConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"eureka.client.enabled=false", "spring.cloud.loadbalancer.cache.enabled=false"})
class Ms1CommunicationTest {

    @Configuration
    @EnableFeignClients(clients = LocationClient.class)
    @ImportAutoConfiguration({
            UtilAutoConfiguration.class, JacksonAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class,
            SimpleDiscoveryClientAutoConfiguration.class, LoadBalancerAutoConfiguration.class,
            BlockingLoadBalancerClientAutoConfiguration.class, FeignLoadBalancerAutoConfiguration.class,
            FeignAutoConfiguration.class})
    @Import({FavoriteController.class, FavoriteService.class, LocationService.class, GlobalExceptionHandler.class})
    static class TestConfig {
    }

    private static final HttpServer FAKE_MS1 = startFakeMs1();

    @MockitoBean
    private FavoriteRepository favoriteRepository;
    @MockitoBean
    private FavoriteProducer favoriteProducer;
    @MockitoBean
    private JwtUtil jwtUtil;
    @Autowired
    private FavoriteController controller;
    @Autowired
    private GlobalExceptionHandler exceptionHandler;

    private MockMvc mvc;

    @DynamicPropertySource
    static void registerFakeMs1(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.MS1[0].uri",
                () -> "http://localhost:" + FAKE_MS1.getAddress().getPort());
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(exceptionHandler).build();
        when(jwtUtil.getUserIdFromToken()).thenReturn("user1");
        when(favoriteRepository.save(any(Favorite.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void returnsCityFromMs1() throws Exception {
        mvc.perform(get("/users/me/favorites/city/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tunis"));
    }

    @Test
    void existingCityIsAddedWithTheNameAndCountryFromMs1() throws Exception {
        addFavorite(1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.cityName").value("Tunis"))
                .andExpect(jsonPath("$.country").value("TN"));
    }

    @Test
    void duplicateFavoriteReturns409() throws Exception {
        when(favoriteRepository.countByUserIdAndCityId("user1", 1L)).thenReturn(1L);
        addFavorite(1).andExpect(status().isConflict());
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void unknownCityReturns404() throws Exception {
        addFavorite(404).andExpect(status().isNotFound());
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void unreadableResponseReturns502() throws Exception {
        addFavorite(502).andExpect(status().isBadGateway());
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void unavailableMs1Returns503() throws Exception {
        addFavorite(503).andExpect(status().isServiceUnavailable());
        verify(favoriteRepository, never()).save(any());
    }

    private ResultActions addFavorite(long cityId) throws Exception {
        return mvc.perform(post("/users/me/favorites")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cityId\":" + cityId + ",\"cityName\":\"faux nom\",\"country\":\"faux pays\",\"position\":1}"));
    }

    /** /cities/1 -> ville, /cities/404 -> 404, /cities/502 -> JSON casse, /cities/503 -> connexion coupee */
    private static HttpServer startFakeMs1() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/cities/", exchange -> {
                String id = exchange.getRequestURI().getPath().substring("/cities/".length());
                if (id.equals("503")) {
                    exchange.close();
                    return;
                }
                String json = id.equals("502") ? "{not json"
                        : "{\"id\":1,\"name\":\"Tunis\",\"latitude\":36.8,\"longitude\":10.18,\"countryId\":1,\"countryCode\":\"TN\",\"country\":\"Tunisie\",\"timezoneId\":1}";
                byte[] body = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(id.equals("404") ? 404 : 200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
