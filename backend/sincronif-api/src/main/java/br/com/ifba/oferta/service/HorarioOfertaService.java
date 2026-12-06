package br.com.ifba.oferta.service;

import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação do serviço de regras de negócio da entidade HorarioOferta (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class HorarioOfertaService implements HorarioOfertaIService {

    private final HorarioOfertaRepository horarioOfertaRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<HorarioOferta> findAll(Pageable pageable) {
        log.info("Listando horários de oferta paginados: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        return horarioOfertaRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HorarioOferta> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable) {
        if (ofertaDisciplinaId == null || !ofertaDisciplinaRepository.existsById(ofertaDisciplinaId)) {
            throw new BusinessException(
                    "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId);
        }
        log.info("Listando horários da oferta de disciplina id={}", ofertaDisciplinaId);
        return horarioOfertaRepository.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public HorarioOferta findById(Long id) {
        log.info("Buscando horário de oferta por id={}", id);
        return horarioOfertaRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Horário de oferta não encontrado para o id: " + id));
    }

    @Override
    @Transactional
    public HorarioOferta save(HorarioOferta horario) {
        normalizarCampos(horario);
        validarRegrasNegocio(horario, false);
        log.info("Salvando horário de oferta ofertaId={} dia={} faixaId={}",
                horario.getOfertaDisciplinaId(), horario.getDiaSemana(), horario.getFaixaHorarioId());
        return horarioOfertaRepository.save(horario);
    }

    @Override
    @Transactional
    public void update(HorarioOferta horario) {
        if (horario.getId() == null) {
            throw new BusinessException("O identificador do horário de oferta é obrigatório para atualização.");
        }
        HorarioOferta existente = horarioOfertaRepository.findById(horario.getId())
                .orElseThrow(() -> new BusinessException(
                        "Horário de oferta não encontrado para o id: " + horario.getId()));

        normalizarCampos(horario);
        validarRegrasNegocio(horario, true);
        horario.setCriadoEm(existente.getCriadoEm());

        log.info("Atualizando horário de oferta id={}", horario.getId());
        horarioOfertaRepository.save(horario);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        HorarioOferta existente = horarioOfertaRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Horário de oferta não encontrado para o id: " + id));
        log.info("Removendo horário de oferta id={}", existente.getId());
        horarioOfertaRepository.delete(existente);
    }

    private void normalizarCampos(HorarioOferta horario) {
        if (horario.getSalaEspecifica() != null) {
            horario.setSalaEspecifica(horario.getSalaEspecifica().trim());
            if (horario.getSalaEspecifica().isBlank()) {
                horario.setSalaEspecifica(null);
            }
        }
    }

    private void validarRegrasNegocio(HorarioOferta horario, boolean isUpdate) {
        if (horario.getOfertaDisciplinaId() == null
                || !ofertaDisciplinaRepository.existsById(horario.getOfertaDisciplinaId())) {
            throw new BusinessException(
                    "Oferta de disciplina não encontrada para o id: " + horario.getOfertaDisciplinaId());
        }
        if (horario.getFaixaHorarioId() == null
                || !faixaHorarioCampusRepository.existsById(horario.getFaixaHorarioId())) {
            throw new BusinessException(
                    "Faixa de horário do campus não encontrada para o id: " + horario.getFaixaHorarioId());
        }

        boolean slotDuplicado = isUpdate
                ? horarioOfertaRepository.existsByOfertaDisciplinaIdAndDiaSemanaAndFaixaHorarioIdAndIdNot(
                        horario.getOfertaDisciplinaId(),
                        horario.getDiaSemana(),
                        horario.getFaixaHorarioId(),
                        horario.getId())
                : horarioOfertaRepository.existsByOfertaDisciplinaIdAndDiaSemanaAndFaixaHorarioId(
                        horario.getOfertaDisciplinaId(),
                        horario.getDiaSemana(),
                        horario.getFaixaHorarioId());

        if (slotDuplicado) {
            throw new BusinessException(
                    "Já existe horário cadastrado para esta oferta no mesmo dia da semana e faixa horária.");
        }
    }
}
