package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de vínculo docente-curso (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteCursoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do vínculo docente-curso é obrigatório para atualização.")
    private Long id;

    @JsonProperty("perfilDocenteId")
    @NotNull(message = "O identificador do perfil docente é obrigatório.")
    private Long perfilDocenteId;

    @JsonProperty("cursoId")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("atuacaoPrincipal")
    @NotNull(message = "O indicador de atuação principal é obrigatório.")
    private Boolean atuacaoPrincipal;

    @JsonProperty("ativo")
    @NotNull(message = "O status ativo/inativo do vínculo é obrigatório.")
    private Boolean ativo;
}
