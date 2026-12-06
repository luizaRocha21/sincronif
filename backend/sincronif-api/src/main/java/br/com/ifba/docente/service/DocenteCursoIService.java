package br.com.ifba.docente.service;

import br.com.ifba.docente.entity.DocenteCurso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para vínculos N:N entre docentes e cursos (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface DocenteCursoIService {

    Page<DocenteCurso> findAll(Pageable pageable);

    Page<DocenteCurso> findByPerfilDocenteId(Long perfilDocenteId, Pageable pageable);

    Page<DocenteCurso> findByCursoId(Long cursoId, Pageable pageable);

    DocenteCurso findById(Long id);

    DocenteCurso save(DocenteCurso docenteCurso);

    DocenteCurso update(DocenteCurso docenteCurso);

    void delete(Long id);
}
