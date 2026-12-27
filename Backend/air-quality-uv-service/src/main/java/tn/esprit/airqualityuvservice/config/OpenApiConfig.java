package tn.esprit.airqualityuvservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI airQualityOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("SkyCast - MS6 Air Quality & UV")
                        .version("1.0.0")
                        .description(
                                "API de gestion de la qualité de l'air "
                                        + "et des indices UV."
                        )
                )
                .components(new Components()
                        .addSecuritySchemes(
                                "bearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                        )
                );
    }
}