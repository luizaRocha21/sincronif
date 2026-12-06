package br.com.ifba.periodoletivo.service;

import br.com.ifba.periodoletivo.entity.SubperiodoLetivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade SubperiodoLetivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface SubperiodoLetivoIService {

    Page<SubperiodoLetivo> findAll(Pageable pageable);

    Page<SubperiodoLetivo> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    SubperiodoLetivo findById(Long id);

    SubperiodoLetivo save(SubperiodoLetivo subperiodoLetivo);

    SubperiodoLetivo update(SubperiodoLetivo subperiodoLetivo);

    void delete(Long id);
}
