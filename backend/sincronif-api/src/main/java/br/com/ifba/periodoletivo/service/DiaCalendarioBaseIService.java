package br.com.ifba.periodoletivo.service;

import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Interface de contrato de serviço para operações de negócio da entidade DiaCalendarioBase (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface DiaCalendarioBaseIService {

    Page<DiaCalendarioBase> findAll(Pageable pageable);

    Page<DiaCalendarioBase> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable);

    DiaCalendarioBase findById(Long id);

    boolean ehDiaLetivo(Long periodoId, LocalDate data);

    DiaCalendarioBase save(DiaCalendarioBase diaCalendarioBase);

    DiaCalendarioBase update(DiaCalendarioBase diaCalendarioBase);

    void delete(Long id);
}
