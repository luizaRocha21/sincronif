package br.com.ifba.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO de resposta consolidada do progresso de Estágio (meta padrão 200h) e
 * Atividades Complementares (meta padrão 100h) do usuário autenticado.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ProgressoComplementarResponseDto {

    @JsonProperty("usuario_id")
    private Long usuarioId;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("curso_sigla")
    private String cursoSigla;

    @JsonProperty("estagio")
    private ProgressoCategoriaComplementarDto estagio;

    @JsonProperty("atividades_complementares")
    private ProgressoCategoriaComplementarDto atividadesComplementares;

    @JsonProperty("meta_total_horas")
    private BigDecimal metaTotalHoras;

    @JsonProperty("horas_concluidas_total")
    private BigDecimal horasConcluidasTotal;

    @JsonProperty("horas_restantes_total")
    private BigDecimal horasRestantesTotal;

    @JsonProperty("percentual_geral_concluido")
    private BigDecimal percentualGeralConcluido;
}
