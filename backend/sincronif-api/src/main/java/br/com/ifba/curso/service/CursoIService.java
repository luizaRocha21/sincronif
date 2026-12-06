package br.com.ifba.curso.service;

import br.com.ifba.curso.entity.Curso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade Curso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface CursoIService {

    Page<Curso> findAll(Pageable pageable);

    Page<Curso> findByModalidadeId(Long modalidadeId, Pageable pageable);

    Curso findById(Long id);

    Curso save(Curso curso);

    Curso update(Curso curso);

    void delete(Long id);
}
