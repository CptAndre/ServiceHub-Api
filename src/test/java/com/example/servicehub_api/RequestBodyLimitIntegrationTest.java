package com.example.servicehub_api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.max-payload-size-bytes=1024")
@ActiveProfiles("test")
class RequestBodyLimitIntegrationTest {
    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper mapper;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void realHttpRequestsReturnCorrelated413ForKnownAndChunkedBodies(boolean chunked) throws Exception {
        byte[] body = ("{\"ignored\":\"" + "x".repeat(1024) + "\"}").getBytes(StandardCharsets.UTF_8);
        var publisher = chunked ? HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(body))
                : HttpRequest.BodyPublishers.ofByteArray(body);
        if (chunked) assertEquals(-1, publisher.contentLength());
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/auth/login"))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .header("X-Request-Id", "body-limit-regression").POST(publisher).build();
        try (var client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(413, response.statusCode());
            assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("application/problem+json"));
            assertEquals("body-limit-regression", response.headers().firstValue("X-Request-Id").orElseThrow());
            var problem = mapper.readTree(response.body());
            assertEquals(413, problem.path("status").asInt());
            assertEquals("body-limit-regression", problem.path("requestId").asText());
        }
    }
}
