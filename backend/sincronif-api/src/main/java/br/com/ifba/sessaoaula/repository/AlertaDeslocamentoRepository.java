package br.com.ifba.sessaoaula.repository;

import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade 1:1 AlertaDeslocamento (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface AlertaDeslocamentoRepository extends JpaRepository<AlertaDeslocamento, Long> {

    Optional<AlertaDeslocamento> findBySessaoAulaId(Long sessaoAulaId);

    Page<AlertaDeslocamento> findByCursoId(Long cursoId, Pageable pageable);

    Page<AlertaDeslocamento> findByDataReferencia(LocalDate dataReferencia, Pageable pageable);

    Page<AlertaDeslocamento> findByCursoIdAndDataReferencia(
            Long cursoId, LocalDate dataReferencia, Pageable pageable);

    List<AlertaDeslocamento> findByDataReferencia(LocalDate dataReferencia);
}
