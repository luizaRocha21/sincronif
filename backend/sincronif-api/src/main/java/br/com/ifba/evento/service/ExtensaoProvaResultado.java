package br.com.ifba.evento.service;

import br.com.ifba.evento.entity.EventoAcademico;

import java.util.List;

/**
 * Resultado consolidado da operação de extensão de prova (+20/+30 min) e disparo de
 * notificações Web Push aos docentes do horário seguinte com alunos em comum.
 *
 * @author Equipe SincronIF
 */
public record ExtensaoProvaResultado(
        EventoAcademico eventoAtualizado,
        int minutosAdicionados,
        int minutosExtensaoTotal,
        String faixaHorarioSeguinteCodigo,
        int totalDocentesNotificados,
        int totalNotificacoesPushEnviadas,
        List<DocenteNotificadoExtensaoResultado> docentesNotificados
) {
}
