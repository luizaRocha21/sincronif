package br.com.ifba.estudante.repository;

import br.com.ifba.estudante.entity.PerfilEstudante;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade PerfilEstudante (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface PerfilEstudanteRepository extends JpaRepository<PerfilEstudante, Long> {

    Optional<PerfilEstudante> findByUsuarioId(Long usuarioId);

    Optional<PerfilEstudante> findByMatriculaSuapIgnoreCase(String matriculaSuap);

    Page<PerfilEstudante> findByCursoId(Long cursoId, Pageable pageable);

    Page<PerfilEstudante> findByTurmaBaseId(Long turmaBaseId, Pageable pageable);

    boolean existsByUsuarioId(Long usuarioId);

    boolean existsByUsuarioIdAndIdNot(Long usuarioId, Long id);

    boolean existsByMatriculaSuapIgnoreCase(String matriculaSuap);

    boolean existsByMatriculaSuapIgnoreCaseAndIdNot(String matriculaSuap, Long id);
}
