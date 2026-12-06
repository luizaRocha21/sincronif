package br.com.ifba.reposicao.repository;

import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.reposicao.entity.AcordoLiberacao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositório Spring Data JPA para a entidade {@link AcordoLiberacao} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface AcordoLiberacaoRepository extends JpaRepository<AcordoLiberacao, Long> {

    Page<AcordoLiberacao> findByCursoId(Long cursoId, Pageable pageable);

    Page<AcordoLiberacao> findBySessaoAulaId(Long sessaoAulaId, Pageable pageable);

    Page<AcordoLiberacao> findBySolicitacaoReposicaoId(Long solicitacaoReposicaoId, Pageable pageable);

    Page<AcordoLiberacao> findByStatus(StatusFluxoAprovacaoEnum status, Pageable pageable);
}
