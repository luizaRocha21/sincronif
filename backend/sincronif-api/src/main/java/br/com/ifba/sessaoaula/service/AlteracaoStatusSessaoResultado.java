package br.com.ifba.sessaoaula.service;

import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;

import java.util.List;

/**
 * Resultado de domínio da operação de alteração de status de uma sessão de aula e
 * eventual recálculo em cascata (RF12) dos alertas de deslocamento do dia.
 *
 * @author Equipe SincronIF
 */
public record AlteracaoStatusSessaoResultado(
        SessaoAula sessaoAtualizada,
        boolean recalculoCascataExecutado,
        List<AlertaDeslocamento> alertasAtualizados
) {
}
