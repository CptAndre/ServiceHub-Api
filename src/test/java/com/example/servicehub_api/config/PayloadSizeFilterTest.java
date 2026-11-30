package com.example.servicehub_api.config;

import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PayloadSizeFilterTest {
    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
    private final PayloadSizeFilter filter = new PayloadSizeFilter(8, mapper);

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsOversizedBodiesWithAndWithoutDeclaredLength(boolean unknownLength) throws Exception {
        var request = request("123456789", unknownLength);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> fail("Corpo excedente não deve chegar à aplicação"));
        assertEquals(413, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/problem+json"));
        assertEquals("urn:servicehub:problem:http-413", mapper.readTree(response.getContentAsString()).path("type").asText());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void preservesBodiesAtTheLimitForDownstreamConsumers(boolean unknownLength) throws Exception {
        byte[] expected = "ação1234".getBytes(StandardCharsets.UTF_8);
        var request = request("ação1234", unknownLength);
        var response = new MockHttpServletResponse();
        new PayloadSizeFilter(expected.length, mapper).doFilter(request, response, (req, res) ->
                assertArrayEquals(expected, req.getInputStream().readAllBytes()));
        assertEquals(200, response.getStatus());
    }

    @Test
    void readerUsesTheDeclaredCharsetAndDoesNotAllowMixingBodyAccessors() throws Exception {
        var request = request("ação", true);
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            assertEquals("ação", req.getReader().readLine());
            assertThrows(IllegalStateException.class, req::getInputStream);
        });
    }

    private MockHttpServletRequest request(String body, boolean unknownLength) {
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/login") {
            @Override public int getContentLength() { return unknownLength ? -1 : super.getContentLength(); }
            @Override public long getContentLengthLong() { return unknownLength ? -1 : super.getContentLengthLong(); }
        };
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }
}
