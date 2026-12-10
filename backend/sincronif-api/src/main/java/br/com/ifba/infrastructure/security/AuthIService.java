package br.com.ifba.infrastructure.security;

import br.com.ifba.auth.dto.GoogleLoginRequestDto;
import br.com.ifba.auth.dto.RegisterRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginResponseDto;
import br.com.ifba.infrastructure.security.dto.TokenValidacaoResponseDto;

/**
 * Interface de contrato do serviço de autenticação BCrypt + JWT e Google ID Token do SincronIF.
 *
 * @author Equipe SincronIF
 */
public interface AuthIService {

    LoginResponseDto autenticar(LoginRequestDto request, String ipOrigem);

    LoginResponseDto registrarEstudante(RegisterRequestDto request, String ipOrigem);

    LoginResponseDto autenticarComGoogle(GoogleLoginRequestDto request, String ipOrigem);

    TokenValidacaoResponseDto validarTokenBearer(String authorizationHeader);
}
