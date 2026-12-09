package br.com.ifba.infrastructure.exception;

import lombok.extern.log4j.Log4j2;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Interceptador global de exceções da API SincronIF (padrão PRG04).
 * Trata BusinessException (400), MethodArgumentNotValidException (400 com fields),
 * erros de leitura/parâmetros/ordenação (400), NoResourceFoundException (404),
 * MaxUploadSizeExceededException (413) e Exception (500).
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

        return construirRespostaErro(HttpStatus.BAD_REQUEST, ex.getMessage());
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
     * Trata corpo JSON ausente, malformado ou com formato incompatível (HTTP 400 Bad Request).
     *
     * @param ex Exceção de leitura de mensagem HTTP.
     * @return ResponseEntity com payload padronizado de 400 Bad Request.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleHttpMessageNotReadableException(
            final HttpMessageNotReadableException ex) {
        log.warn("Corpo JSON malformado ou ilegível na requisição.");

        return construirRespostaErro(
                HttpStatus.BAD_REQUEST,
                "Corpo da requisição JSON inválido ou malformado.");
    }

    /**
     * Trata parâmetros de rota ou query com tipo incompatível (HTTP 400 Bad Request).
     *
     * @param ex Exceção de incompatibilidade de tipo em argumento de método.
     * @return ResponseEntity com payload padronizado de 400 Bad Request.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleMethodArgumentTypeMismatchException(
            final MethodArgumentTypeMismatchException ex) {
        final String nomeParametro = ex.getName();
        log.warn("Tipo de parâmetro inválido na requisição: {}", nomeParametro);

        final String mensagem = (nomeParametro != null && !nomeParametro.isBlank())
                ? "Parâmetro com tipo inválido na requisição: " + nomeParametro + "."
                : "Tipo de parâmetro inválido informado na requisição.";

        return construirRespostaErro(HttpStatus.BAD_REQUEST, mensagem);
    }

    /**
     * Trata ausência de parâmetro obrigatório na requisição (HTTP 400 Bad Request).
     *
     * @param ex Exceção de parâmetro ausente do Spring MVC.
     * @return ResponseEntity com payload padronizado de 400 Bad Request.
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleMissingServletRequestParameterException(
            final MissingServletRequestParameterException ex) {
        final String nomeParametro = ex.getParameterName();
        log.warn("Parâmetro obrigatório ausente na requisição: {}", nomeParametro);

        return construirRespostaErro(
                HttpStatus.BAD_REQUEST,
                "Parâmetro obrigatório ausente na requisição: " + nomeParametro + ".");
    }

    /**
     * Trata propriedades inválidas enviadas no parâmetro de ordenação (sort) de consultas paginadas (HTTP 400 Bad Request).
     *
     * @param ex Exceção de referência de propriedade inválida do Spring Data.
     * @return ResponseEntity com payload padronizado de 400 Bad Request.
     */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<Map<String, Object>> handlePropertyReferenceException(
            final PropertyReferenceException ex) {
        log.warn("Propriedade de ordenação inválida informada na requisição: {}", ex.getPropertyName());

        return construirRespostaErro(
                HttpStatus.BAD_REQUEST,
                "Propriedade de ordenação inválida informada na requisição.");
    }

    /**
     * Trata uploads que ultrapassam o limite máximo configurado no servidor (HTTP 413 Payload Too Large).
     *
     * @param ex Exceção de limite de upload excedido.
     * @return ResponseEntity com payload padronizado de 413 Payload Too Large.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxUploadSizeExceededException(
            final MaxUploadSizeExceededException ex) {
        log.warn("Upload rejeitado por exceder o tamanho máximo permitido.");

        return construirRespostaErro(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "O arquivo enviado excede o tamanho máximo permitido.");
    }

    /**
     * Trata requisições para recursos/rotas inexistentes (HTTP 404 Not Found),
     * evitando que falhas de rota sejam registradas como erro interno 500.
     *
     * @param ex Exceção de recurso estático/rota não encontrada do Spring MVC.
     * @return ResponseEntity com payload padronizado de 404 Not Found.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNoResourceFoundException(final NoResourceFoundException ex) {
        log.debug("Recurso não encontrado: {}", ex.getResourcePath());

        return construirRespostaErro(HttpStatus.NOT_FOUND, "Recurso não encontrado.");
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

        return construirRespostaErro(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocorreu um erro interno inesperado no servidor.");
    }

    private ResponseEntity<Map<String, Object>> construirRespostaErro(
            final HttpStatus status,
            final String mensagem) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", mensagem);

        return ResponseEntity.status(status).body(body);
    }
}
