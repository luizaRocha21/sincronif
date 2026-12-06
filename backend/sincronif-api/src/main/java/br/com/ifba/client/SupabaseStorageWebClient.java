package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Cliente HTTP reativo baseado em Spring WebClient para operações de upload e
 * geração de URL assinada temporária no Supabase Storage (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class SupabaseStorageWebClient {

    private static final int MAX_BUFFER_BYTES = 20 * 1024 * 1024;
    private static final int MIN_EXPIRES_IN_SECONDS = 60;
    private static final int MAX_EXPIRES_IN_SECONDS = 604800; // 7 dias
    private static final Pattern BUCKET_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9._-]{1,62}$");
    private static final Pattern OBJECT_PATH_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{0,254}$");

    private final WebClient webClient;
    private final String baseUrl;
    private final String serviceRoleKey;
    private final String defaultBucket;
    private final int defaultSignedUrlExpiresIn;
    private final Duration timeout;

    public SupabaseStorageWebClient(
            WebClient.Builder webClientBuilder,
            @Value("${app.clients.supabase-storage.base-url}") String baseUrl,
            @Value("${app.clients.supabase-storage.service-role-key:}") String serviceRoleKey,
            @Value("${app.clients.supabase-storage.default-bucket:sincronif-documentos}") String defaultBucket,
            @Value("${app.clients.supabase-storage.signed-url-expires-in:3600}") int defaultSignedUrlExpiresIn,
            @Value("${app.clients.supabase-storage.timeout-seconds:30}") long timeoutSeconds) {
        this.baseUrl = normalizarBaseUrl(baseUrl);
        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(MAX_BUFFER_BYTES))
                .build();

        this.webClient = webClientBuilder.clone()
                .baseUrl(this.baseUrl)
                .exchangeStrategies(strategies)
                .build();
        this.serviceRoleKey = serviceRoleKey != null ? serviceRoleKey.trim() : "";
        this.defaultBucket = defaultBucket != null && !defaultBucket.isBlank()
                ? defaultBucket.trim()
                : "sincronif-documentos";
        this.defaultSignedUrlExpiresIn = normalizarExpiracao(defaultSignedUrlExpiresIn);
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 30);
    }

    /**
     * Indica se o cliente do Supabase Storage possui URL real e chave de serviço configuradas.
     *
     * @return {@code true} quando pronto para envio real ao Supabase Storage.
     */
    public boolean isConfigurado() {
        return !serviceRoleKey.isBlank()
                && !baseUrl.isBlank()
                && !baseUrl.contains("SEU-PROJETO");
    }

    public String getDefaultBucket() {
        return defaultBucket;
    }

    /**
     * Realiza upload de um arquivo binário para o bucket padrão do Supabase Storage.
     *
     * @param objectPath Caminho relativo seguro dentro do bucket.
     * @param conteudo Bytes do arquivo.
     * @param contentType Tipo MIME validado do arquivo.
     * @param upsert Indica se deve sobrescrever um objeto existente com mesmo caminho.
     * @return {@link Mono} com metadados do upload realizado.
     */
    public Mono<StorageUploadResult> uploadArquivo(
            String objectPath,
            byte[] conteudo,
            String contentType,
            boolean upsert) {
        return uploadArquivo(defaultBucket, objectPath, conteudo, contentType, upsert);
    }

    /**
     * Realiza upload de um arquivo binário para o bucket e caminho especificados no Supabase Storage.
     *
     * @param bucket Nome do bucket no Supabase Storage.
     * @param objectPath Caminho relativo seguro do objeto (sem path traversal).
     * @param conteudo Bytes do arquivo.
     * @param contentType Tipo MIME validado do arquivo.
     * @param upsert Indica se deve sobrescrever objeto pré-existente.
     * @return {@link Mono} com {@link StorageUploadResult}.
     */
    public Mono<StorageUploadResult> uploadArquivo(
            String bucket,
            String objectPath,
            byte[] conteudo,
            String contentType,
            boolean upsert) {
        validarConfiguracao();
        String bucketLimpo = validarBucket(bucket);
        String caminhoLimpo = validarObjectPath(objectPath);
        if (conteudo == null || conteudo.length == 0) {
            return Mono.error(new BusinessException("Não é possível enviar um arquivo vazio ao Storage."));
        }
        MediaType mediaType = resolverMediaType(contentType);

        String[] segmentos = caminhoLimpo.split("/");

        return webClient.post()
                .uri(uriBuilder -> {
                    var builder = uriBuilder.pathSegment("object", bucketLimpo);
                    for (String segmento : segmentos) {
                        builder = builder.pathSegment(segmento);
                    }
                    return builder.build();
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceRoleKey)
                .header("apikey", serviceRoleKey)
                .header("x-upsert", Boolean.toString(upsert))
                .contentType(mediaType)
                .bodyValue(conteudo)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(node -> {
                    String key = node != null && node.hasNonNull("Key")
                            ? node.get("Key").asText()
                            : bucketLimpo + "/" + caminhoLimpo;
                    log.info("Upload concluído no Supabase Storage: bucket={} path={} bytes={}",
                            bucketLimpo, caminhoLimpo, conteudo.length);
                    return new StorageUploadResult(
                            bucketLimpo,
                            caminhoLimpo,
                            key,
                            mediaType.toString(),
                            conteudo.length
                    );
                })
                .onErrorMap(this::traduzirErroStorage);
    }

    /**
     * Gera uma URL assinada temporária para acesso seguro ao arquivo no bucket padrão.
     *
     * @param objectPath Caminho relativo do objeto no bucket padrão.
     * @return {@link Mono} com {@link SignedUrlResult}.
     */
    public Mono<SignedUrlResult> gerarUrlAssinada(String objectPath) {
        return gerarUrlAssinada(defaultBucket, objectPath, defaultSignedUrlExpiresIn);
    }

    /**
     * Gera uma URL assinada temporária (download privado) no Supabase Storage.
     *
     * @param bucket Nome do bucket no Supabase Storage.
     * @param objectPath Caminho relativo seguro do objeto.
     * @param expiresInSeconds Validade em segundos (60s a 7 dias).
     * @return {@link Mono} com {@link SignedUrlResult} contendo a URL completa assinada.
     */
    public Mono<SignedUrlResult> gerarUrlAssinada(
            String bucket,
            String objectPath,
            Integer expiresInSeconds) {
        validarConfiguracao();
        String bucketLimpo = validarBucket(bucket);
        String caminhoLimpo = validarObjectPath(objectPath);
        int expiracao = normalizarExpiracao(
                expiresInSeconds != null ? expiresInSeconds : defaultSignedUrlExpiresIn);

        String[] segmentos = caminhoLimpo.split("/");

        return webClient.post()
                .uri(uriBuilder -> {
                    var builder = uriBuilder.pathSegment("object", "sign", bucketLimpo);
                    for (String segmento : segmentos) {
                        builder = builder.pathSegment(segmento);
                    }
                    return builder.build();
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceRoleKey)
                .header("apikey", serviceRoleKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("expiresIn", expiracao))
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(node -> {
                    String signedPath = extrairSignedUrl(node);
                    String urlCompleta = resolverUrlCompleta(signedPath);
                    log.info("URL assinada gerada no Supabase Storage: bucket={} path={} expiresIn={}s",
                            bucketLimpo, caminhoLimpo, expiracao);
                    return new SignedUrlResult(bucketLimpo, caminhoLimpo, urlCompleta, expiracao);
                })
                .onErrorMap(this::traduzirErroStorage);
    }

    private String extrairSignedUrl(JsonNode node) {
        if (node == null) {
            throw new BusinessException("Supabase Storage retornou resposta vazia ao gerar URL assinada.");
        }
        if (node.hasNonNull("signedURL")) {
            return node.get("signedURL").asText();
        }
        if (node.hasNonNull("signedUrl")) {
            return node.get("signedUrl").asText();
        }
        throw new BusinessException("Campo 'signedURL' ausente na resposta do Supabase Storage.");
    }

    private String resolverUrlCompleta(String signedPath) {
        if (signedPath == null || signedPath.isBlank()) {
            throw new BusinessException("URL assinada retornada pelo Supabase Storage está vazia.");
        }
        String limpa = signedPath.trim();
        if (limpa.startsWith("https://") || limpa.startsWith("http://")) {
            return limpa;
        }
        if (limpa.startsWith("/storage/v1/")) {
            String origem = baseUrl.replaceFirst("/storage/v1$", "");
            return origem + limpa;
        }
        return limpa.startsWith("/") ? baseUrl + limpa : baseUrl + "/" + limpa;
    }

    private void validarConfiguracao() {
        if (!isConfigurado()) {
            throw new BusinessException(
                    "Supabase Storage não configurado: defina SUPABASE_STORAGE_BASE_URL e SUPABASE_SERVICE_ROLE_KEY no servidor.");
        }
    }

    private String validarBucket(String bucket) {
        if (bucket == null || bucket.isBlank()) {
            throw new BusinessException("O nome do bucket do Supabase Storage é obrigatório.");
        }
        String limpo = bucket.trim();
        if (!BUCKET_PATTERN.matcher(limpo).matches()) {
            throw new BusinessException("Nome de bucket inválido para o Supabase Storage.");
        }
        return limpo;
    }

    private String validarObjectPath(String objectPath) {
        if (objectPath == null || objectPath.isBlank()) {
            throw new BusinessException("O caminho do arquivo no Storage é obrigatório.");
        }
        String limpo = objectPath.trim();
        if (limpo.startsWith("/") || limpo.endsWith("/") || limpo.contains("..") || limpo.contains("//")) {
            throw new BusinessException("Caminho de arquivo inválido para o Supabase Storage.");
        }
        if (!OBJECT_PATH_PATTERN.matcher(limpo).matches()) {
            throw new BusinessException("Caminho de objeto contém caracteres não permitidos no Storage.");
        }
        return limpo;
    }

    private MediaType resolverMediaType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(contentType.trim());
        } catch (Exception ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private int normalizarExpiracao(int expiresInSeconds) {
        if (expiresInSeconds < MIN_EXPIRES_IN_SECONDS) {
            return MIN_EXPIRES_IN_SECONDS;
        }
        return Math.min(expiresInSeconds, MAX_EXPIRES_IN_SECONDS);
    }

    private String normalizarBaseUrl(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        String limpa = url.trim();
        return limpa.endsWith("/") ? limpa.substring(0, limpa.length() - 1) : limpa;
    }

    private Throwable traduzirErroStorage(Throwable throwable) {
        if (throwable instanceof BusinessException) {
            return throwable;
        }
        if (throwable instanceof WebClientResponseException responseEx) {
            int status = responseEx.getStatusCode().value();
            log.error("Erro HTTP {} no Supabase Storage: {}", status, responseEx.getStatusText());
            if (status == 401 || status == 403) {
                return new BusinessException(
                        "Acesso negado ao Supabase Storage: verifique SUPABASE_SERVICE_ROLE_KEY e permissões do bucket.");
            }
            if (status == 404) {
                return new BusinessException(
                        "Bucket ou arquivo não encontrado no Supabase Storage.");
            }
            return new BusinessException(
                    "Falha na comunicação com o Supabase Storage (HTTP " + status + ").");
        }
        log.error("Erro inesperado ao acessar o Supabase Storage: {}", throwable.getMessage());
        return new BusinessException("Não foi possível concluir a operação no Supabase Storage.");
    }
}
