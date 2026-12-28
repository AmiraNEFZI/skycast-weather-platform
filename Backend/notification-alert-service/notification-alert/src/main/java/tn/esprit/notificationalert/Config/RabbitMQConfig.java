package tn.esprit.notificationalert.Config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "skycast.events";

    public static final String FAVORITE_ADDED_KEY =
            "favorite.added";

    public static final String FAVORITE_ADDED_QUEUE =
            "ms5.favorite-added.queue";

    public static final String RESERVE_LOW_KEY =
            "irrigation.reserve.low";

    public static final String RESERVE_LOW_QUEUE =
            "ms5.irrigation.reserve.low.queue";

    public static final String RESTRICTION_KEY =
            "irrigation.restriction.published";

    public static final String RESTRICTION_QUEUE =
            "ms5.irrigation.restriction.queue";

    public static final String LOCATION_DELETED_KEY =
            "location.deleted";

    public static final String LOCATION_DELETED_QUEUE =
            "ms5.location-deleted.queue";

    public static final String METEO_QUEUE =
            "notifications.meteo.actuelle";

    @Bean
    public TopicExchange skycastExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue favoriteAddedQueue() {
        return new Queue(FAVORITE_ADDED_QUEUE, true);
    }

    @Bean
    public Binding favoriteAddedBinding(
            @Qualifier("favoriteAddedQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(FAVORITE_ADDED_KEY);
    }

    @Bean
    public Queue reserveLowQueue() {
        return new Queue(RESERVE_LOW_QUEUE, true);
    }

    @Bean
    public Binding reserveLowBinding(
            @Qualifier("reserveLowQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(RESERVE_LOW_KEY);
    }

    @Bean
    public Queue restrictionQueue() {
        return new Queue(RESTRICTION_QUEUE, true);
    }

    @Bean
    public Binding restrictionBinding(
            @Qualifier("restrictionQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(RESTRICTION_KEY);
    }

    @Bean
    public Queue locationDeletedQueue() {
        return new Queue(LOCATION_DELETED_QUEUE, true);
    }

    @Bean
    public Binding locationDeletedBinding(
            @Qualifier("locationDeletedQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(LOCATION_DELETED_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        var converter = new JacksonJsonMessageConverter();
        // Team contract: always deserialize with MS5's own DTO, never the sender's class name.
        converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }

    @Bean
    public Queue meteoQueue() {
        return new Queue(METEO_QUEUE, true);
    }
}