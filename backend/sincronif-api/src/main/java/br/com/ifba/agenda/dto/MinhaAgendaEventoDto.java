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
        Boolean ehMinhaDisciplina,

        @JsonProperty("docenteNome")
        String docenteNome,

        @JsonProperty("disciplinaCodigo")
        String disciplinaCodigo,

        @JsonProperty("disciplinaNome")
        String disciplinaNome,

        @JsonProperty("turmaNome")
        String turmaNome,

        @JsonProperty("abrangenciaImpacto")
        String abrangenciaImpacto,

        @JsonProperty("qtdAlunosImpactados")
        Integer qtdAlunosImpactados,

        @JsonProperty("todosAlunosImpactados")
        Boolean todosAlunosImpactados,

        @JsonProperty("aulaImpactada")
        Boolean aulaImpactada,

        @JsonProperty("motivoImpacto")
        String motivoImpacto
) {
    /**
     * Construtor retrocompatível de 25 argumentos utilizado em fluxos que não requerem
     * metadados de impacto docente (preserva intacto o comportamento do perfil ESTUDANTE).
     */
    public MinhaAgendaEventoDto(
            String id,
            String titulo,
            LocalDate dataEvento,
            String tipoEvento,
            String camada,
            String status,
            String cursoCodigo,
            String cursoSigla,
            String cursoNome,
            String faixaHorarioCodigo,
            String origem,
            String categoria,
            Long ofertaDisciplinaId,
            String materiaNome,
            String descricao,
            LocalTime horaInicio,
            LocalTime horaFim,
            String linkClassroom,
            Boolean concluido,
            Boolean ehClassroom,
            Boolean editavel,
            Boolean origemEstudantilDa,
            Boolean eventoDaConjunto,
            String escopoDa,
            Boolean ehMinhaDisciplina) {
        this(
                id,
                titulo,
                dataEvento,
                tipoEvento,
                camada,
                status,
                cursoCodigo,
                cursoSigla,
                cursoNome,
                faixaHorarioCodigo,
                origem,
                categoria,
                ofertaDisciplinaId,
                materiaNome,
                descricao,
                horaInicio,
                horaFim,
                linkClassroom,
                concluido,
                ehClassroom,
                editavel,
                origemEstudantilDa,
                eventoDaConjunto,
                escopoDa,
                ehMinhaDisciplina,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    @JsonProperty("comentarioDocente")
    public String comentarioDocente() {
        return "AULA".equalsIgnoreCase(this.origem) ? this.descricao : null;
    }
}
