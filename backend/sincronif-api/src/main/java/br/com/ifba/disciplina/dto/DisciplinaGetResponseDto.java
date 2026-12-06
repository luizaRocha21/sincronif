package br.com.ifba.disciplina.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * DTO de resposta para consultas de Disciplina.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DisciplinaGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("curso_id")
    private Long cursoId;

    @JsonProperty("codigo")
    private String codigo;

    @JsonProperty("sigla")
    private String sigla;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("semestre_ideal")
    private Integer semestreIdeal;

    @JsonProperty("carga_horaria_total")
    private Integer cargaHorariaTotal;

    @JsonProperty("carga_horaria_teorica")
    private Integer cargaHorariaTeorica;

    @JsonProperty("carga_horaria_pratica")
    private Integer cargaHorariaPratica;

    @JsonProperty("optativa")
    private Boolean optativa;

    @JsonProperty("ementa")
    private String ementa;

    @JsonProperty("objetivos")
    private String objetivos;

    @JsonProperty("bibliografia_basica")
    private String bibliografiaBasica;

    @JsonProperty("bibliografia_complementar")
    private String bibliografiaComplementar;

    @JsonProperty("ativa")
    private Boolean ativa;

    @JsonProperty("prerequisitos_ids")
    private Set<Long> preRequisitosIds = new LinkedHashSet<>();

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;

    @JsonProperty("atualizado_em")
    private OffsetDateTime atualizadoEm;
}
