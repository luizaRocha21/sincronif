package br.com.ifba.infrastructure.enums;

/**
 * Tipos de operações registradas na trilha de auditoria institucional.
 *
 * @author Equipe SincronIF
 */
public enum AcaoAuditoriaEnum {
    CREATE,
    UPDATE,
    SOFT_DELETE,
    LOGIN,
    APROVACAO_FLUXO,
    REJEICAO_FLUXO,
    SINCRONIZACAO_CLASSROOM,
    ALERTA_DESLOCAMENTO_EMITIDO
}
