package ru.mirea.legalcrm.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Описание REST API для Swagger UI (/swagger-ui.html, доступ — администратор). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI legalCrmOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Legal CRM REST API")
                        .version("1.0.0")
                        .description("Обращения клиентов по юридическим услугам: единый API для web (React), "
                                + "JavaFX и Android. Авторизация: POST /api/auth/login → accessToken → кнопка Authorize."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
