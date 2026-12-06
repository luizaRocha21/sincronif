package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de vínculo docente-curso N:N (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DocenteCursoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("perfilDocenteId")
    private Long perfilDocenteId;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("atuacaoPrincipal")
    private Boolean atuacaoPrincipal;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;
}
