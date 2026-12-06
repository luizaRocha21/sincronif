package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição opcional para geração de guia de revisão via RAG pgvector + ementa
 * ({@code POST /ia/guia-revisao/{ofertaId}}).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GuiaRevisaoRequestDto {

    @JsonProperty("topico_foco")
    @Size(max = 300, message = "O tópico de foco deve ter no máximo 300 caracteres.")
    private String topicoFoco;

    @JsonProperty("quantidade_questoes")
    @Min(value = 1, message = "A quantidade de questões do simulado deve ser no mínimo 1.")
    @Max(value = 15, message = "A quantidade de questões do simulado deve ser no máximo 15.")
    private Integer quantidadeQuestoes = 5;

    @JsonProperty("limite_materiais_rag")
    @Min(value = 1, message = "O limite de materiais RAG deve ser no mínimo 1.")
    @Max(value = 20, message = "O limite de materiais RAG deve ser no máximo 20.")
    private Integer limiteMateriaisRag = 8;
}
