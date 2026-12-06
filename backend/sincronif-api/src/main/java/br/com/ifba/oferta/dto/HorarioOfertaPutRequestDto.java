package br.com.ifba.oferta.dto;

import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de HorarioOferta (PUT /horarios-oferta/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class HorarioOfertaPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador do horário da oferta é obrigatório para atualização.")
    private Long id;

    @JsonProperty("oferta_disciplina_id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório.")
    private Long ofertaDisciplinaId;

    @JsonProperty("faixa_horario_id")
    @NotNull(message = "O identificador da faixa de horário é obrigatório.")
    private Long faixaHorarioId;

    @JsonProperty("dia_semana")
    @NotNull(message = "O dia da semana é obrigatório.")
    private DiaSemanaEnum diaSemana;

    @JsonProperty("sala_especifica")
    @Size(max = 80, message = "A sala específica deve ter no máximo 80 caracteres.")
    private String salaEspecifica;

    @JsonProperty("ativo")
    private Boolean ativo = Boolean.TRUE;
}
