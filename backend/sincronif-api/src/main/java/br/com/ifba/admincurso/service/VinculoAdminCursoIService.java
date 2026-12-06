package br.com.ifba.admincurso.service;

import br.com.ifba.admincurso.entity.VinculoAdminCurso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade VinculoAdminCurso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface VinculoAdminCursoIService {

    Page<VinculoAdminCurso> findAll(Pageable pageable);

    Page<VinculoAdminCurso> findByUsuarioId(Long usuarioId, Pageable pageable);

    Page<VinculoAdminCurso> findByCursoId(Long cursoId, Pageable pageable);

    VinculoAdminCurso findById(Long id);

    VinculoAdminCurso save(VinculoAdminCurso vinculoAdminCurso);

    VinculoAdminCurso update(VinculoAdminCurso vinculoAdminCurso);

    void delete(Long id);
}
