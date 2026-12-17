package br.com.ifba.docente.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Item ranqueado de sugestão de data e faixa oficial para agendamento de prova/avaliação
 * retornado por {@code GET /docente/provas/sugestoes}.
 *
 * @author Equipe SincronIF
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SugestaoDiaProvaItemDto {

    @JsonProperty("data")
    private LocalDate data;

    @JsonProperty("diaSemana")
    private String diaSemana;

    @JsonProperty("diaSemanaLabel")
    private String diaSemanaLabel;

    @JsonProperty("faixaHorarioId")
    private Long faixaHorarioId;

    @JsonProperty("faixaHorarioCodigo")
    private String faixaHorarioCodigo;

    @JsonProperty("horaInicio")
    private LocalTime horaInicio;

    @JsonProperty("horaFim")
    private LocalTime horaFim;

    @JsonProperty("ehHorarioRegularDisciplina")
    private Boolean ehHorarioRegularDisciplina;

    @JsonProperty("ehSabadoLetivo")
    private Boolean ehSabadoLetivo;

    @JsonProperty("pontuacao")
    private Integer pontuacao;

    @JsonProperty("classificacao")
    private String classificacao;

    @JsonProperty("qtdAlunosMatriculados")
    private Integer qtdAlunosMatriculados;

    @JsonProperty("qtdAlunosLivres")
    private Integer qtdAlunosLivres;

    @JsonProperty("qtdAlunosConflitoHorario")
    private Integer qtdAlunosConflitoHorario;

    @JsonProperty("disciplinasConflitantes")
    private List<String> disciplinasConflitantes;

    @JsonProperty("qtdIntermunicipais")
    private Integer qtdIntermunicipais;

    @JsonProperty("menorHorarioSaida")
    private LocalTime menorHorarioSaida;

    @JsonProperty("aproveitaDeslocamento")
    private Boolean aproveitaDeslocamento;

    @JsonProperty("geraDeslocamentoExclusivo")
    private Boolean geraDeslocamentoExclusivo;

    @JsonProperty("justificativas")
    private List<String> justificativas;

    @JsonProperty("conflitosDetectados")
    private List<ConflitoProvaDetectadoDto> conflitosDetectados;
}
