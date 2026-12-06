package br.com.ifba.push.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * DTO de resposta para consultas de AssinaturaPush.
 * Por segurança, jamais expõe as chaves criptográficas p256dh_key e auth_key.
 *
 * @author Equipe SincronIF
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AssinaturaPushGetResponseDto {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("usuario_id")
    private Long usuarioId;

    @JsonProperty("endpoint")
    private String endpoint;

    @JsonProperty("user_agent")
    private String userAgent;

    @JsonProperty("dispositivo_apelido")
    private String dispositivoApelido;

    @JsonProperty("ativa")
    private Boolean ativa;

    @JsonProperty("ultimo_envio_em")
    private OffsetDateTime ultimoEnvioEm;

    @JsonProperty("criado_em")
    private OffsetDateTime criadoEm;
}
