package com.example.servicehub_api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiContractIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Test
    void registrationAcceptsThePasswordUsedByTheBenchmarkAndCanLogin() throws Exception {
        String email = UUID.randomUUID() + "@example.invalid";
        String password = "Senha123";
        postJson("/api/v1/auth/register", Map.of("fullName", "João Prestador", "email", email,
                "password", password, "role", "PROVIDER"), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("PROVIDER"))
                .andExpect(jsonPath("$.papel").value("PROVIDER"));
        postJson("/api/v1/auth/login", Map.of("email", email, "password", password), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void publicationAlwaysUsesTheTokenEvenWhenTheBodyAttemptsToChooseAnotherProvider() throws Exception {
        Account publisher = account("PROVIDER"), other = account("PROVIDER");
        var response = postJson("/api/v1/servicos", Map.of("title", "Suporte", "price", 150,
                "category", "SUPORTE_TECNICO", "providerId", other.id(), "prestadorId", other.id()), publisher.token())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.providerId").value(publisher.id()))
                .andExpect(jsonPath("$.prestadorId").value(publisher.id()));
        assertNotNull(response.andReturn());
        createService(publisher);
    }

    @Test
    void reviewOfPendingRequestReturns409() throws Exception {
        Account client = account("CLIENT"), provider = account("PROVIDER");
        long id = book(client, createService(provider)).path("id").asLong();
        postJson("/api/v1/avaliacoes", Map.of("rating", 5, "requestId", id), client.token())
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:http-409"));
    }

    @Test
    void englishContractCompletesTheJourneyAndReviewsArePublic() throws Exception {
        Account client = account("CLIENT"), provider = account("PROVIDER");
        long service = createService(provider);
        JsonNode booking = book(client, service);
        long id = booking.path("id").asLong();
        assertEquals("PENDING", booking.path("status").asText());
        assertEquals(150, booking.path("totalPrice").decimalValue().intValueExact());
        assertEquals(service, booking.path("serviceId").asLong());
        assertEquals(provider.id(), booking.path("providerId").asLong());
        assertEquals(client.id(), booking.path("clientId").asLong());
        for (String state : new String[]{"ACCEPTED", "IN_PROGRESS", "COMPLETED"}) {
            mvc.perform(patch("/api/v1/contratos/{id}", id).header("Authorization", "Bearer " + provider.token())
                            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("status", state))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(state));
        }
        var review = Map.of("rating", 5, "comment", "Atendimento concluído", "requestId", id);
        postJson("/api/v1/avaliacoes", review, client.token()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestId").value(id)).andExpect(jsonPath("$.rating").value(5));
        postJson("/api/v1/avaliacoes", review, client.token()).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/prestadores/{id}/avaliacoes", provider.id()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].rating").value(5))
                .andExpect(jsonPath("$.content[0].reviewerId").value(client.id()));
        mvc.perform(patch("/api/v1/contratos/{id}", id).header("Authorization", "Bearer " + provider.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PENDING\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.type").value("urn:servicehub:problem:invalid-transition"));
    }

    @Test
    void professorBenchContractRunsAllBusinessAndSecuritySteps() throws Exception {
        Account provider = account("PROVIDER"), client = account("CLIENT");
        var serviceResult = postJson("/api/v1/services", Map.of("title", "Instalação elétrica residencial",
                        "description", "Tomadas, disjuntores e fiação", "price", 150, "category", "ELETRICA"), provider.token())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.providerId").value(provider.id())).andReturn();
        long serviceId = mapper.readTree(serviceResult.getResponse().getContentAsString()).path("id").asLong();

        var requestResult = postJson("/api/v1/service-requests", Map.of("serviceId", serviceId,
                        "scheduledAt", LocalDateTime.now().plusDays(7).withHour(9).withMinute(0).withSecond(0).withNano(0),
                        "notes", "Apartamento 302"), client.token())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        JsonNode createdRequest = mapper.readTree(requestResult.getResponse().getContentAsString());
        long requestId = createdRequest.path("id").asLong();
        assertEquals(150, createdRequest.path("totalPrice").decimalValue().intValueExact());

        for (String state : new String[]{"ACCEPTED", "IN_PROGRESS", "COMPLETED"}) {
            mvc.perform(patch("/api/v1/service-requests/{id}/status", requestId)
                            .header("Authorization", "Bearer " + provider.token())
                            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("status", state))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(state));
        }

        postJson("/api/v1/service-requests/" + requestId + "/reviews",
                        Map.of("rating", 5, "comment", "Pontual e caprichoso."), client.token())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber()).andExpect(jsonPath("$.rating").value(5));
        mvc.perform(get("/api/v1/services/{id}/reviews", serviceId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].rating").value(5));

        postJson("/api/v1/services", Map.of("title", "Teste", "price", 10, "category", "OUTROS"), null)
                .andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:unauthorized"));
        postJson("/api/v1/services", Map.of("title", "Teste", "price", 10, "category", "OUTROS"), client.token())
                .andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:forbidden"));
        mvc.perform(patch("/api/v1/service-requests/{id}/status", requestId)
                        .header("Authorization", "Bearer " + provider.token()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PENDING\"}"))
                .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:invalid-transition"));
    }

    @Test
    void mvcSecurityAndPayloadFiltersShareTheProblemContractAndCorrelationId() throws Exception {
        mvc.perform(get("/api/v1/clientes").header("X-Request-Id", "checkpoint-401"))
                .andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:unauthorized"))
                .andExpect(jsonPath("$.instance").value("/api/v1/clientes"))
                .andExpect(jsonPath("$.requestId").value("checkpoint-401"));
        Account client = account("CLIENT");
        postJson("/api/v1/servicos", Map.of("title", "Proibido", "price", 150, "category", "LIMPEZA"), client.token())
                .andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:forbidden"));
        postJson("/api/v1/auth/register", Map.of(), null).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:http-400"));
        mvc.perform(post("/api/v1/auth/register").header("X-Request-Id", "checkpoint-413")
                        .contentType(MediaType.APPLICATION_JSON).content("x".repeat(1_048_577)))
                .andExpect(status().is(413)).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:http-413"))
                .andExpect(jsonPath("$.requestId").value("checkpoint-413"));
    }

    @Test
    void documentationAndExplicitCorsSupportTheLocalPresentation() throws Exception {
        mvc.perform(options("/api/v1/servicos").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "Authorization,X-Request-Id"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/v1/servicos").header("Origin", "https://untrusted.example.invalid")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        mvc.perform(get("/docs")).andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/swagger-ui/index.html")));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/api-docs/v1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.ServicoRequestDTO.properties.providerId").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ServicoRequestDTO.properties.prestadorId").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ContratoResponseDTO.properties.totalPrice").exists())
                .andExpect(jsonPath("$.paths['/api/v1/servicos'].post.responses['409'].content['application/problem+json']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/prestadores/{prestadorId}/avaliacoes'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/services/{serviceId}/reviews'].get.security").doesNotExist());
    }

    private Account account(String role) throws Exception {
        String email = UUID.randomUUID() + "@example.invalid", password = "Senha-checkpoint-2026";
        var created = postJson("/api/v1/auth/register", Map.of("fullName", "Teste do checkpoint", "email", email,
                        "password", password, "role", role), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.fullName").value("Teste do checkpoint")).andReturn();
        long id = mapper.readTree(created.getResponse().getContentAsString()).path("id").asLong();
        var logged = postJson("/api/v1/auth/login", Map.of("email", email, "password", password), null)
                .andExpect(status().isOk()).andReturn();
        return new Account(id, mapper.readTree(logged.getResponse().getContentAsString()).path("accessToken").asText());
    }

    private long createService(Account provider) throws Exception {
        var result = postJson("/api/v1/servicos", Map.of("title", "Suporte", "price", 150, "category", "SUPORTE_TECNICO"), provider.token())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.providerId").value(provider.id()))
                .andExpect(jsonPath("$.title").value("Suporte")).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private JsonNode book(Account client, long service) throws Exception {
        var result = postJson("/api/v1/contratos/bookings", Map.of("clientId", client.id(), "serviceId", service), client.token())
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private ResultActions postJson(String path, Object body, String token) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request);
    }

    private record Account(long id, String token) {}
}
