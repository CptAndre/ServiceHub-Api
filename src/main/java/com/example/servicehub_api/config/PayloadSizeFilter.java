package com.example.servicehub_api.config;

import java.io.IOException;
import com.example.servicehub_api.exception.ApiProblems;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import org.jspecify.annotations.NonNull;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class PayloadSizeFilter extends OncePerRequestFilter {

    private final long maxPayloadBytes;
    private final ObjectMapper mapper;

    public PayloadSizeFilter(@Value("${app.max-payload-size-bytes:1048576}") long maxPayloadBytes, ObjectMapper mapper) {
        this.maxPayloadBytes = maxPayloadBytes;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (request.getContentLengthLong() > maxPayloadBytes) {
            ApiProblems.write(mapper, request, response, HttpStatus.CONTENT_TOO_LARGE.value(),
                    "Payload muito grande", "O tamanho máximo permitido foi excedido");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
