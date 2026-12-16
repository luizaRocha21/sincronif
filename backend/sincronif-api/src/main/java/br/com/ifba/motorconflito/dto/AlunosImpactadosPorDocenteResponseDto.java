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

    @JsonProperty("docente_nome")
    private String docenteNome;

    @JsonProperty("docente_siape")
    private String docenteSiape;

    @JsonProperty("abrangencia_impacto")
    private String abrangenciaImpacto;

    @JsonProperty("todos_alunos_impactados")
    private Boolean todosAlunosImpactados;

    @JsonProperty("qtd_alunos_impactados")
    private Integer qtdAlunosImpactados;

    @JsonProperty("total_alunos_impactados")
    private Integer totalAlunosImpactados;

    @JsonProperty("alunos_impactados")
    private List<AlunoImpactadoDocenteDto> alunosImpactados;

    public AlunosImpactadosPorDocenteResponseDto(
            Long eventoId,
            String eventoTitulo,
            LocalDate dataEvento,
            Long docenteId,
            Integer totalAlunosImpactados,
            List<AlunoImpactadoDocenteDto> alunosImpactados) {
        this(
                eventoId,
                eventoTitulo,
                dataEvento,
                docenteId,
                null,
                null,
                null,
                Boolean.FALSE,
                totalAlunosImpactados,
                totalAlunosImpactados,
                alunosImpactados
        );
    }

    @JsonProperty("docenteNome")
    public String getDocenteNomeCamel() {
        return this.docenteNome;
    }

    @JsonProperty("docenteSiape")
    public String getDocenteSiapeCamel() {
        return this.docenteSiape;
    }

    @JsonProperty("abrangenciaImpacto")
    public String getAbrangenciaImpactoCamel() {
        return this.abrangenciaImpacto;
    }

    @JsonProperty("todosAlunosImpactados")
    public Boolean getTodosAlunosImpactadosCamel() {
        return this.todosAlunosImpactados;
    }

    @JsonProperty("qtdAlunosImpactados")
    public Integer getQtdAlunosImpactadosCamel() {
        return this.qtdAlunosImpactados;
    }
}
