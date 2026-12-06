package br.com.ifba.estudante.service;

import br.com.ifba.estudante.entity.PerfilEstudante;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade PerfilEstudante (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface PerfilEstudanteIService {

    Page<PerfilEstudante> findAll(Pageable pageable);

    Page<PerfilEstudante> findByCursoId(Long cursoId, Pageable pageable);

    Page<PerfilEstudante> findByTurmaBaseId(Long turmaBaseId, Pageable pageable);

    PerfilEstudante findById(Long id);

    PerfilEstudante findByUsuarioId(Long usuarioId);

    PerfilEstudante save(PerfilEstudante perfilEstudante);

    PerfilEstudante update(PerfilEstudante perfilEstudante);

    void delete(Long id);
}
