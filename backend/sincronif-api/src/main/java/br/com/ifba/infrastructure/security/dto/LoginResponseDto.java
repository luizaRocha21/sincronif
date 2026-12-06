package br.com.ifba.infrastructure.security.dto;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * DTO de resposta emitido após autenticação bem-sucedida com token JWT e escopos autorizados.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoginResponseDto {

    @JsonProperty("token")
    private String token;

    @JsonProperty("tipo")
    private String tipo = "Bearer";

    @JsonProperty("expiraEmSegundos")
    private Long expiraEmSegundos;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("login")
    private String login;

    @JsonProperty("nomeCompleto")
    private String nomeCompleto;

    @JsonProperty("papelPrincipal")
    private PapelUsuarioEnum papelPrincipal;

    @JsonProperty("cursosPermitidos")
    private Set<Long> cursosPermitidos;

    @JsonProperty("mandatosDaVigentesCursos")
    private Set<Long> mandatosDaVigentesCursos;
}
