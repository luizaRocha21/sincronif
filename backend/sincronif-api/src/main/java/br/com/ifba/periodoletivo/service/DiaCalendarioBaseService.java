package br.com.ifba.periodoletivo.service;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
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
import java.time.LocalDate;
import java.util.Optional;

/**
 * Implementação das regras de negócio para DiaCalendarioBase (padrão PRG04).
 * Inclui verificação consolidada ehDiaLetivo(periodoId, data).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class DiaCalendarioBaseService implements DiaCalendarioBaseIService {

    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;

    @Override
    public Page<DiaCalendarioBase> findAll(Pageable pageable) {
        log.info("Listando dias do calendário base paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return diaCalendarioBaseRepository.findAll(pageable);
    }

    @Override
    public Page<DiaCalendarioBase> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable) {
        obterPeriodoLetivo(periodoLetivoId);
        log.info("Listando dias do calendário do período letivo ID: {} - página: {}, tamanho: {}",
                periodoLetivoId, pageable.getPageNumber(), pageable.getPageSize());
        return diaCalendarioBaseRepository.findByPeriodoLetivoId(periodoLetivoId, pageable);
    }

    @Override
    public DiaCalendarioBase findById(Long id) {
        return diaCalendarioBaseRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Dia do calendário base não encontrado para o ID: " + id));
    }

    @Override
    public boolean ehDiaLetivo(Long periodoId, LocalDate data) {
        if (periodoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        if (data == null) {
            throw new BusinessException("A data de consulta é obrigatória.");
        }

        PeriodoLetivo periodo = obterPeriodoLetivo(periodoId);
        if (data.isBefore(periodo.getDataInicio()) || data.isAfter(periodo.getDataFim())) {
            return false;
        }

        Optional<DiaCalendarioBase> registro =
                diaCalendarioBaseRepository.findByPeriodoLetivoIdAndDataReferencia(periodoId, data);
        if (registro.isPresent()) {
            return Boolean.TRUE.equals(registro.get().getEhDiaLetivo());
        }

        DayOfWeek diaSemana = data.getDayOfWeek();
        if (diaSemana == DayOfWeek.SUNDAY) {
            return false;
        }
        if (diaSemana == DayOfWeek.SATURDAY) {
            return sabadoReferenciaRepository.existsByPeriodoLetivoIdAndDataSabado(periodoId, data);
        }

        return true;
    }

    @Override
    @Transactional
    public DiaCalendarioBase save(DiaCalendarioBase diaCalendarioBase) {
        normalizarCampos(diaCalendarioBase);
        validarReferencias(diaCalendarioBase);

        if (diaCalendarioBaseRepository.existsByPeriodoLetivoIdAndDataReferencia(
                diaCalendarioBase.getPeriodoLetivoId(), diaCalendarioBase.getDataReferencia())) {
            throw new BusinessException(
                    "Já existe um registro no calendário para a data "
                            + diaCalendarioBase.getDataReferencia() + " neste período letivo.");
        }

        log.info("Salvando dia do calendário base {} ({}) no período ID: {}",
                diaCalendarioBase.getDataReferencia(),
                diaCalendarioBase.getTipoDia(),
                diaCalendarioBase.getPeriodoLetivoId());
        return diaCalendarioBaseRepository.save(diaCalendarioBase);
    }

    @Override
    @Transactional
    public DiaCalendarioBase update(DiaCalendarioBase diaCalendarioBase) {
        DiaCalendarioBase existente = findById(diaCalendarioBase.getId());
        normalizarCampos(diaCalendarioBase);
        validarReferencias(diaCalendarioBase);

        if (diaCalendarioBaseRepository.existsByPeriodoLetivoIdAndDataReferenciaAndIdNot(
                diaCalendarioBase.getPeriodoLetivoId(),
                diaCalendarioBase.getDataReferencia(),
                diaCalendarioBase.getId())) {
            throw new BusinessException(
                    "Já existe outro registro no calendário para a data "
                            + diaCalendarioBase.getDataReferencia() + " neste período letivo.");
        }

        diaCalendarioBase.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando dia do calendário base ID: {}", diaCalendarioBase.getId());
        return diaCalendarioBaseRepository.save(diaCalendarioBase);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        DiaCalendarioBase existente = findById(id);
        log.info("Removendo dia do calendário base ID: {}", id);
        diaCalendarioBaseRepository.delete(existente);
    }

    private PeriodoLetivo obterPeriodoLetivo(Long periodoLetivoId) {
        if (periodoLetivoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        return periodoLetivoRepository.findById(periodoLetivoId)
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o ID: " + periodoLetivoId));
    }

    private void validarReferencias(DiaCalendarioBase dia) {
        obterPeriodoLetivo(dia.getPeriodoLetivoId());
        if (dia.getModalidadeId() == null || !modalidadeEnsinoRepository.existsById(dia.getModalidadeId())) {
            throw new BusinessException(
                    "Modalidade de ensino não encontrada para o ID: " + dia.getModalidadeId());
        }
    }

    private void normalizarCampos(DiaCalendarioBase dia) {
        if (dia.getTitulo() != null) {
            dia.setTitulo(dia.getTitulo().trim());
        }
        if (dia.getDescricao() != null) {
            dia.setDescricao(dia.getDescricao().trim());
        }
        if (dia.getEhDiaLetivo() == null) {
            dia.setEhDiaLetivo(Boolean.TRUE);
        }
    }
}
