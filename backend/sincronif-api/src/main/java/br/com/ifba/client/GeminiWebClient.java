package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.util.retry.Retry;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Cliente HTTP reativo baseado em Spring WebClient para a Google Gemini API,
 * com suporte a geração estruturada via JSON Schema (generateContent) e embeddings
 * semânticos de 768 dimensões para pgvector (embedContent - padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class GeminiWebClient {

    private static final int MAX_BUFFER_BYTES = 35 * 1024 * 1024;
    private static final long DEFAULT_TIMEOUT_SECONDS = 90L;
    private static final String HEADER_API_KEY = "x-goog-api-key";
    private static final String HEADER_UPLOAD_PROTOCOL = "X-Goog-Upload-Protocol";
    private static final String HEADER_UPLOAD_COMMAND = "X-Goog-Upload-Command";
    private static final String HEADER_UPLOAD_CONTENT_LENGTH = "X-Goog-Upload-Header-Content-Length";
    private static final String HEADER_UPLOAD_CONTENT_TYPE = "X-Goog-Upload-Header-Content-Type";
    private static final String HEADER_UPLOAD_OFFSET = "X-Goog-Upload-Offset";
    private static final String HEADER_UPLOAD_URL = "x-goog-upload-url";
    private static final String USER_AGENT_VALUE = "aistudio-build";
    private static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String DEFAULT_UPLOAD_FILES_URL = "https://generativelanguage.googleapis.com/upload/v1beta/files";
    private static final String ALLOWED_GEMINI_HOST = "generativelanguage.googleapis.com";
    private static final String DEFAULT_GENERATE_MODEL = "gemini-2.5-flash";
    private static final String DEFAULT_EMBEDDING_MODEL = "gemini-embedding-001";
    private static final String ERRO_AMIGAVEL_LEITURA =
            "Não foi possível ler o arquivo automaticamente agora. Tente novamente em instantes.";
    private static final String ERRO_AMIGAVEL_UPLOAD_ARQUIVO =
            "Não foi possível processar este arquivo agora. Tente novamente ou envie um arquivo menor.";
    private static final Pattern TRAILING_SLASHES_PATTERN = Pattern.compile("/+$");

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final String apiKey;
    private final String generateModel;
    private final String embeddingModel;
    private final int embeddingDimensions;
    private final Duration timeout;

    public GeminiWebClient(
            WebClient.Builder webClientBuilder,
            ObjectMapper objectMapper,
            @Value("${app.clients.gemini.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl,
            @Value("${app.clients.gemini.api-key:}") String apiKey,
            @Value("${app.clients.gemini.generate-model:" + DEFAULT_GENERATE_MODEL + "}") String generateModel,
            @Value("${app.clients.gemini.embedding-model:" + DEFAULT_EMBEDDING_MODEL + "}") String embeddingModel,
            @Value("${app.clients.gemini.embedding-dimensions:768}") int embeddingDimensions,
            @Value("${app.clients.gemini.timeout-seconds:90}") long timeoutSeconds) {
        this.baseUrl = normalizarBaseUrl(baseUrl);
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : DEFAULT_TIMEOUT_SECONDS);
        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(MAX_BUFFER_BYTES))
                .build();

        HttpClient httpClient = HttpClient.create()
                .responseTimeout(this.timeout);

        this.webClient = webClientBuilder.clone()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .exchangeStrategies(strategies)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT_VALUE)
                .build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.generateModel = sanitizarNomeModelo(generateModel, DEFAULT_GENERATE_MODEL);
        this.embeddingModel = sanitizarNomeModelo(embeddingModel, DEFAULT_EMBEDDING_MODEL);
        this.embeddingDimensions = embeddingDimensions > 0 ? embeddingDimensions : 768;
    }

    /**
     * Executa {@code generateContent} somente textual exigindo resposta JSON compatível com o schema informado.
     *
     * @param systemInstruction Instrução de sistema opcional.
     * @param prompt Comando textual para o modelo.
     * @param responseSchema Esquema JSON (OpenAPI / Gemini Schema) esperado na resposta.
     * @return {@link Mono} contendo o JSON textual extraído da resposta do modelo.
     */
    public Mono<String> generateContentJson(
            String systemInstruction,
            String prompt,
            Map<String, Object> responseSchema) {
        return generateContentJsonWithMedia(systemInstruction, prompt, null, null, responseSchema);
    }

    /**
     * Executa {@code generateContent} multimodal (texto + PDF ou imagem em {@code inlineData})
     * exigindo resposta estruturada em JSON Schema.
     *
     * @param systemInstruction Instrução de sistema opcional.
     * @param prompt Comando textual de extração/análise.
     * @param mediaBytes Bytes do arquivo anexado (PDF, PNG, JPEG ou WebP), opcional.
     * @param mimeType Tipo MIME validado do anexo, obrigatório se {@code mediaBytes} for informado.
     * @param responseSchema Esquema JSON esperado na resposta estruturada.
     * @return {@link Mono} contendo o JSON textual retornado pelo Gemini.
     */
    public Mono<String> generateContentJsonWithMedia(
            String systemInstruction,
            String prompt,
            byte[] mediaBytes,
            String mimeType,
            Map<String, Object> responseSchema) {
        if (apiKey.isBlank()) {
            return Mono.error(erroApiKeyAusente());
        }
        if (prompt == null || prompt.isBlank()) {
            return Mono.error(new BusinessException("O prompt para a Gemini API não pode estar vazio."));
        }
        if (mediaBytes != null && mediaBytes.length > 0 && (mimeType == null || mimeType.isBlank())) {
            return Mono.error(new BusinessException("O tipo MIME da mídia é obrigatório ao enviar anexos ao Gemini."));
        }

        Map<String, Object> payload = montarPayloadGenerateContent(
                systemInstruction, prompt, mediaBytes, mimeType, null, null, responseSchema);
        String endpoint = montarEndpoint(generateModel, "generateContent");

        return webClient.post()
                .uri(URI.create(endpoint))
                .header(HEADER_API_KEY, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .retryWhen(criarPoliticaRetry("generateContent"))
                .map(this::extrairTextoRespostaGenerateContent)
                .onErrorMap(ex -> traduzirErroGemini(ex, endpoint));
    }

    /**
     * Executa {@code generateContent} referenciando um arquivo previamente enviado à Gemini Files API
     * via {@code file_data} ({@code mime_type} + {@code file_uri}), exigindo resposta em JSON Schema.
     *
     * @param systemInstruction Instrução de sistema opcional.
     * @param prompt Comando textual de análise/geração.
     * @param fileUri URI do arquivo retornado pela Gemini Files API.
     * @param mimeType Tipo MIME do arquivo (ex.: {@code application/pdf}).
     * @param responseSchema Esquema JSON esperado na resposta estruturada.
     * @return {@link Mono} contendo o JSON textual retornado pelo Gemini.
     */
    public Mono<String> generateContentJsonWithFileUri(
            String systemInstruction,
            String prompt,
            String fileUri,
            String mimeType,
            Map<String, Object> responseSchema) {
        if (apiKey.isBlank()) {
            return Mono.error(erroApiKeyAusente());
        }
        if (prompt == null || prompt.isBlank()) {
            return Mono.error(new BusinessException("O prompt para a Gemini API não pode estar vazio."));
        }
        if (fileUri == null || fileUri.isBlank()) {
            return Mono.error(new BusinessException("A URI do arquivo na Gemini Files API é obrigatória."));
        }
        if (mimeType == null || mimeType.isBlank()) {
            return Mono.error(new BusinessException("O tipo MIME do arquivo é obrigatório ao usar file_data no Gemini."));
        }

        String uriValidada;
        try {
            uriValidada = validarUriGeminiPermitida(fileUri.trim(), "file_uri");
        } catch (BusinessException ex) {
            return Mono.error(ex);
        }
        Map<String, Object> payload = montarPayloadGenerateContent(
                systemInstruction, prompt, null, null, uriValidada, mimeType, responseSchema);
        String endpoint = montarEndpoint(generateModel, "generateContent");

        return webClient.post()
                .uri(URI.create(endpoint))
                .header(HEADER_API_KEY, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .retryWhen(criarPoliticaRetry("generateContent"))
                .map(this::extrairTextoRespostaGenerateContent)
                .onErrorMap(ex -> traduzirErroGemini(ex, endpoint));
    }

    /**
     * Envia um arquivo binário (até 30 MB) para a Gemini Files API usando o protocolo resumable oficial,
     * retornando o {@code file.uri} pronto para uso em {@code file_data} no {@code generateContent}.
     *
     * @param bytes Conteúdo binário completo do arquivo.
     * @param mimeType Tipo MIME validado do arquivo (ex.: {@code application/pdf}).
     * @param displayName Nome amigável do arquivo para registro na Gemini Files API.
     * @return URI do arquivo ({@code file.uri}) retornado pela API do Gemini.
     */
    public String uploadArquivoGemini(byte[] bytes, String mimeType, String displayName) {
        if (apiKey.isBlank()) {
            throw erroApiKeyAusente();
        }
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException("O arquivo enviado está vazio.");
        }
        if (mimeType == null || mimeType.isBlank()) {
            throw new BusinessException("O tipo MIME do arquivo é obrigatório para upload na Gemini Files API.");
        }

        String mimeLimpo = mimeType.trim();
        String nomeExibicao = sanitizarDisplayName(displayName);
        String startUrl = resolverUrlUploadFiles();
        String etapaAtualUrl = startUrl;

        try {
            Map<String, Object> metadataPayload = Map.of(
                    "file", Map.of("display_name", nomeExibicao)
            );

            ResponseEntity<Void> startResponse = webClient.post()
                    .uri(URI.create(startUrl))
                    .header(HEADER_API_KEY, apiKey)
                    .header(HEADER_UPLOAD_PROTOCOL, "resumable")
                    .header(HEADER_UPLOAD_COMMAND, "start")
                    .header(HEADER_UPLOAD_CONTENT_LENGTH, String.valueOf(bytes.length))
                    .header(HEADER_UPLOAD_CONTENT_TYPE, mimeLimpo)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(metadataPayload)
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(timeout)
                    .block();

            if (startResponse == null) {
                log.error("Gemini Files API retornou resposta nula ao iniciar upload resumable em {}", startUrl);
                throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
            }

            String uploadUrl = extrairHeaderCaseInsensitive(startResponse.getHeaders(), HEADER_UPLOAD_URL);
            if (uploadUrl == null || uploadUrl.isBlank()) {
                log.error("Gemini Files API não retornou cabeçalho '{}' no início do upload em {}",
                        HEADER_UPLOAD_URL, startUrl);
                throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
            }

            String uploadUrlValidada = validarUriGeminiPermitida(uploadUrl.trim(), "upload_url");
            etapaAtualUrl = mascararQueryUrl(uploadUrlValidada);

            JsonNode finalizeResponse = webClient.post()
                    .uri(URI.create(uploadUrlValidada))
                    .header(HEADER_UPLOAD_OFFSET, "0")
                    .header(HEADER_UPLOAD_COMMAND, "upload, finalize")
                    .contentType(MediaType.parseMediaType(mimeLimpo))
                    .contentLength(bytes.length)
                    .bodyValue(bytes)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .timeout(timeout)
                    .block();

            if (finalizeResponse == null) {
                log.error("Gemini Files API retornou resposta nula na finalização do upload em {}", etapaAtualUrl);
                throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
            }

            String fileUri = finalizeResponse.path("file").path("uri").asText("").trim();
            if (fileUri.isEmpty()) {
                log.error("Gemini Files API não retornou 'file.uri' após upload em {}: {}",
                        etapaAtualUrl, finalizeResponse);
                throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
            }
            return fileUri;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw traduzirErroUploadGemini(ex, etapaAtualUrl);
        }
    }

    /**
     * Executa {@code generateContent} estruturado e desserializa o JSON resultante diretamente
     * para o tipo Java informado via Jackson {@link ObjectMapper}.
     *
     * @param systemInstruction Instrução de sistema opcional.
     * @param prompt Comando textual de extração.
     * @param mediaBytes Bytes opcionais de mídia (PDF ou imagem).
     * @param mimeType Tipo MIME da mídia.
     * @param responseSchema Esquema JSON de resposta.
     * @param targetClass Classe alvo para desserialização.
     * @param <T> Tipo do DTO de destino.
     * @return {@link Mono} com o objeto desserializado.
     */
    public <T> Mono<T> generateStructuredContent(
            String systemInstruction,
            String prompt,
            byte[] mediaBytes,
            String mimeType,
            Map<String, Object> responseSchema,
            Class<T> targetClass) {
        return generateContentJsonWithMedia(systemInstruction, prompt, mediaBytes, mimeType, responseSchema)
                .map(json -> {
                    try {
                        return objectMapper.readValue(json, targetClass);
                    } catch (Exception ex) {
                        log.error("Falha ao desserializar JSON estruturado do Gemini para {}: {}",
                                targetClass.getSimpleName(), ex.getMessage());
                        throw new BusinessException(
                                "A resposta estruturada da IA não pôde ser interpretada no formato esperado.");
                    }
                });
    }

    /**
     * Gera embedding vetorial de 768 dimensões via {@code embedContent} compatível com a coluna
     * {@code VECTOR(768)} (pgvector) do SincronIF.
     *
     * @param texto Conteúdo textual a ser vetorizado.
     * @return {@link Mono} com lista imutável de 768 valores {@link Double}.
     */
    public Mono<List<Double>> embedContent(String texto) {
        return embedContent(texto, "RETRIEVAL_DOCUMENT");
    }

    /**
     * Gera embedding vetorial de 768 dimensões via {@code embedContent} permitindo especificar
     * o {@code taskType} (ex.: {@code RETRIEVAL_DOCUMENT} ou {@code RETRIEVAL_QUERY}).
     *
     * @param texto Conteúdo textual a ser vetorizado.
     * @param taskType Tipo de tarefa semântica opcional.
     * @return {@link Mono} com lista imutável de valores {@link Double} na dimensão configurada (768d).
     */
    public Mono<List<Double>> embedContent(String texto, String taskType) {
        if (apiKey.isBlank()) {
            return Mono.error(erroApiKeyAusente());
        }
        if (texto == null || texto.isBlank()) {
            return Mono.error(new BusinessException("O texto para geração de embedding não pode estar vazio."));
        }

        Map<String, Object> part = Map.of("text", texto.trim());
        Map<String, Object> content = Map.of("parts", List.of(part));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", "models/" + embeddingModel);
        payload.put("content", content);
        payload.put("outputDimensionality", embeddingDimensions);
        if (taskType != null && !taskType.isBlank()) {
            payload.put("taskType", taskType.trim().toUpperCase(Locale.ROOT));
        }

        String endpoint = montarEndpoint(embeddingModel, "embedContent");

        return webClient.post()
                .uri(URI.create(endpoint))
                .header(HEADER_API_KEY, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .retryWhen(criarPoliticaRetry("embedContent"))
                .map(this::extrairVetorEmbedding)
                .onErrorMap(ex -> traduzirErroGemini(ex, endpoint));
    }

    /**
     * Converte um vetor de embedding em literal textual compatível com PostgreSQL pgvector (ex.: {@code [0.1,0.2,...]}).
     *
     * @param embedding Vetor de dimensões retornado por {@link #embedContent(String)}.
     * @return String formatada para persistência/consulta em coluna {@code VECTOR(768)}.
     */
    public String formatarPgVector(List<Double> embedding) {
        if (embedding == null || embedding.size() != embeddingDimensions) {
            throw new BusinessException(
                    "Embedding inválido: esperado vetor com exatamente " + embeddingDimensions + " dimensões.");
        }
        StringBuilder sb = new StringBuilder(embedding.size() * 12);
        sb.append('[');
        for (int i = 0; i < embedding.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(embedding.get(i));
        }
        sb.append(']');
        return sb.toString();
    }

    private Map<String, Object> montarPayloadGenerateContent(
            String systemInstruction,
            String prompt,
            byte[] mediaBytes,
            String mimeType,
            String fileUri,
            String fileMimeType,
            Map<String, Object> responseSchema) {
        Map<String, Object> payload = new LinkedHashMap<>();

        if (systemInstruction != null && !systemInstruction.isBlank()) {
            payload.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction.trim()))
            ));
        }

        List<Map<String, Object>> parts = new ArrayList<>();
        if (fileUri != null && !fileUri.isBlank()) {
            Map<String, Object> fileData = new LinkedHashMap<>();
            fileData.put("mime_type", fileMimeType.trim());
            fileData.put("file_uri", fileUri.trim());
            parts.add(Map.of("file_data", fileData));
        }
        if (mediaBytes != null && mediaBytes.length > 0) {
            String base64 = Base64.getEncoder().encodeToString(mediaBytes);
            Map<String, Object> inlineData = new LinkedHashMap<>();
            inlineData.put("mimeType", mimeType.trim());
            inlineData.put("data", base64);
            parts.add(Map.of("inlineData", inlineData));
        }
        parts.add(Map.of("text", prompt.trim()));

        payload.put("contents", List.of(Map.of(
                "role", "user",
                "parts", parts
        )));

        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("responseMimeType", MediaType.APPLICATION_JSON_VALUE);
        if (responseSchema != null && !responseSchema.isEmpty()) {
            generationConfig.put("responseSchema", responseSchema);
        }
        payload.put("generationConfig", generationConfig);

        return payload;
    }

    private String extrairTextoRespostaGenerateContent(JsonNode root) {
        if (root == null) {
            throw new BusinessException("A Gemini API retornou resposta vazia.");
        }

        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new BusinessException("A Gemini API não retornou candidatos válidos para a solicitação.");
        }

        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            throw new BusinessException("A Gemini API não retornou conteúdo textual na resposta.");
        }

        StringBuilder acumulado = new StringBuilder();
        for (JsonNode part : parts) {
            if (part.hasNonNull("text")) {
                acumulado.append(part.get("text").asText());
            }
        }

        String textoLimpo = limparBlocosMarkdownJson(acumulado.toString());
        if (textoLimpo.isBlank()) {
            throw new BusinessException("O conteúdo JSON retornado pela Gemini API está vazio.");
        }
        return textoLimpo;
    }

    private List<Double> extrairVetorEmbedding(JsonNode root) {
        if (root == null) {
            throw new BusinessException("A Gemini API retornou resposta vazia ao gerar embedding.");
        }

        JsonNode valuesNode = root.path("embedding").path("values");
        if (!valuesNode.isArray() || valuesNode.isEmpty()) {
            throw new BusinessException("A Gemini API não retornou o vetor 'embedding.values'.");
        }

        List<Double> vetor = new ArrayList<>(valuesNode.size());
        for (JsonNode valor : valuesNode) {
            if (!valor.isNumber()) {
                throw new BusinessException("Valor não numérico encontrado no vetor de embedding.");
            }
            vetor.add(valor.asDouble());
        }

        if (vetor.size() != embeddingDimensions) {
            throw new BusinessException(
                    "Dimensão de embedding divergente: esperado " + embeddingDimensions
                            + ", recebido " + vetor.size() + ".");
        }
        return List.copyOf(vetor);
    }

    private Retry criarPoliticaRetry(String operacao) {
        return Retry.backoff(2, Duration.ofSeconds(1))
                .maxBackoff(Duration.ofSeconds(4))
                .filter(this::ehErroTransitorio)
                .doBeforeRetry(signal -> log.warn(
                        "Tentando novamente chamada Gemini {} (tentativa {}): {}",
                        operacao, signal.totalRetries() + 1, signal.failure().getMessage()));
    }

    private boolean ehErroTransitorio(Throwable throwable) {
        if (throwable instanceof WebClientRequestException) {
            return true;
        }
        if (throwable instanceof WebClientResponseException responseEx) {
            int status = responseEx.getStatusCode().value();
            return status == 429 || status == 500 || status == 502 || status == 503 || status == 504;
        }
        return false;
    }

    private String montarEndpoint(String modelo, String acao) {
        String cleanBase = baseUrl.trim().replaceAll("/+$", "");
        String cleanModel = modelo.trim().replaceFirst("^models/", "");
        return cleanBase + "/models/" + cleanModel + ":" + acao;
    }

    private Throwable traduzirErroGemini(Throwable throwable, String fullUrl) {
        if (throwable instanceof BusinessException) {
            return throwable;
        }
        WebClientResponseException responseEx = null;
        if (throwable instanceof WebClientResponseException direct) {
            responseEx = direct;
        } else if (throwable.getCause() instanceof WebClientResponseException nested) {
            responseEx = nested;
        }

        if (responseEx != null) {
            int status = responseEx.getStatusCode().value();
            String responseBody = responseEx.getResponseBodyAsString();
            log.error("Gemini HTTP {} em {}: {}", status, fullUrl, responseBody);
            return new BusinessException(ERRO_AMIGAVEL_LEITURA);
        }
        log.error("Falha de comunicação com a Gemini API em {}: {}", fullUrl, throwable.getMessage());
        return new BusinessException(ERRO_AMIGAVEL_LEITURA);
    }

    private BusinessException erroApiKeyAusente() {
        log.error("Integração Gemini indisponível: configure a variável de ambiente GEMINI_API_KEY no servidor.");
        return new BusinessException(
                "O assistente de leitura automática está temporariamente indisponível. Tente novamente em instantes.");
    }

    private String limparBlocosMarkdownJson(String texto) {
        String resultado = texto != null ? texto.trim() : "";
        if (resultado.isEmpty()) {
            return "";
        }
        int inicioBloco = resultado.indexOf("```");
        if (inicioBloco >= 0) {
            int fimLinhaAbertura = resultado.indexOf('\n', inicioBloco);
            int inicioConteudo = fimLinhaAbertura >= 0 ? fimLinhaAbertura + 1 : inicioBloco + 3;
            int fimBloco = resultado.indexOf("```", inicioConteudo);
            if (fimBloco > inicioConteudo) {
                resultado = resultado.substring(inicioConteudo, fimBloco).trim();
            } else {
                resultado = resultado.substring(inicioConteudo).trim();
            }
        }
        if (!resultado.startsWith("{") && !resultado.startsWith("[")) {
            int primeiraChave = resultado.indexOf('{');
            int ultimaChave = resultado.lastIndexOf('}');
            if (primeiraChave >= 0 && ultimaChave > primeiraChave) {
                resultado = resultado.substring(primeiraChave, ultimaChave + 1).trim();
            }
        }
        return resultado;
    }

    private String normalizarBaseUrl(String url) {
        if (url == null || url.isBlank()) {
            return DEFAULT_BASE_URL;
        }
        String limpa = TRAILING_SLASHES_PATTERN.matcher(url.trim()).replaceAll("");
        if ("https://generativelanguage.googleapis.com".equalsIgnoreCase(limpa)) {
            return limpa + "/v1beta";
        }
        return limpa;
    }

    private String resolverUrlUploadFiles() {
        try {
            URI baseUri = URI.create(baseUrl);
            String host = baseUri.getHost();
            if (host == null || ALLOWED_GEMINI_HOST.equalsIgnoreCase(host)) {
                return DEFAULT_UPLOAD_FILES_URL;
            }
            String scheme = baseUri.getScheme() != null ? baseUri.getScheme() : "https";
            String authority = baseUri.getPort() > 0 ? host + ":" + baseUri.getPort() : host;
            return scheme + "://" + authority + "/upload/v1beta/files";
        } catch (IllegalArgumentException ex) {
            return DEFAULT_UPLOAD_FILES_URL;
        }
    }

    private String extrairHeaderCaseInsensitive(HttpHeaders headers, String headerName) {
        if (headers == null || headerName == null) {
            return null;
        }
        String direto = headers.getFirst(headerName);
        if (direto != null && !direto.isBlank()) {
            return direto;
        }
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(headerName)
                    && entry.getValue() != null && !entry.getValue().isEmpty()) {
                return entry.getValue().get(0);
            }
        }
        return null;
    }

    private String validarUriGeminiPermitida(String rawUrl, String contexto) {
        try {
            URI parsed = URI.create(rawUrl);
            String scheme = parsed.getScheme();
            String host = parsed.getHost();
            if (scheme == null || host == null) {
                log.error("URI inválida recebida da Gemini Files API ({}): {}", contexto, mascararQueryUrl(rawUrl));
                throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
            }

            if ("https".equalsIgnoreCase(scheme) && ALLOWED_GEMINI_HOST.equalsIgnoreCase(host)) {
                return rawUrl;
            }

            URI baseUri = URI.create(baseUrl);
            if (baseUri.getHost() != null
                    && baseUri.getHost().equalsIgnoreCase(host)
                    && baseUri.getScheme() != null
                    && baseUri.getScheme().equalsIgnoreCase(scheme)) {
                return rawUrl;
            }

            log.error("URI bloqueada fora do domínio permitido da Gemini API ({}): host={}", contexto, host);
            throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
        } catch (IllegalArgumentException ex) {
            log.error("Falha ao validar URI da Gemini Files API ({}): {}", contexto, ex.getMessage());
            throw new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
        }
    }

    private BusinessException traduzirErroUploadGemini(Throwable throwable, String etapaUrl) {
        if (throwable instanceof BusinessException businessEx) {
            return businessEx;
        }
        WebClientResponseException responseEx = null;
        if (throwable instanceof WebClientResponseException direct) {
            responseEx = direct;
        } else if (throwable.getCause() instanceof WebClientResponseException nested) {
            responseEx = nested;
        }

        if (responseEx != null) {
            int status = responseEx.getStatusCode().value();
            String responseBody = responseEx.getResponseBodyAsString();
            log.error("Gemini Files API HTTP {} em {}: {}", status, etapaUrl, responseBody);
            return new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
        }
        log.error("Falha de comunicação com a Gemini Files API em {}: {}", etapaUrl, throwable.getMessage());
        return new BusinessException(ERRO_AMIGAVEL_UPLOAD_ARQUIVO);
    }

    private String sanitizarDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return "material-manual.pdf";
        }
        String limpo = displayName
                .replaceAll("[\\p{Cntrl}]", " ")
                .trim();
        if (limpo.isEmpty()) {
            return "material-manual.pdf";
        }
        return limpo.length() > 200 ? limpo.substring(0, 200) : limpo;
    }

    private String mascararQueryUrl(String url) {
        if (url == null) {
            return "";
        }
        int queryIdx = url.indexOf('?');
        return queryIdx >= 0 ? url.substring(0, queryIdx) + "?<redacted>" : url;
    }

    private String sanitizarNomeModelo(String modelo, String padrao) {
        if (modelo == null || modelo.isBlank()) {
            return padrao;
        }
        String limpo = modelo.trim().replaceFirst("^models/", "");
        return limpo.isBlank() ? padrao : limpo;
    }
}
