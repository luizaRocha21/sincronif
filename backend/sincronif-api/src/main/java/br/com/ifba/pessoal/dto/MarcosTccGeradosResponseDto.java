package br.com.ifba.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta contendo o resumo e os marcos de TCC gerados/atualizados
 * na agenda pessoal (Camada 4) do usuário autenticado.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MarcosTccGeradosResponseDto {

    @JsonProperty("periodo_letivo_id")
    private Long periodoLetivoId;

    @JsonProperty("periodo_letivo_codigo")
    private String periodoLetivoCodigo;

    @JsonProperty("data_inicio_periodo")
    private LocalDate dataInicioPeriodo;

    @JsonProperty("data_fim_periodo")
    private LocalDate dataFimPeriodo;

    @JsonProperty("data_defesa_referencia")
    private LocalDate dataDefesaReferencia;

    @JsonProperty("total_criados")
    private Integer totalCriados;

    @JsonProperty("total_atualizados")
    private Integer totalAtualizados;

    @JsonProperty("total_mantidos")
    private Integer totalMantidos;

    @JsonProperty("marcos")
    private List<EventoPessoalGetResponseDto> marcos = new ArrayList<>();
}
