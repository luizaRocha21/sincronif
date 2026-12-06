package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Carga útil JSON enviada via Web Push (somente dados agregados, sem PII estudantil).
 *
 * @author Equipe SincronIF
 */
public record WebPushPayload(
        @JsonProperty("titulo") String titulo,
        @JsonProperty("mensagem") String mensagem,
        @JsonProperty("sessao_aula_id") Long sessaoAulaId,
        @JsonProperty("tag") String tag
) {
}
