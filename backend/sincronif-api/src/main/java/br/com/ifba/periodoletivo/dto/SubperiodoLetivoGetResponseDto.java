package br.com.ifba.periodoletivo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de subperíodo letivo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SubperiodoLetivoGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("periodoLetivoId")
    private Long periodoLetivoId;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("ordem")
    private Integer ordem;

    @JsonProperty("dataInicio")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicio;

    @JsonProperty("dataFim")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFim;

    @JsonProperty("dataLimiteFechamentoNotas")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataLimiteFechamentoNotas;

    @JsonProperty("criadoEm")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizadoEm")
    private OffsetDateTime atualizadoEm;
}
