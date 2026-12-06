package br.com.ifba.infrastructure.security.dto;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

/**
 * DTO de resposta para validação de token JWT e escopos dinâmicos de acesso.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TokenValidacaoResponseDto {

    @JsonProperty("valido")
    private Boolean valido;

    @JsonProperty("usuarioId")
    private Long usuarioId;

    @JsonProperty("login")
    private String login;

    @JsonProperty("papelPrincipal")
    private PapelUsuarioEnum papelPrincipal;

    @JsonProperty("expiraEm")
    private Instant expiraEm;

    @JsonProperty("cursosPermitidos")
    private Set<Long> cursosPermitidos;

    @JsonProperty("mandatosDaVigentesCursos")
    private Set<Long> mandatosDaVigentesCursos;
}
