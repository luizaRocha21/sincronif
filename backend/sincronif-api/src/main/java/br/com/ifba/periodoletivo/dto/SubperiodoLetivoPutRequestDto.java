package br.com.ifba.periodoletivo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para atualização de subperíodo letivo existente (@NotNull id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SubperiodoLetivoPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do subperíodo letivo é obrigatório para atualização.")
    private Long id;

    @JsonProperty("periodoLetivoId")
    @NotNull(message = "O identificador do período letivo é obrigatório.")
    private Long periodoLetivoId;

    @JsonProperty("nome")
    @NotBlank(message = "O nome do subperíodo letivo é obrigatório.")
    @Size(min = 2, max = 80, message = "O nome do subperíodo deve ter entre 2 e 80 caracteres.")
    private String nome;

    @JsonProperty("ordem")
    @NotNull(message = "A ordem do subperíodo letivo é obrigatória.")
    @Min(value = 1, message = "A ordem do subperíodo letivo deve ser no mínimo 1.")
    private Integer ordem;

    @JsonProperty("dataInicio")
    @NotNull(message = "A data de início do subperíodo letivo é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @NotNull(message = "A data de término do subperíodo letivo é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("dataLimiteFechamentoNotas")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataLimiteFechamentoNotas;
}
