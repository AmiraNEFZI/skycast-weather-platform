package com.skycast.favoritespreferences;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import com.skycast.favoritespreferences.consumer.LocationDeletedConsumer;
import com.skycast.favoritespreferences.entity.Favorite;
import com.skycast.favoritespreferences.entity.UserPreferences;
import com.skycast.favoritespreferences.event.LocationDeletedEvent;
import com.skycast.favoritespreferences.repository.FavoriteRepository;
import com.skycast.favoritespreferences.repository.UserPreferencesRepository;
import com.skycast.favoritespreferences.service.FavoriteService;
import com.skycast.favoritespreferences.service.UserPreferencesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Teste la reaction de MS4 a "location.deleted", sans RabbitMQ ni MongoDB. */
class LocationDeletedConsumerTest {

    private FavoriteRepository favorites;
    private UserPreferencesRepository preferences;
    private LocationDeletedConsumer consumer;

    @BeforeEach
    void setUp() {
        favorites = mock(FavoriteRepository.class);
        preferences = mock(UserPreferencesRepository.class);
        consumer = new LocationDeletedConsumer(
                new FavoriteService(favorites, null, null, null),
                new UserPreferencesService(preferences, null, null));
    }

    @Test
    void supprimeLeFavoriEtRecalculePositionEtDefaut() {
        Favorite deleted = Favorite.builder().id("a").userId("u1").cityId(6L).position(1).isDefault(true).build();
        Favorite kept = Favorite.builder().id("b").userId("u1").cityId(1L).position(2).isDefault(false).build();
        when(favorites.findByCityId(6L)).thenReturn(List.of(deleted));
        when(favorites.findByUserIdOrderByPositionAsc("u1")).thenReturn(List.of(kept));

        consumer.onLocationDeleted(event(6L));

        verify(favorites).deleteById("a");
        verify(favorites, never()).deleteById("b");
        assertEquals(1, kept.getPosition());
        assertTrue(kept.getIsDefault());
    }

    @Test
    void videLaVilleParDefautDesPreferences() {
        UserPreferences prefs = UserPreferences.builder().userId("u1").defaultCityId(6L).build();
        when(preferences.findByDefaultCityId(6L)).thenReturn(List.of(prefs));

        consumer.onLocationDeleted(event(6L));

        assertNull(prefs.getDefaultCityId());
        verify(preferences).save(prefs);
    }

    @Test
    void messageRecuDeuxFoisOuVilleSansFavoriNeFaitRien() {
        consumer.onLocationDeleted(event(6L));

        verify(favorites, never()).deleteById(any());
        verify(preferences, never()).save(any());
    }

    @Test
    void messageSansCityIdEstIgnore() {
        consumer.onLocationDeleted(event(null));

        verifyNoInteractions(favorites, preferences);
    }

    /** MS1 met le nom de SA classe dans l'en-tete __TypeId__ : MS4 doit utiliser son propre type. */
    @Test
    void litLeJsonDeMs1SansDependreDeSaClasseJava() {
        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setHeader("__TypeId__", "com.ms1.ms1.event.LocationDeletedEvent");
        properties.setInferredArgumentType(LocationDeletedEvent.class);
        String json = """
                {"cityId":6,"villeId":"6","cityName":"Sfax","occurredAt":"2026-12-19T21:58:12.574863900Z","nouveauChamp":1}
                """;

        Object event = new RabbitMQConfig().jsonMessageConverter()
                .fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), properties));

        assertEquals(new LocationDeletedEvent(6L, "6", "Sfax", Instant.parse("2026-12-19T21:58:12.574863900Z")), event);
    }

    private static LocationDeletedEvent event(Long cityId) {
        return new LocationDeletedEvent(cityId, String.valueOf(cityId), "Ville test", Instant.now());
    }
}
