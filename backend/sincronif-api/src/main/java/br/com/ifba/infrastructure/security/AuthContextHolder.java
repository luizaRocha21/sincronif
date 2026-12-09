package br.com.ifba.infrastructure.security;

import br.com.ifba.infrastructure.exception.BusinessException;

/**
 * Armazena o identificador do usuário autenticado no escopo da thread da requisição atual
 * utilizando {@link ThreadLocal}, garantindo limpeza explícita ao término do ciclo HTTP.
 *
 * @author Equipe SincronIF
 */
public final class AuthContextHolder {

    private static final ThreadLocal<Long> USUARIO_ID_HOLDER = new ThreadLocal<>();

    private AuthContextHolder() {
    }

    /**
     * Define o identificador do usuário autenticado na thread atual.
     *
     * @param usuarioId Identificador do usuário extraído do token JWT validado.
     */
    public static void setUsuarioId(final Long usuarioId) {
        if (usuarioId == null) {
            USUARIO_ID_HOLDER.remove();
            return;
        }
        USUARIO_ID_HOLDER.set(usuarioId);
    }

    /**
     * Retorna o identificador do usuário autenticado na thread atual, ou {@code null} se ausente.
     *
     * @return Identificador do usuário autenticado ou {@code null}.
     */
    public static Long getUsuarioId() {
        return USUARIO_ID_HOLDER.get();
    }

    /**
     * Retorna o identificador do usuário autenticado na thread atual, lançando
     * {@link BusinessException} caso o contexto de autenticação não esteja preenchido.
     *
     * @return Identificador obrigatório do usuário autenticado.
     */
    public static Long getUsuarioIdObrigatorio() {
        final Long usuarioId = USUARIO_ID_HOLDER.get();
        if (usuarioId == null) {
            throw new BusinessException("Usuário autenticado não identificado no contexto da requisição.");
        }
        return usuarioId;
    }

    /**
     * Remove o identificador do usuário da thread atual para evitar vazamento entre requisições.
     */
    public static void clear() {
        USUARIO_ID_HOLDER.remove();
    }
}
