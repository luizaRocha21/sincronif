package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de entrada para o endpoint {@code POST /classroom/extensao/sincronizar},
 * recebendo os itens coletados pela extensão do navegador vinculados a uma
 * {@code oferta_disciplina_id} ou {@code classroom_course_id} (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SyncClassroomExtensaoRequestDto {

    @JsonProperty("oferta_disciplina_id")
    private Long ofertaDisciplinaId;

    @JsonProperty("classroom_course_id")
    @Size(max = 120, message = "O identificador da turma no Google Classroom deve ter no máximo 120 caracteres.")
    private String classroomCourseId;

    @JsonProperty("itens")
    @NotEmpty(message = "A lista de itens para sincronização não pode estar vazia.")
    @Size(max = 200, message = "O lote da extensão deve conter no máximo 200 itens por requisição.")
    @Valid
    private List<ItemExtensaoClassroomDto> itens = new ArrayList<>();
}
