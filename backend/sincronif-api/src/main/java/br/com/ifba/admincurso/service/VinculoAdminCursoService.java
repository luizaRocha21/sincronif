package br.com.ifba.admincurso.service;

import br.com.ifba.admincurso.entity.VinculoAdminCurso;
import br.com.ifba.admincurso.repository.VinculoAdminCursoRepository;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Implementação das regras de negócio para VinculoAdminCurso (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class VinculoAdminCursoService implements VinculoAdminCursoIService {

    private final VinculoAdminCursoRepository vinculoAdminCursoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CursoRepository cursoRepository;

    @Override
    public Page<VinculoAdminCurso> findAll(Pageable pageable) {
        log.info("Listando vínculos de administradores de curso paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return vinculoAdminCursoRepository.findAll(pageable);
    }

    @Override
    public Page<VinculoAdminCurso> findByUsuarioId(Long usuarioId, Pageable pageable) {
        validarUsuarioExistente(usuarioId);
        return vinculoAdminCursoRepository.findByUsuarioId(usuarioId, pageable);
    }

    @Override
    public Page<VinculoAdminCurso> findByCursoId(Long cursoId, Pageable pageable) {
        validarCursoExistente(cursoId);
        return vinculoAdminCursoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public VinculoAdminCurso findById(Long id) {
        return vinculoAdminCursoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Vínculo de administrador de curso não encontrado para o ID: " + id));
    }

    @Override
    @Transactional
    public VinculoAdminCurso save(VinculoAdminCurso vinculoAdminCurso) {
        normalizarCampos(vinculoAdminCurso);
        validarReferenciasEDatas(vinculoAdminCurso);

        if (vinculoAdminCursoRepository.existsByUsuarioIdAndCursoId(
                vinculoAdminCurso.getUsuarioId(), vinculoAdminCurso.getCursoId())) {
            throw new BusinessException(
                    "O usuário informado já possui vínculo administrativo para este curso.");
        }

        log.info("Salvando vínculo de administrador de curso para usuário ID {} no curso ID {}",
                vinculoAdminCurso.getUsuarioId(), vinculoAdminCurso.getCursoId());
        return vinculoAdminCursoRepository.save(vinculoAdminCurso);
    }

    @Override
    @Transactional
    public VinculoAdminCurso update(VinculoAdminCurso vinculoAdminCurso) {
        VinculoAdminCurso existente = findById(vinculoAdminCurso.getId());
        normalizarCampos(vinculoAdminCurso);
        validarReferenciasEDatas(vinculoAdminCurso);

        if (vinculoAdminCursoRepository.existsByUsuarioIdAndCursoIdAndIdNot(
                vinculoAdminCurso.getUsuarioId(),
                vinculoAdminCurso.getCursoId(),
                vinculoAdminCurso.getId())) {
            throw new BusinessException(
                    "Já existe outro vínculo administrativo entre o usuário e o curso informados.");
        }

        vinculoAdminCurso.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando vínculo de administrador de curso ID: {}", vinculoAdminCurso.getId());
        return vinculoAdminCursoRepository.save(vinculoAdminCurso);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        VinculoAdminCurso existente = findById(id);
        log.info("Removendo vínculo de administrador de curso ID: {}", id);
        vinculoAdminCursoRepository.delete(existente);
    }

    private void validarReferenciasEDatas(VinculoAdminCurso vinculo) {
        validarUsuarioExistente(vinculo.getUsuarioId());
        validarCursoExistente(vinculo.getCursoId());

        if (vinculo.getDataFim() != null && vinculo.getDataInicio() != null
                && vinculo.getDataFim().isBefore(vinculo.getDataInicio())) {
            throw new BusinessException(
                    "A data de término do vínculo administrativo não pode ser anterior à data de início.");
        }
    }

    private void validarUsuarioExistente(Long usuarioId) {
        if (usuarioId == null || !usuarioRepository.existsById(usuarioId)) {
            throw new BusinessException("Usuário não encontrado para o ID: " + usuarioId);
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(VinculoAdminCurso vinculo) {
        if (vinculo.getCargo() == null || vinculo.getCargo().isBlank()) {
            vinculo.setCargo("COORDENADOR_CURSO");
        } else {
            vinculo.setCargo(vinculo.getCargo().trim().toUpperCase());
        }
        if (vinculo.getPortariaDesignacao() != null) {
            vinculo.setPortariaDesignacao(vinculo.getPortariaDesignacao().trim());
        }
        if (vinculo.getDataInicio() == null) {
            vinculo.setDataInicio(LocalDate.now());
        }
        if (vinculo.getAtivo() == null) {
            vinculo.setAtivo(Boolean.TRUE);
        }
    }
}
