package br.com.ifba.faixahorario.service;

import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade FaixaHorarioCampus (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface FaixaHorarioCampusIService {

    Page<FaixaHorarioCampus> findAll(Pageable pageable);

    FaixaHorarioCampus findById(Long id);

    FaixaHorarioCampus traduzirSuap(String codigo, TurnoEnum turno);

    FaixaHorarioCampus save(FaixaHorarioCampus faixaHorarioCampus);

    FaixaHorarioCampus update(FaixaHorarioCampus faixaHorarioCampus);

    void delete(Long id);
}
