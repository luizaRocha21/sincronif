package br.com.ifba.mandatoda.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.mandatoda.entity.MandatoDA;
import br.com.ifba.mandatoda.repository.MandatoDARepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para MandatoDA (padrão PRG04).
 * Avalia vigência dinâmica por meio de {@link MandatoDA#estaVigente()}.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class MandatoDAService implements MandatoDAIService {

    private final MandatoDARepository mandatoDARepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final CursoRepository cursoRepository;

    @Override
    public Page<MandatoDA> findAll(Pageable pageable) {
        log.info("Listando mandatos do DA paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return mandatoDARepository.findAll(pageable);
    }

    @Override
    public Page<MandatoDA> findByCursoId(Long cursoId, Pageable pageable) {
        validarCursoExistente(cursoId);
        return mandatoDARepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public Page<MandatoDA> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable) {
        validarPerfilEstudanteExistente(perfilEstudanteId);
        return mandatoDARepository.findByPerfilEstudanteId(perfilEstudanteId, pageable);
    }

    @Override
    public MandatoDA findById(Long id) {
        return mandatoDARepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Mandato do Diretório Acadêmico não encontrado para o ID: " + id));
    }

    @Override
    public boolean possuiMandatoVigente(Long perfilEstudanteId, Long cursoId) {
        if (perfilEstudanteId == null || cursoId == null) {
            return false;
        }
        return mandatoDARepository
                .findByPerfilEstudanteIdAndCursoIdAndAtivoTrue(perfilEstudanteId, cursoId)
                .stream()
                .anyMatch(MandatoDA::estaVigente);
    }

    @Override
    @Transactional
    public MandatoDA save(MandatoDA mandatoDA) {
        normalizarCampos(mandatoDA);
        validarReferenciasEDatas(mandatoDA);

        log.info("Salvando mandato do DA '{}' ({}) para perfil estudantil ID: {}",
                mandatoDA.getNomeGestao(), mandatoDA.getCargo(), mandatoDA.getPerfilEstudanteId());
        return mandatoDARepository.save(mandatoDA);
    }

    @Override
    @Transactional
    public MandatoDA update(MandatoDA mandatoDA) {
        MandatoDA existente = findById(mandatoDA.getId());
        normalizarCampos(mandatoDA);
        validarReferenciasEDatas(mandatoDA);

        mandatoDA.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando mandato do DA ID: {}", mandatoDA.getId());
        return mandatoDARepository.save(mandatoDA);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        MandatoDA existente = findById(id);
        log.info("Removendo mandato do DA ID: {}", id);
        mandatoDARepository.delete(existente);
    }

    private void validarReferenciasEDatas(MandatoDA mandato) {
        validarPerfilEstudanteExistente(mandato.getPerfilEstudanteId());
        validarCursoExistente(mandato.getCursoId());

        if (mandato.getDataInicio() == null || mandato.getDataFim() == null) {
            throw new BusinessException("As datas de início e término do mandato são obrigatórias.");
        }
        if (mandato.getDataFim().isBefore(mandato.getDataInicio())) {
            throw new BusinessException(
                    "A data de término do mandato não pode ser anterior à data de início.");
        }
    }

    private void validarPerfilEstudanteExistente(Long perfilEstudanteId) {
        if (perfilEstudanteId == null || !perfilEstudanteRepository.existsById(perfilEstudanteId)) {
            throw new BusinessException(
                    "Perfil estudantil não encontrado para o ID: " + perfilEstudanteId);
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(MandatoDA mandato) {
        if (mandato.getNomeGestao() != null) {
            mandato.setNomeGestao(mandato.getNomeGestao().trim());
        }
        if (mandato.getCargo() != null) {
            mandato.setCargo(mandato.getCargo().trim());
        }
        if (mandato.getAtivo() == null) {
            mandato.setAtivo(Boolean.TRUE);
        }
    }
}
