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

/** Contrato RFC 9457 compartilhado pelo MVC e pelos filtros HTTP e de segurança. */
public final class ApiProblems {
    private ApiProblems() {}

    public static ProblemDetail create(int status, String title, List<String> messages, HttpServletRequest request) {
        String typeSuffix = switch (status) {
            case 401 -> "unauthorized";
            case 403 -> "forbidden";
            default -> "http-" + status;
        };
        return create(status, title, messages, request, typeSuffix);
    }

    public static ProblemDetail create(int status, String title, List<String> messages,
                                       HttpServletRequest request, String typeSuffix) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), String.join("; ", messages));
        problem.setType(URI.create("urn:servicehub:problem:" + typeSuffix));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        // Extensões preservadas para clientes da representação de erro anterior.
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
        // Os filtros usam Jackson 2; as extensões ficam no mesmo nível usado pelo MVC.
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
