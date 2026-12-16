package br.com.ifba.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição dedicado para alternância do status de conclusão ({@code concluido})
 * de um evento pessoal via {@code PATCH /eventos-pessoais/{id}/concluido} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class EventoPessoalConcluidoPatchRequestDto {

    @JsonProperty("concluido")
    @NotNull(message = "O indicador 'concluido' é obrigatório.")
    private Boolean concluido;
}
