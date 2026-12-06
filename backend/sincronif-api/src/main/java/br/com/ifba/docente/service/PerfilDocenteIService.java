package br.com.ifba.docente.service;

import br.com.ifba.docente.entity.PerfilDocente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade PerfilDocente (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface PerfilDocenteIService {

    Page<PerfilDocente> findAll(Pageable pageable);

    PerfilDocente findById(Long id);

    PerfilDocente findByUsuarioId(Long usuarioId);

    PerfilDocente save(PerfilDocente perfilDocente);

    PerfilDocente update(PerfilDocente perfilDocente);

    void delete(Long id);
}
