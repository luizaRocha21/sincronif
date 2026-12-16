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

    @JsonProperty("nomeCompleto")
    private String nomeCompleto;

    @JsonProperty("email")
    private String email;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("cursoSigla")
    private String cursoSigla;

    @JsonProperty("cursoNome")
    private String cursoNome;

    @JsonProperty("cidadeResidencia")
    private String cidadeResidencia;

    public TokenValidacaoResponseDto(
            final Boolean valido,
            final Long usuarioId,
            final String login,
            final PapelUsuarioEnum papelPrincipal,
            final Instant expiraEm,
            final Set<Long> cursosPermitidos,
            final Set<Long> mandatosDaVigentesCursos) {
        this(
                valido,
                usuarioId,
                login,
                papelPrincipal,
                expiraEm,
                cursosPermitidos,
                mandatosDaVigentesCursos,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    public TokenValidacaoResponseDto(
            final Boolean valido,
            final Long usuarioId,
            final String login,
            final PapelUsuarioEnum papelPrincipal,
            final Instant expiraEm,
            final Set<Long> cursosPermitidos,
            final Set<Long> mandatosDaVigentesCursos,
            final String nomeCompleto,
            final String email,
            final Long cursoId,
            final String cursoSigla,
            final String cursoNome) {
        this(
                valido,
                usuarioId,
                login,
                papelPrincipal,
                expiraEm,
                cursosPermitidos,
                mandatosDaVigentesCursos,
                nomeCompleto,
                email,
                cursoId,
                cursoSigla,
                cursoNome,
                null
        );
    }
}
