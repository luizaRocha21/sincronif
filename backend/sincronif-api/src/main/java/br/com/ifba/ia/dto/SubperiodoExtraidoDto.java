package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO editável representando um subperíodo letivo (unidade/bimestre/etapa)
 * extraído de PDF de calendário acadêmico (RF05).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SubperiodoExtraidoDto {

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("ordem")
    private Integer ordem;

    @JsonProperty("data_inicio")
    private LocalDate dataInicio;

    @JsonProperty("data_fim")
    private LocalDate dataFim;

    @JsonProperty("data_limite_fechamento_notas")
    private LocalDate dataLimiteFechamentoNotas;
}
