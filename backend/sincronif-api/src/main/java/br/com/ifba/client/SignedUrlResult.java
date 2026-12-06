package br.com.ifba.client;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Resultado imutável da geração de URL assinada temporária no Supabase Storage.
 *
 * @author Equipe SincronIF
 */
public record SignedUrlResult(
        @JsonProperty("bucket") String bucket,
        @JsonProperty("object_path") String objectPath,
        @JsonProperty("signed_url") String signedUrl,
        @JsonProperty("expires_in_seconds") int expiresInSeconds
) {
}
