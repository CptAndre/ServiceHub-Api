package com.example.servicehub_api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI serviceHubOpenAPI(@Value("${app.version}") String version) {
        return new OpenAPI()
                .info(new Info().title("ServiceHub API").version(version)
                        .description("Clientes, prestadores, serviços, ordens, avaliações e pagamentos. Contrato REST v1."))
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    @Bean
    public GroupedOpenApi v1Api() {
        return GroupedOpenApi.builder().group("v1").pathsToMatch("/api/v1/**").build();
    }

    @Bean
    public GlobalOpenApiCustomizer legacyOperations() {
        return api -> {
            if (api.getComponents() == null) api.setComponents(new Components());
            var problem = new ObjectSchema();
            problem.addProperty("type", new StringSchema().example("urn:servicehub:problem:http-409"));
            problem.addProperty("title", new StringSchema());
            problem.addProperty("status", new IntegerSchema());
            problem.addProperty("detail", new StringSchema());
            problem.addProperty("instance", new StringSchema());
            problem.setRequired(List.of("type", "title", "status", "detail", "instance"));
            api.getComponents().addSchemas("ApiProblem", problem);
            if (api.getPaths() == null) return;
            api.getPaths().forEach((path, item) -> {
                item.readOperations().forEach(operation -> {
                    for (String status : List.of("400", "401", "403", "404", "409", "413", "500")) {
                        var response = operation.getResponses().getOrDefault(status, new ApiResponse()
                                .description("Erro HTTP " + status + "; ver contrato ProblemDetail no README"));
                        response.setContent(new Content().addMediaType("application/problem+json",
                                new io.swagger.v3.oas.models.media.MediaType()
                                        .schema(new Schema<>().$ref("#/components/schemas/ApiProblem"))));
                        operation.getResponses().addApiResponse(status, response);
                    }
                });
                if (path.startsWith("/api/") && !path.startsWith("/api/v1/")) {
                    item.readOperations().forEach(operation -> operation.setDeprecated(true));
                }
            });
        };
    }
}
