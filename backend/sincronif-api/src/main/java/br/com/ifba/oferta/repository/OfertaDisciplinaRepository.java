package br.com.ifba.oferta.repository;

import br.com.ifba.oferta.entity.OfertaDisciplina;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade OfertaDisciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface OfertaDisciplinaRepository extends JpaRepository<OfertaDisciplina, Long> {

    Optional<OfertaDisciplina> findByDiarioSuapIgnoreCase(String diarioSuap);

    Optional<OfertaDisciplina> findByCodigoOfertaIgnoreCase(String codigoOferta);

    Optional<OfertaDisciplina> findByClassroomCourseId(String classroomCourseId);

    Page<OfertaDisciplina> findByCursoId(Long cursoId, Pageable pageable);

    Page<OfertaDisciplina> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    List<OfertaDisciplina> findByDocenteResponsavelIdOrDocenteApoioId(
            Long docenteResponsavelId, Long docenteApoioId);

    @Query("""
            SELECT o
            FROM OfertaDisciplina o
            WHERE o.ativa = true
              AND (o.docenteResponsavelId = :docenteId OR o.docenteApoioId = :docenteId)
            """)
    List<OfertaDisciplina> findAtivasPorDocente(@Param("docenteId") Long docenteId);

    boolean existsByDiarioSuapIgnoreCase(String diarioSuap);

    boolean existsByDiarioSuapIgnoreCaseAndIdNot(String diarioSuap, Long id);

    boolean existsByCodigoOfertaIgnoreCase(String codigoOferta);

    boolean existsByCodigoOfertaIgnoreCaseAndIdNot(String codigoOferta, Long id);
}
