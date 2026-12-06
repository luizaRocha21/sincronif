package br.com.ifba.infrastructure.enums;

/**
 * Origem do registro de matrícula do estudante em uma oferta de disciplina.
 *
 * @author Equipe SincronIF
 */
public enum OrigemMatriculaEnum {
    MANUAL,
    IMPORTACAO_CSV_SUAP,
    AUTO_MATRICULA,
    INTEGRACAO_SUAP,
    PRINT_SUAP_LOCAL
}
