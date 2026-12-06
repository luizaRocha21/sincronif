package br.com.ifba.motorconflito.strategy;

import br.com.ifba.evento.entity.EventoAcademico;

import java.util.List;

/**
 * Contexto determinístico de dados consolidados entregue à estratégia de regras
 * normativas da modalidade de ensino ({@link IRegraModalidadeStrategy}).
 *
 * @author Equipe SincronIF
 */
public record ContextoRegraModalidade(
        EventoAcademico eventoAvaliado,
        int horasAulaDiaMaximo,
        int qtdEstudantesExcedendoLimiteDiario,
        List<EventoAcademico> provasDaMesmaOferta,
        int qtdEstudantesNapne
) {
}
