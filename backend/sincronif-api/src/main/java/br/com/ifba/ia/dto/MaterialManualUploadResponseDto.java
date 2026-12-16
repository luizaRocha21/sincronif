package br.com.ifba.ia.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de resposta do endpoint {@code POST /ia/materiais-manuais/upload} para envio
 * de arquivos de estudo (PDF via Gemini Files API ou texto .txt/.md) de até 30 MB
 * usados em Resumo Ancorado e Simulado Interativo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MaterialManualUploadResponseDto {

    @JsonProperty("tipo")
    private String tipo;

    @JsonProperty("nome")
    private String nome;

    @JsonProperty("textoExtraido")
    private String textoExtraido;

    @JsonProperty("fileUri")
    private String fileUri;

    @JsonProperty("mimeType")
    private String mimeType;

    @JsonProperty("tamanhoBytes")
    private Long tamanhoBytes;
}
