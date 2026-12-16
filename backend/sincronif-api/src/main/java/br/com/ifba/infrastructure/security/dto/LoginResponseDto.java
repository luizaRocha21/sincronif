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

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("cursoSigla")
    private String cursoSigla;

    @JsonProperty("cursoNome")
    private String cursoNome;

    @JsonProperty("cidadeResidencia")
    private String cidadeResidencia;

    public LoginResponseDto(
            final String token,
            final String tipo,
            final Long expiraEmSegundos,
            final Long usuarioId,
            final String login,
            final String nomeCompleto,
            final PapelUsuarioEnum papelPrincipal,
            final Set<Long> cursosPermitidos,
            final Set<Long> mandatosDaVigentesCursos) {
        this(
                token,
                tipo,
                expiraEmSegundos,
                usuarioId,
                login,
                nomeCompleto,
                papelPrincipal,
                cursosPermitidos,
                mandatosDaVigentesCursos,
                null,
                null,
                null,
                null
        );
    }

    public LoginResponseDto(
            final String token,
            final String tipo,
            final Long expiraEmSegundos,
            final Long usuarioId,
            final String login,
            final String nomeCompleto,
            final PapelUsuarioEnum papelPrincipal,
            final Set<Long> cursosPermitidos,
            final Set<Long> mandatosDaVigentesCursos,
            final Long cursoId,
            final String cursoSigla,
            final String cursoNome) {
        this(
                token,
                tipo,
                expiraEmSegundos,
                usuarioId,
                login,
                nomeCompleto,
                papelPrincipal,
                cursosPermitidos,
                mandatosDaVigentesCursos,
                cursoId,
                cursoSigla,
                cursoNome,
                null
        );
    }
}
