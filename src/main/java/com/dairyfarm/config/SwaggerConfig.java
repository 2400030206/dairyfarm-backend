package com.dairyfarm.config;

import com.dairyfarm.dto.response.*;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.*;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;

@Configuration
public class SwaggerConfig {
    @Bean
    public OpenAPI api() {
        SecurityScheme bearer =
                new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT");
        return new OpenAPI()
                .info(
                        new Info()
                                .title("DairyFarm API")
                                .version("1.1")
                                .description(
                                        "Prices in INR. Use the login token in Authorize. Delivery"
                                                + " dates use Asia/Kolkata. Standard Checkout uses paise. "
                                                + "Only server-verified captures confirm online orders."))
                .components(new Components().addSecuritySchemes("bearerAuth", bearer));
    }

    @Bean
    public OpenApiCustomizer describeAccess() {
        return api ->
                api.getPaths()
                        .forEach(
                                (path, item) -> {
                                    boolean publicApi =
                                            path.startsWith("/api/auth/")
                                                    || path.startsWith("/api/products")
                                                    || path.equals("/api/categories")
                                                    || path.startsWith("/api/reviews/product/")
                                                    || path.equals("/api/payments/webhook");
                                    for (var operation : item.readOperations()) {
                                        var responses = operation.getResponses();
                                        responses.addApiResponse(
                                                "400",
                                                new ApiResponse()
                                                        .description(
                                                                "Invalid request or business"
                                                                        + " rule"));
                                        if (!publicApi) {
                                            operation.addSecurityItem(
                                                    new SecurityRequirement()
                                                            .addList("bearerAuth"));
                                            responses.addApiResponse(
                                                    "403",
                                                    new ApiResponse()
                                                            .description("Insufficient role"));
                                        }
                                        if (!publicApi
                                                || path.endsWith("/login")
                                                || path.endsWith("/webhook")) {
                                            responses.addApiResponse(
                                                    "401",
                                                    new ApiResponse()
                                                            .description(
                                                                    "Invalid or missing"
                                                                            + " authentication"));
                                        }
                                        if (path.contains("{")) {
                                            responses.addApiResponse(
                                                    "404",
                                                    new ApiResponse()
                                                            .description("Resource not found"));
                                        }
                                        responses.addApiResponse(
                                                "409",
                                                new ApiResponse()
                                                        .description(
                                                                "Conflicting state or duplicate"));
                                    }
                                });
    }
}
