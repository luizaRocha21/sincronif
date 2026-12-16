package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.HttpMessageWriter;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.client.reactive.MockClientHttpRequest;
import org.springframework.web.reactive.function.BodyInserter;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes unitários da integração com a Gemini Files API (protocolo resumable)
 * e envio de {@code file_data} em {@link GeminiWebClient}.
 *
 * @author Equipe SincronIF
 */
class GeminiWebClientFilesApiTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void deveExecutarUploadResumableEmDuasEtapasERetornarFileUri() {
        byte[] pdfBytes = "%PDF-1.7\nConteudo de aula".getBytes(StandardCharsets.UTF_8);
        List<ClientRequest> requisicoes = new ArrayList<>();
        AtomicInteger chamada = new AtomicInteger(0);

        ExchangeFunction exchange = request -> {
            requisicoes.add(request);
            int passo = chamada.incrementAndGet();
            if (passo == 1) {
                return Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header("X-Goog-Upload-URL",
                                "https://generativelanguage.googleapis.com/upload/v1beta/files?upload_id=sessao-123")
                        .body("")
                        .build());
            }
            String jsonFinal = """
                    {
                      "file": {
                        "name": "files/abc123",
                        "uri": "https://generativelanguage.googleapis.com/v1beta/files/abc123",
                        "mimeType": "application/pdf"
                      }
                    }
                    """;
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(jsonFinal)
                    .build());
        };

        GeminiWebClient client = criarCliente(exchange);
        String fileUri = client.uploadArquivoGemini(pdfBytes, "application/pdf", "Aula_04_Normalizacao.pdf");

        assertEquals("https://generativelanguage.googleapis.com/v1beta/files/abc123", fileUri);
        assertEquals(2, requisicoes.size());

        ClientRequest startReq = requisicoes.get(0);
        assertEquals("https://generativelanguage.googleapis.com/upload/v1beta/files", startReq.url().toString());
        assertEquals("test-api-key", startReq.headers().getFirst("x-goog-api-key"));
        assertEquals("resumable", startReq.headers().getFirst("X-Goog-Upload-Protocol"));
        assertEquals("start", startReq.headers().getFirst("X-Goog-Upload-Command"));
        assertEquals(String.valueOf(pdfBytes.length),
                startReq.headers().getFirst("X-Goog-Upload-Header-Content-Length"));
        assertEquals("application/pdf", startReq.headers().getFirst("X-Goog-Upload-Header-Content-Type"));

        ClientRequest uploadReq = requisicoes.get(1);
        assertEquals("https://generativelanguage.googleapis.com/upload/v1beta/files?upload_id=sessao-123",
                uploadReq.url().toString());
        assertEquals("0", uploadReq.headers().getFirst("X-Goog-Upload-Offset"));
        assertEquals("upload, finalize", uploadReq.headers().getFirst("X-Goog-Upload-Command"));
        assertEquals("application/pdf", uploadReq.headers().getFirst(HttpHeaders.CONTENT_TYPE));
    }

    @Test
    void deveBloquearUploadUrlForaDoDominioOficialDaGeminiApi() {
        byte[] pdfBytes = "%PDF-1.7\nConteudo".getBytes(StandardCharsets.UTF_8);

        ExchangeFunction exchange = request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header("x-goog-upload-url", "https://attacker.example.com/upload")
                .body("")
                .build());

        GeminiWebClient client = criarCliente(exchange);

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> client.uploadArquivoGemini(pdfBytes, "application/pdf", "aula.pdf")
        );

        assertEquals("Não foi possível processar este arquivo agora. Tente novamente ou envie um arquivo menor.",
                ex.getMessage());
    }

    @Test
    void deveLancarMensagemAmigavelQuandoUploadGeminiFalharComHttp500() {
        byte[] pdfBytes = "%PDF-1.7\nConteudo".getBytes(StandardCharsets.UTF_8);

        ExchangeFunction exchange = request -> Mono.just(ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("{\"error\":{\"message\":\"Internal error\"}}")
                .build());

        GeminiWebClient client = criarCliente(exchange);

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> client.uploadArquivoGemini(pdfBytes, "application/pdf", "aula.pdf")
        );

        assertEquals("Não foi possível processar este arquivo agora. Tente novamente ou envie um arquivo menor.",
                ex.getMessage());
    }

    @Test
    void deveEnviarFileDataEmGenerateContentJsonWithFileUri() throws Exception {
        List<String> corposCapturados = new ArrayList<>();

        ExchangeFunction exchange = request -> {
            MockClientHttpRequest mockReq = new MockClientHttpRequest(request.method(), request.url());
            request.body().insert(mockReq, new BodyInserter.Context() {
                @Override
                public List<HttpMessageWriter<?>> messageWriters() {
                    return ExchangeStrategies.withDefaults().messageWriters();
                }

                @Override
                public Optional<ServerHttpRequest> serverRequest() {
                    return Optional.empty();
                }

                @Override
                public Map<String, Object> hints() {
                    return Map.of();
                }
            }).block();
            String bodyStr = mockReq.getBodyAsString().block();
            corposCapturados.add(bodyStr);

            String respostaGemini = """
                    {
                      "candidates": [
                        {
                          "content": {
                            "parts": [
                              { "text": "{\\"ok\\": true}" }
                            ]
                          }
                        }
                      ]
                    }
                    """;
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(respostaGemini)
                    .build());
        };

        GeminiWebClient client = criarCliente(exchange);
        String json = client.generateContentJsonWithFileUri(
                "Instrução de sistema",
                "Gere o resumo ancorado",
                "https://generativelanguage.googleapis.com/v1beta/files/xyz789",
                "application/pdf",
                Map.of("type", "OBJECT")
        ).block();

        assertEquals("{\"ok\": true}", json);
        assertEquals(1, corposCapturados.size());

        JsonNode payload = objectMapper.readTree(corposCapturados.get(0));
        JsonNode parts = payload.path("contents").get(0).path("parts");
        assertTrue(parts.isArray());
        assertEquals("application/pdf", parts.get(0).path("file_data").path("mime_type").asText());
        assertEquals("https://generativelanguage.googleapis.com/v1beta/files/xyz789",
                parts.get(0).path("file_data").path("file_uri").asText());
        assertEquals("Gere o resumo ancorado", parts.get(1).path("text").asText());
    }

    private GeminiWebClient criarCliente(ExchangeFunction exchange) {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(exchange);
        return new GeminiWebClient(
                builder,
                objectMapper,
                "https://generativelanguage.googleapis.com/v1beta",
                "test-api-key",
                "gemini-2.5-flash",
                "gemini-embedding-001",
                768,
                90
        );
    }
}
