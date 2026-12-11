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
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Cliente HTTP baseado em Spring WebClient para sincronização das turmas, atividades,
 * submissões do estudante e materiais de apoio no Google Classroom (v1),
 * utilizando {@code Authorization: Bearer <accessToken>} por requisição (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class GoogleClassroomWebClient {

    public static final String STATUS_ENTREGUE = "ENTREGUE";
    public static final String STATUS_PENDENTE = "PENDENTE";

    private static final String DEFAULT_BASE_URL = "https://classroom.googleapis.com/v1";
    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");
    private static final int MAX_BUFFER_BYTES = 10 * 1024 * 1024;
    private static final int MAX_ACCESS_TOKEN_LENGTH = 4096;
    private static final Pattern TRAILING_SLASHES_PATTERN = Pattern.compile("/+$");
    private static final Pattern COURSE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,120}$");

    private static final String MSG_CONEXAO_AUSENTE =
            "Não foi possível conectar ao Google Classroom. Conecte sua conta novamente e tente outra vez.";
    private static final String MSG_PERMISSAO_EXPIRADA =
            "Sua conexão com o Google Classroom expirou ou não possui permissão de acesso. Conecte sua conta novamente.";
    private static final String MSG_RECURSO_NAO_ENCONTRADO =
            "Não encontramos os dados solicitados no Google Classroom. Tente atualizar novamente em instantes.";
    private static final String MSG_INDISPONIVEL =
            "Não foi possível atualizar suas matérias do Google Classroom agora. Tente novamente em instantes.";

    private final WebClient webClient;
    private final String baseUrl;
    private final Duration timeout;

    public GoogleClassroomWebClient(
            WebClient.Builder webClientBuilder,
            @Value("${app.clients.classroom.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl,
            @Value("${app.clients.classroom.timeout-seconds:20}") long timeoutSeconds) {
        this.baseUrl = normalizarBaseUrl(baseUrl);
        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(MAX_BUFFER_BYTES))
                .build();
        this.webClient = webClientBuilder.clone()
                .exchangeStrategies(strategies)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 20);
    }

    /**
     * Lista as turmas ativas em que o usuário autenticado participa como estudante no Google Classroom.
     * Endpoint: {@code GET /courses?courseStates=ACTIVE&studentId=me&pageSize=50}
     *
     * @param accessToken Credencial de acesso Google enviada pelo cliente autenticado.
     * @return Lista de turmas ativas retornadas pelo Google Classroom.
     */
    public List<CourseItem> listarTurmasAtivas(String accessToken) {
        String tokenLimpo = validarAccessToken(accessToken);
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/courses")
                .queryParam("courseStates", "ACTIVE")
                .queryParam("studentId", "me")
                .queryParam("pageSize", 50)
                .build()
                .toUri();

        JsonNode root = executarGet(uri, tokenLimpo, false);
        return mapearTurmas(root);
    }

    /**
     * Lista as atividades avaliativas ({@code courseWork}) de uma turma do Google Classroom.
     * Endpoint: {@code GET /courses/{courseId}/courseWork?pageSize=100}
     *
     * @param accessToken Credencial de acesso Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @return Lista de atividades da turma.
     */
    public List<CourseWorkItem> listarAtividades(String accessToken, String courseId) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/courses/{courseId}/courseWork")
                .queryParam("pageSize", 100)
                .buildAndExpand(courseIdLimpo)
                .toUri();

        JsonNode root = executarGet(uri, tokenLimpo, false);
        return mapearAtividades(root);
    }

    /**
     * Lista as submissões do estudante autenticado para todas as atividades de uma turma.
     * Endpoint: {@code GET /courses/{courseId}/courseWork/-/studentSubmissions?userId=me&pageSize=100}
     *
     * @param accessToken Credencial de acesso Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @return Lista de submissões do estudante já mapeadas para {@code ENTREGUE} ou {@code PENDENTE}.
     */
    public List<StudentSubmissionItem> listarSubmissoesAluno(String accessToken, String courseId) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/courses/{courseId}/courseWork/-/studentSubmissions")
                .queryParam("userId", "me")
                .queryParam("pageSize", 100)
                .buildAndExpand(courseIdLimpo)
                .toUri();

        JsonNode root = executarGet(uri, tokenLimpo, false);
        return mapearSubmissoes(root);
    }

    /**
     * Lista os materiais de apoio ({@code courseWorkMaterials}) de uma turma do Google Classroom.
     * Endpoint: {@code GET /courses/{courseId}/courseWorkMaterials?pageSize=50}
     * Trata respostas HTTP 403 e 404 de forma resiliente, retornando lista vazia sem interromper
     * a sincronização das demais informações.
     *
     * @param accessToken Credencial de acesso Google.
     * @param courseId Identificador da turma no Google Classroom.
     * @return Lista de materiais de apoio ou lista vazia em caso de 403/404.
     */
    public List<CourseWorkMaterialItem> listarMateriais(String accessToken, String courseId) {
        String tokenLimpo = validarAccessToken(accessToken);
        String courseIdLimpo = validarCourseId(courseId);
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/courses/{courseId}/courseWorkMaterials")
                .queryParam("pageSize", 50)
                .buildAndExpand(courseIdLimpo)
                .toUri();

        JsonNode root = executarGet(uri, tokenLimpo, true);
        if (root == null) {
            return List.of();
        }
        return mapearMateriais(root);
    }

    /**
     * Converte os objetos {@code dueDate} ({@code year}, {@code month}, {@code day}) e
     * {@code dueTime} ({@code hours}, {@code minutes}) do Google Classroom em {@link OffsetDateTime}
     * no fuso {@code America/Bahia}. Quando {@code dueTime} vier nulo ou vazio, assume {@code 23:59}
     * em {@code America/Bahia}.
     *
     * @param dueDateNode Nó JSON {@code dueDate}.
     * @param dueTimeNode Nó JSON {@code dueTime} (opcional).
     * @return {@link OffsetDateTime} correspondente ou {@code null} quando {@code dueDate} estiver ausente.
     */
    public OffsetDateTime converterDataEntrega(JsonNode dueDateNode, JsonNode dueTimeNode) {
        if (dueDateNode == null || !dueDateNode.isObject()
                || !dueDateNode.hasNonNull("year")
                || !dueDateNode.hasNonNull("month")
                || !dueDateNode.hasNonNull("day")) {
            return null;
        }
        try {
            int ano = dueDateNode.get("year").asInt();
            int mes = dueDateNode.get("month").asInt();
            int dia = dueDateNode.get("day").asInt();
            LocalDate data = LocalDate.of(ano, mes, dia);

            boolean temHorario = dueTimeNode != null
                    && dueTimeNode.isObject()
                    && (dueTimeNode.hasNonNull("hours")
                    || dueTimeNode.hasNonNull("minutes")
                    || dueTimeNode.hasNonNull("seconds"));

            if (!temHorario) {
                return ZonedDateTime.of(data, LocalTime.of(23, 59), ZONA_BAHIA).toOffsetDateTime();
            }

            int hora = dueTimeNode.hasNonNull("hours") ? dueTimeNode.get("hours").asInt() : 0;
            int minuto = dueTimeNode.hasNonNull("minutes") ? dueTimeNode.get("minutes").asInt() : 0;
            int segundo = dueTimeNode.hasNonNull("seconds") ? dueTimeNode.get("seconds").asInt() : 0;
            return OffsetDateTime.of(data, LocalTime.of(hora, minuto, segundo), ZoneOffset.UTC)
                    .atZoneSameInstant(ZONA_BAHIA)
                    .toOffsetDateTime();
        } catch (DateTimeException ex) {
            log.warn("Data de entrega inválida ignorada na resposta do Google Classroom: {}", ex.getMessage());
            return null;
        }
    }

    /**
     * Mapeia o estado de submissão retornado pelo Google Classroom para o padrão do SincronIF:
     * {@code ENTREGUE} ({@code TURNED_IN} ou {@code RETURNED}) e {@code PENDENTE}
     * ({@code NEW}, {@code CREATED}, {@code RECLAIMED_BY_STUDENT} ou ausente).
     *
     * @param submissionState Estado bruto retornado pelo Google Classroom.
     * @return {@code ENTREGUE} ou {@code PENDENTE}.
     */
    public String mapearStatusEntrega(String submissionState) {
        if (submissionState == null || submissionState.isBlank()) {
            return STATUS_PENDENTE;
        }
        String normalizado = submissionState.trim().toUpperCase(Locale.ROOT);
        if ("TURNED_IN".equals(normalizado) || "RETURNED".equals(normalizado)) {
            return STATUS_ENTREGUE;
        }
        return STATUS_PENDENTE;
    }

    private JsonNode executarGet(URI uri, String tokenLimpo, boolean tolerarForbiddenENotFound) {
        try {
            return webClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLimpo)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .timeout(timeout)
                    .block();
        } catch (WebClientResponseException responseEx) {
            int status = responseEx.getStatusCode().value();
            String corpo = resumirCorpoErro(responseEx.getResponseBodyAsString());
            if (tolerarForbiddenENotFound && (status == 403 || status == 404)) {
                log.warn("Consulta opcional de materiais no Google Classroom retornou HTTP {} para {} (seguindo sincronização): {}",
                        status, uri, corpo);
                return null;
            }
            log.error("Erro HTTP {} ao consultar Google Classroom ({}): {}", status, uri, corpo);
            throw traduzirErroHttp(status);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Falha de comunicação ao consultar Google Classroom ({}): {}", uri, ex.getMessage(), ex);
            throw new BusinessException(MSG_INDISPONIVEL);
        }
    }

    private BusinessException traduzirErroHttp(int status) {
        if (status == 401 || status == 403) {
            return new BusinessException(MSG_PERMISSAO_EXPIRADA);
        }
        if (status == 404) {
            return new BusinessException(MSG_RECURSO_NAO_ENCONTRADO);
        }
        return new BusinessException(MSG_INDISPONIVEL);
    }

    private List<CourseItem> mapearTurmas(JsonNode root) {
        List<CourseItem> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("courses") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                String id = textoOuNulo(item, "id");
                if (id == null || id.isBlank()) {
                    continue;
                }
                String descricao = textoOuNulo(item, "description");
                if (descricao == null || descricao.isBlank()) {
                    descricao = textoOuNulo(item, "descriptionHeading");
                }
                resultado.add(new CourseItem(
                        id.trim(),
                        textoOuNulo(item, "name"),
                        textoOuNulo(item, "section"),
                        textoOuNulo(item, "room"),
                        descricao,
                        sanitizarUrlSegura(textoOuNulo(item, "alternateLink")),
                        textoOuNulo(item, "courseState")
                ));
            }
        }
        return resultado;
    }

    private List<CourseWorkItem> mapearAtividades(JsonNode root) {
        List<CourseWorkItem> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("courseWork") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                String id = textoOuNulo(item, "id");
                if (id == null || id.isBlank()) {
                    continue;
                }
                resultado.add(new CourseWorkItem(
                        id.trim(),
                        textoOuNulo(item, "courseId"),
                        textoOuNulo(item, "title"),
                        textoOuNulo(item, "description"),
                        textoOuNulo(item, "workType"),
                        converterDataEntrega(item.path("dueDate"), item.path("dueTime")),
                        decimalOuNulo(item, "maxPoints"),
                        sanitizarUrlSegura(textoOuNulo(item, "alternateLink")),
                        parseOffsetDateTimeOpcional(textoOuNulo(item, "updateTime"))
                ));
            }
        }
        return resultado;
    }

    private List<StudentSubmissionItem> mapearSubmissoes(JsonNode root) {
        List<StudentSubmissionItem> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("studentSubmissions") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                String courseWorkId = textoOuNulo(item, "courseWorkId");
                if (courseWorkId == null || courseWorkId.isBlank()) {
                    continue;
                }
                String state = textoOuNulo(item, "state");
                resultado.add(new StudentSubmissionItem(
                        textoOuNulo(item, "id"),
                        courseWorkId.trim(),
                        state,
                        mapearStatusEntrega(state),
                        parseOffsetDateTimeOpcional(textoOuNulo(item, "updateTime"))
                ));
            }
        }
        return resultado;
    }

    private List<CourseWorkMaterialItem> mapearMateriais(JsonNode root) {
        List<CourseWorkMaterialItem> resultado = new ArrayList<>();
        JsonNode array = root != null ? root.path("courseWorkMaterial") : null;
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                String id = textoOuNulo(item, "id");
                if (id == null || id.isBlank()) {
                    continue;
                }
                resultado.add(new CourseWorkMaterialItem(
                        id.trim(),
                        textoOuNulo(item, "courseId"),
                        textoOuNulo(item, "title"),
                        textoOuNulo(item, "description"),
                        sanitizarUrlSegura(textoOuNulo(item, "alternateLink")),
                        parseOffsetDateTimeOpcional(textoOuNulo(item, "updateTime"))
                ));
            }
        }
        return resultado;
    }

    private String validarAccessToken(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BusinessException(MSG_CONEXAO_AUSENTE);
        }
        String limpo = accessToken.trim();
        if (limpo.regionMatches(true, 0, "Bearer ", 0, 7)) {
            limpo = limpo.substring(7).trim();
        }
        if (limpo.isBlank()
                || limpo.length() > MAX_ACCESS_TOKEN_LENGTH
                || limpo.indexOf('\r') >= 0
                || limpo.indexOf('\n') >= 0) {
            throw new BusinessException(MSG_CONEXAO_AUSENTE);
        }
        return limpo;
    }

    private String validarCourseId(String courseId) {
        if (courseId == null || !COURSE_ID_PATTERN.matcher(courseId.trim()).matches()) {
            throw new BusinessException("Não foi possível identificar a matéria selecionada no Google Classroom.");
        }
        return courseId.trim();
    }

    private String normalizarBaseUrl(String rawBaseUrl) {
        if (rawBaseUrl == null || rawBaseUrl.isBlank()) {
            return DEFAULT_BASE_URL;
        }
        String limpa = TRAILING_SLASHES_PATTERN.matcher(rawBaseUrl.trim()).replaceAll("");
        return limpa.isBlank() ? DEFAULT_BASE_URL : limpa;
    }

    private String textoOuNulo(JsonNode node, String campo) {
        if (node == null || !node.hasNonNull(campo)) {
            return null;
        }
        String valor = node.get(campo).asText();
        return valor != null && !valor.isBlank() ? valor.trim() : null;
    }

    private BigDecimal decimalOuNulo(JsonNode node, String campo) {
        if (node == null || !node.hasNonNull(campo)) {
            return null;
        }
        JsonNode valorNode = node.get(campo);
        if (valorNode.isNumber()) {
            return valorNode.decimalValue();
        }
        try {
            return new BigDecimal(valorNode.asText().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private OffsetDateTime parseOffsetDateTimeOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(valor.trim()).atZoneSameInstant(ZONA_BAHIA).toOffsetDateTime();
        } catch (DateTimeException ex) {
            return null;
        }
    }

    private String sanitizarUrlSegura(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String limpa = url.trim();
        try {
            URI uri = URI.create(limpa);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if ("https".equals(scheme) || "http".equals(scheme)) {
                return limpa;
            }
            return null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String resumirCorpoErro(String corpo) {
        if (corpo == null || corpo.isBlank()) {
            return "(corpo vazio)";
        }
        String compacto = corpo.replaceAll("\\s+", " ").trim();
        return compacto.length() > 800 ? compacto.substring(0, 800) + "..." : compacto;
    }

    /**
     * Representação imutável de uma turma ativa retornada pelo Google Classroom.
     */
    public record CourseItem(
            String googleCourseId,
            String nome,
            String secao,
            String sala,
            String descricao,
            String linkClassroom,
            String estado
    ) {
    }

    /**
     * Representação imutável de uma atividade ({@code courseWork}) retornada pelo Google Classroom.
     */
    public record CourseWorkItem(
            String googleCourseworkId,
            String googleCourseId,
            String titulo,
            String descricao,
            String tipo,
            OffsetDateTime dataEntrega,
            BigDecimal pontuacaoMaxima,
            String linkClassroom,
            OffsetDateTime atualizadoEm
    ) {
    }

    /**
     * Representação imutável de uma submissão do estudante no Google Classroom.
     */
    public record StudentSubmissionItem(
            String submissionId,
            String googleCourseworkId,
            String estadoBruto,
            String statusEntrega,
            OffsetDateTime atualizadoEm
    ) {
    }

    /**
     * Representação imutável de um material de apoio ({@code courseWorkMaterial}) no Google Classroom.
     */
    public record CourseWorkMaterialItem(
            String googleMaterialId,
            String googleCourseId,
            String titulo,
            String descricao,
            String linkClassroom,
            OffsetDateTime atualizadoEm
    ) {
    }
}
