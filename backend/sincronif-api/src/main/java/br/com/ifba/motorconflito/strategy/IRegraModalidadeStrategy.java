package br.com.ifba.motorconflito.strategy;

import java.util.List;

/**
 * Contrato Strategy para aplicação determinística de normas acadêmicas específicas
 * por modalidade de ensino (Superior, Técnico Integrado, PROEJA) antes de qualquer
 * invocação a serviços de IA.
 *
 * @author Equipe SincronIF
 */
public interface IRegraModalidadeStrategy {

    /**
     * Código institucional da modalidade de ensino (ex.: {@code SUPERIOR}).
     *
     * @return Código em maiúsculas.
     */
    String getCodigoModalidade();

    /**
     * Indica se a estratégia está ativa no campus para execução no motor de conflitos.
     *
     * @return {@code true} quando ativa.
     */
    boolean isAtiva();

    /**
     * Limite normativo máximo de horas-aula por dia para estudantes da modalidade.
     *
     * @return Limite de horas-aula diárias.
     */
    int getMaxHorasAulaPorDia();

    /**
     * Antecedência mínima (em horas) para devolução de avaliação corrigida antes da
     * aplicação da próxima prova na mesma disciplina/oferta.
     *
     * @return Intervalo mínimo em horas.
     */
    int getMinHorasDevolucaoAntesProximaProva();

    /**
     * Avalia determinísticamente todas as regras normativas da modalidade para o contexto informado.
     *
     * @param contexto Dados consolidados do evento, carga horária diária, provas da oferta e contagem agregada NAPNE.
     * @return Lista imutável de violações e alertas normativos detectados.
     */
    List<RegraModalidadeViolacao> avaliarRegrasEvento(ContextoRegraModalidade contexto);
}
