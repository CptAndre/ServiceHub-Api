package com.example.servicehub_api.exception;

import com.example.servicehub_api.config.RequestIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import java.io.IOException;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;

/** The same RFC 9457 contract for MVC exceptions and servlet/security filters. */
public final class ApiProblems {
    private ApiProblems() {}

    public static ProblemDetail create(int status, String title, List<String> messages, HttpServletRequest request) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), String.join("; ", messages));
        problem.setType(URI.create("urn:servicehub:problem:http-" + status));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        // Compatibility extensions for clients of the previous error representation.
        problem.setProperty("timestamp", OffsetDateTime.now());
        problem.setProperty("erro", title);
        problem.setProperty("mensagens", messages);
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) problem.setProperty("requestId", requestId);
        return problem;
    }

    public static void write(ObjectMapper mapper, HttpServletRequest request, HttpServletResponse response,
                             int status, String title, String detail) throws IOException {
        var problem = create(status, title, List.of(detail), request);
        // Filters use Jackson 2; flatten extensions just as Spring MVC's ProblemDetail mixin does.
        var body = new LinkedHashMap<String, Object>();
        body.put("type", problem.getType());
        body.put("title", problem.getTitle());
        body.put("status", problem.getStatus());
        body.put("detail", problem.getDetail());
        body.put("instance", problem.getInstance());
        if (problem.getProperties() != null) body.putAll(problem.getProperties());
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write(mapper.writeValueAsString(body));
    }
}
