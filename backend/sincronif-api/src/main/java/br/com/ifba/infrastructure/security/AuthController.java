package br.com.ifba.infrastructure.security;

import br.com.ifba.auth.dto.GoogleLoginRequestDto;
import br.com.ifba.auth.dto.RegisterRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginResponseDto;
import br.com.ifba.infrastructure.security.dto.TokenValidacaoResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST de autenticação (BCrypt + JWT), cadastro público de estudante,
 * login via Google ID Token e validação de sessão do SincronIF (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthIService authService;

    /**
     * Autentica um usuário com validação BCrypt e emite token JWT assinado.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param dto Credenciais de login (login/e-mail e senha).
     * @param request Requisição HTTP para registro de IP de origem na auditoria.
     * @return ResponseEntity contendo LoginResponseDto (200 OK).
     */
    @PostMapping(
            path = "/login",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<LoginResponseDto> login(
            @RequestBody @Valid final LoginRequestDto dto,
            final HttpServletRequest request) {
        final String ipOrigem = extrairIpCliente(request);
        final LoginResponseDto response = authService.autenticar(dto, ipOrigem);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Realiza o cadastro público seguro de um novo estudante com papel fixo ESTUDANTE,
     * cria perfil estudantil básico se {@code cursoId} for informado e já emite o token JWT.
     *
     * @author Equipe SincronIF
     * @apiNote Papel fixo ESTUDANTE no servidor para impedir escalonamento de privilégio.
     * @param dto Dados de cadastro público do estudante.
     * @param request Requisição HTTP para registro de IP de origem na auditoria.
     * @return ResponseEntity contendo LoginResponseDto com JWT emitido (201 Created).
     */
    @PostMapping(
            path = "/register",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<LoginResponseDto> register(
            @RequestBody @Valid final RegisterRequestDto dto,
            final HttpServletRequest request) {
        final String ipOrigem = extrairIpCliente(request);
        final LoginResponseDto response = authService.registrarEstudante(dto, ipOrigem);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Autentica ou provisiona automaticamente (papel ESTUDANTE) um usuário mediante
     * validação do Google ID Token no endpoint oficial {@code oauth2.googleapis.com/tokeninfo}.
     *
     * @author Equipe SincronIF
     * @apiNote Valida email_verified e audience (aud) contra google.oauth.client-id.
     * @param dto Payload contendo o Google ID Token.
     * @param request Requisição HTTP para registro de IP de origem na auditoria.
     * @return ResponseEntity contendo LoginResponseDto com JWT emitido (200 OK).
     */
    @PostMapping(
            path = "/google",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<LoginResponseDto> googleLogin(
            @RequestBody @Valid final GoogleLoginRequestDto dto,
            final HttpServletRequest request) {
        final String ipOrigem = extrairIpCliente(request);
        final LoginResponseDto response = authService.autenticarComGoogle(dto, ipOrigem);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Valida o token Bearer enviado no cabeçalho Authorization e retorna dados do usuário autenticado,
     * curso estudantil vinculado (quando houver) e escopos vigentes.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (rotas /auth/validar e /auth/me)
     * @param authorizationHeader Cabeçalho HTTP Authorization no formato Bearer.
     * @return ResponseEntity contendo TokenValidacaoResponseDto (200 OK).
     */
    @GetMapping(path = {"/validar", "/me"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TokenValidacaoResponseDto> validar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) final String authorizationHeader) {
        final TokenValidacaoResponseDto response = authService.validarTokenBearer(authorizationHeader);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private String extrairIpCliente(final HttpServletRequest request) {
        return request != null ? request.getRemoteAddr() : null;
    }
}
