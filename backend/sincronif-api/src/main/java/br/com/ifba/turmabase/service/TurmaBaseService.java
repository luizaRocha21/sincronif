package br.com.ifba.turmabase.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para TurmaBase (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class TurmaBaseService implements TurmaBaseIService {

    private final TurmaBaseRepository turmaBaseRepository;
    private final CursoRepository cursoRepository;

    @Override
    public Page<TurmaBase> findAll(Pageable pageable) {
        log.info("Listando turmas base paginadas - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return turmaBaseRepository.findAll(pageable);
    }

    @Override
    public Page<TurmaBase> findByCursoId(Long cursoId, Pageable pageable) {
        validarCursoExistente(cursoId);
        log.info("Listando turmas base do curso ID: {} - página: {}, tamanho: {}",
                cursoId, pageable.getPageNumber(), pageable.getPageSize());
        return turmaBaseRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public TurmaBase findById(Long id) {
        return turmaBaseRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Turma base não encontrada para o ID: " + id));
    }

    @Override
    @Transactional
    public TurmaBase save(TurmaBase turmaBase) {
        normalizarCampos(turmaBase);
        validarCursoExistente(turmaBase.getCursoId());

        if (turmaBaseRepository.existsByCodigoIgnoreCase(turmaBase.getCodigo())) {
            throw new BusinessException(
                    "Já existe uma turma base cadastrada com o código: " + turmaBase.getCodigo());
        }

        log.info("Salvando nova turma base: {}", turmaBase.getCodigo());
        return turmaBaseRepository.save(turmaBase);
    }

    @Override
    @Transactional
    public TurmaBase update(TurmaBase turmaBase) {
        TurmaBase existente = findById(turmaBase.getId());
        normalizarCampos(turmaBase);
        validarCursoExistente(turmaBase.getCursoId());

        if (turmaBaseRepository.existsByCodigoIgnoreCaseAndIdNot(
                turmaBase.getCodigo(), turmaBase.getId())) {
            throw new BusinessException(
                    "Já existe outra turma base cadastrada com o código: " + turmaBase.getCodigo());
        }

        turmaBase.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando turma base ID: {}", turmaBase.getId());
        return turmaBaseRepository.save(turmaBase);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        TurmaBase existente = findById(id);
        log.info("Removendo turma base ID: {}", id);
        turmaBaseRepository.delete(existente);
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(TurmaBase turmaBase) {
        if (turmaBase.getCodigo() != null) {
            turmaBase.setCodigo(turmaBase.getCodigo().trim().toUpperCase());
        }
        if (turmaBase.getNome() != null) {
            turmaBase.setNome(turmaBase.getNome().trim());
        }
        if (turmaBase.getSalaPadrao() != null) {
            turmaBase.setSalaPadrao(turmaBase.getSalaPadrao().trim());
        }
        if (turmaBase.getAtiva() == null) {
            turmaBase.setAtiva(Boolean.TRUE);
        }
    }
}
