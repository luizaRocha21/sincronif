package br.com.ifba.ia.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.client.GeminiWebClient;
import br.com.ifba.client.SupabaseStorageWebClient;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.ia.dto.BlocoEstudoSemanalDto;
import br.com.ifba.ia.dto.GuiaRevisaoRequestDto;
import br.com.ifba.ia.dto.GuiaRevisaoResponseDto;
import br.com.ifba.ia.dto.PlanoEstudosSemanalRequestDto;
import br.com.ifba.ia.dto.PlanoEstudosSemanalResponseDto;
import br.com.ifba.ia.entity.EstudoIASalvo;
import br.com.ifba.ia.repository.EstudoIASalvoRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.JwtAuthenticationInterceptor;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários para material manual em Guia de Revisão, persistência de
 * {@link EstudoIASalvo} e identificação de disciplinas + formatação de descrição
 * no Plano Semanal de Estudos.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class EstudoIASalvoEPlanoSemanalTest {

    private static final String JSON_GUIA_VALIDO = """
            {
              "resumo_geral": "Resumo ancorado no material fornecido pelo estudante.",
              "topicos_chave": [
                {
                  "titulo": "Arquitetura REST",
                  "sintese": "Princípios stateless e verbos HTTP.",
                  "pontos_criticos": ["Idempotência", "Códigos de status"],
                  "referencia_material": "Anotações da Aula 04"
                }
              ],
              "estilo_docente": {
                "perfil_avaliativo": "Prático com foco em projetos reais.",
                "enfase_teoria_vs_pratica": "70% prática / 30% teoria",
                "padroes_cobranca": ["Implementação de endpoints"],
                "evidencias_observadas": ["Material manual da aula"]
              },
              "dicas_estudo": ["Revise os códigos HTTP 200, 201, 204, 400 e 403."],
              "simulado": [
                {
                  "numero": 1,
                  "tipo": "MULTIPLA_ESCOLHA",
                  "nivel_dificuldade": "BASICO",
                  "topico_relacionado": "REST",
                  "enunciado": "Qual código HTTP indica criação bem-sucedida?",
                  "alternativas": ["A) 200", "B) 201", "C) 204", "D) 400"],
                  "gabarito": "B",
                  "justificativa": "201 Created indica que um novo recurso foi persistido."
                }
              ]
            }
            """;

    @Mock private GeminiWebClient geminiWebClient;
    @Mock private SupabaseStorageWebClient supabaseStorageWebClient;
    @Mock private ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    @Mock private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock private HorarioOfertaRepository horarioOfertaRepository;
    @Mock private MatriculaRepository matriculaRepository;
    @Mock private DisciplinaRepository disciplinaRepository;
    @Mock private PerfilDocenteRepository perfilDocenteRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock private SessaoAulaRepository sessaoAulaRepository;
    @Mock private MaterialClassroomRepository materialClassroomRepository;
    @Mock private ClassroomTurmaRepository classroomTurmaRepository;
    @Mock private ClassroomAtividadeRepository classroomAtividadeRepository;
    @Mock private EventoPessoalRepository eventoPessoalRepository;
    @Mock private ScopedRbacService scopedRbacService;
    @Mock private AuditoriaLogIService auditoriaLogService;
    @Mock private EstudoIASalvoRepository estudoIASalvoRepository;
    @Mock private JwtService jwtService;

    private IntegracaoIAService integracaoIAService;
    private EstudoIASalvoService estudoIASalvoService;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        integracaoIAService = new IntegracaoIAService(
                geminiWebClient,
                supabaseStorageWebClient,
                modalidadeEnsinoRepository,
                perfilEstudanteRepository,
                faixaHorarioCampusRepository,
                ofertaDisciplinaRepository,
                horarioOfertaRepository,
                matriculaRepository,
                disciplinaRepository,
                perfilDocenteRepository,
                usuarioRepository,
                eventoAcademicoRepository,
                sessaoAulaRepository,
                materialClassroomRepository,
                classroomTurmaRepository,
                classroomAtividadeRepository,
                eventoPessoalRepository,
                scopedRbacService,
                auditoriaLogService,
                objectMapper
        );
        estudoIASalvoService = new EstudoIASalvoService(
                estudoIASalvoRepository,
                usuarioRepository,
                ofertaDisciplinaRepository,
                disciplinaRepository,
                auditoriaLogService,
                objectMapper
        );
    }

    @Test
    void deveIncluirMaterialManualTextoNoPromptESomarUmNaContagemDeMateriais() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        OfertaDisciplina oferta = criarOferta(100L, 1L, 50L);
        Disciplina disciplina = criarDisciplina(50L, "PRG04", "PRG04", "Programação Web");

        when(ofertaDisciplinaRepository.findById(100L)).thenReturn(Optional.of(oferta));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));
        when(scopedRbacService.possuiAcessoAoCurso(10L, 1L)).thenReturn(true);
        when(disciplinaRepository.findById(50L)).thenReturn(Optional.of(disciplina));
        when(eventoAcademicoRepository.findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(100L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findExternalActivityIdsComEmbeddingPorOferta(100L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findByOfertaDisciplinaId(eq(100L), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(10L)).thenReturn(List.of());
        when(geminiWebClient.generateContentJson(anyString(), anyString(), anyMap()))
                .thenReturn(Mono.just(JSON_GUIA_VALIDO));

        GuiaRevisaoRequestDto req = new GuiaRevisaoRequestDto();
        req.setTopicoFoco("REST API");
        req.setMaterialManualNome("Anotações Aula 04");
        req.setMaterialManualTexto("Conceitos de REST, verbos HTTP e DTOs Spring Boot.");

        GuiaRevisaoResponseDto resp = integracaoIAService.gerarGuiaRevisao(100L, req, 10L);

        assertEquals(1, resp.getTotalMateriaisRagUtilizados());
        assertEquals(1, resp.getMateriaisReferenciados().size());
        assertEquals("Anotações Aula 04", resp.getMateriaisReferenciados().get(0).getTitulo());

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(geminiWebClient).generateContentJson(anyString(), promptCaptor.capture(), anyMap());
        assertTrue(promptCaptor.getValue().contains("Material da aula fornecido pelo estudante"));
        assertTrue(promptCaptor.getValue().contains("Conceitos de REST, verbos HTTP e DTOs Spring Boot."));
    }

    @Test
    void deveEnviarPdfManualComoInlineDataESomarContagemQuandoTextoEPdfForemInformados() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        OfertaDisciplina oferta = criarOferta(100L, 1L, 50L);
        Disciplina disciplina = criarDisciplina(50L, "PRG04", "PRG04", "Programação Web");
        byte[] pdfFake = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.UTF_8);
        String pdfBase64 = Base64.getEncoder().encodeToString(pdfFake);

        when(ofertaDisciplinaRepository.findById(100L)).thenReturn(Optional.of(oferta));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));
        when(scopedRbacService.possuiAcessoAoCurso(10L, 1L)).thenReturn(true);
        when(disciplinaRepository.findById(50L)).thenReturn(Optional.of(disciplina));
        when(eventoAcademicoRepository.findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(100L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findExternalActivityIdsComEmbeddingPorOferta(100L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findByOfertaDisciplinaId(eq(100L), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(10L)).thenReturn(List.of());
        when(geminiWebClient.generateContentJsonWithMedia(
                anyString(), anyString(), any(byte[].class), eq("application/pdf"), anyMap()))
                .thenReturn(Mono.just(JSON_GUIA_VALIDO));

        GuiaRevisaoRequestDto req = new GuiaRevisaoRequestDto();
        req.setMaterialManualNome("Slides_Spring.pdf");
        req.setMaterialManualTexto("Resumo das camadas Controller, Service e Repository.");
        req.setMaterialManualBase64(pdfBase64);
        req.setMaterialManualMimeType("application/pdf");

        GuiaRevisaoResponseDto resp = integracaoIAService.gerarGuiaRevisao(100L, req, 10L);

        assertEquals(2, resp.getTotalMateriaisRagUtilizados());
        ArgumentCaptor<byte[]> pdfCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(geminiWebClient).generateContentJsonWithMedia(
                anyString(), anyString(), pdfCaptor.capture(), eq("application/pdf"), anyMap());
        assertArrayEquals(pdfFake, pdfCaptor.getValue());
        verify(geminiWebClient, never()).generateContentJson(anyString(), anyString(), anyMap());
    }

    @Test
    void deveGarantirNomeRealDaDisciplinaEEspacoAntesDeMotivoNoPlanoSemanal() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(77L);
        perfil.setUsuarioId(10L);
        perfil.setCursoId(1L);
        perfil.setCidadeResidencia("Lapão");
        perfil.setTempoMedioDeslocamentoMin(45);
        perfil.setUtilizaTransporteIntermunicipal(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = criarOferta(201L, 1L, 301L);
        Disciplina discPrg04 = criarDisciplina(301L, "PRG04", "PRG04", "Programação Web");

        Matricula mat = new Matricula();
        mat.setId(501L);
        mat.setOfertaDisciplinaId(201L);
        mat.setPerfilEstudanteId(77L);
        mat.setStatus(StatusMatriculaEnum.CURSANDO);

        ClassroomTurma turmaEngSoft = new ClassroomTurma();
        turmaEngSoft.setId(901L);
        turmaEngSoft.setUsuarioId(10L);
        turmaEngSoft.setNome("Engenharia de Software");

        String jsonPlano = """
                {
                  "resumo_estrategia": "Foco nas entregas da semana.",
                  "alertas_logistica": [],
                  "blocos": [
                    {
                      "titulo": "Revisar arquitetura de sistemas",
                      "descricao": "Estudar padrões de camadas e arquitetura de sistemas.",
                      "data_evento": "2026-12-16",
                      "hora_inicio": "09:00",
                      "hora_fim": "10:30",
                      "oferta_disciplina_id": 201,
                      "disciplina_nome": "Estudo Geral",
                      "prioridade": "ALTA",
                      "motivo_agendamento": "Prova de PRG04 na sexta-feira",
                      "lembrete_minutos_antes": 15
                    },
                    {
                      "titulo": "Diagramas UML de Engenharia de Software",
                      "descricao": "Modelar casos de uso e diagramas de sequência",
                      "data_evento": "2026-12-17",
                      "hora_inicio": "14:00",
                      "hora_fim": "15:30",
                      "oferta_disciplina_id": null,
                      "disciplina_nome": "Estudo Geral",
                      "prioridade": "MEDIA",
                      "motivo_agendamento": "Entrega do projeto",
                      "lembrete_minutos_antes": 15
                    }
                  ]
                }
                """;

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));
        when(perfilEstudanteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfil));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(77L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(mat));
        when(ofertaDisciplinaRepository.findAllById(any())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepository.findAllById(any())).thenReturn(List.of(discPrg04));
        when(faixaHorarioCampusRepository.findByAtivaTrueOrderByOrdemAsc()).thenReturn(List.of());
        when(horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(any())).thenReturn(List.of());
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(any(), any(), any()))
                .thenReturn(List.of());
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of());
        when(materialClassroomRepository
                .findByOfertaDisciplinaIdInAndDataEntregaLimiteBetweenOrderByDataEntregaLimiteAsc(any(), any(), any()))
                .thenReturn(List.of());
        when(eventoPessoalRepository.findByUsuarioIdAndCategoriaAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(10L), any(), any(), any())).thenReturn(List.of());
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(10L), any(), any())).thenReturn(List.of());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(10L)).thenReturn(List.of(turmaEngSoft));
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(10L), any(), any()))
                .thenReturn(List.of());
        when(geminiWebClient.generateContentJson(anyString(), anyString(), anyMap()))
                .thenReturn(Mono.just(jsonPlano));

        PlanoEstudosSemanalRequestDto req = new PlanoEstudosSemanalRequestDto();
        req.setDataInicioSemana(LocalDate.of(2026, 12, 14));
        req.setDiasHorizonte(7);
        req.setSalvarNaCamada4(Boolean.FALSE);

        PlanoEstudosSemanalResponseDto resp = integracaoIAService.gerarPlanoEstudosSemanal(req, 10L);

        assertEquals(2, resp.getBlocos().size());
        BlocoEstudoSemanalDto bloco1 = resp.getBlocos().get(0);
        assertEquals("PRG04 · Programação Web", bloco1.getDisciplinaNome());
        assertEquals(201L, bloco1.getOfertaDisciplinaId());
        assertTrue(bloco1.getDescricao().contains("sistemas. Motivo: Prova de PRG04 na sexta-feira"));
        assertFalse(bloco1.getDescricao().contains("sistemas.Motivo:"));

        BlocoEstudoSemanalDto bloco2 = resp.getBlocos().get(1);
        assertEquals("Engenharia de Software", bloco2.getDisciplinaNome());
        assertTrue(bloco2.getDescricao().contains("sequência. Motivo: Entrega do projeto"));
    }

    @Test
    void deveSalvarListarEValidarPropriedadeAoExcluirEstudoIASalvo() {
        Usuario dono = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        Usuario outro = criarUsuario(20L, PapelUsuarioEnum.DOCENTE);

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(dono));
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(outro));

        EstudoIASalvo entrada = new EstudoIASalvo();
        entrada.setOfertaDisciplinaId(100L);
        entrada.setDisciplinaNome("PRG04 · Programação Web");
        entrada.setTipo("resumo");
        entrada.setTopicoFoco("Spring Boot");
        entrada.setTitulo("Resumo de Spring Boot");
        entrada.setConteudoJson("{\"resumo_geral\":\"Conteúdo válido\"}");

        when(estudoIASalvoRepository.save(any(EstudoIASalvo.class))).thenAnswer(inv -> {
            EstudoIASalvo arg = inv.getArgument(0);
            arg.setId(55L);
            arg.setCriadoEm(OffsetDateTime.now());
            return arg;
        });

        EstudoIASalvo salvo = estudoIASalvoService.salvar(entrada, 10L);
        assertNotNull(salvo.getId());
        assertEquals(10L, salvo.getUsuarioId());
        assertEquals("RESUMO", salvo.getTipo());

        when(estudoIASalvoRepository.findByUsuarioIdAndTipoOrderByCriadoEmDesc(10L, "RESUMO"))
                .thenReturn(List.of(salvo));
        List<EstudoIASalvo> filtrados = estudoIASalvoService.listarPorUsuario(10L, "resumo");
        assertEquals(1, filtrados.size());

        when(estudoIASalvoRepository.findById(55L)).thenReturn(Optional.of(salvo));
        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> estudoIASalvoService.excluir(55L, 20L));
        assertTrue(ex.getMessage().contains("Acesso negado"));
        verify(estudoIASalvoRepository, never()).delete(any());

        estudoIASalvoService.excluir(55L, 10L);
        verify(estudoIASalvoRepository).delete(salvo);
    }

    @Test
    void interceptorDeveLiberarRotasDeEstudosSalvosParaTodosOsPapeisAutenticados() throws Exception {
        JwtAuthenticationInterceptor interceptor = new JwtAuthenticationInterceptor(
                jwtService, usuarioRepository, new ObjectMapper());
        for (PapelUsuarioEnum papel : List.of(
                PapelUsuarioEnum.ESTUDANTE,
                PapelUsuarioEnum.MEMBRO_DA,
                PapelUsuarioEnum.DOCENTE,
                PapelUsuarioEnum.ADMIN_CURSO,
                PapelUsuarioEnum.SUPER_ADMIN)) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/ia/estudos-salvos");
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token-" + papel.name());
            MockHttpServletResponse response = new MockHttpServletResponse();

            when(jwtService.extrairTokenBearer("Bearer token-" + papel.name())).thenReturn("token-" + papel.name());
            when(jwtService.validarToken("token-" + papel.name()))
                    .thenReturn(new JwtService.JwtPayload(
                            10L, "user@ifba.edu.br", papel, Instant.now().plusSeconds(3600)));

            assertTrue(interceptor.preHandle(request, response, new Object()));
        }
    }

    private Usuario criarUsuario(Long id, PapelUsuarioEnum papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNomeCompleto("Usuário " + id);
        u.setPapelPrincipal(papel);
        u.setAtivo(Boolean.TRUE);
        return u;
    }

    private OfertaDisciplina criarOferta(Long id, Long cursoId, Long disciplinaId) {
        OfertaDisciplina o = new OfertaDisciplina();
        o.setId(id);
        o.setCursoId(cursoId);
        o.setDisciplinaId(disciplinaId);
        o.setDiarioSuap("20261.ADS." + id);
        o.setAtiva(Boolean.TRUE);
        return o;
    }

    private Disciplina criarDisciplina(Long id, String codigo, String sigla, String nome) {
        Disciplina d = new Disciplina();
        d.setId(id);
        d.setCursoId(1L);
        d.setCodigo(codigo);
        d.setSigla(sigla);
        d.setNome(nome);
        d.setCargaHorariaTotal(60);
        d.setCargaHorariaTeorica(30);
        d.setCargaHorariaPratica(30);
        d.setEmenta("Ementa oficial da disciplina " + nome);
        return d;
    }
}
