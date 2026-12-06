package br.com.ifba.matricula.dto;

import br.com.ifba.infrastructure.enums.OrigemMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO de requisição para atualização de Matricula (PUT /matriculas/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MatriculaPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador da matrícula é obrigatório para atualização.")
    private Long id;

    @JsonProperty("oferta_disciplina_id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório.")
    private Long ofertaDisciplinaId;

    @JsonProperty("perfil_estudante_id")
    @NotNull(message = "O identificador do perfil do estudante é obrigatório.")
    private Long perfilEstudanteId;

    @JsonProperty("origem_matricula")
    @NotNull(message = "A origem da matrícula é obrigatória.")
    private OrigemMatriculaEnum origemMatricula;

    @JsonProperty("status")
    @NotNull(message = "O status da matrícula é obrigatório.")
    private StatusMatriculaEnum status;

    @JsonProperty("media_parcial")
    @DecimalMin(value = "0.00", message = "A média parcial não pode ser menor que 0.")
    @DecimalMax(value = "10.00", message = "A média parcial não pode ser maior que 10.")
    private BigDecimal mediaParcial;

    @JsonProperty("total_faltas")
    @Min(value = 0, message = "O total de faltas não pode ser negativo.")
    private Integer totalFaltas = 0;

    @JsonProperty("percentual_frequencia")
    @DecimalMin(value = "0.00", message = "O percentual de frequência não pode ser menor que 0.")
    @DecimalMax(value = "100.00", message = "O percentual de frequência não pode ser maior que 100.")
    private BigDecimal percentualFrequencia = new BigDecimal("100.00");

    @JsonProperty("notificacao_push_ativa")
    private Boolean notificacaoPushAtiva = Boolean.TRUE;
}
