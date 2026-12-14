package com.ufc.analytics.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ufcAnalyticsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("UFC Analytics API")
                        .version("v1")
                        .description("API de dados compartilhada do UFC Analytics.\n\n"
                                + "**Contrato versionado (`/api/v1`)** para consumo independente por múltiplos módulos.\n\n"
                                + "**Convenções:**\n"
                                + "- Campos ausentes retornam `null` (nunca `0` ou valor estimado — API-22).\n"
                                + "- Listagens paginadas retornam `{ data: [...], meta: { page, size, totalElements, totalPages } }` e aceitam `page`, `size`, `sort` e `dir` (`asc`|`desc`) (API-34).\n"
                                + "- Erros seguem `{ timestamp, status, error, message, path, details[] }` com códigos `400`, `404`, `409` e `500`.\n"
                                + "- Fotos sem licença retornam o placeholder genérico `/assets/athlete-placeholder.svg` (API-25).")
                        .license(new License().name("Uso interno do projeto")));
    }
}
