package br.com.ifba.periodoletivo.service;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.entity.SubperiodoLetivo;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SubperiodoLetivoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para SubperiodoLetivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class SubperiodoLetivoService implements SubperiodoLetivoIService {

    private final SubperiodoLetivoRepository subperiodoLetivoRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;

    @Override
    public Page<SubperiodoLetivo> findAll(Pageable pageable) {
        log.info("Listando subperíodos letivos paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return subperiodoLetivoRepository.findAll(pageable);
    }

    @Override
    public Page<SubperiodoLetivo> findByPeriodoLetivoId(Long periodoLetivoId, Pageable pageable) {
        obterPeriodoLetivo(periodoLetivoId);
        log.info("Listando subperíodos do período letivo ID: {} - página: {}, tamanho: {}",
                periodoLetivoId, pageable.getPageNumber(), pageable.getPageSize());
        return subperiodoLetivoRepository.findByPeriodoLetivoId(periodoLetivoId, pageable);
    }

    @Override
    public SubperiodoLetivo findById(Long id) {
        return subperiodoLetivoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Subperíodo letivo não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public SubperiodoLetivo save(SubperiodoLetivo subperiodoLetivo) {
        normalizarCampos(subperiodoLetivo);
        PeriodoLetivo periodo = obterPeriodoLetivo(subperiodoLetivo.getPeriodoLetivoId());
        validarIntervaloDatas(subperiodoLetivo, periodo);

        if (subperiodoLetivoRepository.existsByPeriodoLetivoIdAndOrdem(
                subperiodoLetivo.getPeriodoLetivoId(), subperiodoLetivo.getOrdem())) {
            throw new BusinessException(
                    "Já existe um subperíodo com a ordem " + subperiodoLetivo.getOrdem()
                            + " para o período letivo informado.");
        }

        log.info("Salvando novo subperíodo letivo '{}' (ordem {}) no período ID: {}",
                subperiodoLetivo.getNome(), subperiodoLetivo.getOrdem(), subperiodoLetivo.getPeriodoLetivoId());
        return subperiodoLetivoRepository.save(subperiodoLetivo);
    }

    @Override
    @Transactional
    public SubperiodoLetivo update(SubperiodoLetivo subperiodoLetivo) {
        SubperiodoLetivo existente = findById(subperiodoLetivo.getId());
        normalizarCampos(subperiodoLetivo);
        PeriodoLetivo periodo = obterPeriodoLetivo(subperiodoLetivo.getPeriodoLetivoId());
        validarIntervaloDatas(subperiodoLetivo, periodo);

        if (subperiodoLetivoRepository.existsByPeriodoLetivoIdAndOrdemAndIdNot(
                subperiodoLetivo.getPeriodoLetivoId(), subperiodoLetivo.getOrdem(), subperiodoLetivo.getId())) {
            throw new BusinessException(
                    "Já existe outro subperíodo com a ordem " + subperiodoLetivo.getOrdem()
                            + " para o período letivo informado.");
        }

        subperiodoLetivo.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando subperíodo letivo ID: {}", subperiodoLetivo.getId());
        return subperiodoLetivoRepository.save(subperiodoLetivo);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        SubperiodoLetivo existente = findById(id);
        log.info("Removendo subperíodo letivo ID: {}", id);
        subperiodoLetivoRepository.delete(existente);
    }

    private PeriodoLetivo obterPeriodoLetivo(Long periodoLetivoId) {
        if (periodoLetivoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }
        return periodoLetivoRepository.findById(periodoLetivoId)
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o ID: " + periodoLetivoId));
    }

    private void validarIntervaloDatas(SubperiodoLetivo subperiodo, PeriodoLetivo periodo) {
        if (subperiodo.getDataInicio() == null || subperiodo.getDataFim() == null) {
            throw new BusinessException("As datas de início e término do subperíodo letivo são obrigatórias.");
        }
        if (!subperiodo.getDataFim().isAfter(subperiodo.getDataInicio())) {
            throw new BusinessException(
                    "A data de término do subperíodo letivo deve ser posterior à data de início.");
        }
        if (subperiodo.getDataInicio().isBefore(periodo.getDataInicio())
                || subperiodo.getDataFim().isAfter(periodo.getDataFim())) {
            throw new BusinessException(
                    "O intervalo do subperíodo letivo deve estar contido entre "
                            + periodo.getDataInicio() + " e " + periodo.getDataFim() + ".");
        }
    }

    private void normalizarCampos(SubperiodoLetivo subperiodo) {
        if (subperiodo.getNome() != null) {
            subperiodo.setNome(subperiodo.getNome().trim());
        }
    }
}
