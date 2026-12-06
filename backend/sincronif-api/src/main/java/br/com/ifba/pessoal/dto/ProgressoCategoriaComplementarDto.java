package br.com.ifba.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO de detalhamento de progresso para uma categoria de horas complementares
 * (Estágio 200h ou Atividades Complementares 100h).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ProgressoCategoriaComplementarDto {

    @JsonProperty("categoria")
    private String categoria;

    @JsonProperty("meta_horas")
    private BigDecimal metaHoras;

    @JsonProperty("horas_concluidas")
    private BigDecimal horasConcluidas;

    @JsonProperty("horas_planejadas_pendentes")
    private BigDecimal horasPlanejadasPendentes;

    @JsonProperty("horas_restantes")
    private BigDecimal horasRestantes;

    @JsonProperty("percentual_concluido")
    private BigDecimal percentualConcluido;

    @JsonProperty("meta_atingida")
    private Boolean metaAtingida;

    @JsonProperty("total_registros")
    private Integer totalRegistros;

    @JsonProperty("registros_concluidos")
    private Integer registrosConcluidos;
}
