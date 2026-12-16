package br.com.ifba.docente.repository;

import br.com.ifba.docente.entity.PerfilDocente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade PerfilDocente (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface PerfilDocenteRepository extends JpaRepository<PerfilDocente, Long> {

    List<PerfilDocente> findByAtivoTrue();

    Optional<PerfilDocente> findByUsuarioId(Long usuarioId);

    boolean existsByUsuarioId(Long usuarioId);

    boolean existsByUsuarioIdAndIdNot(Long usuarioId, Long id);

    boolean existsBySiapeIgnoreCase(String siape);

    boolean existsBySiapeIgnoreCaseAndIdNot(String siape, Long id);
}
