package br.com.ifba.evento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

/**
 * DTO público mínimo e imutável para exibição na Agenda Mensal Pública do IFBA
 * (Camadas 1, 2A e 2B), em conformidade estrita com a LGPD (sem dados pessoais,
 * sem Camada 4 e sem informações sensíveis/NAPNE).
 *
 * @author Equipe SincronIF
 */
public record PublicAgendaEventoDto(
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

        @JsonProperty("origemEstudantilDa")
        Boolean origemEstudantilDa,

        @JsonProperty("eventoDaConjunto")
        Boolean eventoDaConjunto,

        @JsonProperty("escopoDa")
        String escopoDa,

        @JsonProperty("disciplinaCodigo")
        String disciplinaCodigo,

        @JsonProperty("disciplinaNome")
        String disciplinaNome,

        @JsonProperty("categoria")
        String categoria,

        @JsonProperty("descricao")
        String descricao,

        @JsonProperty("comentarioDocente")
        String comentarioDocente
) {
    public PublicAgendaEventoDto(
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
            Boolean origemEstudantilDa,
            Boolean eventoDaConjunto,
            String escopoDa,
            String disciplinaCodigo,
            String disciplinaNome) {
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
                origemEstudantilDa,
                eventoDaConjunto,
                escopoDa,
                disciplinaCodigo,
                disciplinaNome,
                null,
                null,
                null
        );
    }

    public PublicAgendaEventoDto(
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
            Boolean origemEstudantilDa,
            Boolean eventoDaConjunto,
            String escopoDa) {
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
                origemEstudantilDa,
                eventoDaConjunto,
                escopoDa,
                null,
                null,
                null,
                null,
                null
        );
    }
}
