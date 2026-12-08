package com.example.servicehub_api.exception;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            @NonNull Exception ex, @Nullable Object body, @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode statusCode, @NonNull WebRequest request) {
        // O Spring escolhe o status e os headers; a API padroniza somente o corpo.
        if (statusCode.is5xxServerError()) {
            log.error("Falha HTTP interna: status={} exceptionType={}", statusCode.value(), ex.getClass().getSimpleName());
        }
        ProblemDetail error = errorFor(ex, statusCode, ((ServletWebRequest) request).getRequest());
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return super.handleExceptionInternal(ex, error, responseHeaders, statusCode, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> integrityViolation(HttpServletRequest request) {
        log.warn("Operação rejeitada por restrição de integridade do banco");
        return response(request, HttpStatus.CONFLICT, "Operação não permitida",
                List.of("O registro viola uma regra de unicidade, validade ou relacionamento do banco de dados."));
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ProblemDetail> concurrentModification(HttpServletRequest request) {
        return response(request, HttpStatus.CONFLICT, "Conflito de atualização",
                List.of("O recurso está sendo alterado. Consulte o estado atual e tente novamente."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> accessDenied(HttpServletRequest request) {
        return response(request, HttpStatus.FORBIDDEN, "Acesso negado",
                List.of("Seu perfil não tem permissão para esta operação"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> generic(Exception ex, HttpServletRequest request) {
        log.error("Falha interna: exceptionType={}", ex.getClass().getSimpleName());
        return response(request, HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
                List.of("Não foi possível processar a solicitação"));
    }

    private ProblemDetail errorFor(Exception ex, HttpStatusCode status, HttpServletRequest request) {
        if (status.is5xxServerError()) {
            return error(request, status, "Erro interno", List.of("Não foi possível processar a solicitação"));
        }
        if (ex instanceof MethodArgumentNotValidException validation) {
            List<String> messages = validation.getBindingResult().getFieldErrors().stream()
                    .map(field -> field.getField() + ": " + field.getDefaultMessage()).toList();
            return error(request, status, "Dados inválidos", messages);
        }
        if (ex instanceof HttpMessageNotReadableException) {
            return error(request, status, "Corpo da requisição inválido",
                    List.of("JSON malformado ou tipo de dado incompatível"));
        }
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            return error(request, status, "Parâmetro inválido",
                    List.of("O parâmetro '" + mismatch.getName() + "' possui formato inválido"));
        }
        if (ex instanceof ResponseStatusException declared) {
            HttpStatus knownStatus = HttpStatus.resolve(status.value());
            String title = knownStatus == null ? "Erro HTTP" : knownStatus.getReasonPhrase();
            if (ex instanceof InvalidRequestTransitionException) {
                return ApiProblems.create(status.value(), title,
                        List.of(declared.getReason() == null ? title : declared.getReason()), request,
                        "invalid-transition");
            }
            return error(request, status, title, List.of(declared.getReason() == null ? title : declared.getReason()));
        }
        String message = switch (status.value()) {
            case 400 -> "Parâmetros obrigatórios ausentes ou inválidos";
            case 404 -> "Recurso não encontrado";
            case 405 -> "Método HTTP não suportado para este recurso";
            case 406 -> "O formato solicitado não está disponível";
            case 413 -> "O tamanho máximo permitido foi excedido";
            case 415 -> "Tipo de conteúdo não suportado";
            case 429 -> "Limite de requisições excedido";
            default -> "Não foi possível processar a requisição";
        };
        return error(request, status, status.value() == 405 ? "Método não permitido" : message, List.of(message));
    }

    private ProblemDetail error(HttpServletRequest request, HttpStatusCode status, String title, List<String> messages) {
        return ApiProblems.create(status.value(), title, messages, request);
    }

    private ResponseEntity<ProblemDetail> response(HttpServletRequest request, HttpStatus status, String title, List<String> messages) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(error(request, status, title, messages));
    }
}
