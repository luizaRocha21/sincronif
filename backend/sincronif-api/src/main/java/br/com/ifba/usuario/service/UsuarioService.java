package br.com.ifba.usuario.service;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.PasswordHashService;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementação do serviço de regras de negócio da entidade Usuario (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class UsuarioService implements UsuarioIService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordHashService passwordHashService;

    @Override
    @Transactional
    public Usuario save(Usuario usuario) {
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
        log.info("Salvando novo usuário: {}", usuario.getLogin());
        return usuarioRepository.save(usuario);
    }

    @Override
    @Transactional
    public Usuario update(Usuario usuario) {
        if (usuario.getId() == null) {
            throw new BusinessException("O identificador (id) do usuário é obrigatório para atualização.");
        }
        Usuario existente = findById(usuario.getId());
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
        Usuario usuario = findById(id);
        log.info("Removendo usuário ID: {}", id);
        usuarioRepository.delete(usuario);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Usuario> findAll(Pageable pageable) {
        log.info("Listando usuários paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return usuarioRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Usuario findById(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o ID: " + id));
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