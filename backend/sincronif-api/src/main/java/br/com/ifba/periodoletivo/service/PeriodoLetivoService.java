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
 * Implementação das regras de negócio para PeriodoLetivo e verificação de dias letivos (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class PeriodoLetivoService implements PeriodoLetivoIService {

    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;

    @Override
    public Page<PeriodoLetivo> findAll(Pageable pageable) {
        log.info("Listando períodos letivos paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return periodoLetivoRepository.findAll(pageable);
    }

    @Override
    public Page<PeriodoLetivo> findByModalidadeId(Long modalidadeId, Pageable pageable) {
        validarModalidadeExistente(modalidadeId);
        log.info("Listando períodos letivos da modalidade ID: {} - página: {}, tamanho: {}",
                modalidadeId, pageable.getPageNumber(), pageable.getPageSize());
        return periodoLetivoRepository.findByModalidadeId(modalidadeId, pageable);
    }

    @Override
    public PeriodoLetivo findById(Long id) {
        return periodoLetivoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o ID: " + id));
    }

    @Override
    public boolean ehDiaLetivo(Long periodoId, LocalDate data) {
        if (periodoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        if (data == null) {
            throw new BusinessException("A data de consulta é obrigatória.");
        }

        PeriodoLetivo periodo = findById(periodoId);
        if (data.isBefore(periodo.getDataInicio()) || data.isAfter(periodo.getDataFim())) {
            log.info("Data {} fora do intervalo do período letivo ID {} ({} a {})",
                    data, periodoId, periodo.getDataInicio(), periodo.getDataFim());
            return false;
        }

        Optional<DiaCalendarioBase> diaCalendario =
                diaCalendarioBaseRepository.findByPeriodoLetivoIdAndDataReferencia(periodoId, data);
        if (diaCalendario.isPresent()) {
            return Boolean.TRUE.equals(diaCalendario.get().getEhDiaLetivo());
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
    public PeriodoLetivo save(PeriodoLetivo periodoLetivo) {
        normalizarCampos(periodoLetivo);
        validarModalidadeExistente(periodoLetivo.getModalidadeId());
        validarIntervaloDatas(periodoLetivo);

        if (periodoLetivoRepository.existsByModalidadeIdAndCodigoIgnoreCase(
                periodoLetivo.getModalidadeId(), periodoLetivo.getCodigo())) {
            throw new BusinessException(
                    "Já existe um período letivo cadastrado com o código '"
                            + periodoLetivo.getCodigo() + "' para a modalidade informada.");
        }

        log.info("Salvando novo período letivo: {} (modalidade ID: {})",
                periodoLetivo.getCodigo(), periodoLetivo.getModalidadeId());
        return periodoLetivoRepository.save(periodoLetivo);
    }

    @Override
    @Transactional
    public PeriodoLetivo update(PeriodoLetivo periodoLetivo) {
        PeriodoLetivo existente = findById(periodoLetivo.getId());
        normalizarCampos(periodoLetivo);
        validarModalidadeExistente(periodoLetivo.getModalidadeId());
        validarIntervaloDatas(periodoLetivo);

        if (periodoLetivoRepository.existsByModalidadeIdAndCodigoIgnoreCaseAndIdNot(
                periodoLetivo.getModalidadeId(), periodoLetivo.getCodigo(), periodoLetivo.getId())) {
            throw new BusinessException(
                    "Já existe outro período letivo cadastrado com o código '"
                            + periodoLetivo.getCodigo() + "' para a modalidade informada.");
        }

        periodoLetivo.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando período letivo ID: {}", periodoLetivo.getId());
        return periodoLetivoRepository.save(periodoLetivo);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PeriodoLetivo existente = findById(id);
        log.info("Removendo período letivo ID: {}", id);
        periodoLetivoRepository.delete(existente);
    }

    private void validarModalidadeExistente(Long modalidadeId) {
        if (modalidadeId == null || !modalidadeEnsinoRepository.existsById(modalidadeId)) {
            throw new BusinessException(
                    "Modalidade de ensino não encontrada para o ID: " + modalidadeId);
        }
    }

    private void validarIntervaloDatas(PeriodoLetivo periodo) {
        if (periodo.getDataInicio() == null || periodo.getDataFim() == null) {
            throw new BusinessException("As datas de início e término do período letivo são obrigatórias.");
        }
        if (!periodo.getDataFim().isAfter(periodo.getDataInicio())) {
            throw new BusinessException(
                    "A data de término do período letivo deve ser posterior à data de início.");
        }
    }

    private void normalizarCampos(PeriodoLetivo periodo) {
        if (periodo.getCodigo() != null) {
            periodo.setCodigo(periodo.getCodigo().trim().toUpperCase());
        }
        if (periodo.getEmAndamento() == null) {
            periodo.setEmAndamento(Boolean.FALSE);
        }
        if (periodo.getAtivo() == null) {
            periodo.setAtivo(Boolean.TRUE);
        }
    }
}
