package br.com.ifba.push.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de requisição para atualização de assinatura Web Push (PUT /assinaturas-push/update).
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AssinaturaPushPutRequestDto {

    @JsonProperty("id")
    @NotNull(message = "O identificador da assinatura push é obrigatório para atualização.")
    private Long id;

    @JsonProperty("usuario_id")
    @NotNull(message = "O identificador do usuário é obrigatório.")
    private Long usuarioId;

    @JsonProperty("endpoint")
    @NotBlank(message = "O endpoint Web Push é obrigatório.")
    @Size(max = 2048, message = "O endpoint Web Push deve ter no máximo 2048 caracteres.")
    private String endpoint;

    @JsonProperty("p256dh_key")
    @NotBlank(message = "A chave p256dh da assinatura é obrigatória.")
    @Size(max = 512, message = "A chave p256dh deve ter no máximo 512 caracteres.")
    private String p256dhKey;

    @JsonProperty("auth_key")
    @NotBlank(message = "A chave auth da assinatura é obrigatória.")
    @Size(max = 512, message = "A chave auth deve ter no máximo 512 caracteres.")
    private String authKey;

    @JsonProperty("user_agent")
    @Size(max = 255, message = "O user-agent deve ter no máximo 255 caracteres.")
    private String userAgent;

    @JsonProperty("dispositivo_apelido")
    @Size(max = 80, message = "O apelido do dispositivo deve ter no máximo 80 caracteres.")
    private String dispositivoApelido;

    @JsonProperty("ativa")
    private Boolean ativa = Boolean.TRUE;
}
