package br.com.ifba.disciplina.service;

import br.com.ifba.disciplina.entity.Disciplina;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato de serviço para regras de negócio da entidade Disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface DisciplinaIService {

    Page<Disciplina> findAll(Pageable pageable);

    Page<Disciplina> findByCursoId(Long cursoId, Pageable pageable);

    Disciplina findById(Long id);

    Disciplina save(Disciplina disciplina);

    void update(Disciplina disciplina);

    void delete(Long id);
}
