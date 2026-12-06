package br.com.ifba.reposicao.repository;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.reposicao.entity.SolicitacaoReposicao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositório Spring Data JPA para a entidade {@link SolicitacaoReposicao} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface SolicitacaoReposicaoRepository extends JpaRepository<SolicitacaoReposicao, Long> {

    Page<SolicitacaoReposicao> findByCursoId(Long cursoId, Pageable pageable);

    Page<SolicitacaoReposicao> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<SolicitacaoReposicao> findByDocenteSolicitanteId(Long docenteSolicitanteId, Pageable pageable);

    Page<SolicitacaoReposicao> findByStatus(StatusFluxoAprovacaoEnum status, Pageable pageable);
}
