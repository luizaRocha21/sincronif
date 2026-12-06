package br.com.ifba.periodoletivo.dto;

import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de dia do calendário acadêmico base (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DiaCalendarioBaseGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("periodoLetivoId")
    private Long periodoLetivoId;

    @JsonProperty("modalidadeId")
    private Long modalidadeId;

    @JsonProperty("dataReferencia")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataReferencia;

    @JsonProperty("tipoDia")
    private TipoDiaCalendarioEnum tipoDia;

    @JsonProperty("titulo")
    private String titulo;

    @JsonProperty("descricao")
    private String descricao;

    @JsonProperty("ehDiaLetivo")
    private Boolean ehDiaLetivo;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
