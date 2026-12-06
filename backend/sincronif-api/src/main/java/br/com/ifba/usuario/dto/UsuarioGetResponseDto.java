package br.com.ifba.usuario.dto;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de usuário (nunca expõe hashAcesso/credenciais, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UsuarioGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("login")
    private String login;

    @JsonProperty("email")
    private String email;

    @JsonProperty("nomeCompleto")
    private String nomeCompleto;

    @JsonProperty("nomeExibicao")
    private String nomeExibicao;

    @JsonProperty("papelPrincipal")
    private PapelUsuarioEnum papelPrincipal;

    @JsonProperty("telefoneWhatsapp")
    private String telefoneWhatsapp;

    @JsonProperty("avatarUrl")
    private String avatarUrl;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("ultimoLoginEm")
    private OffsetDateTime ultimoLoginEm;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
