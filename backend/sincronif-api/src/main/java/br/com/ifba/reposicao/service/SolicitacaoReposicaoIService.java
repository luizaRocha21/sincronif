package br.com.ifba.reposicao.service;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.reposicao.entity.SolicitacaoReposicao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato de serviço para regras de negócio de {@link SolicitacaoReposicao}
 * voltadas a opções nível {@code AMARELO} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface SolicitacaoReposicaoIService {

    Page<SolicitacaoReposicao> findAll(Pageable pageable);

    Page<SolicitacaoReposicao> findByCursoId(Long cursoId, Pageable pageable);

    Page<SolicitacaoReposicao> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<SolicitacaoReposicao> findByDocenteSolicitanteId(Long docenteSolicitanteId, Pageable pageable);

    Page<SolicitacaoReposicao> findByStatus(StatusFluxoAprovacaoEnum status, Pageable pageable);

    SolicitacaoReposicao findById(Long id);

    SolicitacaoReposicao save(SolicitacaoReposicao solicitacao, Long usuarioAutenticadoId);

    void update(SolicitacaoReposicao solicitacao, Long usuarioAutenticadoId);

    void delete(Long id, Long usuarioAutenticadoId);
}
