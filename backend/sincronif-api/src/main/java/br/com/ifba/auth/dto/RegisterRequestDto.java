package br.com.ifba.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para cadastro público seguro de estudante (papel fixo ESTUDANTE no servidor).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RegisterRequestDto {

    @JsonProperty("nomeCompleto")
    @NotBlank(message = "O nome completo é obrigatório.")
    @Size(max = 160, message = "O nome completo deve ter no máximo 160 caracteres.")
    private String nomeCompleto;

    @JsonProperty("email")
    @NotBlank(message = "O e-mail é obrigatório.")
    @Email(message = "Informe um endereço de e-mail válido.")
    @Size(max = 160, message = "O e-mail deve ter no máximo 160 caracteres.")
    private String email;

    @JsonProperty("senha")
    @NotBlank(message = "A senha é obrigatória.")
    @Size(min = 8, max = 128, message = "A senha deve ter entre 8 e 128 caracteres.")
    private String senha;

    @JsonProperty("cursoId")
    private Long cursoId;
}
