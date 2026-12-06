package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de questão do simulado estruturado em JSON gerado pelo guia de revisão.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class QuestaoSimuladoDto {

    @JsonProperty("numero")
    private Integer numero;

    @JsonProperty("tipo")
    private String tipo;

    @JsonProperty("nivel_dificuldade")
    private String nivelDificuldade;

    @JsonProperty("topico_relacionado")
    private String topicoRelacionado;

    @JsonProperty("enunciado")
    private String enunciado;

    @JsonProperty("alternativas")
    private List<String> alternativas = new ArrayList<>();

    @JsonProperty("gabarito")
    private String gabarito;

    @JsonProperty("justificativa")
    private String justificativa;
}
