package br.com.ifba.usuario.dto;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de usuário existente (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UsuarioPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do usuário é obrigatório para atualização.")
    private Long id;

    @JsonProperty("login")
    @NotBlank(message = "O login é obrigatório.")
    @Size(min = 3, max = 100, message = "O login deve ter entre 3 e 100 caracteres.")
    private String login;

    @JsonProperty("email")
    @NotBlank(message = "O e-mail é obrigatório.")
    @Email(message = "O e-mail informado é inválido.")
    @Size(max = 160, message = "O e-mail deve ter no máximo 160 caracteres.")
    private String email;

    @JsonProperty("hashAcesso")
    @Size(min = 6, max = 255, message = "A credencial de acesso deve ter entre 6 e 255 caracteres.")
    private String hashAcesso;

    @JsonProperty("nomeCompleto")
    @NotBlank(message = "O nome completo é obrigatório.")
    @Size(min = 3, max = 160, message = "O nome completo deve ter entre 3 e 160 caracteres.")
    private String nomeCompleto;

    @JsonProperty("nomeExibicao")
    @Size(max = 80, message = "O nome de exibição deve ter no máximo 80 caracteres.")
    private String nomeExibicao;

    @JsonProperty("papelPrincipal")
    @NotNull(message = "O papel principal do usuário é obrigatório.")
    private PapelUsuarioEnum papelPrincipal;

    @JsonProperty("telefoneWhatsapp")
    @Size(max = 25, message = "O telefone/WhatsApp deve ter no máximo 25 caracteres.")
    private String telefoneWhatsapp;

    @JsonProperty("avatarUrl")
    private String avatarUrl;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do usuário é obrigatório.")
    private Boolean ativo;
}
