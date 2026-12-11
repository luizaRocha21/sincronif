package br.com.ifba.classroom.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO de resposta consolidada para {@code POST /classroom/sincronizar}, contendo resumo
 * quantitativo e listas atualizadas de matérias e atividades do usuário autenticado (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GoogleClassroomSincronizarResponseDto {

    @JsonProperty("totalMaterias")
    private int totalMaterias;

    @JsonProperty("totalAtividades")
    private int totalAtividades;

    @JsonProperty("totalPendentes")
    private long totalPendentes;

    @JsonProperty("sincronizadoEm")
    private OffsetDateTime sincronizadoEm;

    @JsonProperty("turmas")
    private List<ClassroomTurmaGetResponseDto> turmas = new ArrayList<>();

    @JsonProperty("atividades")
    private List<ClassroomAtividadeGetResponseDto> atividades = new ArrayList<>();
}
