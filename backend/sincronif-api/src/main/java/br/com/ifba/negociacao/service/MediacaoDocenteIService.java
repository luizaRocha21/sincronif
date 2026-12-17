package br.com.ifba.negociacao.service;

import br.com.ifba.negociacao.dto.AbrirMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoGetResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoGetResponseDto;
import br.com.ifba.negociacao.dto.ResponderMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.entity.NegociacaoConflito;

import java.util.List;

/**
 * Contrato de serviço para o fluxo completo de Mediação Professor → Professor
 * (abertura, listagem enriquecida com nomes reais e disciplinas, contrapropostas,
 * aceite/recusa/cancelamento com atualização automática do calendário de provas).
 *
 * @author Equipe SincronIF
 */
public interface MediacaoDocenteIService {

    NegociacaoConflitoGetResponseDto abrirMediacao(
            AbrirMediacaoDocenteRequestDto dto, Long usuarioAutenticadoId);

    List<NegociacaoConflitoGetResponseDto> listarMinhasMediacoes(
            Long usuarioAutenticadoId, String statusFiltro);

    NegociacaoConflitoGetResponseDto buscarMediacaoEnriquecidaPorId(
            Long negociacaoId, Long usuarioAutenticadoId);

    List<NegociacaoConflitoGetResponseDto> enriquecerNegociacoes(
            List<NegociacaoConflito> negociacoes, Long usuarioAutenticadoId);

    MensagemNegociacaoGetResponseDto adicionarMensagem(
            Long negociacaoId, MensagemNegociacaoPostRequestDto dto, Long usuarioAutenticadoId);

    List<MensagemNegociacaoGetResponseDto> listarMensagensEnriquecidas(
            Long negociacaoId, Long usuarioAutenticadoId);

    NegociacaoConflitoGetResponseDto responderMediacao(
            Long negociacaoId, ResponderMediacaoDocenteRequestDto dto, Long usuarioAutenticadoId);
}
