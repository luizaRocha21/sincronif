package br.com.ifba.faixahorario.dto;

import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * DTO de requisição para criação de nova faixa de horário do campus (sem id, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FaixaHorarioCampusPostRequestDto {

    @JsonProperty("codigo")
    @NotBlank(message = "O código da faixa de horário é obrigatório.")
    @Size(min = 2, max = 15, message = "O código da faixa deve ter entre 2 e 15 caracteres.")
    private String codigo;

    @JsonProperty("turno")
    @NotNull(message = "O turno da faixa de horário é obrigatório.")
    private TurnoEnum turno;

    @JsonProperty("ordem")
    @NotNull(message = "A ordem da faixa de horário é obrigatória.")
    @Min(value = 1, message = "A ordem da faixa de horário deve ser no mínimo 1.")
    private Integer ordem;

    @JsonProperty("horaInicio")
    @NotNull(message = "O horário de início é obrigatório.")
    @JsonFormat(pattern = "HH:mm[:ss]")
    private LocalTime horaInicio;

    @JsonProperty("horaFim")
    @NotNull(message = "O horário de término é obrigatório.")
    @JsonFormat(pattern = "HH:mm[:ss]")
    private LocalTime horaFim;

    @JsonProperty("quantidadeTempos")
    @Min(value = 1, message = "A quantidade de tempos deve ser no mínimo 1.")
    private Integer quantidadeTempos = 2;

    @JsonProperty("descricao")
    @Size(max = 100, message = "A descrição deve ter no máximo 100 caracteres.")
    private String descricao;

    @JsonProperty("ativa")
    private Boolean ativa = Boolean.TRUE;
}
