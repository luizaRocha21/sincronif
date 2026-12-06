package br.com.ifba.periodoletivo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de período letivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PeriodoLetivoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("modalidadeId")
    private Long modalidadeId;

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("ano")
    private Integer ano;

    @JsonProperty("semestre")
    private Integer semestre;

    @JsonProperty("dataInicio")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("emAndamento")
    private Boolean emAndamento;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
