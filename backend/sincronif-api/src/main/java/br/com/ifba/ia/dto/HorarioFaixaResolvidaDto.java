package br.com.ifba.ia.dto;

import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * DTO representando um horário extraído do print do SUAP já resolvido contra a
 * tabela real {@code faixas_horario_campus} (ex.: N12 17:20-18:50, N34 18:50-20:20, N56 20:30-22:00 - RF07).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class HorarioFaixaResolvidaDto {

    @JsonProperty("dia_semana")
    private DiaSemanaEnum diaSemana;

    @JsonProperty("codigo_faixa")
    private String codigoFaixa;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("turno")
    private TurnoEnum turno;

    @JsonProperty("hora_inicio")
    private LocalTime horaInicio;

    @JsonProperty("hora_fim")
    private LocalTime horaFim;

    @JsonProperty("quantidade_tempos")
    private Integer quantidadeTempos;

    @JsonProperty("sala")
    private String sala;

    @JsonProperty("horario_bruto_suap")
    private String horarioBrutoSuap;
}
