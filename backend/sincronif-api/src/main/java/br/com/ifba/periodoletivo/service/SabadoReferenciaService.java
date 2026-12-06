package br.com.ifba.periodoletivo.service;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;

/**
 * Implementação das regras de negócio para SabadoReferencia (padrão PRG04).
 * Valida diaSemanaSubstituido no intervalo 1..5 e dataSabado caindo em sábado.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class SabadoReferenciaService implements SabadoReferenciaIService {

    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;

    @Override
    public Page<SabadoReferencia> findAll(Pageable pageable) {
        log.info("Listando sábados de referência paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return sabadoReferenciaRepository.findAll(pageable);
    }

    @Override
    public Page<SabadoReferencia> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable) {
        obterPeriodoLetivo(periodoLetivoId);
        log.info("Listando sábados de referência do período letivo ID: {} - página: {}, tamanho: {}",
                periodoLetivoId, pageable.getPageNumber(), pageable.getPageSize());
        return sabadoReferenciaRepository.findByPeriodoLetivoId(periodoLetivoId, pageable);
    }

    @Override
    public SabadoReferencia findById(Long id) {
        return sabadoReferenciaRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Sábado de referência não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public SabadoReferencia save(SabadoReferencia sabadoReferencia) {
        normalizarEValidar(sabadoReferencia);

        if (sabadoReferenciaRepository.existsByPeriodoLetivoIdAndDataSabado(
                sabadoReferencia.getPeriodoLetivoId(), sabadoReferencia.getDataSabado())) {
            throw new BusinessException(
                    "Já existe um sábado de referência cadastrado para a data "
                            + sabadoReferencia.getDataSabado() + " neste período letivo.");
        }

        log.info("Salvando sábado de referência {} (substituindo dia {} / {}) no período ID: {}",
                sabadoReferencia.getDataSabado(),
                sabadoReferencia.getDiaSemanaSubstituido(),
                sabadoReferencia.getDiaSemanaReferencia(),
                sabadoReferencia.getPeriodoLetivoId());
        return sabadoReferenciaRepository.save(sabadoReferencia);
    }

    @Override
    @Transactional
    public SabadoReferencia update(SabadoReferencia sabadoReferencia) {
        SabadoReferencia existente = findById(sabadoReferencia.getId());
        normalizarEValidar(sabadoReferencia);

        if (sabadoReferenciaRepository.existsByPeriodoLetivoIdAndDataSabadoAndIdNot(
                sabadoReferencia.getPeriodoLetivoId(),
                sabadoReferencia.getDataSabado(),
                sabadoReferencia.getId())) {
            throw new BusinessException(
                    "Já existe outro sábado de referência cadastrado para a data "
                            + sabadoReferencia.getDataSabado() + " neste período letivo.");
        }

        sabadoReferencia.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando sábado de referência ID: {}", sabadoReferencia.getId());
        return sabadoReferenciaRepository.save(sabadoReferencia);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        SabadoReferencia existente = findById(id);
        log.info("Removendo sábado de referência ID: {}", id);
        sabadoReferenciaRepository.delete(existente);
    }

    private PeriodoLetivo obterPeriodoLetivo(Long periodoLetivoId) {
        if (periodoLetivoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        return periodoLetivoRepository.findById(periodoLetivoId)
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o ID: " + periodoLetivoId));
    }

    private void normalizarEValidar(SabadoReferencia sabado) {
        PeriodoLetivo periodo = obterPeriodoLetivo(sabado.getPeriodoLetivoId());

        if (sabado.getModalidadeId() == null || !modalidadeEnsinoRepository.existsById(sabado.getModalidadeId())) {
            throw new BusinessException(
                    "Modalidade de ensino não encontrada para o ID: " + sabado.getModalidadeId());
        }

        if (sabado.getDiaCalendarioId() != null
                && !diaCalendarioBaseRepository.existsById(sabado.getDiaCalendarioId())) {
            throw new BusinessException(
                    "Dia do calendário base não encontrado para o ID: " + sabado.getDiaCalendarioId());
        }

        if (sabado.getDataSabado() == null) {
            throw new BusinessException("A data do sábado letivo é obrigatória.");
        }
        if (sabado.getDataSabado().getDayOfWeek() != DayOfWeek.SATURDAY) {
            throw new BusinessException(
                    "A data informada (" + sabado.getDataSabado() + ") não corresponde a um sábado.");
        }
        if (sabado.getDataSabado().isBefore(periodo.getDataInicio())
                || sabado.getDataSabado().isAfter(periodo.getDataFim())) {
            throw new BusinessException(
                    "A data do sábado letivo deve estar dentro do intervalo do período letivo ("
                            + periodo.getDataInicio() + " a " + periodo.getDataFim() + ").");
        }

        Integer diaSubstituido = sabado.getDiaSemanaSubstituido();
        if (diaSubstituido == null || diaSubstituido < 1 || diaSubstituido > 5) {
            throw new BusinessException(
                    "O dia da semana substituído deve estar entre 1 (Segunda-feira) e 5 (Sexta-feira).");
        }

        sabado.sincronizarDiaSemana();

        if (sabado.getObservacao() != null) {
            sabado.setObservacao(sabado.getObservacao().trim());
        }
    }
}
