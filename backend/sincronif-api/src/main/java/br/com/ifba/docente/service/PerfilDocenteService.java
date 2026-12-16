package br.com.ifba.docente.service;

import br.com.ifba.docente.dto.DocenteResumoResponseDto;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
    @Transactional(readOnly = true)
    public List<DocenteResumoResponseDto> listarDocentesAtivosOrdenadosPorNome() {
        List<PerfilDocente> docentesAtivos = perfilDocenteRepository.findByAtivoTrue();
        if (docentesAtivos.isEmpty()) {
            return List.of();
        }

        Set<Long> usuarioIds = docentesAtivos.stream()
                .map(PerfilDocente::getUsuarioId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());

        Map<Long, Usuario> usuariosPorId = new HashMap<>();
        if (!usuarioIds.isEmpty()) {
            for (Usuario usuario : usuarioRepository.findAllById(usuarioIds)) {
                usuariosPorId.put(usuario.getId(), usuario);
            }
        }

        List<DocenteResumoResponseDto> lista = new ArrayList<>();
        for (PerfilDocente perfil : docentesAtivos) {
            Usuario usuario = usuariosPorId.get(perfil.getUsuarioId());
            if (usuario == null || !Boolean.TRUE.equals(usuario.getAtivo())) {
                continue;
            }
            String nome = (usuario.getNomeCompleto() != null && !usuario.getNomeCompleto().isBlank())
                    ? usuario.getNomeCompleto().trim()
                    : (usuario.getNomeExibicao() != null && !usuario.getNomeExibicao().isBlank()
                            ? usuario.getNomeExibicao().trim()
                            : usuario.getLogin());
            String docenteNome = formatarNomeDocenteReal(usuario);
            lista.add(new DocenteResumoResponseDto(
                    perfil.getId(),
                    perfil.getUsuarioId(),
                    nome,
                    docenteNome,
                    perfil.getSiape(),
                    perfil.getTitulacao(),
                    perfil.getAreaAtuacao()
            ));
        }

        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        collator.setStrength(Collator.PRIMARY);
        lista.sort((a, b) -> collator.compare(
                a.getNomeCompleto() != null ? a.getNomeCompleto() : "",
                b.getNomeCompleto() != null ? b.getNomeCompleto() : ""
        ));
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> buscarNomesUsuariosPorIds(Collection<Long> usuarioIds) {
        Map<Long, Usuario> usuarios = buscarUsuariosPorIds(usuarioIds);
        if (usuarios.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> nomesPorId = new HashMap<>();
        for (Map.Entry<Long, Usuario> entry : usuarios.entrySet()) {
            Usuario usuario = entry.getValue();
            String nome = (usuario.getNomeCompleto() != null && !usuario.getNomeCompleto().isBlank())
                    ? usuario.getNomeCompleto().trim()
                    : (usuario.getNomeExibicao() != null && !usuario.getNomeExibicao().isBlank()
                            ? usuario.getNomeExibicao().trim()
                            : usuario.getLogin());
            nomesPorId.put(entry.getKey(), nome);
        }
        return nomesPorId;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Usuario> buscarUsuariosPorIds(Collection<Long> usuarioIds) {
        if (usuarioIds == null || usuarioIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> idsLimpos = usuarioIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        if (idsLimpos.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Usuario> usuariosPorId = new HashMap<>();
        for (Usuario usuario : usuarioRepository.findAllById(idsLimpos)) {
            if (usuario.getId() != null) {
                usuariosPorId.put(usuario.getId(), usuario);
            }
        }
        return usuariosPorId;
    }

    public static String formatarNomeDocenteReal(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        String base = (usuario.getNomeCompleto() != null && !usuario.getNomeCompleto().isBlank())
                ? usuario.getNomeCompleto().trim()
                : (usuario.getNomeExibicao() != null && !usuario.getNomeExibicao().isBlank()
                        ? usuario.getNomeExibicao().trim()
                        : (usuario.getLogin() != null ? usuario.getLogin().trim() : null));
        if (base == null || base.isBlank()) {
            return null;
        }
        String lower = base.toLowerCase(Locale.ROOT);
        if (lower.startsWith("prof.") || lower.startsWith("prof ")
                || lower.startsWith("profa.") || lower.startsWith("profa ")) {
            return base;
        }
        return "Prof. " + base;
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
