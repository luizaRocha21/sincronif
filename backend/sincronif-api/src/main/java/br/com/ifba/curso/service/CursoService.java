package br.com.ifba.curso.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para Curso (padrão PRG04).
 * Garante unicidade da sigla e do código, além da integridade da modalidade vinculada.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class CursoService implements CursoIService {

    private final CursoRepository cursoRepository;
    private final ModalidadeEnsinoRepository modalidadeEnsinoRepository;

    @Override
    public Page<Curso> findAll(Pageable pageable) {
        log.info("Listando cursos paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return cursoRepository.findAll(pageable);
    }

    @Override
    public Page<Curso> findByModalidadeId(Long modalidadeId, Pageable pageable) {
        validarModalidadeExistente(modalidadeId);
        log.info("Listando cursos da modalidade ID: {} - página: {}, tamanho: {}",
                modalidadeId, pageable.getPageNumber(), pageable.getPageSize());
        return cursoRepository.findByModalidadeId(modalidadeId, pageable);
    }

    @Override
    public Curso findById(Long id) {
        return cursoRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Curso não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public Curso save(Curso curso) {
        normalizarCampos(curso);
        validarModalidadeExistente(curso.getModalidadeId());

        if (cursoRepository.existsBySiglaIgnoreCase(curso.getSigla())) {
            throw new BusinessException(
                    "Já existe um curso cadastrado com a sigla: " + curso.getSigla());
        }

        if (cursoRepository.existsByCodigoIgnoreCase(curso.getCodigo())) {
            throw new BusinessException(
                    "Já existe um curso cadastrado com o código: " + curso.getCodigo());
        }

        log.info("Salvando novo curso: {} ({})", curso.getSigla(), curso.getCodigo());
        return cursoRepository.save(curso);
    }

    @Override
    @Transactional
    public Curso update(Curso curso) {
        Curso existente = findById(curso.getId());
        normalizarCampos(curso);
        validarModalidadeExistente(curso.getModalidadeId());

        if (cursoRepository.existsBySiglaIgnoreCaseAndIdNot(curso.getSigla(), curso.getId())) {
            throw new BusinessException(
                    "Já existe outro curso cadastrado com a sigla: " + curso.getSigla());
        }

        if (cursoRepository.existsByCodigoIgnoreCaseAndIdNot(curso.getCodigo(), curso.getId())) {
            throw new BusinessException(
                    "Já existe outro curso cadastrado com o código: " + curso.getCodigo());
        }

        curso.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando curso ID: {}", curso.getId());
        return cursoRepository.save(curso);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Curso existente = findById(id);
        log.info("Removendo curso ID: {}", id);
        cursoRepository.delete(existente);
    }

    private void validarModalidadeExistente(Long modalidadeId) {
        if (modalidadeId == null || !modalidadeEnsinoRepository.existsById(modalidadeId)) {
            throw new BusinessException(
                    "Modalidade de ensino não encontrada para o ID: " + modalidadeId);
        }
    }

    private void normalizarCampos(Curso curso) {
        if (curso.getCodigo() != null) {
            curso.setCodigo(curso.getCodigo().trim().toUpperCase());
        }
        if (curso.getSigla() != null) {
            curso.setSigla(curso.getSigla().trim().toUpperCase());
        }
        if (curso.getNome() != null) {
            curso.setNome(curso.getNome().trim());
        }
        if (curso.getCorTemaHex() == null || curso.getCorTemaHex().isBlank()) {
            curso.setCorTemaHex("#1B5E3A");
        } else {
            curso.setCorTemaHex(curso.getCorTemaHex().trim().toUpperCase());
        }
    }
}
