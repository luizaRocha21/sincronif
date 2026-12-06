package br.com.ifba.periodoletivo.service;

import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade SabadoReferencia (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface SabadoReferenciaIService {

    Page<SabadoReferencia> findAll(Pageable pageable);

    Page<SabadoReferencia> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    SabadoReferencia findById(Long id);

    SabadoReferencia save(SabadoReferencia sabadoReferencia);

    SabadoReferencia update(SabadoReferencia sabadoReferencia);

    void delete(Long id);
}
