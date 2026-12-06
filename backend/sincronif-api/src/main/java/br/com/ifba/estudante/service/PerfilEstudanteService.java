package br.com.ifba.estudante.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para PerfilEstudante (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class PerfilEstudanteService implements PerfilEstudanteIService {

    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final UsuarioRepository usuarioRepository;
    private final CursoRepository cursoRepository;
    private final TurmaBaseRepository turmaBaseRepository;

    @Override
    public Page<PerfilEstudante> findAll(Pageable pageable) {
        log.info("Listando perfis estudantis paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return perfilEstudanteRepository.findAll(pageable);
    }

    @Override
    public Page<PerfilEstudante> findByCursoId(Long cursoId, Pageable pageable) {
        validarCursoExistente(cursoId);
        return perfilEstudanteRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public Page<PerfilEstudante> findByTurmaBaseId(Long turmaBaseId, Pageable pageable) {
        if (turmaBaseId == null || !turmaBaseRepository.existsById(turmaBaseId)) {
            throw new BusinessException("Turma base não encontrada para o ID: " + turmaBaseId);
        }
        return perfilEstudanteRepository.findByTurmaBaseId(turmaBaseId, pageable);
    }

    @Override
    public PerfilEstudante findById(Long id) {
        return perfilEstudanteRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Perfil estudantil não encontrado para o ID: " + id));
    }

    @Override
    public PerfilEstudante findByUsuarioId(Long usuarioId) {
        return perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new BusinessException(
                        "Perfil estudantil não encontrado para o usuário ID: " + usuarioId));
    }

    @Override
    @Transactional
    public PerfilEstudante save(PerfilEstudante perfilEstudante) {
        normalizarCampos(perfilEstudante);
        validarReferencias(perfilEstudante);

        if (perfilEstudanteRepository.existsByUsuarioId(perfilEstudante.getUsuarioId())) {
            throw new BusinessException(
                    "Já existe um perfil estudantil vinculado ao usuário ID: " + perfilEstudante.getUsuarioId());
        }

        if (perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase(perfilEstudante.getMatriculaSuap())) {
            throw new BusinessException(
                    "Já existe um estudante cadastrado com a matrícula SUAP: " + perfilEstudante.getMatriculaSuap());
        }

        log.info("Salvando novo perfil estudantil matrícula: {}", perfilEstudante.getMatriculaSuap());
        return perfilEstudanteRepository.save(perfilEstudante);
    }

    @Override
    @Transactional
    public PerfilEstudante update(PerfilEstudante perfilEstudante) {
        PerfilEstudante existente = findById(perfilEstudante.getId());
        normalizarCampos(perfilEstudante);
        validarReferencias(perfilEstudante);

        if (perfilEstudanteRepository.existsByUsuarioIdAndIdNot(
                perfilEstudante.getUsuarioId(), perfilEstudante.getId())) {
            throw new BusinessException(
                    "Já existe outro perfil estudantil vinculado ao usuário ID: " + perfilEstudante.getUsuarioId());
        }

        if (perfilEstudanteRepository.existsByMatriculaSuapIgnoreCaseAndIdNot(
                perfilEstudante.getMatriculaSuap(), perfilEstudante.getId())) {
            throw new BusinessException(
                    "Já existe outro estudante cadastrado com a matrícula SUAP: " + perfilEstudante.getMatriculaSuap());
        }

        perfilEstudante.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando perfil estudantil ID: {}", perfilEstudante.getId());
        return perfilEstudanteRepository.save(perfilEstudante);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PerfilEstudante existente = findById(id);
        log.info("Removendo perfil estudantil ID: {}", id);
        perfilEstudanteRepository.delete(existente);
    }

    private void validarReferencias(PerfilEstudante perfil) {
        if (perfil.getUsuarioId() == null || !usuarioRepository.existsById(perfil.getUsuarioId())) {
            throw new BusinessException("Usuário não encontrado para o ID: " + perfil.getUsuarioId());
        }
        validarCursoExistente(perfil.getCursoId());
        if (perfil.getTurmaBaseId() != null && !turmaBaseRepository.existsById(perfil.getTurmaBaseId())) {
            throw new BusinessException("Turma base não encontrada para o ID: " + perfil.getTurmaBaseId());
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(PerfilEstudante perfil) {
        if (perfil.getMatriculaSuap() != null) {
            perfil.setMatriculaSuap(perfil.getMatriculaSuap().trim().toUpperCase());
        }
        if (perfil.getSemestreIngresso() != null) {
            perfil.setSemestreIngresso(perfil.getSemestreIngresso().trim());
        }
        if (perfil.getCidadeResidencia() != null) {
            perfil.setCidadeResidencia(perfil.getCidadeResidencia().trim());
        }
        if (perfil.getMeioTransporte() != null) {
            String meio = perfil.getMeioTransporte().trim();
            perfil.setMeioTransporte(meio.isEmpty() ? null : meio);
        }
    }
}
