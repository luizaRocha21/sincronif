package br.com.ifba.turmabase.repository;

import br.com.ifba.turmabase.entity.TurmaBase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade TurmaBase (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface TurmaBaseRepository extends JpaRepository<TurmaBase, Long> {

    Optional<TurmaBase> findByCodigoIgnoreCase(String codigo);

    Page<TurmaBase> findByCursoId(Long cursoId, Pageable pageable);

    Page<TurmaBase> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    Page<TurmaBase> findByCursoIdAndPeriodoLetivoId(Long cursoId, Long periodoLetivoId, Pageable pageable);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}
