package br.com.ifba.disciplina.repository;

import br.com.ifba.disciplina.entity.Disciplina;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade Disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface DisciplinaRepository extends JpaRepository<Disciplina, Long> {

    Page<Disciplina> findByCursoId(Long cursoId, Pageable pageable);

    Optional<Disciplina> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}
