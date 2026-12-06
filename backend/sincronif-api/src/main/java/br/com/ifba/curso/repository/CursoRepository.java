package br.com.ifba.curso.repository;

import br.com.ifba.curso.entity.Curso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositório Spring Data JPA para a entidade Curso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface CursoRepository extends JpaRepository<Curso, Long> {

    Page<Curso> findByModalidadeId(Long modalidadeId, Pageable pageable);

    Optional<Curso> findBySiglaIgnoreCase(String sigla);

    boolean existsBySiglaIgnoreCase(String sigla);

    boolean existsBySiglaIgnoreCaseAndIdNot(String sigla, Long id);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}
