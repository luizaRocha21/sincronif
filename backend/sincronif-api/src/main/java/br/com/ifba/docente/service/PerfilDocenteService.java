package br.com.ifba.docente.service;

import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação das regras de negócio para PerfilDocente (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class PerfilDocenteService implements PerfilDocenteIService {

    private final PerfilDocenteRepository perfilDocenteRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    public Page<PerfilDocente> findAll(Pageable pageable) {
        log.info("Listando perfis docentes paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return perfilDocenteRepository.findAll(pageable);
    }

    @Override
    public PerfilDocente findById(Long id) {
        return perfilDocenteRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Perfil docente não encontrado para o ID: " + id));
    }

    @Override
    public PerfilDocente findByUsuarioId(Long usuarioId) {
        return perfilDocenteRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new BusinessException(
                        "Perfil docente não encontrado para o usuário ID: " + usuarioId));
    }

    @Override
    @Transactional
    public PerfilDocente save(PerfilDocente perfilDocente) {
        normalizarCampos(perfilDocente);
        validarUsuarioExistente(perfilDocente.getUsuarioId());

        if (perfilDocenteRepository.existsByUsuarioId(perfilDocente.getUsuarioId())) {
            throw new BusinessException(
                    "Já existe um perfil docente vinculado ao usuário ID: " + perfilDocente.getUsuarioId());
        }

        if (perfilDocente.getSiape() != null
                && !perfilDocente.getSiape().isBlank()
                && perfilDocenteRepository.existsBySiapeIgnoreCase(perfilDocente.getSiape())) {
            throw new BusinessException(
                    "Já existe um docente cadastrado com a matrícula SIAPE: " + perfilDocente.getSiape());
        }

        log.info("Salvando novo perfil docente para o usuário ID: {}", perfilDocente.getUsuarioId());
        return perfilDocenteRepository.save(perfilDocente);
    }

    @Override
    @Transactional
    public PerfilDocente update(PerfilDocente perfilDocente) {
        PerfilDocente existente = findById(perfilDocente.getId());
        normalizarCampos(perfilDocente);
        validarUsuarioExistente(perfilDocente.getUsuarioId());

        if (perfilDocenteRepository.existsByUsuarioIdAndIdNot(
                perfilDocente.getUsuarioId(), perfilDocente.getId())) {
            throw new BusinessException(
                    "Já existe outro perfil docente vinculado ao usuário ID: " + perfilDocente.getUsuarioId());
        }

        if (perfilDocente.getSiape() != null
                && !perfilDocente.getSiape().isBlank()
                && perfilDocenteRepository.existsBySiapeIgnoreCaseAndIdNot(
                        perfilDocente.getSiape(), perfilDocente.getId())) {
            throw new BusinessException(
                    "Já existe outro docente cadastrado com a matrícula SIAPE: " + perfilDocente.getSiape());
        }

        perfilDocente.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando perfil docente ID: {}", perfilDocente.getId());
        return perfilDocenteRepository.save(perfilDocente);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PerfilDocente existente = findById(id);
        log.info("Removendo perfil docente ID: {}", id);
        perfilDocenteRepository.delete(existente);
    }

    private void validarUsuarioExistente(Long usuarioId) {
        if (usuarioId == null || !usuarioRepository.existsById(usuarioId)) {
            throw new BusinessException("Usuário não encontrado para o ID: " + usuarioId);
        }
    }

    private void normalizarCampos(PerfilDocente perfil) {
        if (perfil.getSiape() != null) {
            String siapeLimpo = perfil.getSiape().trim();
            perfil.setSiape(siapeLimpo.isEmpty() ? null : siapeLimpo);
        }
        if (perfil.getTitulacao() != null) {
            perfil.setTitulacao(perfil.getTitulacao().trim());
        }
        if (perfil.getAreaAtuacao() != null) {
            perfil.setAreaAtuacao(perfil.getAreaAtuacao().trim());
        }
        if (perfil.getRegimeTrabalho() == null || perfil.getRegimeTrabalho().isBlank()) {
            perfil.setRegimeTrabalho("DE");
        } else {
            perfil.setRegimeTrabalho(perfil.getRegimeTrabalho().trim().toUpperCase());
        }
        if (perfil.getAtivo() == null) {
            perfil.setAtivo(Boolean.TRUE);
        }
    }
}
