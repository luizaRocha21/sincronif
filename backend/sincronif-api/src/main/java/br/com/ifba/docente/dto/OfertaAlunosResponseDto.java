package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * DTO de resposta com a lista de estudantes matriculados e métricas de deslocamento
 * de uma oferta de disciplina do docente.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class OfertaAlunosResponseDto {

    @JsonProperty("ofertaDisciplinaId")
    private Long ofertaDisciplinaId;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("disciplinaCodigo")
    private String disciplinaCodigo;

    @JsonProperty("disciplinaNome")
    private String disciplinaNome;

    @JsonProperty("diarioSuap")
    private String diarioSuap;

    @JsonProperty("dataReferencia")
    private LocalDate dataReferencia;

    @JsonProperty("qtdAlunosTotal")
    private Integer qtdAlunosTotal;

    @JsonProperty("qtdAlunosDeslocamento")
    private Integer qtdAlunosDeslocamento;

    @JsonProperty("menorHorarioSaida")
    private LocalTime menorHorarioSaida;

    @JsonProperty("qtdAlunosAulaUnica")
    private Integer qtdAlunosAulaUnica;

    @JsonProperty("menorSaidaAulaUnica")
    private LocalTime menorSaidaAulaUnica;

    @JsonProperty("alunos")
    private List<AlunoHorarioDeslocamentoDto> alunos;
}
