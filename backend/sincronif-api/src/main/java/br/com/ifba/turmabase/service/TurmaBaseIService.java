package br.com.ifba.turmabase.service;

import br.com.ifba.turmabase.entity.TurmaBase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade TurmaBase (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface TurmaBaseIService {

    Page<TurmaBase> findAll(Pageable pageable);

    Page<TurmaBase> findByCursoId(Long cursoId, Pageable pageable);

    TurmaBase findById(Long id);

    TurmaBase save(TurmaBase turmaBase);

    TurmaBase update(TurmaBase turmaBase);

    void delete(Long id);
}
