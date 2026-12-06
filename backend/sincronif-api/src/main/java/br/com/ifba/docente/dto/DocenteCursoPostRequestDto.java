package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para vincular um docente a um curso (N:N, sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteCursoPostRequestDto {

    @JsonProperty("perfilDocenteId")
    @NotNull(message = "O identificador do perfil docente é obrigatório.")
    private Long perfilDocenteId;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("atuacaoPrincipal")
    private Boolean atuacaoPrincipal = Boolean.FALSE;

    @JsonProperty("ativo")
    private Boolean ativo = Boolean.TRUE;
}
