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

import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
    private static final int MAX_OBJECT_PATH_LENGTH = 255;
    private static final Pattern BUCKET_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9._-]{1,62}$");
    private static final Pattern OBJECT_PATH_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{0,254}$");
    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern INVALID_FILENAME_CHAR_PATTERN = Pattern.compile("[^a-zA-Z0-9._-]");
    private static final Pattern TRAILING_SLASHES_PATTERN = Pattern.compile("/+$");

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
        String caminhoLimpo = higienizarObjectPath(objectPath, true);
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
                .header("x-upsert", "true")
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
        String caminhoLimpo = higienizarObjectPath(objectPath, false);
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
            String origem = TRAILING_SLASHES_PATTERN.matcher(
                    baseUrl.replaceFirst("/storage/v1$", "")
            ).replaceAll("");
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

    private String higienizarObjectPath(String objectPath, boolean garantirUnicidade) {
        if (objectPath == null || objectPath.isBlank()) {
            throw new BusinessException("O caminho do arquivo no Storage é obrigatório.");
        }

        String normalizado = objectPath.trim().replace('\\', '/');
        String[] partesBrutas = normalizado.split("/");
        List<String> segmentosLimpos = new ArrayList<>();

        for (String parte : partesBrutas) {
            if (parte == null || parte.isBlank()) {
                continue;
            }
            String segmentoBruto = parte.trim();
            if (".".equals(segmentoBruto) || "..".equals(segmentoBruto) || segmentoBruto.contains("..")) {
                throw new BusinessException("Caminho de arquivo inválido para o Supabase Storage.");
            }
            segmentosLimpos.add(higienizarNomeSegmento(segmentoBruto));
        }

        if (segmentosLimpos.isEmpty()) {
            throw new BusinessException("Caminho de arquivo inválido para o Supabase Storage.");
        }

        if (garantirUnicidade) {
            int ultimoIndice = segmentosLimpos.size() - 1;
            String nomeArquivo = segmentosLimpos.get(ultimoIndice);
            String prefixoCurto = UUID.randomUUID().toString().substring(0, 8);
            segmentosLimpos.set(ultimoIndice, prefixoCurto + "_" + nomeArquivo);
        }

        String caminhoFinal = String.join("/", segmentosLimpos);
        if (caminhoFinal.length() > MAX_OBJECT_PATH_LENGTH) {
            caminhoFinal = limitarTamanhoObjectPath(segmentosLimpos);
        }

        if (!OBJECT_PATH_PATTERN.matcher(caminhoFinal).matches()) {
            throw new BusinessException("Caminho de objeto contém caracteres não permitidos no Storage.");
        }
        return caminhoFinal;
    }

    private String higienizarNomeSegmento(String segmento) {
        String semAcentos = Normalizer.normalize(segmento, Normalizer.Form.NFD);
        semAcentos = DIACRITICS_PATTERN.matcher(semAcentos).replaceAll("");
        String limpo = INVALID_FILENAME_CHAR_PATTERN.matcher(semAcentos).replaceAll("_");
        if (limpo.isEmpty() || !Character.isLetterOrDigit(limpo.charAt(0))) {
            limpo = "f_" + limpo;
        }
        return limpo;
    }

    private String limitarTamanhoObjectPath(List<String> segmentos) {
        int ultimoIndice = segmentos.size() - 1;
        String diretorio = ultimoIndice > 0
                ? String.join("/", segmentos.subList(0, ultimoIndice)) + "/"
                : "";
        int espacoArquivo = MAX_OBJECT_PATH_LENGTH - diretorio.length();
        if (espacoArquivo <= 0) {
            throw new BusinessException("Caminho de arquivo muito longo para o Supabase Storage.");
        }

        String nomeArquivo = segmentos.get(ultimoIndice);
        if (nomeArquivo.length() <= espacoArquivo) {
            return diretorio + nomeArquivo;
        }

        int pontoExtensao = nomeArquivo.lastIndexOf('.');
        String extensao = (pontoExtensao > 0 && nomeArquivo.length() - pontoExtensao <= 10)
                ? nomeArquivo.substring(pontoExtensao)
                : "";
        int limiteBase = Math.max(1, espacoArquivo - extensao.length());
        String baseCortada = nomeArquivo.substring(0, Math.min(nomeArquivo.length(), limiteBase));
        return diretorio + baseCortada + extensao;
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
        return TRAILING_SLASHES_PATTERN.matcher(url.trim()).replaceAll("");
    }

    private Throwable traduzirErroStorage(Throwable throwable) {
        if (throwable instanceof BusinessException) {
            return throwable;
        }
        if (throwable instanceof WebClientResponseException responseEx) {
            int status = responseEx.getStatusCode().value();
            String responseBody = responseEx.getResponseBodyAsString();
            log.error("Erro HTTP {} no Supabase Storage ({}): body={}",
                    status, responseEx.getStatusText(), responseBody);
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
