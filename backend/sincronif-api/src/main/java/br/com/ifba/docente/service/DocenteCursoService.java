package br.com.ifba.docente.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para o relacionamento N:N DocenteCurso (padrão PRG04).
 * Permite atuação simultânea do docente em múltiplos cursos (ex.: ADS e MIND).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class DocenteCursoService implements DocenteCursoIService {

    private final DocenteCursoRepository docenteCursoRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final CursoRepository cursoRepository;

    @Override
    public Page<DocenteCurso> findAll(Pageable pageable) {
        log.info("Listando vínculos docente-curso paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return docenteCursoRepository.findAll(pageable);
    }

    @Override
    public Page<DocenteCurso> findByPerfilDocenteId(Long perfilDocenteId, Pageable pageable) {
        validarPerfilDocenteExistente(perfilDocenteId);
        return docenteCursoRepository.findByPerfilDocenteId(perfilDocenteId, pageable);
    }

    @Override
    public Page<DocenteCurso> findByCursoId(Long cursoId, Pageable pageable) {
        validarCursoExistente(cursoId);
        return docenteCursoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public DocenteCurso findById(Long id) {
        return docenteCursoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Vínculo docente-curso não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public DocenteCurso save(DocenteCurso docenteCurso) {
        validarPerfilDocenteExistente(docenteCurso.getPerfilDocenteId());
        validarCursoExistente(docenteCurso.getCursoId());

        if (docenteCursoRepository.existsByPerfilDocenteIdAndCursoId(
                docenteCurso.getPerfilDocenteId(), docenteCurso.getCursoId())) {
            throw new BusinessException(
                    "O docente informado já possui vínculo cadastrado para este curso.");
        }

        if (docenteCurso.getAtuacaoPrincipal() == null) {
            docenteCurso.setAtuacaoPrincipal(Boolean.FALSE);
        }
        if (docenteCurso.getAtivo() == null) {
            docenteCurso.setAtivo(Boolean.TRUE);
        }

        log.info("Vinculando docente ID {} ao curso ID {}",
                docenteCurso.getPerfilDocenteId(), docenteCurso.getCursoId());
        return docenteCursoRepository.save(docenteCurso);
    }

    @Override
    @Transactional
    public DocenteCurso update(DocenteCurso docenteCurso) {
        DocenteCurso existente = findById(docenteCurso.getId());
        validarPerfilDocenteExistente(docenteCurso.getPerfilDocenteId());
        validarCursoExistente(docenteCurso.getCursoId());

        if (docenteCursoRepository.existsByPerfilDocenteIdAndCursoIdAndIdNot(
                docenteCurso.getPerfilDocenteId(), docenteCurso.getCursoId(), docenteCurso.getId())) {
            throw new BusinessException(
                    "Já existe outro vínculo entre o docente e o curso informados.");
        }

        docenteCurso.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando vínculo docente-curso ID: {}", docenteCurso.getId());
        return docenteCursoRepository.save(docenteCurso);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        DocenteCurso existente = findById(id);
        log.info("Removendo vínculo docente-curso ID: {}", id);
        docenteCursoRepository.delete(existente);
    }

    private void validarPerfilDocenteExistente(Long perfilDocenteId) {
        if (perfilDocenteId == null || !perfilDocenteRepository.existsById(perfilDocenteId)) {
            throw new BusinessException("Perfil docente não encontrado para o ID: " + perfilDocenteId);
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }
}
