package br.com.ifba.oferta.dto;

import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de HorarioOferta.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class HorarioOfertaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("faixa_horario_id")
    private Long faixaHorarioId;

    @JsonProperty("dia_semana")
    private DiaSemanaEnum diaSemana;

    @JsonProperty("sala_especifica")
    private String salaEspecifica;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;
}
