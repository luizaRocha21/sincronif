package br.com.ifba.motorconflito.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * DTO de resposta consolidada da consulta RF14 de estudantes impactados por docente.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlunosImpactadosPorDocenteResponseDto {

    @JsonProperty("evento_id")
    private Long eventoId;

    @JsonProperty("evento_titulo")
    private String eventoTitulo;

    @JsonProperty("data_evento")
    private LocalDate dataEvento;

    @JsonProperty("docente_id")
    private Long docenteId;

    @JsonProperty("total_alunos_impactados")
    private Integer totalAlunosImpactados;

    @JsonProperty("alunos_impactados")
    private List<AlunoImpactadoDocenteDto> alunosImpactados;
}
