package br.com.ifba.docente.dto;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.evento.controller.PublicAgendaController;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO de resposta do Calendário das Turmas do docente, restrito aos cursos vinculados
 * em {@code docentes_cursos}, sem duplicidade de sábados letivos e com flag {@code ehMinhaDisciplina}.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CalendarioTurmasDocenteResponseDto {

    @JsonProperty("ano")
    private Integer ano;

    @JsonProperty("mes")
    private Integer mes;

    @JsonProperty("cursoIdSelecionado")
    private Long cursoIdSelecionado;

    @JsonProperty("cursosDisponiveis")
    private List<PublicAgendaController.PublicAgendaCursoDto> cursosDisponiveis;

    @JsonProperty("eventos")
    private List<MinhaAgendaEventoDto> eventos;
}
