package br.com.ifba.infrastructure.exception;

import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Interceptador global de exceções da API SincronIF (padrão PRG04).
 * Trata BusinessException (400), MethodArgumentNotValidException (400 com fields) e Exception (500).
 *
 * @author Equipe SincronIF
 */
@Log4j2
@ControllerAdvice
public class ApiExceptionHandler {

    /**
     * Trata exceções de regra de negócio (HTTP 400 Bad Request).
     *
     * @param ex Exceção de negócio lançada pela camada de serviço.
     * @return ResponseEntity com detalhes padronizados do erro.
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, Object>> handleBusinessException(final BusinessException ex) {
        log.warn("Violação de regra de negócio: {}", ex.getMessage());

        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", ex.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    /**
     * Trata erros de validação de campos de DTOs anotados com @Valid (HTTP 400 Bad Request).
     *
     * @param ex Exceção contendo os erros de validação por campo.
     * @return ResponseEntity com timestamp, status, error e mapa fields.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(final MethodArgumentNotValidException ex) {
        final Map<String, String> fields = new LinkedHashMap<>();
        for (final FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fields.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        log.warn("Erro de validação de campos na requisição: {}", fields);

        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Erro de validação nos campos informados.");
        body.put("fields", fields);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    /**
     * Trata falhas inesperadas no servidor (HTTP 500 Internal Server Error).
     *
     * @param ex Exceção genérica não tratada.
     * @return ResponseEntity com mensagem padronizada de erro interno.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(final Exception ex) {
        log.error("Erro interno inesperado no servidor SincronIF", ex);

        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
        body.put("error", "Ocorreu um erro interno inesperado no servidor.");

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
