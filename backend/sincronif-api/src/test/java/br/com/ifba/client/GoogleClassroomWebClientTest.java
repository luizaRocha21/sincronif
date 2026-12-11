package br.com.ifba.client;

import br.com.ifba.infrastructure.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testes unitários para {@link GoogleClassroomWebClient}, validando conversão de
 * {@code dueDate}/{@code dueTime} no fuso {@code America/Bahia}, mapeamento de status
 * de submissão, resiliência em HTTP 403/404 nos materiais e mensagens amigáveis em falhas.
 *
 * @author Equipe SincronIF
 */
class GoogleClassroomWebClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Deve converter dueDate sem dueTime para 23:59 no fuso America/Bahia (-03:00)")
    void deveConverterDueDateSemDueTimePara2359AmericaBahia() throws Exception {
        GoogleClassroomWebClient client = criarClientComStub(req -> Mono.empty());
        JsonNode dueDate = objectMapper.readTree("{\"year\": 2026, \"month\": 10, \"day\": 20}");

        OffsetDateTime resultado = client.converterDataEntrega(dueDate, null);

        assertThat(resultado).isNotNull();
        assertThat(resultado.getYear()).isEqualTo(2026);
        assertThat(resultado.getMonthValue()).isEqualTo(10);
        assertThat(resultado.getDayOfMonth()).isEqualTo(20);
        assertThat(resultado.getHour()).isEqualTo(23);
        assertThat(resultado.getMinute()).isEqualTo(59);
        assertThat(resultado.getOffset()).isEqualTo(ZoneOffset.ofHours(-3));
    }

    @Test
    @DisplayName("Deve converter dueDate com dueTime em UTC para o instante equivalente em America/Bahia")
    void deveConverterDueDateComDueTimeParaAmericaBahia() throws Exception {
        GoogleClassroomWebClient client = criarClientComStub(req -> Mono.empty());
        JsonNode dueDate = objectMapper.readTree("{\"year\": 2026, \"month\": 10, \"day\": 21}");
        JsonNode dueTime = objectMapper.readTree("{\"hours\": 2, \"minutes\": 30}");

        OffsetDateTime resultado = client.converterDataEntrega(dueDate, dueTime);

        assertThat(resultado).isNotNull();
        assertThat(resultado.getYear()).isEqualTo(2026);
        assertThat(resultado.getMonthValue()).isEqualTo(10);
        assertThat(resultado.getDayOfMonth()).isEqualTo(20);
        assertThat(resultado.getHour()).isEqualTo(23);
        assertThat(resultado.getMinute()).isEqualTo(30);
        assertThat(resultado.getOffset()).isEqualTo(ZoneOffset.ofHours(-3));
    }

    @Test
    @DisplayName("Deve mapear estados de submissão para ENTREGUE e PENDENTE corretamente")
    void deveMapearEstadosSubmissaoCorretamente() {
        GoogleClassroomWebClient client = criarClientComStub(req -> Mono.empty());

        assertThat(client.mapearStatusEntrega("TURNED_IN")).isEqualTo("ENTREGUE");
        assertThat(client.mapearStatusEntrega("RETURNED")).isEqualTo("ENTREGUE");
        assertThat(client.mapearStatusEntrega("NEW")).isEqualTo("PENDENTE");
        assertThat(client.mapearStatusEntrega("CREATED")).isEqualTo("PENDENTE");
        assertThat(client.mapearStatusEntrega("RECLAIMED_BY_STUDENT")).isEqualTo("PENDENTE");
        assertThat(client.mapearStatusEntrega(null)).isEqualTo("PENDENTE");
        assertThat(client.mapearStatusEntrega("")).isEqualTo("PENDENTE");
    }

    @Test
    @DisplayName("Deve tratar HTTP 403 e 404 de forma resiliente em listarMateriais retornando lista vazia")
    void deveTratar403E404ResilientementeEmListarMateriais() {
        GoogleClassroomWebClient client403 = criarClientComStub(req -> Mono.just(
                ClientResponse.create(HttpStatus.FORBIDDEN)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"error\":{\"code\":403,\"message\":\"Permission denied\"}}")
                        .build()
        ));
        GoogleClassroomWebClient client404 = criarClientComStub(req -> Mono.just(
                ClientResponse.create(HttpStatus.NOT_FOUND)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"error\":{\"code\":404,\"message\":\"Not found\"}}")
                        .build()
        ));

        List<GoogleClassroomWebClient.CourseWorkMaterialItem> materiais403 =
                client403.listarMateriais("token-valido", "course-123");
        List<GoogleClassroomWebClient.CourseWorkMaterialItem> materiais404 =
                client404.listarMateriais("token-valido", "course-123");

        assertThat(materiais403).isEmpty();
        assertThat(materiais404).isEmpty();
    }

    @Test
    @DisplayName("Deve lançar BusinessException amigável sem termos técnicos em HTTP 401 do Google")
    void deveLancarBusinessExceptionAmigavelEmErro401() {
        GoogleClassroomWebClient client401 = criarClientComStub(req -> Mono.just(
                ClientResponse.create(HttpStatus.UNAUTHORIZED)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"error\":{\"code\":401,\"message\":\"Invalid Credentials\"}}")
                        .build()
        ));

        assertThatThrownBy(() -> client401.listarTurmasAtivas("token-expirado"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Google Classroom")
                .hasMessageNotContaining("401")
                .hasMessageNotContaining("OAuth")
                .hasMessageNotContaining("token")
                .hasMessageNotContaining("escopo")
                .hasMessageNotContaining("API");
    }

    private GoogleClassroomWebClient criarClientComStub(ExchangeFunction exchangeFunction) {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(exchangeFunction);
        return new GoogleClassroomWebClient(builder, "https://classroom.googleapis.com/v1", 10);
    }
}
