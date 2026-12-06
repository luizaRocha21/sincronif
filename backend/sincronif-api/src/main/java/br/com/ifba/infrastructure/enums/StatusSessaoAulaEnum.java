package br.com.ifba.infrastructure.enums;

/**
 * Status operacional de execução diária de uma sessão de aula.
 *
 * @author Equipe SincronIF
 */
public enum StatusSessaoAulaEnum {
    PENDENTE,
    CONFIRMADA,
    NEGADA,
    CANCELADA_DOCENTE,
    CANCELADA_INSTITUCIONAL,
    REPOSICAO,
    ANTECIPACAO,
    LIBERADA_ACORDO,
    ASSINCRONA
}
