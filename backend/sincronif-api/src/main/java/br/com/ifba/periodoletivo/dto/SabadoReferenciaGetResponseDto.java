package br.com.ifba.periodoletivo.dto;

import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de sábado letivo de referência (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SabadoReferenciaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("periodoLetivoId")
    private Long periodoLetivoId;

    @JsonProperty("modalidadeId")
    private Long modalidadeId;

    @JsonProperty("diaCalendarioId")
    private Long diaCalendarioId;

    @JsonProperty("dataSabado")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataSabado;

    @JsonProperty("diaSemanaSubstituido")
    private Integer diaSemanaSubstituido;

    @JsonProperty("diaSemanaReferencia")
    private DiaSemanaEnum diaSemanaReferencia;

    @JsonProperty("observacao")
    private String observacao;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
