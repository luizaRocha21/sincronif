package br.com.ifba.ia.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.client.GeminiWebClient;
import br.com.ifba.client.SupabaseStorageWebClient;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.ia.dto.GuiaRevisaoRequestDto;
import br.com.ifba.ia.dto.GuiaRevisaoResponseDto;
import br.com.ifba.ia.dto.MaterialManualUploadResponseDto;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.JwtAuthenticationInterceptor;
import br.com.ifba.infrastructure.security.JwtService;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.repository.MaterialClassroomRepository;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários para permissões multi-papel e fallback resiliente de
 * {@link IntegracaoIAService#gerarGuiaRevisao(Long, GuiaRevisaoRequestDto, Long)}.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class IntegracaoIAServiceGuiaRevisaoTest {

    private static final String JSON_GUIA_VALIDO = """
            {
              "resumo_geral": "Resumo estruturado ancorado na ementa e nas atividades do Classroom.",
              "topicos_chave": [
                {
                  "titulo": "Normalização 1FN-3FN",
                  "sintese": "Eliminação de redundâncias e dependências parciais/transitivas.",
                  "pontos_criticos": ["Chave candidata", "Dependência funcional"],
                  "referencia_material": "Ementa oficial + Lista 02"
                }
              ],
              "estilo_docente": {
                "perfil_avaliativo": "Questões aplicadas de modelagem relacional.",
                "enfase_teoria_vs_pratica": "60% prática / 40% teoria",
                "padroes_cobranca": ["Estudos de caso"],
                "evidencias_observadas": ["Atividades do Classroom"]
              },
              "dicas_estudo": ["Resolva exercícios de decomposição em 3FN."],
              "simulado": [
                {
                  "numero": 1,
                  "tipo": "MULTIPLA_ESCOLHA",
                  "nivel_dificuldade": "INTERMEDIARIO",
                  "topico_relacionado": "Normalização",
                  "enunciado": "Qual forma normal elimina dependências transitivas?",
                  "alternativas": ["A) 1FN", "B) 2FN", "C) 3FN", "D) 0FN"],
                  "gabarito": "C",
                  "justificativa": "A 3FN elimina dependências transitivas de atributos não-chave."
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
    @Mock private JwtService jwtService;

    private IntegracaoIAService service;

    @BeforeEach
    void setUp() {
        service = new IntegracaoIAService(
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
                new ObjectMapper()
        );
    }

    @Test
    void devePermitirEstudanteDoMesmoCursoSemMatriculaCursandoESemMateriaisVetorizadosComFallbackClassroom() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        OfertaDisciplina oferta = criarOferta(100L, 1L, 50L, 200L);
        Disciplina disciplina = criarDisciplina(50L, "ADS-BD1", "BD1", "Banco de Dados I");
        PerfilEstudante perfil = criarPerfilEstudante(77L, 10L, 1L);

        ClassroomTurma turma = new ClassroomTurma();
        turma.setId(301L);
        turma.setUsuarioId(10L);
        turma.setGoogleCourseId("gc-bd1");
        turma.setNome("ADS-BD1 Banco de Dados I - 2026.1");

        ClassroomAtividade atividade = new ClassroomAtividade();
        atividade.setId(401L);
        atividade.setUsuarioId(10L);
        atividade.setTurmaId(301L);
        atividade.setTipo("ASSIGNMENT");
        atividade.setTitulo("Lista 02 - Normalização e MER");
        atividade.setDescricao("Aplicar 1FN, 2FN e 3FN no esquema acadêmico.");
        atividade.setPontuacaoMaxima(new BigDecimal("10.00"));
        atividade.setDataEntrega(OffsetDateTime.now().plusDays(5));

        when(ofertaDisciplinaRepository.findById(100L)).thenReturn(Optional.of(oferta));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));
        when(scopedRbacService.possuiAcessoAoCurso(10L, 1L)).thenReturn(true);
        when(disciplinaRepository.findById(50L)).thenReturn(Optional.of(disciplina));
        when(perfilDocenteRepository.findById(200L)).thenReturn(Optional.empty());
        when(eventoAcademicoRepository.findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(100L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findExternalActivityIdsComEmbeddingPorOferta(100L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findByOfertaDisciplinaId(eq(100L), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(10L)).thenReturn(List.of(turma));
        when(classroomAtividadeRepository.listarPorUsuarioETurmaOrdenadas(10L, 301L))
                .thenReturn(List.of(atividade));
        when(geminiWebClient.generateContentJson(anyString(), anyString(), anyMap()))
                .thenReturn(Mono.just(JSON_GUIA_VALIDO));

        GuiaRevisaoRequestDto req = new GuiaRevisaoRequestDto();
        req.setTopicoFoco("Normalização 1FN até 3FN");
        req.setQuantidadeQuestoes(5);

        GuiaRevisaoResponseDto resp = service.gerarGuiaRevisao(100L, req, 10L);

        assertNotNull(resp);
        assertEquals(100L, resp.getOfertaDisciplinaId());
        assertEquals("ADS-BD1", resp.getDisciplinaCodigo());
        assertEquals(1, resp.getSimulado().size());
        assertFalse(resp.getAvisos().isEmpty());
        verify(geminiWebClient, never()).embedContent(anyString(), anyString());

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(geminiWebClient).generateContentJson(anyString(), promptCaptor.capture(), anyMap());
        String promptEnviado = promptCaptor.getValue();
        assertTrue(promptEnviado.contains("ADS-BD1"));
        assertTrue(promptEnviado.contains("Banco de Dados I"));
        assertTrue(promptEnviado.contains("Modelagem conceitual, lógico e normalização"));
        assertTrue(promptEnviado.contains("Normalização 1FN até 3FN"));
        assertTrue(promptEnviado.contains("Lista 02 - Normalização e MER"));
        assertEquals(77L, perfil.getId());
    }

    @Test
    void devePermitirEstudanteMatriculadoViaPerfilEstudanteIdMesmoEmOutroCurso() {
        Usuario estudante = criarUsuario(11L, PapelUsuarioEnum.ESTUDANTE);
        OfertaDisciplina oferta = criarOferta(101L, 2L, 51L, null);
        Disciplina disciplina = criarDisciplina(51L, "MIND-IA1", "IA1", "Inteligência Artificial");
        PerfilEstudante perfil = criarPerfilEstudante(88L, 11L, 1L);

        when(ofertaDisciplinaRepository.findById(101L)).thenReturn(Optional.of(oferta));
        when(usuarioRepository.findById(11L)).thenReturn(Optional.of(estudante));
        when(scopedRbacService.possuiAcessoAoCurso(11L, 2L)).thenReturn(false);
        when(perfilEstudanteRepository.findByUsuarioId(11L)).thenReturn(Optional.of(perfil));
        when(matriculaRepository.existsByOfertaDisciplinaIdAndPerfilEstudanteId(101L, 88L)).thenReturn(true);
        when(disciplinaRepository.findById(51L)).thenReturn(Optional.of(disciplina));
        when(eventoAcademicoRepository.findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(101L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findExternalActivityIdsComEmbeddingPorOferta(101L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findByOfertaDisciplinaId(eq(101L), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(11L)).thenReturn(List.of());
        when(geminiWebClient.generateContentJson(anyString(), anyString(), anyMap()))
                .thenReturn(Mono.just(JSON_GUIA_VALIDO));

        GuiaRevisaoResponseDto resp = service.gerarGuiaRevisao(101L, new GuiaRevisaoRequestDto(), 11L);

        assertNotNull(resp);
        assertEquals("MIND-IA1", resp.getDisciplinaCodigo());
        verify(matriculaRepository).existsByOfertaDisciplinaIdAndPerfilEstudanteId(101L, 88L);
    }

    @Test
    void deveBloquearEstudanteSemVinculoNoCursoESemMatriculaNaOferta() {
        Usuario estudanteOutroCurso = criarUsuario(12L, PapelUsuarioEnum.ESTUDANTE);
        OfertaDisciplina oferta = criarOferta(102L, 2L, 52L, 200L);
        PerfilEstudante perfilOutroCurso = criarPerfilEstudante(89L, 12L, 1L);

        when(ofertaDisciplinaRepository.findById(102L)).thenReturn(Optional.of(oferta));
        when(usuarioRepository.findById(12L)).thenReturn(Optional.of(estudanteOutroCurso));
        when(scopedRbacService.possuiAcessoAoCurso(12L, 2L)).thenReturn(false);
        when(perfilEstudanteRepository.findByUsuarioId(12L)).thenReturn(Optional.of(perfilOutroCurso));
        when(matriculaRepository.existsByOfertaDisciplinaIdAndPerfilEstudanteId(102L, 89L)).thenReturn(false);
        when(perfilDocenteRepository.findByUsuarioId(12L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.gerarGuiaRevisao(102L, new GuiaRevisaoRequestDto(), 12L)
        );

        assertTrue(ex.getMessage().contains("Acesso negado"));
        verify(geminiWebClient, never()).generateContentJson(anyString(), anyString(), anyMap());
    }

    @Test
    void deveFazerFallbackQuandoEmbedContentFalharMesmoExistindoEmbeddingsNaOferta() {
        Usuario membroDa = criarUsuario(13L, PapelUsuarioEnum.MEMBRO_DA);
        OfertaDisciplina oferta = criarOferta(103L, 1L, 53L, 201L);
        Disciplina disciplina = criarDisciplina(53L, "ADS-PRG04", "PRG04", "Programação Web II");
        PerfilDocente docente = new PerfilDocente();
        docente.setId(201L);
        docente.setUsuarioId(301L);
        docente.setTitulacao("Mestre");
        docente.setAreaAtuacao("Engenharia de Software");

        when(ofertaDisciplinaRepository.findById(103L)).thenReturn(Optional.of(oferta));
        when(usuarioRepository.findById(13L)).thenReturn(Optional.of(membroDa));
        when(scopedRbacService.possuiAcessoAoCurso(13L, 1L)).thenReturn(true);
        when(disciplinaRepository.findById(53L)).thenReturn(Optional.of(disciplina));
        when(perfilDocenteRepository.findById(201L)).thenReturn(Optional.of(docente));
        when(usuarioRepository.findById(301L)).thenReturn(Optional.empty());
        when(eventoAcademicoRepository.findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(103L))
                .thenReturn(List.of());
        when(materialClassroomRepository.findExternalActivityIdsComEmbeddingPorOferta(103L))
                .thenReturn(List.of("ext-1"));
        when(geminiWebClient.embedContent(anyString(), eq("RETRIEVAL_QUERY")))
                .thenReturn(Mono.error(new BusinessException("Erro temporário no serviço de embeddings")));
        when(materialClassroomRepository.findByOfertaDisciplinaId(eq(103L), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(13L)).thenReturn(List.of());
        when(geminiWebClient.generateContentJson(anyString(), anyString(), anyMap()))
                .thenReturn(Mono.just(JSON_GUIA_VALIDO));

        GuiaRevisaoResponseDto resp = service.gerarGuiaRevisao(103L, new GuiaRevisaoRequestDto(), 13L);

        assertNotNull(resp);
        assertEquals("ADS-PRG04", resp.getDisciplinaCodigo());
        assertEquals(1, resp.getSimulado().size());
        verify(materialClassroomRepository, never()).buscarSemanticaPorOferta(any(), anyString(), anyInt());
    }

    @Test
    void interceptorDeveLiberarPostGuiaRevisaoParaEstudanteAutenticado() throws Exception {
        JwtAuthenticationInterceptor interceptor = new JwtAuthenticationInterceptor(
                jwtService, usuarioRepository, new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/ia/guia-revisao/100");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token-estudante");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.extrairTokenBearer("Bearer token-estudante")).thenReturn("token-estudante");
        when(jwtService.validarToken("token-estudante"))
                .thenReturn(new JwtService.JwtPayload(
                        10L, "estudante@ifba.edu.br", PapelUsuarioEnum.ESTUDANTE, Instant.now().plusSeconds(3600)));

        boolean permitido = interceptor.preHandle(request, response, new Object());

        assertTrue(permitido);
        assertEquals(200, response.getStatus());
        assertEquals(10L, request.getAttribute(JwtAuthenticationInterceptor.ATTR_USUARIO_AUTENTICADO_ID));
    }

    @Test
    void interceptorDeveLiberarUploadMaterialManualParaEstudanteAutenticado() throws Exception {
        JwtAuthenticationInterceptor interceptor = new JwtAuthenticationInterceptor(
                jwtService, usuarioRepository, new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/ia/materiais-manuais/upload");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token-estudante");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.extrairTokenBearer("Bearer token-estudante")).thenReturn("token-estudante");
        when(jwtService.validarToken("token-estudante"))
                .thenReturn(new JwtService.JwtPayload(
                        10L, "estudante@ifba.edu.br", PapelUsuarioEnum.ESTUDANTE, Instant.now().plusSeconds(3600)));

        boolean permitido = interceptor.preHandle(request, response, new Object());

        assertTrue(permitido);
        assertEquals(200, response.getStatus());
        assertEquals(10L, request.getAttribute(JwtAuthenticationInterceptor.ATTR_USUARIO_AUTENTICADO_ID));
    }

    @Test
    void deveFazerUploadDeMaterialManualTxtERetornarTextoExtraido() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));

        byte[] bytes = "Resumo da aula de Banco de Dados sobre 3FN e chaves estrangeiras."
                .getBytes(StandardCharsets.UTF_8);

        MaterialManualUploadResponseDto resp = service.uploadMaterialManual(
                bytes, "anotacoes_aula03.md", "text/markdown", 10L);

        assertEquals("TEXTO", resp.getTipo());
        assertEquals("anotacoes_aula03.md", resp.getNome());
        assertEquals("text/plain", resp.getMimeType());
        assertEquals((long) bytes.length, resp.getTamanhoBytes());
        assertTrue(resp.getTextoExtraido().contains("3FN"));
        verify(geminiWebClient, never()).uploadArquivoGemini(any(), anyString(), anyString());
    }

    @Test
    void deveFazerUploadDePdfManualParaGeminiFilesApiERetornarFileUri() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));

        byte[] pdfBytes = "%PDF-1.7\nSlides completos de Engenharia de Software".getBytes(StandardCharsets.UTF_8);
        String expectedUri = "https://generativelanguage.googleapis.com/v1beta/files/file-987";
        when(geminiWebClient.uploadArquivoGemini(pdfBytes, "application/pdf", "slides_es.pdf"))
                .thenReturn(expectedUri);

        MaterialManualUploadResponseDto resp = service.uploadMaterialManual(
                pdfBytes, "C:\\temp\\slides_es.pdf", "application/pdf", 10L);

        assertEquals("GEMINI_FILE", resp.getTipo());
        assertEquals("slides_es.pdf", resp.getNome());
        assertEquals(expectedUri, resp.getFileUri());
        assertEquals("application/pdf", resp.getMimeType());
        assertEquals((long) pdfBytes.length, resp.getTamanhoBytes());
        verify(geminiWebClient).uploadArquivoGemini(pdfBytes, "application/pdf", "slides_es.pdf");
    }

    @Test
    void deveRejeitarUploadDeMaterialManualComExtensaoNaoPermitidaOuPdfInvalido() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));

        BusinessException extEx = assertThrows(
                BusinessException.class,
                () -> service.uploadMaterialManual("abc".getBytes(StandardCharsets.UTF_8), "virus.exe", "application/octet-stream", 10L)
        );
        assertTrue(extEx.getMessage().contains(".pdf, .txt ou .md"));

        BusinessException pdfEx = assertThrows(
                BusinessException.class,
                () -> service.uploadMaterialManual("nao-e-pdf".getBytes(StandardCharsets.UTF_8), "falso.pdf", "application/pdf", 10L)
        );
        assertTrue(pdfEx.getMessage().contains("%PDF-"));
    }

    @Test
    void deveUsarFileDataESomarMaterialQuandoMaterialManualFileUriForInformadoNoGuia() {
        Usuario estudante = criarUsuario(10L, PapelUsuarioEnum.ESTUDANTE);
        OfertaDisciplina oferta = criarOferta(100L, 1L, 50L, null);
        Disciplina disciplina = criarDisciplina(50L, "ADS-BD1", "BD1", "Banco de Dados I");
        String fileUri = "https://generativelanguage.googleapis.com/v1beta/files/aula-grande-30mb";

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
        when(geminiWebClient.generateContentJsonWithFileUri(
                anyString(), anyString(), eq(fileUri), eq("application/pdf"), anyMap()))
                .thenReturn(Mono.just(JSON_GUIA_VALIDO));

        GuiaRevisaoRequestDto req = new GuiaRevisaoRequestDto();
        req.setMaterialManualFileUri(fileUri);
        req.setMaterialManualNome("Apostila_Completa_BD1.pdf");
        req.setTopicoFoco("Normalização");

        GuiaRevisaoResponseDto resp = service.gerarGuiaRevisao(100L, req, 10L);

        assertNotNull(resp);
        assertEquals(1, resp.getTotalMateriaisRagUtilizados());
        assertEquals("Apostila_Completa_BD1.pdf", resp.getMateriaisReferenciados().get(0).getTitulo());
        assertEquals("PDF_MANUAL_GEMINI_FILE", resp.getMateriaisReferenciados().get(0).getTipoMaterial());

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(geminiWebClient).generateContentJsonWithFileUri(
                anyString(), promptCaptor.capture(), eq(fileUri), eq("application/pdf"), anyMap());
        assertTrue(promptCaptor.getValue().contains("Apostila_Completa_BD1.pdf"));
        assertTrue(promptCaptor.getValue().contains("file_data"));
        verify(geminiWebClient, never()).generateContentJson(anyString(), anyString(), anyMap());
    }

    @Test
    void deveImportarPrintSuapAutoCriandoPerfilEVinculandoOfertaOficial() {
        Usuario estudante = criarUsuario(11L, PapelUsuarioEnum.ESTUDANTE);

        br.com.ifba.faixahorario.entity.FaixaHorarioCampus faixaN34 =
                new br.com.ifba.faixahorario.entity.FaixaHorarioCampus();
        faixaN34.setId(2L);
        faixaN34.setCodigo("N34");
        faixaN34.setHoraInicio(java.time.LocalTime.of(18, 50));
        faixaN34.setHoraFim(java.time.LocalTime.of(20, 20));
        faixaN34.setAtiva(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = criarOferta(101L, 1L, 51L, 200L);
        ofertaPrg04.setDiarioSuap("20261.ADS.PRG04");
        ofertaPrg04.setCodigoOferta("PRG04-2026.1");

        Disciplina prg04 = criarDisciplina(51L, "PRG04", "PRG04", "Programação Web");

        String respostaGeminiComMarkdown = """
                ```json
                {
                  "periodo_letivo_detectado": "2026.1",
                  "itens": [
                    {
                      "diario_suap": null,
                      "codigo_disciplina": "PRG04",
                      "nome_disciplina": "Programação Web",
                      "sala": "Lab 02",
                      "docente": "Jonatas Bastos",
                      "horarios_raw": "35N34",
                      "horarios": [
                        { "dia_semana": "TERCA", "codigo_faixa": "N34" }
                      ]
                    }
                  ]
                }
                ```
                """;

        byte[] pngMinimo = new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D
        };

        when(perfilEstudanteRepository.findByUsuarioId(11L)).thenReturn(Optional.empty());
        when(usuarioRepository.findById(11L)).thenReturn(Optional.of(estudante));
        when(ofertaDisciplinaRepository.findAll()).thenReturn(List.of(ofertaPrg04));
        when(perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase("EST-11")).thenReturn(false);
        when(perfilEstudanteRepository.save(any(PerfilEstudante.class))).thenAnswer(inv -> {
            PerfilEstudante p = inv.getArgument(0);
            p.setId(300L);
            return p;
        });
        when(faixaHorarioCampusRepository.findByAtivaTrueOrderByOrdemAsc()).thenReturn(List.of(faixaN34));
        when(supabaseStorageWebClient.isConfigurado()).thenReturn(false);
        when(geminiWebClient.generateContentJsonWithMedia(
                anyString(), anyString(), any(byte[].class), eq("image/png"), anyMap()))
                .thenReturn(Mono.just(respostaGeminiComMarkdown));
        when(disciplinaRepository.findAllById(any())).thenReturn(List.of(prg04));
        when(matriculaRepository.findByOfertaDisciplinaIdAndPerfilEstudanteId(101L, 300L))
                .thenReturn(Optional.empty());
        when(matriculaRepository.findByPerfilEstudanteIdAndDiarioSuapLocalIgnoreCaseAndOrigemMatricula(
                eq(300L), anyString(), eq(br.com.ifba.infrastructure.enums.OrigemMatriculaEnum.PRINT_SUAP_LOCAL)))
                .thenReturn(Optional.empty());
        when(matriculaRepository.save(any(br.com.ifba.matricula.entity.Matricula.class))).thenAnswer(inv -> {
            br.com.ifba.matricula.entity.Matricula m = inv.getArgument(0);
            m.setId(900L);
            return m;
        });

        br.com.ifba.ia.dto.PrintSuapExtracaoResponseDto resp = service.extrairPrintSuap(
                null, pngMinimo, "horarios-suap.png", 11L);

        assertEquals(300L, resp.getPerfilEstudanteId());
        assertEquals(1, resp.getTotalDiariosExtraidos());
        assertEquals(1, resp.getTotalMatriculasOficiaisCriadas());
        assertEquals(0, resp.getTotalMatriculasLocaisCriadas());
        assertEquals(1, resp.getItens().size());
        assertEquals(101L, resp.getItens().get(0).getOfertaDisciplinaId());
        assertEquals("OFICIAL_VINCULADA", resp.getItens().get(0).getTipoRegistro());
        assertFalse(Boolean.TRUE.equals(resp.getItens().get(0).getMesclavel()));

        ArgumentCaptor<br.com.ifba.matricula.entity.Matricula> matCaptor =
                ArgumentCaptor.forClass(br.com.ifba.matricula.entity.Matricula.class);
        verify(matriculaRepository).save(matCaptor.capture());
        assertEquals(101L, matCaptor.getValue().getOfertaDisciplinaId());
        assertEquals(br.com.ifba.infrastructure.enums.StatusMatriculaEnum.CURSANDO, matCaptor.getValue().getStatus());
        assertFalse(Boolean.TRUE.equals(matCaptor.getValue().getMesclavel()));
    }

    private Usuario criarUsuario(Long id, PapelUsuarioEnum papel) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNomeCompleto("Usuário Teste " + id);
        usuario.setPapelPrincipal(papel);
        usuario.setAtivo(Boolean.TRUE);
        return usuario;
    }

    private OfertaDisciplina criarOferta(Long id, Long cursoId, Long disciplinaId, Long docenteId) {
        OfertaDisciplina oferta = new OfertaDisciplina();
        oferta.setId(id);
        oferta.setCursoId(cursoId);
        oferta.setDisciplinaId(disciplinaId);
        oferta.setDocenteResponsavelId(docenteId);
        oferta.setDiarioSuap("20261.ADS." + id);
        oferta.setAtiva(Boolean.TRUE);
        return oferta;
    }

    private Disciplina criarDisciplina(Long id, String codigo, String sigla, String nome) {
        Disciplina disciplina = new Disciplina();
        disciplina.setId(id);
        disciplina.setCursoId(1L);
        disciplina.setCodigo(codigo);
        disciplina.setSigla(sigla);
        disciplina.setNome(nome);
        disciplina.setCargaHorariaTotal(60);
        disciplina.setCargaHorariaTeorica(30);
        disciplina.setCargaHorariaPratica(30);
        disciplina.setEmenta("Modelagem conceitual, lógico e normalização até 3FN.");
        disciplina.setObjetivos("Capacitar o estudante em modelagem e SQL.");
        disciplina.setBibliografiaBasica("Elmasri & Navathe - Sistemas de Banco de Dados.");
        return disciplina;
    }

    private PerfilEstudante criarPerfilEstudante(Long id, Long usuarioId, Long cursoId) {
        PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(id);
        perfil.setUsuarioId(usuarioId);
        perfil.setCursoId(cursoId);
        perfil.setAtivo(Boolean.TRUE);
        return perfil;
    }
}
