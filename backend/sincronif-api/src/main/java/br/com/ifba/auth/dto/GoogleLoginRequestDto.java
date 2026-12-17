package br.com.ifba.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para autenticação com Google exclusivamente via Google ID Token
 * ({@code idToken} ou {@code credential}), nunca aceitando e-mail em texto puro.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GoogleLoginRequestDto {

    @JsonProperty("idToken")
    @JsonAlias("credential")
    @NotBlank(message = "O token de identificação do Google (idToken) é obrigatório.")
    private String idToken;
}
