package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO editável representando o período letivo principal extraído do PDF de calendário
 * acadêmico para revisão administrativa antes da publicação na Camada 1 (RF05).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PeriodoLetivoExtraidoDto {

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("ano")
    private Integer ano;

    @JsonProperty("semestre")
    private Integer semestre;

    @JsonProperty("data_inicio")
    private LocalDate dataInicio;

    @JsonProperty("data_fim")
    private LocalDate dataFim;

    @JsonProperty("subperiodos")
    private List<SubperiodoExtraidoDto> subperiodos = new ArrayList<>();
}
