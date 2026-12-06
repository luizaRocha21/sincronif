package br.com.ifba.modalidade.service;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.modalidade.entity.ModalidadeEnsino;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para ModalidadeEnsino (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class ModalidadeEnsinoService implements ModalidadeEnsinoIService {

    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;

    @Override
    public Page<ModalidadeEnsino> findAll(Pageable pageable) {
        log.info("Listando modalidades de ensino paginadas - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return modalidadeEnsinoRepository.findAll(pageable);
    }

    @Override
    public ModalidadeEnsino findById(Long id) {
        return modalidadeEnsinoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Modalidade de ensino não encontrada para o ID: " + id));
    }

    @Override
    @Transactional
    public ModalidadeEnsino save(ModalidadeEnsino modalidadeEnsino) {
        normalizarCampos(modalidadeEnsino);

        if (modalidadeEnsinoRepository.existsByCodigoIgnoreCase(modalidadeEnsino.getCodigo())) {
            throw new BusinessException(
                    "Já existe uma modalidade de ensino cadastrada com o código: "
                            + modalidadeEnsino.getCodigo());
        }

        log.info("Salvando nova modalidade de ensino: {}", modalidadeEnsino.getCodigo());
        return modalidadeEnsinoRepository.save(modalidadeEnsino);
    }

    @Override
    @Transactional
    public ModalidadeEnsino update(ModalidadeEnsino modalidadeEnsino) {
        ModalidadeEnsino existente = findById(modalidadeEnsino.getId());
        normalizarCampos(modalidadeEnsino);

        if (modalidadeEnsinoRepository.existsByCodigoIgnoreCaseAndIdNot(
                modalidadeEnsino.getCodigo(), modalidadeEnsino.getId())) {
            throw new BusinessException(
                    "Já existe outra modalidade de ensino cadastrada com o código: "
                            + modalidadeEnsino.getCodigo());
        }

        modalidadeEnsino.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando modalidade de ensino ID: {}", modalidadeEnsino.getId());
        return modalidadeEnsinoRepository.save(modalidadeEnsino);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        ModalidadeEnsino existente = findById(id);
        log.info("Removendo modalidade de ensino ID: {}", id);
        modalidadeEnsinoRepository.delete(existente);
    }

    private void normalizarCampos(ModalidadeEnsino modalidadeEnsino) {
        if (modalidadeEnsino.getCodigo() != null) {
            modalidadeEnsino.setCodigo(modalidadeEnsino.getCodigo().trim().toUpperCase());
        }
        if (modalidadeEnsino.getNome() != null) {
            modalidadeEnsino.setNome(modalidadeEnsino.getNome().trim());
        }
        if (modalidadeEnsino.getNivelEnsino() != null) {
            modalidadeEnsino.setNivelEnsino(modalidadeEnsino.getNivelEnsino().trim().toUpperCase());
        }
        if (modalidadeEnsino.getRegimePadrao() == null || modalidadeEnsino.getRegimePadrao().isBlank()) {
            modalidadeEnsino.setRegimePadrao("SEMESTRAL");
        } else {
            modalidadeEnsino.setRegimePadrao(modalidadeEnsino.getRegimePadrao().trim().toUpperCase());
        }
        if (modalidadeEnsino.getAtiva() == null) {
            modalidadeEnsino.setAtiva(Boolean.TRUE);
        }
    }
}
