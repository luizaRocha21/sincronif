package br.com.ifba.oferta.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de OfertaDisciplina (PUT /ofertas-disciplina/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class OfertaDisciplinaPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório para atualização.")
    private Long id;

    @JsonProperty("curso_id")
    @NotNull(message = "O identificador do curso é obrigatório.")
    private Long cursoId;

    @JsonProperty("periodo_letivo_id")
    @NotNull(message = "O identificador do período letivo é obrigatório.")
    private Long periodoLetivoId;

    @JsonProperty("disciplina_id")
    @NotNull(message = "O identificador da disciplina é obrigatório.")
    private Long disciplinaId;

    @JsonProperty("turma_base_id")
    private Long turmaBaseId;

    @JsonProperty("docente_responsavel_id")
    @NotNull(message = "O identificador do docente responsável é obrigatório.")
    private Long docenteResponsavelId;

    @JsonProperty("docente_apoio_id")
    private Long docenteApoioId;

    @JsonProperty("diario_suap")
    @NotBlank(message = "O código do diário SUAP é obrigatório.")
    @Size(max = 50, message = "O código do diário SUAP deve ter no máximo 50 caracteres.")
    private String diarioSuap;

    @JsonProperty("codigo_oferta")
    @Size(max = 50, message = "O código da oferta deve ter no máximo 50 caracteres.")
    private String codigoOferta;

    @JsonProperty("sala_padrao")
    @Size(max = 80, message = "A sala padrão deve ter no máximo 80 caracteres.")
    private String salaPadrao;

    @JsonProperty("classroom_course_id")
    @Size(max = 120, message = "O identificador do Google Classroom deve ter no máximo 120 caracteres.")
    private String classroomCourseId;

    @JsonProperty("classroom_link")
    private String classroomLink;

    @JsonProperty("vagas_totais")
    @Min(value = 1, message = "O número de vagas totais deve ser maior que zero.")
    private Integer vagasTotais = 40;

    @JsonProperty("ativa")
    private Boolean ativa = Boolean.TRUE;
}
