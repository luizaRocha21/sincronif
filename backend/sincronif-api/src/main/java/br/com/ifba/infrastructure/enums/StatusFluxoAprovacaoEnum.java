package br.com.ifba.infrastructure.enums;

/**
 * Status do fluxo de aprovação para solicitações de reposição e acordos de liberação.
 *
 * @author Equipe SincronIF
 */
public enum StatusFluxoAprovacaoEnum {
    PENDENTE_TURMA,
    PENDENTE_DOCENTE,
    PENDENTE_COORDENACAO,
    APROVADA,
    REJEITADA,
    CANCELADA
}
