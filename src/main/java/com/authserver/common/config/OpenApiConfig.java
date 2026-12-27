package com.authserver.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Trang Swagger: thêm nút Authorize để thử các API cần access token (US-19). */
@Configuration
class OpenApiConfig {

  private static final String BEARER = "bearerAuth";

  @Bean
  OpenAPI openApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("Auth Login Server API")
                .version("0.1.0")
                .description("Hợp đồng đầy đủ: docs/api/openapi.yaml"))
        .components(
            new Components()
                .addSecuritySchemes(
                    BEARER,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Dán accessToken nhận được từ POST /api/v1/auth/login")))
        // Khai báo chung cho mọi API; endpoint công khai không đọc header này nên không ảnh hưởng
        .addSecurityItem(new SecurityRequirement().addList(BEARER));
  }
}
