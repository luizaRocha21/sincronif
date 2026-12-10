package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    private static final int MAX_BUFFER_BYTES = 20 * 1024 * 1024;
    private static final String HEADER_API_KEY = "x-goog-api-key";
    private static final String USER_AGENT_VALUE = "aistudio-build";

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String generateModel;
    private final String embeddingModel;
    private final int embeddingDimensions;
    private final Duration timeout;

    public GeminiWebClient(
            WebClient.Builder webClientBuilder,
            ObjectMapper objectMapper,
            @Value("${app.clients.gemini.base-url}") String baseUrl,
            @Value("${app.clients.gemini.api-key:}") String apiKey,
            @Value("${app.clients.gemini.generate-model:gemini-4-hydrogen}") String generateModel,
            @Value("${app.clients.gemini.embedding-model:gemini-embedding-2}") String embeddingModel,
            @Value("${app.clients.gemini.embedding-dimensions:768}") int embeddingDimensions,
            @Value("${app.clients.gemini.timeout-seconds:60}") long timeoutSeconds) {
        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(MAX_BUFFER_BYTES))
                .build();

        this.webClient = webClientBuilder.clone()
                .baseUrl(normalizarBaseUrl(baseUrl))
                .exchangeStrategies(strategies)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT_VALUE)
                .build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.generateModel = sanitizarNomeModelo(generateModel, "gemini-4-hydrogen");
        this.embeddingModel = sanitizarNomeModelo(embeddingModel, "gemini-embedding-2");
        this.embeddingDimensions = embeddingDimensions > 0 ? embeddingDimensions : 768;
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 60);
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
                systemInstruction, prompt, mediaBytes, mimeType, responseSchema);

        return webClient.post()
                .uri("/models/{model}:generateContent", generateModel)
                .header(HEADER_API_KEY, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .retryWhen(criarPoliticaRetry("generateContent"))
                .map(this::extrairTextoRespostaGenerateContent)
                .onErrorMap(this::traduzirErroGemini);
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

        return webClient.post()
                .uri("/models/{model}:embedContent", embeddingModel)
                .header(HEADER_API_KEY, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .retryWhen(criarPoliticaRetry("embedContent"))
                .map(this::extrairVetorEmbedding)
                .onErrorMap(this::traduzirErroGemini);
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
            Map<String, Object> responseSchema) {
        Map<String, Object> payload = new LinkedHashMap<>();

        if (systemInstruction != null && !systemInstruction.isBlank()) {
            payload.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction.trim()))
            ));
        }

        List<Map<String, Object>> parts = new ArrayList<>();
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

    private Throwable traduzirErroGemini(Throwable throwable) {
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
            HttpStatusCode status = responseEx.getStatusCode();
            log.error("Erro HTTP {} na Gemini API: {}", status.value(), responseEx.getStatusText());
            if (status.value() == 401 || status.value() == 403) {
                return new BusinessException(
                        "Falha de autenticação na Gemini API: verifique a variável de ambiente GEMINI_API_KEY.");
            }
            if (status.value() == 404) {
                return new BusinessException(
                        "Modelo Gemini configurado não foi encontrado na API (" + generateModel + " / " + embeddingModel + ").");
            }
            if (status.value() == 429) {
                return new BusinessException(
                        "Limite de cota da Gemini API atingido temporariamente. Tente novamente em instantes.");
            }
            return new BusinessException(
                    "Erro na comunicação com a Gemini API (HTTP " + status.value() + ").");
        }
        log.error("Falha de comunicação com a Gemini API: {}", throwable.getMessage());
        return new BusinessException("Não foi possível concluir a chamada à Gemini API no momento.");
    }

    private BusinessException erroApiKeyAusente() {
        log.error("Integração Gemini indisponível: configure a variável de ambiente GEMINI_API_KEY no servidor.");
        return new BusinessException(
                "O assistente de leitura automática está temporariamente indisponível. Tente novamente em instantes.");
    }

    private String limparBlocosMarkdownJson(String texto) {
        String resultado = texto != null ? texto.trim() : "";
        if (resultado.startsWith("```")) {
            int primeiraQuebra = resultado.indexOf('\n');
            if (primeiraQuebra > 0) {
                resultado = resultado.substring(primeiraQuebra + 1);
            }
            if (resultado.endsWith("```")) {
                resultado = resultado.substring(0, resultado.length() - 3);
            }
        }
        return resultado.trim();
    }

    private String normalizarBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "https://generativelanguage.googleapis.com/v1beta";
        }
        String limpa = baseUrl.trim();
        return limpa.endsWith("/") ? limpa.substring(0, limpa.length() - 1) : limpa;
    }

    private String sanitizarNomeModelo(String modelo, String padrao) {
        if (modelo == null || modelo.isBlank()) {
            return padrao;
        }
        String limpo = modelo.trim();
        if (limpo.startsWith("models/")) {
            limpo = limpo.substring("models/".length());
        }
        return limpo.isBlank() ? padrao : limpo;
    }
}
