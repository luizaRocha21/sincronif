package br.com.ifba.infrastructure.security;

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
 * Controlador REST de autenticação (BCrypt + JWT) e validação de sessão do SincronIF (padrão PRG04).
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
            @RequestBody @Valid LoginRequestDto dto,
            HttpServletRequest request) {
        String ipOrigem = extrairIpCliente(request);
        LoginResponseDto response = authService.autenticar(dto, ipOrigem);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Valida o token Bearer enviado no cabeçalho Authorization e retorna escopos vigentes.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0
     * @param authorizationHeader Cabeçalho HTTP Authorization no formato Bearer.
     * @return ResponseEntity contendo TokenValidacaoResponseDto (200 OK).
     */
    @GetMapping(path = "/validar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TokenValidacaoResponseDto> validar(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader) {
        TokenValidacaoResponseDto response = authService.validarTokenBearer(authorizationHeader);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private String extrairIpCliente(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
