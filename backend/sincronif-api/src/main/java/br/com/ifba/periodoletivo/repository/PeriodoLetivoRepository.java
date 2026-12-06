package br.com.ifba.periodoletivo.repository;

import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade PeriodoLetivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface PeriodoLetivoRepository extends JpaRepository<PeriodoLetivo, Long> {

    Page<PeriodoLetivo> findByModalidadeId(Long modalidadeId, Pageable pageable);

    Optional<PeriodoLetivo> findByModalidadeIdAndCodigoIgnoreCase(Long modalidadeId, String codigo);

    boolean existsByModalidadeIdAndCodigoIgnoreCase(Long modalidadeId, String codigo);

    boolean existsByModalidadeIdAndCodigoIgnoreCaseAndIdNot(Long modalidadeId, String codigo, Long id);
}
