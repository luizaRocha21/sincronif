package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Resposta consolidada do motor de sugestão de melhor dia para prova ({@code GET /docente/provas/sugestoes}).
 *
 * @author Equipe SincronIF
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SugestaoDiasProvaResponseDto {

    @JsonProperty("ofertaDisciplinaId")
    private Long ofertaDisciplinaId;

    @JsonProperty("disciplinaCodigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplinaNome")
    private String disciplinaNome;

    @JsonProperty("cursoSigla")
    private String cursoSigla;

    @JsonProperty("dataInicio")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    private LocalDate dataFim;

    @JsonProperty("impactaOutrosHorarios")
    private Boolean impactaOutrosHorarios;

    @JsonProperty("minutosExtensaoProva")
    private Integer minutosExtensaoProva;

    @JsonProperty("totalAlunosMatriculados")
    private Integer totalAlunosMatriculados;

    @JsonProperty("totalIntermunicipais")
    private Integer totalIntermunicipais;

    @JsonProperty("sugestoes")
    private List<SugestaoDiaProvaItemDto> sugestoes;
}
