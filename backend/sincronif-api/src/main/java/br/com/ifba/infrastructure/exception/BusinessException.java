package br.com.ifba.infrastructure.exception;

/**
 * Exceção personalizada para violações de regras de negócio no SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BusinessException(final String message) {
        super(message);
    }

    public BusinessException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
