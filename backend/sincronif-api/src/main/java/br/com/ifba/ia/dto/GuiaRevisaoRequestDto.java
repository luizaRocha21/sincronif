package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição opcional para geração de guia de revisão via RAG pgvector + ementa
 * ({@code POST /ia/guia-revisao/{ofertaId}}), aceitando também material manual opcional
 * (texto colado ou anexo PDF/texto em base64) fornecido pelo estudante.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GuiaRevisaoRequestDto {

    @JsonProperty("topico_foco")
    @JsonAlias({"topicoFoco"})
    @Size(max = 300, message = "O tópico de foco deve ter no máximo 300 caracteres.")
    private String topicoFoco;

    @JsonProperty("quantidade_questoes")
    @JsonAlias({"quantidadeQuestoes"})
    @Min(value = 1, message = "A quantidade de questões do simulado deve ser no mínimo 1.")
    @Max(value = 15, message = "A quantidade de questões do simulado deve ser no máximo 15.")
    private Integer quantidadeQuestoes = 5;

    @JsonProperty("limite_materiais_rag")
    @JsonAlias({"limiteMateriaisRag"})
    @Min(value = 1, message = "O limite de materiais RAG deve ser no mínimo 1.")
    @Max(value = 20, message = "O limite de materiais RAG deve ser no máximo 20.")
    private Integer limiteMateriaisRag = 8;

    @JsonProperty("material_manual_texto")
    @JsonAlias({"materialManualTexto"})
    @Size(max = 50000, message = "O texto do material manual deve ter no máximo 50000 caracteres.")
    private String materialManualTexto;

    @JsonProperty("material_manual_nome")
    @JsonAlias({"materialManualNome"})
    @Size(max = 200, message = "O nome do material manual deve ter no máximo 200 caracteres.")
    private String materialManualNome;

    @JsonProperty("material_manual_base64")
    @JsonAlias({"materialManualBase64"})
    private String materialManualBase64;

    @JsonProperty("material_manual_mime_type")
    @JsonAlias({"materialManualMimeType"})
    @Size(max = 100, message = "O tipo MIME do material manual deve ter no máximo 100 caracteres.")
    private String materialManualMimeType;

    @JsonProperty("material_manual_file_uri")
    @JsonAlias({"materialManualFileUri"})
    @Size(max = 1000, message = "A URI do material manual na Gemini Files API deve ter no máximo 1000 caracteres.")
    private String materialManualFileUri;
}
