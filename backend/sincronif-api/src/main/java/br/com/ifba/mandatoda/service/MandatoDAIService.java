package br.com.ifba.mandatoda.service;

import br.com.ifba.mandatoda.entity.MandatoDA;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Interface de contrato de serviço para operações de negócio da entidade MandatoDA (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface MandatoDAIService {

    Page<MandatoDA> findAll(Pageable pageable);

    Page<MandatoDA> findByCursoId(Long cursoId, Pageable pageable);

    Page<MandatoDA> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable);

    MandatoDA findById(Long id);

    boolean possuiMandatoVigente(Long perfilEstudanteId, Long cursoId);

    MandatoDA save(MandatoDA mandatoDA);

    MandatoDA update(MandatoDA mandatoDA);

    void delete(Long id);
}
