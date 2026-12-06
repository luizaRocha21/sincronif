package br.com.ifba.periodoletivo.service;

import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Interface de contrato de serviço para operações de negócio da entidade PeriodoLetivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface PeriodoLetivoIService {

    Page<PeriodoLetivo> findAll(Pageable pageable);

    Page<PeriodoLetivo> findByModalidadeId(Long modalidadeId, Pageable pageable);

    PeriodoLetivo findById(Long id);

    boolean ehDiaLetivo(Long periodoId, LocalDate data);

    PeriodoLetivo save(PeriodoLetivo periodoLetivo);

    PeriodoLetivo update(PeriodoLetivo periodoLetivo);

    void delete(Long id);
}
