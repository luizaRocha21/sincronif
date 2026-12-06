package br.com.ifba.evento.service;

/**
 * Registro interno com o detalhamento de cada docente do horário seguinte impactado
 * por alunos em comum durante uma extensão de prova.
 *
 * @author Equipe SincronIF
 */
public record DocenteNotificadoExtensaoResultado(
        Long perfilDocenteId,
        Long usuarioDocenteId,
        Long sessaoAulaSeguinteId,
        Long ofertaDisciplinaSeguinteId,
        String faixaHorarioSeguinteCodigo,
        int qtdAlunosEmComum,
        boolean notificacaoPushEnviada
) {
}
