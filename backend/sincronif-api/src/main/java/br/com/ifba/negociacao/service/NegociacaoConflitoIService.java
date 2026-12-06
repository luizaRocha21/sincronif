package br.com.ifba.negociacao.service;

import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.negociacao.dto.ConcluirNegociacaoRequestDto;
import br.com.ifba.negociacao.entity.MensagemNegociacao;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato de serviço para gerenciamento de threads contextualizadas de
 * {@link NegociacaoConflito} e {@link MensagemNegociacao}, com conclusão transacional
 * atualizando o status dos eventos envolvidos (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface NegociacaoConflitoIService {

    Page<NegociacaoConflito> findAll(Pageable pageable);

    Page<NegociacaoConflito> findByCursoId(Long cursoId, Pageable pageable);

    Page<NegociacaoConflito> findByEventoPrincipalId(Long eventoPrincipalId, Pageable pageable);

    Page<NegociacaoConflito> findByStatus(StatusNegociacaoConflitoEnum status, Pageable pageable);

    NegociacaoConflito findById(Long id);

    NegociacaoConflito save(NegociacaoConflito negociacao, Long usuarioAutenticadoId);

    void update(NegociacaoConflito negociacao, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);

    Page<MensagemNegociacao> listarMensagens(Long negociacaoId, Pageable pageable, Long usuarioAutenticadoId);

    MensagemNegociacao adicionarMensagem(
            Long negociacaoId, MensagemNegociacao mensagem, Long usuarioAutenticadoId);

    ConclusaoNegociacaoResultado concluir(
            Long negociacaoId, ConcluirNegociacaoRequestDto request, Long usuarioAutenticadoId);
}
