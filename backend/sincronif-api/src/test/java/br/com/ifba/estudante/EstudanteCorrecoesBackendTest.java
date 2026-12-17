package br.com.ifba.estudante;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.classroom.service.GoogleClassroomIService;
import br.com.ifba.classroom.service.GoogleClassroomService;
import br.com.ifba.client.GoogleClassroomWebClient;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.DocenteResumoResponseDto;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.PerfilDocenteService;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.estudante.service.PerfilEstudanteService;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.PasswordHashService;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.dto.MinhaMatriculaResponseDto;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.matricula.service.MatriculaService;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.oferta.service.OfertaDisciplinaService;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.pessoal.dto.EventoPessoalAtualizarPorIdRequestDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.pessoal.service.EventoPessoalService;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.AlertaDeslocamentoRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoService;
import br.com.ifba.sessaoaula.service.SessaoAulaService;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários das correções de perfil estudantil (UPSERT da rotina),
 * conclusão de tarefas pessoais (incluindo TCC/IA e horários em branco),
 * listagem de docentes ativos para TCC e nomes reais de disciplinas em matrículas.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class EstudanteCorrecoesBackendTest {

    @Mock
    private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private CursoRepository cursoRepository;
    @Mock
    private TurmaBaseRepository turmaBaseRepository;
    @Mock
    private ScopedRbacService scopedRbacService;
    @Mock
    private EventoPessoalRepository eventoPessoalRepository;
    @Mock
    private ClassroomAtividadeRepository classroomAtividadeRepository;
    @Mock
    private ClassroomTurmaRepository classroomTurmaRepository;
    @Mock
    private PeriodoLetivoRepository periodoLetivoRepository;
    @Mock
    private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock
    private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock
    private AuditoriaLogIService auditoriaLogService;
    @Mock
    private PerfilDocenteRepository perfilDocenteRepository;
    @Mock
    private MatriculaRepository matriculaRepository;
    @Mock
    private DisciplinaRepository disciplinaRepository;
    @Mock
    private PasswordHashService passwordHashService;
    @Mock
    private SessaoAulaRepository sessaoAulaRepository;
    @Mock
    private AlertaDeslocamentoRepository alertaDeslocamentoRepository;
    @Mock
    private HorarioOfertaRepository horarioOfertaRepository;
    @Mock
    private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock
    private DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    @Mock
    private SabadoReferenciaRepository sabadoReferenciaRepository;
    @Mock
    private MaterialClassroomRepository materialClassroomRepository;
    @Mock
    private GoogleClassroomWebClient googleClassroomWebClient;

    @AfterEach
    void limparContextoAuth() {
        AuthContextHolder.clear();
    }

    @Test
    @DisplayName("atualizarMeuPerfil cria PerfilEstudante via UPSERT com curso ADS padrão e matricula EST-{usuarioId}")
    void deveFazerUpsertRotinaQuandoPerfilEstudanteNaoExiste() {
        AuthContextHolder.setUsuarioId(42L);

        Usuario estudante = new Usuario();
        estudante.setId(42L);
        estudante.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        estudante.setAtivo(Boolean.TRUE);

        Curso cursoAds = new Curso();
        cursoAds.setId(1L);
        cursoAds.setSigla("ADS");
        cursoAds.setNome("Análise e Desenvolvimento de Sistemas");
        cursoAds.setAtivo(Boolean.TRUE);

        when(usuarioRepository.findById(42L)).thenReturn(Optional.of(estudante));
        when(perfilEstudanteRepository.findByUsuarioId(42L)).thenReturn(Optional.empty());
        when(cursoRepository.findBySiglaIgnoreCase("ADS")).thenReturn(Optional.of(cursoAds));
        when(perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase("EST-42")).thenReturn(false);
        when(perfilEstudanteRepository.save(any(PerfilEstudante.class))).thenAnswer(inv -> {
            PerfilEstudante salvo = inv.getArgument(0);
            if (salvo.getId() == null) {
                salvo.setId(99L);
            }
            return salvo;
        });

        PerfilEstudanteService service = new PerfilEstudanteService(
                perfilEstudanteRepository, usuarioRepository, cursoRepository,
                turmaBaseRepository, scopedRbacService);

        PerfilEstudante entrada = new PerfilEstudante();
        entrada.setId(0L);
        entrada.setCidadeResidencia("João Dourado");
        entrada.setHorarioSaidaCasa(LocalTime.of(17, 45));
        entrada.setMeioTransporte("Ônibus intermunicipal");
        entrada.setTempoMedioDeslocamentoMin(50);
        entrada.setUtilizaTransporteIntermunicipal(Boolean.TRUE);

        PerfilEstudante resultado = service.atualizarMeuPerfil(entrada);

        assertEquals(42L, resultado.getUsuarioId());
        assertEquals(1L, resultado.getCursoId());
        assertEquals("EST-42", resultado.getMatriculaSuap());
        assertEquals("João Dourado", resultado.getCidadeResidencia());
        assertEquals(LocalTime.of(17, 45), resultado.getHorarioSaidaCasa());
        assertEquals("Ônibus intermunicipal", resultado.getMeioTransporte());
        assertEquals(50, resultado.getTempoMedioDeslocamentoMin());
        assertTrue(resultado.getUtilizaTransporteIntermunicipal());
    }

    @Test
    @DisplayName("alterarConcluido permite ao titular concluir Marco de TCC mesmo com editavel=false e geradoPorIa=true")
    void devePermitirConcluirMarcoTccBloqueadoParaTitular() {
        Usuario estudante = new Usuario();
        estudante.setId(42L);
        estudante.setAtivo(Boolean.TRUE);

        EventoPessoal marcoTcc = new EventoPessoal();
        marcoTcc.setId(7L);
        marcoTcc.setUsuarioId(42L);
        marcoTcc.setCategoria(CategoriaEventoPessoalEnum.MARCO_TCC);
        marcoTcc.setTitulo("TCC - Carta de Aceite (+15d)");
        marcoTcc.setDataEvento(LocalDate.of(2026, 4, 15));
        marcoTcc.setEditavel(Boolean.FALSE);
        marcoTcc.setGeradoPorIa(Boolean.TRUE);
        marcoTcc.setConcluido(Boolean.FALSE);

        when(usuarioRepository.findById(42L)).thenReturn(Optional.of(estudante));
        when(eventoPessoalRepository.findByIdAndUsuarioId(7L, 42L)).thenReturn(Optional.of(marcoTcc));
        when(eventoPessoalRepository.save(any(EventoPessoal.class))).thenAnswer(inv -> inv.getArgument(0));

        EventoPessoalService service = new EventoPessoalService(
                eventoPessoalRepository, classroomAtividadeRepository, classroomTurmaRepository,
                usuarioRepository, periodoLetivoRepository, ofertaDisciplinaRepository,
                perfilEstudanteRepository, cursoRepository, eventoAcademicoRepository,
                scopedRbacService, auditoriaLogService);

        EventoPessoal atualizado = service.alterarConcluido(7L, Boolean.TRUE, 42L);
        assertTrue(atualizado.getConcluido());

        when(eventoPessoalRepository.findByIdAndUsuarioId(7L, 99L)).thenReturn(Optional.empty());
        Usuario outro = new Usuario();
        outro.setId(99L);
        outro.setAtivo(Boolean.TRUE);
        when(usuarioRepository.findById(99L)).thenReturn(Optional.of(outro));
        assertThrows(BusinessException.class, () -> service.alterarConcluido(7L, Boolean.FALSE, 99L));
    }

    @Test
    @DisplayName("EventoPessoalAtualizarPorIdRequestDto aceita horaInicio/horaFim vazios sem erro de desserialização")
    void deveDesserializarHorariosVaziosComoNull() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());

        String json = """
                {
                  "titulo": "Estudar PRG04",
                  "dataEvento": "2026-05-10",
                  "horaInicio": "",
                  "horaFim": "   ",
                  "concluido": true
                }
                """;

        EventoPessoalAtualizarPorIdRequestDto dto =
                mapper.readValue(json, EventoPessoalAtualizarPorIdRequestDto.class);
        assertEquals("Estudar PRG04", dto.getTitulo());
        assertEquals(LocalDate.of(2026, 5, 10), dto.getDataEvento());
        assertNull(dto.getHoraInicio());
        assertNull(dto.getHoraFim());
        assertTrue(dto.getConcluido());
    }

    @Test
    @DisplayName("listarDocentesAtivosOrdenadosPorNome retorna apenas docentes ativos ordenados alfabeticamente")
    void deveListarDocentesAtivosOrdenadosAlfabeticamente() {
        PerfilDocente d1 = new PerfilDocente();
        d1.setId(1L);
        d1.setUsuarioId(101L);
        d1.setTitulacao("Doutorado");
        d1.setAreaAtuacao("Engenharia de Software");
        d1.setAtivo(Boolean.TRUE);

        PerfilDocente d2 = new PerfilDocente();
        d2.setId(2L);
        d2.setUsuarioId(102L);
        d2.setTitulacao("Mestrado");
        d2.setAreaAtuacao("Banco de Dados");
        d2.setAtivo(Boolean.TRUE);

        PerfilDocente d3InativoUsuario = new PerfilDocente();
        d3InativoUsuario.setId(3L);
        d3InativoUsuario.setUsuarioId(103L);
        d3InativoUsuario.setAtivo(Boolean.TRUE);

        Usuario u1 = new Usuario();
        u1.setId(101L);
        u1.setNomeCompleto("Zélia Santos");
        u1.setAtivo(Boolean.TRUE);

        Usuario u2 = new Usuario();
        u2.setId(102L);
        u2.setNomeCompleto("Ana Paula Silva");
        u2.setAtivo(Boolean.TRUE);

        Usuario u3 = new Usuario();
        u3.setId(103L);
        u3.setNomeCompleto("Bruno Inativo");
        u3.setAtivo(Boolean.FALSE);

        when(perfilDocenteRepository.findByAtivoTrue()).thenReturn(List.of(d1, d2, d3InativoUsuario));
        when(usuarioRepository.findAllById(any())).thenReturn(List.of(u1, u2, u3));

        PerfilDocenteService service = new PerfilDocenteService(perfilDocenteRepository, usuarioRepository);
        List<DocenteResumoResponseDto> lista = service.listarDocentesAtivosOrdenadosPorNome();

        assertEquals(2, lista.size());
        assertEquals("Ana Paula Silva", lista.get(0).getNomeCompleto());
        assertEquals("Zélia Santos", lista.get(1).getNomeCompleto());
    }

    @Test
    @DisplayName("listarMinhasMatriculas resolve codigoDisciplina, nomeDisciplina e diarioSuap da disciplina real")
    void deveRetornarNomeRealDaDisciplinaNasMinhasMatriculas() {
        AuthContextHolder.setUsuarioId(42L);

        PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(10L);
        perfil.setUsuarioId(42L);
        perfil.setCursoId(1L);

        Matricula matricula = new Matricula();
        matricula.setId(500L);
        matricula.setPerfilEstudanteId(10L);
        matricula.setOfertaDisciplinaId(20L);
        matricula.setStatus(StatusMatriculaEnum.CURSANDO);

        OfertaDisciplina oferta = new OfertaDisciplina();
        oferta.setId(20L);
        oferta.setDisciplinaId(30L);
        oferta.setDiarioSuap("20261.ADS.PRG04");
        oferta.setCodigoOferta("PRG04-2026.1");
        oferta.setCursoId(1L);

        Disciplina disciplina = new Disciplina();
        disciplina.setId(30L);
        disciplina.setCodigo("PRG04");
        disciplina.setSigla("PRG04");
        disciplina.setNome("Programação Web");

        when(perfilEstudanteRepository.findByUsuarioId(42L)).thenReturn(Optional.of(perfil));
        when(matriculaRepository.findByPerfilEstudanteId(10L, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(matricula)));
        when(ofertaDisciplinaRepository.findAllById(any())).thenReturn(List.of(oferta));
        when(disciplinaRepository.findAllById(any())).thenReturn(List.of(disciplina));

        MatriculaService service = new MatriculaService(
                matriculaRepository, ofertaDisciplinaRepository, disciplinaRepository,
                perfilEstudanteRepository, usuarioRepository, periodoLetivoRepository,
                passwordHashService);

        List<MinhaMatriculaResponseDto> resultado = service.listarMinhasMatriculas();

        assertEquals(1, resultado.size());
        assertEquals(20L, resultado.get(0).getOfertaDisciplinaId());
        assertEquals("PRG04", resultado.get(0).getCodigoDisciplina());
        assertEquals("Programação Web", resultado.get(0).getNomeDisciplina());
        assertEquals("20261.ADS.PRG04", resultado.get(0).getDiarioSuap());
    }

    @Test
    @DisplayName("SessaoAulaService e OfertaDisciplinaService filtram estritamente por matrículas CURSANDO (paridade com Aula Única e sem fallback ADS)")
    void deveFiltrarSessoesEOfertasEstritamentePorMatriculasAtivasDoEstudante() {
        AuthContextHolder.setUsuarioId(42L);
        LocalDate dataAula = LocalDate.of(2026, 12, 16);

        Usuario tiago = new Usuario();
        tiago.setId(42L);
        tiago.setNomeCompleto("Tiago Nascimento Prado");
        tiago.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        tiago.setAtivo(Boolean.TRUE);

        PerfilEstudante perfilTiago = new PerfilEstudante();
        perfilTiago.setId(10L);
        perfilTiago.setUsuarioId(42L);
        perfilTiago.setCursoId(1L);
        perfilTiago.setCidadeResidencia("São Gabriel");
        perfilTiago.setHorarioSaidaCasa(LocalTime.of(16, 40));
        perfilTiago.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        perfilTiago.setAtivo(Boolean.TRUE);

        Matricula matPrg04 = new Matricula();
        matPrg04.setOfertaDisciplinaId(101L);
        matPrg04.setPerfilEstudanteId(10L);
        matPrg04.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula matDiv06 = new Matricula();
        matDiv06.setOfertaDisciplinaId(102L);
        matDiv06.setPerfilEstudanteId(10L);
        matDiv06.setStatus(StatusMatriculaEnum.CURSANDO);

        SessaoAula sessaoPrg04 = new SessaoAula();
        sessaoPrg04.setId(1L);
        sessaoPrg04.setCursoId(1L);
        sessaoPrg04.setOfertaDisciplinaId(101L);
        sessaoPrg04.setFaixaHorarioId(2L);
        sessaoPrg04.setDataAula(dataAula);
        sessaoPrg04.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula sessaoSgt05NaoMatriculada = new SessaoAula();
        sessaoSgt05NaoMatriculada.setId(2L);
        sessaoSgt05NaoMatriculada.setCursoId(1L);
        sessaoSgt05NaoMatriculada.setOfertaDisciplinaId(201L);
        sessaoSgt05NaoMatriculada.setFaixaHorarioId(3L);
        sessaoSgt05NaoMatriculada.setDataAula(dataAula);
        sessaoSgt05NaoMatriculada.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula sessaoPooNaoMatriculada = new SessaoAula();
        sessaoPooNaoMatriculada.setId(3L);
        sessaoPooNaoMatriculada.setCursoId(1L);
        sessaoPooNaoMatriculada.setOfertaDisciplinaId(202L);
        sessaoPooNaoMatriculada.setFaixaHorarioId(2L);
        sessaoPooNaoMatriculada.setDataAula(dataAula);
        sessaoPooNaoMatriculada.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        when(usuarioRepository.findById(42L)).thenReturn(Optional.of(tiago));
        when(perfilEstudanteRepository.findByUsuarioId(42L)).thenReturn(Optional.of(perfilTiago));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(10L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(matPrg04, matDiv06));
        when(sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(dataAula))
                .thenReturn(List.of(sessaoPrg04, sessaoSgt05NaoMatriculada, sessaoPooNaoMatriculada));

        AlertaDeslocamentoService alertaService = new AlertaDeslocamentoService(
                alertaDeslocamentoRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, usuarioRepository, perfilDocenteRepository,
                ofertaDisciplinaRepository);

        SessaoAulaService sessaoService = new SessaoAulaService(
                sessaoAulaRepository, alertaService, cursoRepository,
                ofertaDisciplinaRepository, horarioOfertaRepository,
                faixaHorarioCampusRepository, perfilDocenteRepository, usuarioRepository,
                perfilEstudanteRepository, matriculaRepository);

        // Resumo do Dia do estudante vê APENAS PRG04 (1 aula), nunca SGT05 nem POO
        Page<SessaoAula> aulasTiagoNoDia = sessaoService.findByDataAula(dataAula, PageRequest.of(0, 50));
        assertEquals(1, aulasTiagoNoDia.getTotalElements());
        assertEquals(101L, aulasTiagoNoDia.getContent().get(0).getOfertaDisciplinaId());

        // Paridade com Painel do Dia do docente: AlertaDeslocamentoService marca PRG04 como Aula Única (1) para Tiago
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                Set.of(101L, 201L, 202L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(matPrg04));
        when(perfilEstudanteRepository.findAllById(Set.of(10L))).thenReturn(List.of(perfilTiago));
        when(alertaDeslocamentoRepository.findByDataReferencia(dataAula)).thenReturn(List.of());
        when(alertaDeslocamentoRepository.findBySessaoAulaId(any())).thenReturn(Optional.empty());

        AlertaDeslocamento alertaPrg04 = alertaService.calcularAlertasTempoRealDoDia(dataAula).stream()
                .filter(a -> Long.valueOf(1L).equals(a.getSessaoAulaId()))
                .findFirst()
                .orElseThrow();
        assertEquals(1, alertaPrg04.getQtdAlunosAulaUnica());

        // OfertaDisciplinaService.findAll retorna somente PRG04 e DIV06 para Tiago
        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(101L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setCursoId(1L);

        OfertaDisciplina ofertaDiv06 = new OfertaDisciplina();
        ofertaDiv06.setId(102L);
        ofertaDiv06.setDisciplinaId(12L);
        ofertaDiv06.setCursoId(1L);

        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04, ofertaDiv06));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of());

        OfertaDisciplinaService ofertaService = new OfertaDisciplinaService(
                ofertaDisciplinaRepository, horarioOfertaRepository, sessaoAulaRepository,
                cursoRepository, periodoLetivoRepository, diaCalendarioBaseRepository,
                sabadoReferenciaRepository, disciplinaRepository, turmaBaseRepository,
                perfilDocenteRepository, perfilEstudanteRepository, matriculaRepository,
                usuarioRepository);

        Page<OfertaDisciplina> ofertasEstudante = ofertaService.findAll(PageRequest.of(0, 100));
        assertEquals(2, ofertasEstudante.getTotalElements());

        // Sem matrículas ativas: retorna lista vazia (NUNCA faz fallback para todas as aulas de ADS)
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(10L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of());
        Page<SessaoAula> aulasSemMatricula = sessaoService.findByDataAula(dataAula, PageRequest.of(0, 50));
        assertTrue(aulasSemMatricula.isEmpty());
        assertTrue(ofertaService.findAll(PageRequest.of(0, 100)).isEmpty());
    }

    @Test
    @DisplayName("GoogleClassroomService em modo demonstração/sem OAuth sincroniza exclusivamente disciplinas com matrícula CURSANDO e remove turmas obsoletas")
    void deveSincronizarClassroomModoDemoApenasParaDisciplinasMatriculadas() {
        PerfilEstudante perfilTiago = new PerfilEstudante();
        perfilTiago.setId(10L);
        perfilTiago.setUsuarioId(42L);
        perfilTiago.setCursoId(1L);
        perfilTiago.setAtivo(Boolean.TRUE);

        Matricula matPrg04 = new Matricula();
        matPrg04.setPerfilEstudanteId(10L);
        matPrg04.setOfertaDisciplinaId(101L);
        matPrg04.setStatus(StatusMatriculaEnum.CURSANDO);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(101L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDiarioSuap("20261.ADS.PRG04");
        ofertaPrg04.setCodigoOferta("PRG04-2026.1");
        ofertaPrg04.setSalaPadrao("Lab 02");

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setSigla("PRG04");
        prg04.setNome("Programação Web");

        MaterialClassroom atividadePrg04 = new MaterialClassroom();
        atividadePrg04.setId(701L);
        atividadePrg04.setOfertaDisciplinaId(101L);
        atividadePrg04.setTipoMaterial(TipoMaterialClassroomEnum.ATIVIDADE);
        atividadePrg04.setTitulo("Entrega API REST Spring Boot");
        atividadePrg04.setConteudoExtraido("Implementar endpoints REST com testes.");
        atividadePrg04.setDataEntregaLimite(OffsetDateTime.now().plusDays(3));

        ClassroomTurma turmaObsoletaSgt05 = new ClassroomTurma();
        turmaObsoletaSgt05.setId(900L);
        turmaObsoletaSgt05.setUsuarioId(42L);
        turmaObsoletaSgt05.setGoogleCourseId("SYNC-OFERTA-999");
        turmaObsoletaSgt05.setNome("SGT05 · Tópicos em TI");

        ClassroomTurma turmaSalvaPrg04 = new ClassroomTurma();
        turmaSalvaPrg04.setId(901L);
        turmaSalvaPrg04.setUsuarioId(42L);
        turmaSalvaPrg04.setGoogleCourseId("SYNC-OFERTA-101");
        turmaSalvaPrg04.setNome("PRG04 · Programação Web");

        when(perfilEstudanteRepository.findByUsuarioId(42L)).thenReturn(Optional.of(perfilTiago));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(10L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(matPrg04));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04));
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(42L))
                .thenReturn(List.of(turmaObsoletaSgt05))
                .thenReturn(List.of(turmaSalvaPrg04))
                .thenReturn(List.of(turmaSalvaPrg04));
        when(classroomAtividadeRepository.listarPorUsuarioETurmaOrdenadas(42L, 900L))
                .thenReturn(List.of());
        when(classroomTurmaRepository.findByUsuarioIdAndGoogleCourseId(42L, "SYNC-OFERTA-101"))
                .thenReturn(Optional.empty());
        when(classroomTurmaRepository.save(any(ClassroomTurma.class))).thenReturn(turmaSalvaPrg04);
        when(materialClassroomRepository.findByOfertaDisciplinaId(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(atividadePrg04)));
        when(classroomAtividadeRepository.findByUsuarioIdAndGoogleCourseIdAndGoogleCourseworkId(
                42L, "SYNC-OFERTA-101", "SYNC-MAT-701"))
                .thenReturn(Optional.empty());
        when(classroomAtividadeRepository.save(any(ClassroomAtividade.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(classroomAtividadeRepository.contarPorTurmaEStatus(42L, GoogleClassroomWebClient.STATUS_PENDENTE))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{901L, 1L}));
        when(classroomAtividadeRepository.listarPorUsuarioOrdenadas(42L)).thenReturn(List.of());

        GoogleClassroomService service = new GoogleClassroomService(
                googleClassroomWebClient,
                classroomTurmaRepository,
                classroomAtividadeRepository,
                auditoriaLogService,
                perfilEstudanteRepository,
                matriculaRepository,
                ofertaDisciplinaRepository,
                disciplinaRepository,
                materialClassroomRepository
        );

        GoogleClassroomIService.ResultadoSincronizacao resultado = service.sincronizar(42L, "DEMO_SYNC");

        assertEquals(1, resultado.turmas().size());
        assertEquals("PRG04 · Programação Web", resultado.turmas().get(0).turma().getNome());
        assertEquals(1L, resultado.totalPendentes());
        verify(classroomTurmaRepository).delete(turmaObsoletaSgt05);
        verify(googleClassroomWebClient, never()).listarTurmasAtivas(any());
    }

    @Test
    @DisplayName("SessaoAulaService.alterarStatus aceita NEGADA e ASSINCRONA sem erro 500 mesmo quando recálculo em cascata falha")
    void deveAlterarStatusSessaoParaNegadaEAssincronaSemErro500MesmoSeCascataFalhar() {
        AuthContextHolder.setUsuarioId(10L);
        LocalDate dataAula = LocalDate.of(2026, 12, 18);

        Usuario docente = new Usuario();
        docente.setId(10L);
        docente.setNomeCompleto("Prof. Jonatas Bastos");
        docente.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        docente.setAtivo(Boolean.TRUE);

        PerfilDocente perfilDocente = new PerfilDocente();
        perfilDocente.setId(100L);
        perfilDocente.setUsuarioId(10L);
        perfilDocente.setAtivo(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(101L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        SessaoAula sessao = new SessaoAula();
        sessao.setId(501L);
        sessao.setCursoId(1L);
        sessao.setOfertaDisciplinaId(101L);
        sessao.setDocenteEfetivoId(100L);
        sessao.setDataAula(dataAula);
        sessao.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService alertaMock =
                org.mockito.Mockito.mock(br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService.class);

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(docente));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilDocente));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04));
        when(sessaoAulaRepository.findByIdAndExcluidoEmIsNull(501L)).thenReturn(Optional.of(sessao));
        when(sessaoAulaRepository.save(any(SessaoAula.class))).thenAnswer(inv -> inv.getArgument(0));
        when(alertaMock.recalcularCascataDoDia(dataAula))
                .thenThrow(new RuntimeException("Erro simulado de coluna legada em alertas_deslocamento"));
        when(alertaMock.calcularAlertasTempoRealDoDia(dataAula)).thenReturn(List.of());

        SessaoAulaService sessaoService = new SessaoAulaService(
                sessaoAulaRepository, alertaMock, cursoRepository,
                ofertaDisciplinaRepository, horarioOfertaRepository,
                faixaHorarioCampusRepository, perfilDocenteRepository, usuarioRepository,
                perfilEstudanteRepository, matriculaRepository);

        br.com.ifba.sessaoaula.service.AlteracaoStatusSessaoResultado resNegada =
                sessaoService.alterarStatus(501L, StatusSessaoAulaEnum.NEGADA, "   ");
        assertEquals(StatusSessaoAulaEnum.NEGADA, resNegada.sessaoAtualizada().getStatus());
        assertEquals(Boolean.FALSE, resNegada.sessaoAtualizada().getConfirmadaPeloDocente());
        assertNull(resNegada.sessaoAtualizada().getComentarioDocente());

        br.com.ifba.sessaoaula.service.AlteracaoStatusSessaoResultado resAssincrona =
                sessaoService.alterarStatus(501L, StatusSessaoAulaEnum.ASSINCRONA, "Atividade no Classroom");
        assertEquals(StatusSessaoAulaEnum.ASSINCRONA, resAssincrona.sessaoAtualizada().getStatus());
        assertEquals(Boolean.FALSE, resAssincrona.sessaoAtualizada().getConfirmadaPeloDocente());
        assertEquals("Atividade no Classroom", resAssincrona.sessaoAtualizada().getComentarioDocente());
    }
}
