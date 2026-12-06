package br.com.ifba.infrastructure.security;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.dto.LoginRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginResponseDto;
import br.com.ifba.infrastructure.security.dto.TokenValidacaoResponseDto;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;

/**
 * Serviço de autenticação com verificação BCrypt, emissão/validação JWT
 * e trilha de auditoria de login.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class AuthService implements AuthIService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordHashService passwordHashService;
    private final JwtService jwtService;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    @Transactional
    public LoginResponseDto autenticar(LoginRequestDto request, String ipOrigem) {
        String identificador = request.getLogin().trim();

        Optional<Usuario> optUsuario = usuarioRepository.findByLogin(identificador);
        if (optUsuario.isEmpty()) {
            optUsuario = usuarioRepository.findByEmail(identificador);
        }

        if (optUsuario.isEmpty()) {
            log.warn("Tentativa de autenticação com identificador inexistente.");
            throw new BusinessException("Credenciais inválidas.");
        }

        Usuario usuario = optUsuario.get();
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            log.warn("Tentativa de autenticação em conta inativa - usuarioId: {}", usuario.getId());
            throw new BusinessException("Conta de usuário inativa.");
        }

        if (!passwordHashService.verificarSenha(request.getSenha(), usuario.getHashAcesso())) {
            log.warn("Tentativa de autenticação com senha incorreta - usuarioId: {}", usuario.getId());
            throw new BusinessException("Credenciais inválidas.");
        }

        usuario.setUltimoLoginEm(OffsetDateTime.now());
        usuarioRepository.save(usuario);

        auditoriaLogService.registrar(
                usuario.getId(),
                null,
                null,
                AcaoAuditoriaEnum.LOGIN,
                "usuarios",
                usuario.getId(),
                ipOrigem
        );

        String token = jwtService.gerarToken(usuario);
        Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuario.getId());
        Set<Long> mandatosDaVigentes = scopedRbacService.obterCursosComMandatoDaVigente(usuario.getId());

        log.info("Autenticação concluída com sucesso - usuarioId: {}", usuario.getId());
        return new LoginResponseDto(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                usuario.getId(),
                usuario.getLogin(),
                usuario.getNomeCompleto(),
                usuario.getPapelPrincipal(),
                cursosPermitidos,
                mandatosDaVigentes
        );
    }

    @Override
    public TokenValidacaoResponseDto validarTokenBearer(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        JwtService.JwtPayload payload = jwtService.validarToken(token);

        Usuario usuario = usuarioRepository.findById(payload.usuarioId())
                .orElseThrow(() -> new BusinessException("Usuário associado ao token não encontrado."));

        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }

        Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuario.getId());
        Set<Long> mandatosDaVigentes = scopedRbacService.obterCursosComMandatoDaVigente(usuario.getId());

        return new TokenValidacaoResponseDto(
                Boolean.TRUE,
                usuario.getId(),
                usuario.getLogin(),
                usuario.getPapelPrincipal(),
                payload.expiraEm(),
                cursosPermitidos,
                mandatosDaVigentes
        );
    }
}
