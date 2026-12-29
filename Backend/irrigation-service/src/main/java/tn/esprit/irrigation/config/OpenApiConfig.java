package tn.esprit.irrigation.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI irrigationOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("SkyCast - MS2 Irrigation")
                        .version("1.0.0")
                        .description(
                                "API d'irrigation intelligente : parcelles, cultures, "
                                        + "décisions d'irrigation, restrictions météo, "
                                        + "bilans hydriques et administration."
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
