package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Resultado imutável do upload de um objeto para o Supabase Storage.
 *
 * @author Equipe SincronIF
 */
public record StorageUploadResult(
        @JsonProperty("bucket") String bucket,
        @JsonProperty("object_path") String objectPath,
        @JsonProperty("storage_key") String storageKey,
        @JsonProperty("content_type") String contentType,
        @JsonProperty("tamanho_bytes") long tamanhoBytes
) {
}
