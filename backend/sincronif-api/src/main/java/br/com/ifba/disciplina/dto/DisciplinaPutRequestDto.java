package br.com.ifba.disciplina.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * DTO de requisição para atualização de Disciplina (PUT /disciplinas/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DisciplinaPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador da disciplina é obrigatório para atualização.")
    private Long id;

    @JsonProperty("curso_id")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("codigo")
    @NotBlank(message = "O código da disciplina é obrigatório.")
    @Size(max = 30, message = "O código da disciplina deve ter no máximo 30 caracteres.")
    private String codigo;

    @JsonProperty("sigla")
    @NotBlank(message = "A sigla da disciplina é obrigatória.")
    @Size(max = 20, message = "A sigla da disciplina deve ter no máximo 20 caracteres.")
    private String sigla;

    @JsonProperty("nome")
    @NotBlank(message = "O nome da disciplina é obrigatório.")
    @Size(max = 160, message = "O nome da disciplina deve ter no máximo 160 caracteres.")
    private String nome;

    @JsonProperty("semestre_ideal")
    @NotNull(message = "O semestre ideal é obrigatório.")
    @Min(value = 1, message = "O semestre ideal deve ser maior ou igual a 1.")
    private Integer semestreIdeal;

    @JsonProperty("carga_horaria_total")
    @NotNull(message = "A carga horária total é obrigatória.")
    @Min(value = 1, message = "A carga horária total deve ser maior que zero.")
    private Integer cargaHorariaTotal;

    @JsonProperty("carga_horaria_teorica")
    @Min(value = 0, message = "A carga horária teórica não pode ser negativa.")
    private Integer cargaHorariaTeorica = 0;

    @JsonProperty("carga_horaria_pratica")
    @Min(value = 0, message = "A carga horária prática não pode ser negativa.")
    private Integer cargaHorariaPratica = 0;

    @JsonProperty("optativa")
    private Boolean optativa = Boolean.FALSE;

    @JsonProperty("ementa")
    private String ementa;

    @JsonProperty("objetivos")
    private String objetivos;

    @JsonProperty("bibliografia_basica")
    private String bibliografiaBasica;

    @JsonProperty("bibliografia_complementar")
    private String bibliografiaComplementar;

    @JsonProperty("ativa")
    private Boolean ativa = Boolean.TRUE;

    @JsonProperty("prerequisitos_ids")
    private Set<Long> preRequisitosIds = new LinkedHashSet<>();
}
