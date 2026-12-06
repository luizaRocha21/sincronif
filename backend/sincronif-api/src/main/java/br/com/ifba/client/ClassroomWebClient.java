package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Cliente HTTP reativo baseado em Spring WebClient para integração com a Google Classroom API
 * (turmas, atividades, avisos e materiais de apoio), utilizando token OAuth Bearer repassado
 * por requisição (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class ClassroomWebClient {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Pattern COURSE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,120}$");

    private final WebClient webClient;
    private final Duration timeout;

    public ClassroomWebClient(
            WebClient.Builder webClientBuilder,
            @Value("${app.clients.classroom.base-url}") String baseUrl,
            @Value("${app.clients.classroom.timeout-seconds:20}") long timeoutSeconds) {
        this.webClient = webClientBuilder.clone()
                .baseUrl(normalizarBaseUrl(baseUrl))
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 20);
    }

    /**
     * Lista turmas visíveis ao usuário autenticado no Google Classroom.
     *
     * @param accessToken Token OAuth 2.0 Bearer do usuário Google.
     * @param courseStates Filtro opcional de estado (ex.: {@code ACTIVE}).
     * @param pageSize Quantidade máxima de itens por página (1 a 100).
     * @return {@link Mono} com lista de turmas {@link ClassroomCourseDto}.
     */
    public Mono<List<ClassroomCourseDto>> listarCursos(
            String accessToken,
            String courseStates,
            Integer pageSize) {
        String tokenLimpo = validarAccessToken(accessToken);
        int limite = normalizarPageSize(pageSize);

        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/courses")
                        .queryParam("pageSize", limite)
                        .queryParamIfPresent("courseStates",
                                Optional.ofNullable(courseStates).filter(s -> !s.isBlank()))
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLimpo)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(this::mapearListaCursos)
                .onErrorMap(this::traduzirErroClassroom);
    }

    /**
     * Busca os metadados de uma turma específica pelo {@code courseId} no Google Classroom.
     *
     * @param accessToken Token OAuth 2.0 Bearer do usuário Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @return {@link Mono} com {@link ClassroomCourseDto}.
     */
    public Mono<ClassroomCourseDto> buscarCursoPorId(String accessToken, String courseId) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);

        return webClient.get()
                .uri("/courses/{courseId}", courseIdLimpo)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLimpo)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(this::mapearCurso)
                .onErrorMap(this::traduzirErroClassroom);
    }

    /**
     * Lista atividades avaliativas ({@code courseWork}) publicadas em uma turma do Google Classroom.
     *
     * @param accessToken Token OAuth 2.0 Bearer do usuário Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @param pageSize Quantidade máxima de atividades (1 a 100).
     * @return {@link Mono} com lista de {@link ClassroomCourseWorkDto}.
     */
    public Mono<List<ClassroomCourseWorkDto>> listarAtividades(
            String accessToken,
            String courseId,
            Integer pageSize) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);
        int limite = normalizarPageSize(pageSize);

        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/courses/{courseId}/courseWork")
                        .queryParam("pageSize", limite)
                        .build(courseIdLimpo))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLimpo)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(this::mapearListaAtividades)
                .onErrorMap(this::traduzirErroClassroom);
    }

    /**
     * Lista avisos do mural ({@code announcements}) de uma turma do Google Classroom.
     *
     * @param accessToken Token OAuth 2.0 Bearer do usuário Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @param pageSize Quantidade máxima de avisos (1 a 100).
     * @return {@link Mono} com lista de {@link ClassroomAnnouncementDto}.
     */
    public Mono<List<ClassroomAnnouncementDto>> listarAvisos(
            String accessToken,
            String courseId,
            Integer pageSize) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);
        int limite = normalizarPageSize(pageSize);

        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/courses/{courseId}/announcements")
                        .queryParam("pageSize", limite)
                        .build(courseIdLimpo))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLimpo)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(this::mapearListaAvisos)
                .onErrorMap(this::traduzirErroClassroom);
    }

    /**
     * Lista materiais de apoio ({@code courseWorkMaterials}) publicados em uma turma do Google Classroom.
     *
     * @param accessToken Token OAuth 2.0 Bearer do usuário Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @param pageSize Quantidade máxima de materiais (1 a 100).
     * @return {@link Mono} com lista de {@link ClassroomMaterialDto}.
     */
    public Mono<List<ClassroomMaterialDto>> listarMateriais(
            String accessToken,
            String courseId,
            Integer pageSize) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);
        int limite = normalizarPageSize(pageSize);

        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/courses/{courseId}/courseWorkMaterials")
                        .queryParam("pageSize", limite)
                        .build(courseIdLimpo))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLimpo)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(timeout)
                .map(this::mapearListaMateriais)
                .onErrorMap(this::traduzirErroClassroom);
    }

    private List<ClassroomCourseDto> mapearListaCursos(JsonNode root) {
        List<ClassroomCourseDto> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("courses") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                resultado.add(mapearCurso(item));
            }
        }
        return resultado;
    }

    private ClassroomCourseDto mapearCurso(JsonNode node) {
        return new ClassroomCourseDto(
                textoOuNulo(node, "id"),
                textoOuNulo(node, "name"),
                textoOuNulo(node, "section"),
                textoOuNulo(node, "descriptionHeading"),
                textoOuNulo(node, "room"),
                textoOuNulo(node, "courseState"),
                textoOuNulo(node, "alternateLink")
        );
    }

    private List<ClassroomCourseWorkDto> mapearListaAtividades(JsonNode root) {
        List<ClassroomCourseWorkDto> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("courseWork") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                resultado.add(new ClassroomCourseWorkDto(
                        textoOuNulo(item, "id"),
                        textoOuNulo(item, "courseId"),
                        textoOuNulo(item, "title"),
                        textoOuNulo(item, "description"),
                        textoOuNulo(item, "state"),
                        textoOuNulo(item, "workType"),
                        textoOuNulo(item, "alternateLink"),
                        textoOuNulo(item, "creationTime"),
                        textoOuNulo(item, "updateTime"),
                        extrairDataEntregaIso(item),
                        extrairLinksMateriais(item.path("materials"))
                ));
            }
        }
        return resultado;
    }

    private List<ClassroomAnnouncementDto> mapearListaAvisos(JsonNode root) {
        List<ClassroomAnnouncementDto> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("announcements") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                resultado.add(new ClassroomAnnouncementDto(
                        textoOuNulo(item, "id"),
                        textoOuNulo(item, "courseId"),
                        textoOuNulo(item, "text"),
                        textoOuNulo(item, "state"),
                        textoOuNulo(item, "alternateLink"),
                        textoOuNulo(item, "creationTime"),
                        textoOuNulo(item, "updateTime"),
                        extrairLinksMateriais(item.path("materials"))
                ));
            }
        }
        return resultado;
    }

    private List<ClassroomMaterialDto> mapearListaMateriais(JsonNode root) {
        List<ClassroomMaterialDto> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("courseWorkMaterial") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                resultado.add(new ClassroomMaterialDto(
                        textoOuNulo(item, "id"),
                        textoOuNulo(item, "courseId"),
                        textoOuNulo(item, "title"),
                        textoOuNulo(item, "description"),
                        textoOuNulo(item, "state"),
                        textoOuNulo(item, "alternateLink"),
                        textoOuNulo(item, "creationTime"),
                        textoOuNulo(item, "updateTime"),
                        extrairLinksMateriais(item.path("materials"))
                ));
            }
        }
        return resultado;
    }

    private String extrairDataEntregaIso(JsonNode item) {
        JsonNode dueDate = item.path("dueDate");
        if (!dueDate.isObject() || !dueDate.hasNonNull("year")
                || !dueDate.hasNonNull("month") || !dueDate.hasNonNull("day")) {
            return null;
        }
        int ano = dueDate.get("year").asInt();
        int mes = dueDate.get("month").asInt();
        int dia = dueDate.get("day").asInt();
        String data = String.format("%04d-%02d-%02d", ano, mes, dia);

        JsonNode dueTime = item.path("dueTime");
        if (dueTime.isObject() && dueTime.hasNonNull("hours")) {
            int hora = dueTime.get("hours").asInt();
            int minuto = dueTime.hasNonNull("minutes") ? dueTime.get("minutes").asInt() : 0;
            return String.format("%sT%02d:%02d:00Z", data, hora, minuto);
        }
        return data;
    }

    private List<String> extrairLinksMateriais(JsonNode materialsNode) {
        List<String> links = new ArrayList<>();
        if (materialsNode == null || !materialsNode.isArray()) {
            return links;
        }
        for (JsonNode mat : materialsNode) {
            adicionarSePresente(links, mat.path("driveFile").path("driveFile").path("alternateLink"));
            adicionarSePresente(links, mat.path("link").path("url"));
            adicionarSePresente(links, mat.path("youtubeVideo").path("alternateLink"));
            adicionarSePresente(links, mat.path("form").path("formUrl"));
        }
        return links;
    }

    private void adicionarSePresente(List<String> destino, JsonNode node) {
        if (node != null && node.isTextual()) {
            String valor = node.asText().trim();
            if (!valor.isBlank()) {
                destino.add(valor);
            }
        }
    }

    private String textoOuNulo(JsonNode node, String campo) {
        if (node == null || !node.hasNonNull(campo)) {
            return null;
        }
        return node.get(campo).asText();
    }

    private String validarAccessToken(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BusinessException("Token OAuth do Google Classroom não informado.");
        }
        String limpo = accessToken.trim();
        if (limpo.startsWith("Bearer ")) {
            limpo = limpo.substring(7).trim();
        }
        if (limpo.isBlank()) {
            throw new BusinessException("Token OAuth do Google Classroom está vazio.");
        }
        return limpo;
    }

    private String validarCourseId(String courseId) {
        if (courseId == null || !COURSE_ID_PATTERN.matcher(courseId.trim()).matches()) {
            throw new BusinessException("Identificador de turma do Google Classroom inválido.");
        }
        return courseId.trim();
    }

    private int normalizarPageSize(Integer pageSize) {
        if (pageSize == null || pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private String normalizarBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "https://classroom.googleapis.com/v1";
        }
        String limpa = baseUrl.trim();
        return limpa.endsWith("/") ? limpa.substring(0, limpa.length() - 1) : limpa;
    }

    private Throwable traduzirErroClassroom(Throwable throwable) {
        if (throwable instanceof BusinessException) {
            return throwable;
        }
        if (throwable instanceof WebClientResponseException responseEx) {
            int status = responseEx.getStatusCode().value();
            log.error("Erro HTTP {} na Google Classroom API: {}", status, responseEx.getStatusText());
            if (status == 401 || status == 403) {
                return new BusinessException(
                        "Token OAuth do Google Classroom expirado ou sem escopo autorizado para leitura.");
            }
            if (status == 404) {
                return new BusinessException(
                        "Recurso ou turma não encontrada no Google Classroom.");
            }
            return new BusinessException(
                    "Erro na comunicação com a Google Classroom API (HTTP " + status + ").");
        }
        log.error("Falha de comunicação com a Google Classroom API: {}", throwable.getMessage());
        return new BusinessException("Não foi possível consultar a Google Classroom API no momento.");
    }
}
