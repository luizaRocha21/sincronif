package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Resumo de uma disciplina/oferta ativa ministrada por um docente colega (usado em {@code GET /docente/colegas}).
 *
 * @author Equipe SincronIF
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DocenteColegaDisciplinaDto {

    @JsonProperty("ofertaDisciplinaId")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplinaId")
    private Long disciplinaId;

    @JsonProperty("disciplinaCodigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplinaNome")
    private String disciplinaNome;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("cursoSigla")
    private String cursoSigla;

    @JsonProperty("salaPadrao")
    private String salaPadrao;
}
