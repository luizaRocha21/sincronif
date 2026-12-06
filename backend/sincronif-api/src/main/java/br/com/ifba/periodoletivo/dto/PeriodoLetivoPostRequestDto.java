package br.com.ifba.periodoletivo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para criação de novo período letivo (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PeriodoLetivoPostRequestDto {

    @JsonProperty("modalidadeId")
    @NotNull(message = "O identificador da modalidade de ensino é obrigatório.")
    private Long modalidadeId;

    @JsonProperty("codigo")
    @NotBlank(message = "O código do período letivo é obrigatório.")
    @Size(min = 2, max = 25, message = "O código do período letivo deve ter entre 2 e 25 caracteres.")
    private String codigo;

    @JsonProperty("ano")
    @NotNull(message = "O ano do período letivo é obrigatório.")
    @Min(value = 2000, message = "O ano do período letivo deve ser igual ou superior a 2000.")
    @Max(value = 2100, message = "O ano do período letivo deve ser igual ou inferior a 2100.")
    private Integer ano;

    @JsonProperty("semestre")
    @Min(value = 1, message = "O semestre deve ser 1 ou 2.")
    @Max(value = 2, message = "O semestre deve ser 1 ou 2.")
    private Integer semestre;

    @JsonProperty("dataInicio")
    @NotNull(message = "A data de início do período letivo é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @NotNull(message = "A data de término do período letivo é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("emAndamento")
    private Boolean emAndamento = Boolean.FALSE;

    @JsonProperty("ativo")
    private Boolean ativo = Boolean.TRUE;
}
