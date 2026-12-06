package br.com.ifba.infrastructure.security;

import br.com.ifba.infrastructure.security.dto.LoginRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginResponseDto;
import br.com.ifba.infrastructure.security.dto.TokenValidacaoResponseDto;

/**
 * Interface de contrato do serviço de autenticação BCrypt + JWT do SincronIF.
 *
 * @author Equipe SincronIF
 */
public interface AuthIService {

    LoginResponseDto autenticar(LoginRequestDto request, String ipOrigem);

    TokenValidacaoResponseDto validarTokenBearer(String authorizationHeader);
}
