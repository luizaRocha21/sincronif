package br.com.ifba.faixahorario.dto;

import br.com.ifba.infrastructure.enums.TurnoEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de faixa de horário do campus (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FaixaHorarioCampusGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("turno")
    private TurnoEnum turno;

    @JsonProperty("ordem")
    private Integer ordem;

    @JsonProperty("horaInicio")
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime horaInicio;

    @JsonProperty("horaFim")
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime horaFim;

    @JsonProperty("quantidadeTempos")
    private Integer quantidadeTempos;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("ativa")
    private Boolean ativa;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
