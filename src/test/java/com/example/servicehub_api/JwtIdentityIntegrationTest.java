package com.example.servicehub_api;

import com.example.servicehub_api.service.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JwtIdentityIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JwtService jwt;
    @Value("${jwt.secret}") String secret;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Test
    void emailReuseCannotTransferAnExistingTokenToAnotherAccount() throws Exception {
        String originalEmail = UUID.randomUUID() + "@example.invalid";
        Account original = account(originalEmail);
        assertEquals(Long.toString(original.id()), jwt.parseClaims(original.token()).getSubject());
        mvc.perform(put("/api/v1/prestadores/{id}", original.id()).header("Authorization", bearer(original))
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of(
                                "fullName", "Prestador original", "email", UUID.randomUUID() + "@example.invalid"))))
                .andExpect(status().isOk());
        Account replacement = account(originalEmail);
        assertNotEquals(original.id(), replacement.id());

        publish(original);
        publish(replacement);
        mvc.perform(delete("/api/v1/prestadores/{id}", original.id()).header("Authorization", bearer(original)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/prestadores").header("Authorization", bearer(original)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/prestadores").header("Authorization", bearer(replacement)))
                .andExpect(status().isOk());
    }

    @Test
    void emailSubjectTokensRequireANewLogin() throws Exception {
        String email = UUID.randomUUID() + "@example.invalid";
        Account account = account(email);
        String legacyToken = Jwts.builder().subject(email).claim("roles", List.of("ROLE_PROVIDER"))
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))).compact();
        mvc.perform(get("/api/v1/prestadores").header("Authorization", "Bearer " + legacyToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/prestadores").header("Authorization", bearer(account)))
                .andExpect(status().isOk());
    }

    private Account account(String email) throws Exception {
        String password = "Senha-de-regressao-2026";
        var created = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("fullName", "Prestador de teste", "email", email,
                                "password", password, "role", "PROVIDER"))))
                .andExpect(status().isCreated()).andReturn();
        long id = mapper.readTree(created.getResponse().getContentAsString()).path("id").asLong();
        var logged = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return new Account(id, mapper.readTree(logged.getResponse().getContentAsString()).path("accessToken").asText());
    }

    private void publish(Account account) throws Exception {
        mvc.perform(post("/api/v1/servicos").header("Authorization", bearer(account)).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("title", "Suporte", "price", 150, "category", "SUPORTE_TECNICO"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.providerId").value(account.id()));
    }

    private String bearer(Account account) { return "Bearer " + account.token(); }
    private record Account(long id, String token) {}
}
