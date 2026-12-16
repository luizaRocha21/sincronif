package br.com.ifba.agenda.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * DTO unificado de item da Minha Agenda autenticada, compatível com a agenda mensal pública
 * e enriquecido com metadados de compromissos pessoais (Camada 4) e atividades do Google Classroom.
 *
 * @author Equipe SincronIF
 */
public record MinhaAgendaEventoDto(
        @JsonProperty("id")
        String id,

        @JsonProperty("titulo")
        String titulo,

        @JsonProperty("dataEvento")
        LocalDate dataEvento,

        @JsonProperty("tipoEvento")
        String tipoEvento,

        @JsonProperty("camada")
        String camada,

        @JsonProperty("status")
        String status,

        @JsonProperty("cursoCodigo")
        String cursoCodigo,

        @JsonProperty("cursoSigla")
        String cursoSigla,

        @JsonProperty("cursoNome")
        String cursoNome,

        @JsonProperty("faixaHorarioCodigo")
        String faixaHorarioCodigo,

        @JsonProperty("origem")
        String origem,

        @JsonProperty("categoria")
        String categoria,

        @JsonProperty("ofertaDisciplinaId")
        Long ofertaDisciplinaId,

        @JsonProperty("materiaNome")
        String materiaNome,

        @JsonProperty("descricao")
        String descricao,

        @JsonProperty("horaInicio")
        LocalTime horaInicio,

        @JsonProperty("horaFim")
        LocalTime horaFim,

        @JsonProperty("linkClassroom")
        String linkClassroom,

        @JsonProperty("concluido")
        Boolean concluido,

        @JsonProperty("ehClassroom")
        Boolean ehClassroom,

        @JsonProperty("editavel")
        Boolean editavel,

        @JsonProperty("origemEstudantilDa")
        Boolean origemEstudantilDa,

        @JsonProperty("eventoDaConjunto")
        Boolean eventoDaConjunto,

        @JsonProperty("escopoDa")
        String escopoDa,

        @JsonProperty("ehMinhaDisciplina")
        Boolean ehMinhaDisciplina
) {
}
