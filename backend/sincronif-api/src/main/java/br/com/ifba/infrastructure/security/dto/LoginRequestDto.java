package br.com.ifba.infrastructure.security.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para autenticação de usuário via login ou e-mail e senha.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoginRequestDto {

    @JsonProperty("login")
    @NotBlank(message = "O login ou e-mail institucional é obrigatório.")
    private String login;

    @JsonProperty("senha")
    @NotBlank(message = "A senha é obrigatória.")
    private String senha;
}
