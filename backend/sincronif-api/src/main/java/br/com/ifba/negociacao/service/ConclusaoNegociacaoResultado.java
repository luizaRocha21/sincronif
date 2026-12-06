package br.com.ifba.negociacao.service;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.negociacao.entity.MensagemNegociacao;
import br.com.ifba.negociacao.entity.NegociacaoConflito;

/**
 * Resultado transacional consolidado da conclusão de uma {@link NegociacaoConflito}
 * com os eventos acadêmicos atualizados e eventual mensagem oficial de encerramento.
 *
 * @author Equipe SincronIF
 */
public record ConclusaoNegociacaoResultado(
        NegociacaoConflito negociacaoAtualizada,
        EventoAcademico eventoPrincipalAtualizado,
        EventoAcademico eventoConflitanteAtualizado,
        MensagemNegociacao mensagemEncerramento
) {
}
