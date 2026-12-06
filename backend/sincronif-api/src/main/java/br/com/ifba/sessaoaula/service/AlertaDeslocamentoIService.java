package br.com.ifba.sessaoaula.service;

import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de serviço para gerenciamento dos alertas agregados de deslocamento (1:1 com SessaoAula - LGPD).
 *
 * @author Equipe SincronIF
 */
public interface AlertaDeslocamentoIService {

    Page<AlertaDeslocamento> findAll(Pageable pageable);

    Page<AlertaDeslocamento> findByCursoId(Long cursoId, Pageable pageable);

    Page<AlertaDeslocamento> findByDataReferencia(LocalDate dataReferencia, Pageable pageable);

    Page<AlertaDeslocamento> findByCursoIdAndDataReferencia(
            Long cursoId, LocalDate dataReferencia, Pageable pageable);

    AlertaDeslocamento findById(Long id);

    AlertaDeslocamento findBySessaoAulaId(Long sessaoAulaId);

    List<AlertaDeslocamento> recalcularCascataDoDia(LocalDate dataAula);

    AlertaDeslocamento marcarNotificacaoDisparada(Long alertaId);
}
