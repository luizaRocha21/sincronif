package br.com.ifba.matricula.service;

/**
 * Resultado de domínio da operação transacional de importação em lote de matrículas via CSV SUAP.
 *
 * @author Equipe SincronIF
 */
public record ImportacaoLoteMatriculaResultado(
        int totalLinhasProcessadas,
        int totalMatriculasCriadas,
        int totalMatriculasJaExistentes,
        int totalUsuariosProvisionados,
        int totalPerfisEstudanteProvisionados
) {
}
