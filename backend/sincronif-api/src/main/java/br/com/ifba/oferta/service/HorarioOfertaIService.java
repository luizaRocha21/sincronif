package br.com.ifba.oferta.service;

import br.com.ifba.oferta.entity.HorarioOferta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato de serviço para regras de negócio da entidade HorarioOferta (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface HorarioOfertaIService {

    Page<HorarioOferta> findAll(Pageable pageable);

    Page<HorarioOferta> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    HorarioOferta findById(Long id);

    HorarioOferta save(HorarioOferta horarioOferta);

    void update(HorarioOferta horarioOferta);

    void delete(Long id);
}
