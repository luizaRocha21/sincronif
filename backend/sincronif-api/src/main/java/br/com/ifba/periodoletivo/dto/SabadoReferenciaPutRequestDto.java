package br.com.ifba.periodoletivo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO de requisição para atualização de sábado letivo de referência (@NotNull id, diaSemanaSubstituido 1..5, padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SabadoReferenciaPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador (id) do sábado de referência é obrigatório para atualização.")
    private Long id;

    @JsonProperty("periodoLetivoId")
    @NotNull(message = "O identificador do período letivo é obrigatório.")
    private Long periodoLetivoId;

    @JsonProperty("modalidadeId")
    @NotNull(message = "O identificador da modalidade de ensino é obrigatório.")
    private Long modalidadeId;

    @JsonProperty("diaCalendarioId")
    private Long diaCalendarioId;

    @JsonProperty("dataSabado")
    @NotNull(message = "A data do sábado letivo é obrigatória.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataSabado;

    @JsonProperty("diaSemanaSubstituido")
    @NotNull(message = "O dia da semana substituído é obrigatório (1 = Segunda a 5 = Sexta).")
    @Min(value = 1, message = "O dia da semana substituído deve estar entre 1 (Segunda) e 5 (Sexta).")
    @Max(value = 5, message = "O dia da semana substituído deve estar entre 1 (Segunda) e 5 (Sexta).")
    private Integer diaSemanaSubstituido;

    @JsonProperty("observacao")
    @Size(max = 255, message = "A observação deve ter no máximo 255 caracteres.")
    private String observacao;
}
