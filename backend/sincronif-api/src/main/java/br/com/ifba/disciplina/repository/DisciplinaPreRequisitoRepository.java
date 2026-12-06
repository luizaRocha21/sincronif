package br.com.ifba.disciplina.repository;

import br.com.ifba.disciplina.entity.DisciplinaPreRequisito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositório Spring Data JPA para a entidade associativa DisciplinaPreRequisito (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Repository
public interface DisciplinaPreRequisitoRepository extends JpaRepository<DisciplinaPreRequisito, Long> {

    List<DisciplinaPreRequisito> findByDisciplinaId(Long disciplinaId);

    List<DisciplinaPreRequisito> findByDisciplinaIdIn(List<Long> disciplinaIds);

    boolean existsByDisciplinaIdAndPrerequisitoId(Long disciplinaId, Long prerequisitoId);

    void deleteByDisciplinaId(Long disciplinaId);

    void deleteByPrerequisitoId(Long prerequisitoId);
}
