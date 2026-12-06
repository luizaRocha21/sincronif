package br.com.ifba.admincurso.repository;

import br.com.ifba.admincurso.entity.VinculoAdminCurso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade VinculoAdminCurso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface VinculoAdminCursoRepository extends JpaRepository<VinculoAdminCurso, Long> {

    Page<VinculoAdminCurso> findByUsuarioId(Long usuarioId, Pageable pageable);

    Page<VinculoAdminCurso> findByCursoId(Long cursoId, Pageable pageable);

    List<VinculoAdminCurso> findByUsuarioIdAndAtivoTrue(Long usuarioId);

    Optional<VinculoAdminCurso> findByUsuarioIdAndCursoId(Long usuarioId, Long cursoId);

    boolean existsByUsuarioIdAndCursoId(Long usuarioId, Long cursoId);

    boolean existsByUsuarioIdAndCursoIdAndIdNot(Long usuarioId, Long cursoId, Long id);
}
