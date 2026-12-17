package br.com.ifba.docente.repository;

import br.com.ifba.docente.entity.DocenteCurso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repositório Spring Data JPA para a entidade associativa N:N DocenteCurso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface DocenteCursoRepository extends JpaRepository<DocenteCurso, Long> {

    Page<DocenteCurso> findByPerfilDocenteId(Long perfilDocenteId, Pageable pageable);

    Page<DocenteCurso> findByCursoId(Long cursoId, Pageable pageable);

    List<DocenteCurso> findByPerfilDocenteIdAndAtivoTrue(Long perfilDocenteId);

    List<DocenteCurso> findByCursoIdInAndAtivoTrue(Collection<Long> cursoIds);

    boolean existsByPerfilDocenteIdAndCursoId(Long perfilDocenteId, Long cursoId);

    boolean existsByPerfilDocenteIdAndCursoIdAndIdNot(Long perfilDocenteId, Long cursoId, Long id);

    boolean existsByPerfilDocenteIdAndCursoIdAndAtivoTrue(Long perfilDocenteId, Long cursoId);
}
