package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.push.entity.AssinaturaPush;
import br.com.ifba.push.service.AssinaturaPushService;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

/**
 * Cliente HTTP reativo baseado em Spring WebClient para disparo de notificações Web Push
 * com baseUrl e credenciais VAPID configuradas via application.properties (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class WebPushWebClient {

    private static final Duration TIMEOUT_PADRAO = Duration.ofSeconds(5);

    private final WebClient webClient;
    private final String vapidSubject;
    private final String vapidPublicKey;
    private final String gatewayToken;
    private final boolean webPushHabilitado;

    public WebPushWebClient(
            WebClient.Builder webClientBuilder,
            @Value("${app.clients.webpush.base-url:}") String baseUrl,
            @Value("${app.clients.webpush.subject:mailto:sincronif@ifba.edu.br}") String vapidSubject,
            @Value("${app.clients.webpush.vapid-public-key:}") String vapidPublicKey,
            @Value("${app.clients.webpush.vapid-private-key:}") String vapidPrivateKey,
            @Value("${app.clients.webpush.gateway-token:}") String gatewayToken) {
        this.vapidSubject = vapidSubject;
        this.vapidPublicKey = vapidPublicKey;
        this.gatewayToken = gatewayToken;

        boolean baseUrlConfigurada = baseUrl != null && !baseUrl.isBlank();
        boolean vapidConfigurado = vapidPublicKey != null && !vapidPublicKey.isBlank()
                && vapidPrivateKey != null && !vapidPrivateKey.isBlank();

        if (!baseUrlConfigurada || !vapidConfigurado) {
            this.webClient = null;
            this.webPushHabilitado = false;
            log.warn("Web Push desabilitado na inicialização: URL do gateway ou chaves VAPID não configuradas. "
                    + "Envios reais de push serão ignorados até que as variáveis sejam definidas.");
        } else {
            this.webClient = webClientBuilder
                    .baseUrl(baseUrl.trim())
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .build();
            this.webPushHabilitado = true;
        }
    }

    /**
     * Envia uma notificação Web Push para a assinatura especificada após validação de segurança do endpoint.
     *
     * @param assinatura Assinatura Push do dispositivo de destino.
     * @param payload Conteúdo agregado da notificação (sem PII).
     * @return {@code true} quando o gateway confirma o enfileiramento/envio (2xx).
     */
    public boolean enviarNotificacao(AssinaturaPush assinatura, WebPushPayload payload) {
        if (!webPushHabilitado || webClient == null) {
            log.warn("Envio Web Push ignorado: gateway ou chaves VAPID não configurados (assinaturaId={}).",
                    assinatura != null ? assinatura.getId() : null);
            return false;
        }
        if (assinatura == null || !Boolean.TRUE.equals(assinatura.getAtiva())) {
            return false;
        }

        try {
            AssinaturaPushService.validarEndpointSeguro(assinatura.getEndpoint());
        } catch (BusinessException ex) {
            log.warn("Envio Web Push bloqueado por validação de endpoint para assinaturaId={}: {}",
                    assinatura.getId(), ex.getMessage());
            return false;
        }

        WebPushDispatchRequest corpo = new WebPushDispatchRequest(
                assinatura.getEndpoint(),
                assinatura.getP256dhKey(),
                assinatura.getAuthKey(),
                payload
        );

        try {
            WebClient.RequestBodySpec request = webClient.post()
                    .uri("/send")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Vapid-Subject", vapidSubject);

            if (vapidPublicKey != null && !vapidPublicKey.isBlank()) {
                request.header("X-Vapid-Public-Key", vapidPublicKey);
            }
            if (gatewayToken != null && !gatewayToken.isBlank()) {
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + gatewayToken);
            }

            request.bodyValue(corpo)
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(TIMEOUT_PADRAO)
                    .block();

            log.info("Notificação Web Push enviada com sucesso para assinaturaId={} sessaoId={}",
                    assinatura.getId(), payload.sessaoAulaId());
            return true;
        } catch (Exception ex) {
            log.error("Falha ao disparar notificação Web Push para assinaturaId={} sessaoId={}: {}",
                    assinatura.getId(), payload.sessaoAulaId(), ex.getMessage());
            return false;
        }
    }

    private record WebPushDispatchRequest(
            @JsonProperty("endpoint") String endpoint,
            @JsonProperty("p256dh_key") String p256dhKey,
            @JsonProperty("auth_key") String authKey,
            @JsonProperty("payload") WebPushPayload payload
    ) {
    }
}
