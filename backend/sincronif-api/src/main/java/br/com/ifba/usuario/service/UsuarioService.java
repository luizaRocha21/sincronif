package br.com.ifba.usuario.service;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.PasswordHashService;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio da entidade Usuario com controle
 * de acesso baseado em papel e escopo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class UsuarioService implements UsuarioIService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordHashService passwordHashService;
    private final ScopedRbacService scopedRbacService;

    @Override
    @Transactional
    public Usuario save(Usuario usuario) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        validarPermissaoCriacao(autenticado, usuario);

        normalizarCampos(usuario);
        if (usuarioRepository.existsByLogin(usuario.getLogin())) {
            throw new BusinessException("Já existe um usuário cadastrado com o login informado: " + usuario.getLogin());
        }
        if (usuarioRepository.existsByEmail(usuario.getEmail())) {
            throw new BusinessException("Já existe um usuário cadastrado com o e-mail informado: " + usuario.getEmail());
        }
        if (usuario.getHashAcesso() != null
                && !usuario.getHashAcesso().isBlank()
                && !passwordHashService.ehHashBcrypt(usuario.getHashAcesso())) {
            usuario.setHashAcesso(passwordHashService.gerarHash(usuario.getHashAcesso()));
        }
        log.info("Salvando novo usuário com papel: {}", usuario.getPapelPrincipal());
        return usuarioRepository.save(usuario);
    }

    @Override
    @Transactional
    public Usuario update(Usuario usuario) {
        if (usuario.getId() == null) {
            throw new BusinessException("O identificador (id) do usuário é obrigatório para atualização.");
        }
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        Usuario existente = buscarPorIdInterno(usuario.getId());
        validarPermissaoAtualizacao(autenticado, existente, usuario);

        normalizarCampos(usuario);
        if (usuarioRepository.existsByLoginAndIdNot(usuario.getLogin(), usuario.getId())) {
            throw new BusinessException("Já existe outro usuário cadastrado com o login informado: " + usuario.getLogin());
        }
        if (usuarioRepository.existsByEmailAndIdNot(usuario.getEmail(), usuario.getId())) {
            throw new BusinessException("Já existe outro usuário cadastrado com o e-mail informado: " + usuario.getEmail());
        }
        if (usuario.getHashAcesso() == null || usuario.getHashAcesso().isBlank()) {
            usuario.setHashAcesso(existente.getHashAcesso());
        } else if (!passwordHashService.ehHashBcrypt(usuario.getHashAcesso())) {
            usuario.setHashAcesso(passwordHashService.gerarHash(usuario.getHashAcesso()));
        }
        usuario.setCriadoEm(existente.getCriadoEm());
        usuario.setUltimoLoginEm(existente.getUltimoLoginEm());
        log.info("Atualizando usuário ID: {}", usuario.getId());
        return usuarioRepository.save(usuario);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        Usuario usuario = buscarPorIdInterno(id);
        validarPermissaoRemocao(autenticado, usuario);

        log.info("Removendo usuário ID: {}", id);
        usuarioRepository.delete(usuario);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Usuario> findAll(Pageable pageable) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        log.info("Listando usuários paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return usuarioRepository.findAll(pageable);
        }

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO) {
            Set<Long> cursosAdmin = obterCursosAdminDoUsuario(autenticado.getId());
            if (cursosAdmin.isEmpty()) {
                throw new BusinessException(
                        "Acesso negado: usuário não possui vínculo administrativo vigente em nenhum curso.");
            }
            List<Usuario> filtrados = usuarioRepository.findAll(pageable.getSort()).stream()
                    .filter(alvo -> alvo.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN)
                    .filter(alvo -> autenticado.getId().equals(alvo.getId())
                            || usuarioPertenceAosCursos(alvo.getId(), cursosAdmin))
                    .toList();
            return paginarLista(filtrados, pageable);
        }

        log.warn("Acesso negado à listagem de usuários - usuarioId={}, papel={}",
                autenticado.getId(), autenticado.getPapelPrincipal());
        throw new BusinessException("Acesso negado: apenas SUPER_ADMIN pode listar todos os usuários.");
    }

    @Override
    @Transactional(readOnly = true)
    public Usuario findById(Long id) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        Usuario alvo = buscarPorIdInterno(id);

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || autenticado.getId().equals(alvo.getId())) {
            return alvo;
        }

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO) {
            Set<Long> cursosAdmin = obterCursosAdminDoUsuario(autenticado.getId());
            if (alvo.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN
                    && usuarioPertenceAosCursos(alvo.getId(), cursosAdmin)) {
                return alvo;
            }
            throw new BusinessException(
                    "Acesso negado: ADMIN_CURSO só pode consultar usuários vinculados aos seus cursos.");
        }

        log.warn("Acesso negado à consulta de outro usuário - usuarioId={}, alvoId={}",
                autenticado.getId(), id);
        throw new BusinessException("Acesso negado: o usuário só pode consultar o próprio registro.");
    }

    private Usuario buscarPorIdInterno(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o ID: " + id));
    }

    private Usuario obterUsuarioAutenticadoAtivo() {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        Usuario autenticado = usuarioRepository.findById(usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException("Usuário autenticado não encontrado."));
        if (!Boolean.TRUE.equals(autenticado.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return autenticado;
    }

    private void validarPermissaoCriacao(Usuario autenticado, Usuario novoUsuario) {
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }

        if (novoUsuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN pode criar usuário com papel SUPER_ADMIN.");
        }

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO) {
            Set<Long> cursosAdmin = obterCursosAdminDoUsuario(autenticado.getId());
            if (cursosAdmin.isEmpty()) {
                throw new BusinessException(
                        "Acesso negado: usuário não possui vínculo administrativo vigente em nenhum curso.");
            }
            return;
        }

        throw new BusinessException("Acesso negado: apenas gestores autorizados podem cadastrar usuários.");
    }

    private void validarPermissaoAtualizacao(Usuario autenticado, Usuario existente, Usuario atualizado) {
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }

        if (existente.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || atualizado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN pode alterar ou atribuir papel SUPER_ADMIN.");
        }

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO) {
            Set<Long> cursosAdmin = obterCursosAdminDoUsuario(autenticado.getId());
            boolean mesmoUsuario = autenticado.getId().equals(existente.getId());
            if (!cursosAdmin.isEmpty() && (mesmoUsuario || usuarioPertenceAosCursos(existente.getId(), cursosAdmin))) {
                return;
            }
            throw new BusinessException(
                    "Acesso negado: ADMIN_CURSO só pode gerenciar usuários vinculados aos seus cursos.");
        }

        throw new BusinessException("Acesso negado: apenas gestores autorizados podem alterar usuários.");
    }

    private void validarPermissaoRemocao(Usuario autenticado, Usuario alvo) {
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }

        if (alvo.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN pode remover usuário com papel SUPER_ADMIN.");
        }

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO) {
            Set<Long> cursosAdmin = obterCursosAdminDoUsuario(autenticado.getId());
            if (!cursosAdmin.isEmpty() && usuarioPertenceAosCursos(alvo.getId(), cursosAdmin)) {
                return;
            }
            throw new BusinessException(
                    "Acesso negado: ADMIN_CURSO só pode remover usuários vinculados aos seus cursos.");
        }

        throw new BusinessException("Acesso negado: apenas gestores autorizados podem remover usuários.");
    }

    private Set<Long> obterCursosAdminDoUsuario(Long usuarioId) {
        return scopedRbacService.obterCursosPermitidos(usuarioId).stream()
                .filter(cursoId -> scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private boolean usuarioPertenceAosCursos(Long usuarioAlvoId, Set<Long> cursosAdmin) {
        if (usuarioAlvoId == null || cursosAdmin.isEmpty()) {
            return false;
        }
        Set<Long> cursosAlvo = scopedRbacService.obterCursosPermitidos(usuarioAlvoId);
        return cursosAlvo.stream().anyMatch(cursosAdmin::contains);
    }

    private Page<Usuario> paginarLista(List<Usuario> itens, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(itens, pageable, itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
    }

    private void normalizarCampos(Usuario usuario) {
        if (usuario.getLogin() != null) {
            usuario.setLogin(usuario.getLogin().trim());
        }
        if (usuario.getEmail() != null) {
            usuario.setEmail(usuario.getEmail().trim().toLowerCase());
        }
        if (usuario.getNomeCompleto() != null) {
            usuario.setNomeCompleto(usuario.getNomeCompleto().trim());
        }
        if (usuario.getNomeExibicao() != null) {
            usuario.setNomeExibicao(usuario.getNomeExibicao().trim());
        }
    }
}