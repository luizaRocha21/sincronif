package br.com.ifba.sessaoaula.service;

import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Contrato de serviço para regras de negócio de SessaoAula com soft delete e alteração de status RF12 (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface SessaoAulaIService {

    Page<SessaoAula> findAll(Pageable pageable);

    Page<SessaoAula> findByCursoId(Long cursoId, Pageable pageable);

    Page<SessaoAula> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable);

    Page<SessaoAula> findByDataAula(LocalDate dataAula, Pageable pageable);

    SessaoAula findById(Long id);

    SessaoAula save(SessaoAula sessaoAula);

    void update(SessaoAula sessaoAula);

    void delete(Long id);

    AlteracaoStatusSessaoResultado alterarStatus(
            Long id, StatusSessaoAulaEnum novoStatus, String comentarioDocente);
}
