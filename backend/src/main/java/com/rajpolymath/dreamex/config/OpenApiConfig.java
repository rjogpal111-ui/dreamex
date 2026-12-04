package com.rajpolymath.dreamex.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** API guidebook. Open http://localhost:8080/swagger-ui.html while the backend runs. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI dreamexOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Dreamex API")
                .version("v1")
                .description("Backend API for the Dreamex social video app."));
    }
}
