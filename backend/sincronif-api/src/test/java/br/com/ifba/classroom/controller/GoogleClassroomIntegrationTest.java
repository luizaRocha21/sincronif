package br.com.ifba.classroom.controller;

import br.com.ifba.classroom.dto.GoogleClassroomSincronizarRequestDto;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.client.GoogleClassroomWebClient;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração JUnit 5 + MockMvc + H2 para os endpoints autenticados
 * {@code POST /classroom/sincronizar}, {@code GET /classroom/turmas} e
 * {@code GET /classroom/atividades}, validando upsert sem duplicidade, contagem de
 * pendências, filtros, ordenação por prazo e isolamento por usuário.
 *
 * @author Equipe SincronIF
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@Transactional
@RequiredArgsConstructor
class GoogleClassroomIntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final ClassroomTurmaRepository classroomTurmaRepository;
    private final ClassroomAtividadeRepository classroomAtividadeRepository;
    private final EventoPessoalRepository eventoPessoalRepository;

    @MockBean
    private GoogleClassroomWebClient googleClassroomWebClient;

    @Test
    @DisplayName("Deve sincronizar sem duplicar, contar pendentes por turma, filtrar e ordenar por dataEntrega")
    void deveSincronizarListarTurmasEFiltrarAtividadesComIsolamento() throws Exception {
        Usuario estudante1 = criarUsuario("estudante.classroom1", "estudante1@ifba.edu.br");
        Usuario estudante2 = criarUsuario("estudante.classroom2", "estudante2@ifba.edu.br");
        String jwt1 = "Bearer " + jwtService.gerarToken(estudante1);
        String jwt2 = "Bearer " + jwtService.gerarToken(estudante2);

        String googleToken = "google-access-token-teste";
        OffsetDateTime prazoProximo = OffsetDateTime.of(2026, 11, 5, 23, 59, 0, 0, ZoneOffset.ofHours(-3));
        OffsetDateTime prazoDistante = OffsetDateTime.of(2026, 11, 18, 23, 59, 0, 0, ZoneOffset.ofHours(-3));

        when(googleClassroomWebClient.listarTurmasAtivas(eq(googleToken))).thenReturn(List.of(
                new GoogleClassroomWebClient.CourseItem(
                        "course-ads-01",
                        "Programação IV",
                        "2026.2",
                        "Lab 03",
                        "Desenvolvimento Web com Spring Boot",
                        "https://classroom.google.com/c/course-ads-01",
                        "ACTIVE"
                )
        ));
        when(googleClassroomWebClient.listarAtividades(eq(googleToken), eq("course-ads-01"))).thenReturn(List.of(
                new GoogleClassroomWebClient.CourseWorkItem(
                        "cw-distante",
                        "course-ads-01",
                        "Projeto Final",
                        "Entrega do projeto",
                        "ASSIGNMENT",
                        prazoDistante,
                        new BigDecimal("10.00"),
                        "https://classroom.google.com/c/course-ads-01/a/cw-distante",
                        prazoDistante
                ),
                new GoogleClassroomWebClient.CourseWorkItem(
                        "cw-proximo",
                        "course-ads-01",
                        "Lista de Exercícios 1",
                        "Resolver questões",
                        "ASSIGNMENT",
                        prazoProximo,
                        new BigDecimal("5.00"),
                        "https://classroom.google.com/c/course-ads-01/a/cw-proximo",
                        prazoProximo
                )
        ));
        when(googleClassroomWebClient.listarSubmissoesAluno(eq(googleToken), eq("course-ads-01"))).thenReturn(List.of(
                new GoogleClassroomWebClient.StudentSubmissionItem(
                        "sub-1", "cw-distante", "TURNED_IN", "ENTREGUE", prazoDistante),
                new GoogleClassroomWebClient.StudentSubmissionItem(
                        "sub-2", "cw-proximo", "CREATED", "PENDENTE", prazoProximo)
        ));
        when(googleClassroomWebClient.listarMateriais(eq(googleToken), eq("course-ads-01"))).thenReturn(List.of(
                new GoogleClassroomWebClient.CourseWorkMaterialItem(
                        "mat-01",
                        "course-ads-01",
                        "Slides Aula 01",
                        "Material introdutório",
                        "https://classroom.google.com/c/course-ads-01/m/mat-01",
                        prazoProximo
                )
        ));

        GoogleClassroomSincronizarRequestDto req = new GoogleClassroomSincronizarRequestDto(googleToken);

        // 1. Primeira sincronização
        MvcResult sync1 = mockMvc.perform(post("/classroom/sincronizar")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMaterias").value(1))
                .andExpect(jsonPath("$.totalAtividades").value(3))
                .andExpect(jsonPath("$.totalPendentes").value(1))
                .andExpect(jsonPath("$.turmas[0].nome").value("Programação IV"))
                .andExpect(jsonPath("$.turmas[0].atividadesPendentes").value(1))
                .andExpect(jsonPath("$.atividades[0].titulo").value("Lista de Exercícios 1"))
                .andExpect(jsonPath("$.atividades[1].titulo").value("Projeto Final"))
                .andReturn();

        JsonNode syncNode = objectMapper.readTree(sync1.getResponse().getContentAsString());
        Long turmaId = syncNode.path("turmas").get(0).path("id").asLong();

        // 2. Segunda sincronização (upsert idempotente sem duplicar registros)
        mockMvc.perform(post("/classroom/sincronizar")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMaterias").value(1))
                .andExpect(jsonPath("$.totalAtividades").value(3));

        assertThat(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(estudante1.getId())).hasSize(1);
        assertThat(classroomAtividadeRepository.listarPorUsuarioOrdenadas(estudante1.getId())).hasSize(3);

        // 3. GET /classroom/turmas
        mockMvc.perform(get("/classroom/turmas")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].atividadesPendentes").value(1));

        // 4. GET /classroom/atividades com filtros opcionais turmaId e status=PENDENTE
        mockMvc.perform(get("/classroom/atividades")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .param("turmaId", turmaId.toString())
                        .param("status", "PENDENTE")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Lista de Exercícios 1"))
                .andExpect(jsonPath("$[0].statusEntrega").value("PENDENTE"));

        // 5. Isolamento: outro usuário não vê turmas nem atividades do estudante1
        mockMvc.perform(get("/classroom/turmas")
                        .header(HttpHeaders.AUTHORIZATION, jwt2)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/classroom/atividades")
                        .header(HttpHeaders.AUTHORIZATION, jwt2)
                        .param("turmaId", turmaId.toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        // 6. Integração com Minha Agenda (/eventos-pessoais/findall): mantém eventos pessoais e inclui Classroom com data_entrega
        EventoPessoal estudoPessoal = new EventoPessoal();
        estudoPessoal.setUsuarioId(estudante1.getId());
        estudoPessoal.setCategoria(CategoriaEventoPessoalEnum.ESTUDO);
        estudoPessoal.setTitulo("Revisão de Banco de Dados");
        estudoPessoal.setDataEvento(LocalDate.of(2026, 11, 5));
        estudoPessoal.setHoraInicio(LocalTime.of(18, 0));
        estudoPessoal.setHoraFim(LocalTime.of(19, 30));
        eventoPessoalRepository.save(estudoPessoal);

        // Consulta mensal (novembro/2026): 1 evento pessoal + 2 atividades Classroom com data_entrega (material sem prazo não entra)
        mockMvc.perform(get("/eventos-pessoais/findall")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .param("ano", "2026")
                        .param("mes", "11")
                        .param("size", "100")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].titulo").value("Revisão de Banco de Dados"))
                .andExpect(jsonPath("$.content[0].categoria").value("ESTUDO"))
                .andExpect(jsonPath("$.content[0].origem").value("PESSOAL"))
                .andExpect(jsonPath("$.content[1].titulo").value("Lista de Exercícios 1"))
                .andExpect(jsonPath("$.content[1].categoria").value("CLASSROOM"))
                .andExpect(jsonPath("$.content[1].origem").value("CLASSROOM"))
                .andExpect(jsonPath("$.content[1].origem_rotulo").value("Atividade Classroom"))
                .andExpect(jsonPath("$.content[1].materia_nome").value("Programação IV"))
                .andExpect(jsonPath("$.content[1].status_entrega").value("PENDENTE"))
                .andExpect(jsonPath("$.content[1].link_classroom").value("https://classroom.google.com/c/course-ads-01/a/cw-proximo"))
                .andExpect(jsonPath("$.content[1].data_evento").value("2026-11-05"))
                .andExpect(jsonPath("$.content[2].titulo").value("Projeto Final"))
                .andExpect(jsonPath("$.content[2].status_entrega").value("ENTREGUE"))
                .andExpect(jsonPath("$.content[2].concluido").value(true));

        // Consulta diária (05/11/2026): apenas o evento pessoal e a atividade Classroom do dia 05
        mockMvc.perform(get("/eventos-pessoais/findall")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .param("data", "2026-11-05")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));

        // Filtro por categoria pessoal existente continua retornando somente eventos da categoria
        mockMvc.perform(get("/eventos-pessoais/findall")
                        .header(HttpHeaders.AUTHORIZATION, jwt1)
                        .param("categoria", "ESTUDO")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].titulo").value("Revisão de Banco de Dados"));

        // Isolamento na agenda pessoal integrada: estudante2 não vê itens do estudante1
        mockMvc.perform(get("/eventos-pessoais/findall")
                        .header(HttpHeaders.AUTHORIZATION, jwt2)
                        .param("ano", "2026")
                        .param("mes", "11")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    private Usuario criarUsuario(String login, String email) {
        Usuario u = new Usuario();
        u.setLogin(login);
        u.setEmail(email);
        u.setHashAcesso("$2a$10$hashDeTesteSomenteParaH2EmMemoria000000000000000000000");
        u.setNomeCompleto("Estudante " + login);
        u.setNomeExibicao(login);
        u.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        u.setAtivo(Boolean.TRUE);
        return usuarioRepository.save(u);
    }
}
