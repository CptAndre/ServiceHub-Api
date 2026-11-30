package com.example.servicehub_api.config;

import com.example.servicehub_api.exception.ApiProblems;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class PayloadSizeFilter extends OncePerRequestFilter {

    private final int maxPayloadBytes;
    private final ObjectMapper mapper;

    public PayloadSizeFilter(@Value("${app.max-payload-size-bytes:1048576}") long maxPayloadBytes, ObjectMapper mapper) {
        if (maxPayloadBytes <= 0 || maxPayloadBytes >= Integer.MAX_VALUE) {
            throw new IllegalArgumentException("O limite do corpo deve estar entre 1 e 2147483646 bytes");
        }
        this.maxPayloadBytes = (int) maxPayloadBytes;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (request.getContentLengthLong() > maxPayloadBytes) {
            reject(request, response);
            return;
        }
        // Ler no máximo limite + 1 também cobre Transfer-Encoding: chunked.
        byte[] body = request.getInputStream().readNBytes(maxPayloadBytes + 1);
        if (body.length > maxPayloadBytes) {
            reject(request, response);
            return;
        }
        filterChain.doFilter(new BufferedBodyRequest(request, body), response);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response) throws IOException {
        ApiProblems.write(mapper, request, response, HttpStatus.CONTENT_TOO_LARGE.value(),
                "Payload muito grande", "O tamanho máximo permitido foi excedido");
    }

    private static final class BufferedBodyRequest extends HttpServletRequestWrapper {
        private final ServletInputStream input;
        private BufferedReader reader;
        private boolean streamRequested;

        private BufferedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.input = new BufferedBodyInputStream(request, body);
        }

        @Override
        public ServletInputStream getInputStream() {
            if (reader != null) throw new IllegalStateException("getReader já foi chamado");
            streamRequested = true;
            return input;
        }

        @Override
        public BufferedReader getReader() {
            if (streamRequested) throw new IllegalStateException("getInputStream já foi chamado");
            if (reader == null) {
                String encoding = getCharacterEncoding();
                Charset charset = encoding == null ? StandardCharsets.ISO_8859_1 : Charset.forName(encoding);
                reader = new BufferedReader(new InputStreamReader(input, charset));
            }
            return reader;
        }
    }

    private static final class BufferedBodyInputStream extends ServletInputStream {
        private final HttpServletRequest request;
        private final ByteArrayInputStream input;
        private boolean listenerRegistered;

        private BufferedBodyInputStream(HttpServletRequest request, byte[] body) {
            this.request = request;
            this.input = new ByteArrayInputStream(body);
        }

        @Override
        public int read() { return input.read(); }

        @Override
        public int read(byte[] bytes, int offset, int length) { return input.read(bytes, offset, length); }

        @Override
        public int available() { return input.available(); }

        @Override
        public boolean isFinished() { return input.available() == 0; }

        @Override
        public boolean isReady() { return true; }

        @Override
        public void setReadListener(ReadListener listener) {
            Objects.requireNonNull(listener, "ReadListener obrigatório");
            if (listenerRegistered || !request.isAsyncStarted()) {
                throw new IllegalStateException("Leitura não bloqueante exige contexto assíncrono e um único listener");
            }
            listenerRegistered = true;
            request.getAsyncContext().start(() -> {
                try {
                    if (!isFinished()) listener.onDataAvailable();
                    if (isFinished()) listener.onAllDataRead();
                } catch (IOException | RuntimeException ex) {
                    listener.onError(ex);
                }
            });
        }
    }
}
