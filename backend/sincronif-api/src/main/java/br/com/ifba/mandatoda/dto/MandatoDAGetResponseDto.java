package br.com.ifba.mandatoda.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de mandato do Diretório Acadêmico (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MandatoDAGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("perfilEstudanteId")
    private Long perfilEstudanteId;

    @JsonProperty("cursoId")
    private Long cursoId;

    @JsonProperty("nomeGestao")
    private String nomeGestao;

    @JsonProperty("cargo")
    private String cargo;

    @JsonProperty("dataInicio")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("ativo")
    private Boolean ativo;

    @JsonProperty("vigente")
    private Boolean vigente;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
