package br.com.ifba.negociacao.repository;

import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repositório Spring Data JPA para a entidade {@link NegociacaoConflito} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface NegociacaoConflitoRepository extends JpaRepository<NegociacaoConflito, Long> {

    Page<NegociacaoConflito> findByCursoId(Long cursoId, Pageable pageable);

    Page<NegociacaoConflito> findByEventoPrincipalId(Long eventoPrincipalId, Pageable pageable);

    Page<NegociacaoConflito> findByStatus(StatusNegociacaoConflitoEnum status, Pageable pageable);

    List<NegociacaoConflito> findByIniciadaPorUsuarioIdOrMediadorUsuarioIdOrderByAtualizadoEmDesc(
            Long iniciadaPorUsuarioId, Long mediadorUsuarioId);

    boolean existsByEventoPrincipalIdAndStatusIn(
            Long eventoPrincipalId, Collection<StatusNegociacaoConflitoEnum> statuses);
}
