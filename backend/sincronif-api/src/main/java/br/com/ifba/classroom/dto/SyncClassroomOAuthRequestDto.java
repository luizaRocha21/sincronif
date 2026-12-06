package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de entrada para disparar sincronização via Google Classroom API (OAuth Bearer)
 * para uma oferta de disciplina (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SyncClassroomOAuthRequestDto {

    @JsonProperty("oferta_disciplina_id")
    @NotNull(message = "O identificador da oferta de disciplina é obrigatório.")
    private Long ofertaDisciplinaId;

    @JsonProperty("classroom_course_id")
    @Size(max = 120, message = "O identificador da turma no Google Classroom deve ter no máximo 120 caracteres.")
    private String classroomCourseId;

    @JsonProperty("page_size")
    @Min(value = 1, message = "O tamanho da página deve ser no mínimo 1.")
    @Max(value = 100, message = "O tamanho da página deve ser no máximo 100.")
    private Integer pageSize = 50;
}
