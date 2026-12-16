package br.com.ifba.agenda.dto;

import br.com.ifba.evento.controller.PublicAgendaController;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Envelope de resposta da Minha Agenda mensal autenticada contendo competência, curso do
 * estudante (quando aplicável), cursos disponíveis para filtro e eventos filtrados pelo perfil.
 *
 * @author Equipe SincronIF
 */
public record MinhaAgendaMesResponseDto(
        @JsonProperty("ano")
        int ano,

        @JsonProperty("mes")
        int mes,

        @JsonProperty("cursoCodigo")
        String cursoCodigo,

        @JsonProperty("cursoSigla")
        String cursoSigla,

        @JsonProperty("cursoNome")
        String cursoNome,

        @JsonProperty("perfilEscopoEstudante")
        boolean perfilEscopoEstudante,

        @JsonProperty("cursos")
        List<PublicAgendaController.PublicAgendaCursoDto> cursos,

        @JsonProperty("eventos")
        List<MinhaAgendaEventoDto> eventos
) {
}
