package br.com.ifba.agenda.service;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.agenda.dto.MinhaAgendaMesResponseDto;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários da {@link MinhaAgendaService} validando o isolamento estrito
 * por curso, modalidade e matrículas ativas para estudantes e membros de DA com
 * perfil estudantil, bem como a preservação do comportamento geral para docentes e admins.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class MinhaAgendaServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock
    private PerfilDocenteRepository perfilDocenteRepository;
    @Mock
    private DocenteCursoRepository docenteCursoRepository;
    @Mock
    private MatriculaRepository matriculaRepository;
    @Mock
    private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock
    private SessaoAulaRepository sessaoAulaRepository;
    @Mock
    private DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    @Mock
    private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock
    private HorarioOfertaRepository horarioOfertaRepository;
    @Mock
    private DisciplinaRepository disciplinaRepository;
    @Mock
    private CursoRepository cursoRepository;
    @Mock
    private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock
    private EventoPessoalRepository eventoPessoalRepository;
    @Mock
    private ClassroomAtividadeRepository classroomAtividadeRepository;
    @Mock
    private ClassroomTurmaRepository classroomTurmaRepository;
    @Mock
    private TurmaBaseRepository turmaBaseRepository;

    @InjectMocks
    private MinhaAgendaService minhaAgendaService;

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    private Curso cursoAds;
    private Curso cursoMind;
    private FaixaHorarioCampus faixaNoite1;
    private YearMonth mesFuturo;

    @BeforeEach
    void setUp() {
        cursoAds = new Curso();
        cursoAds.setId(1L);
        cursoAds.setModalidadeId(10L);
        cursoAds.setCodigo("ADS");
        cursoAds.setSigla("ADS");
        cursoAds.setNome("Análise e Desenvolvimento de Sistemas");
        cursoAds.setAtivo(Boolean.TRUE);

        cursoMind = new Curso();
        cursoMind.setId(2L);
        cursoMind.setModalidadeId(20L);
        cursoMind.setCodigo("MIND");
        cursoMind.setSigla("MIND");
        cursoMind.setNome("Manutenção Industrial");
        cursoMind.setAtivo(Boolean.TRUE);

        faixaNoite1 = new FaixaHorarioCampus();
        faixaNoite1.setId(100L);
        faixaNoite1.setCodigo("N1");
        faixaNoite1.setHoraInicio(LocalTime.of(17, 20));
        faixaNoite1.setHoraFim(LocalTime.of(18, 50));

        mesFuturo = YearMonth.now(ZONA_BAHIA).plusMonths(1);
    }

    @Test
    @DisplayName("Estudante de ADS vê apenas aulas e provas das matrículas ativas, eventos gerais de ADS/campus, calendário da modalidade e seus eventos pessoais/Classroom")
    void deveFiltrarEstritamenteAgendaDeEstudanteAds() {
        final Long usuarioId = 50L;
        final Long perfilId = 500L;
        final Long ofertaPrg04 = 1001L;
        final Long ofertaNaoMatriculadaAds = 1002L;
        final Long ofertaMind = 2001L;

        final Usuario estudante = criarUsuario(usuarioId, PapelUsuarioEnum.ESTUDANTE);
        final PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(perfilId);
        perfil.setUsuarioId(usuarioId);
        perfil.setCursoId(cursoAds.getId());
        perfil.setAtivo(Boolean.TRUE);

        final Matricula matriculaAtiva = new Matricula();
        matriculaAtiva.setId(1L);
        matriculaAtiva.setPerfilEstudanteId(perfilId);
        matriculaAtiva.setOfertaDisciplinaId(ofertaPrg04);
        matriculaAtiva.setStatus(StatusMatriculaEnum.CURSANDO);

        final DiaCalendarioBase diaSuperior = new DiaCalendarioBase();
        diaSuperior.setId(11L);
        diaSuperior.setModalidadeId(10L);
        diaSuperior.setDataReferencia(mesFuturo.atDay(19));
        diaSuperior.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        diaSuperior.setTitulo("Sábado Letivo Superior");

        final DiaCalendarioBase diaIntegrado = new DiaCalendarioBase();
        diaIntegrado.setId(12L);
        diaIntegrado.setModalidadeId(20L);
        diaIntegrado.setDataReferencia(mesFuturo.atDay(19));
        diaIntegrado.setTipoDia(TipoDiaCalendarioEnum.CONSELHO_CLASSE);
        diaIntegrado.setTitulo("Conselho Integrado");

        final EventoAcademico provaPrg04 = criarEventoAcademico(
                21L, "Prova PRG04", mesFuturo.atDay(14),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), ofertaPrg04);

        final EventoAcademico provaAdsNaoMatriculada = criarEventoAcademico(
                22L, "Prova Disciplina Não Matriculada", mesFuturo.atDay(15),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), ofertaNaoMatriculadaAds);

        final EventoAcademico eventoDaAds = criarEventoAcademico(
                23L, "Roda de Conversa DA ADS", mesFuturo.atDay(16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoAds.getId(), null);

        final EventoAcademico eventoDaMind = criarEventoAcademico(
                24L, "Palestra MIND", mesFuturo.atDay(16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoMind.getId(), null);

        final EventoAcademico provaMind = criarEventoAcademico(
                25L, "Prova Prática MIND", mesFuturo.atDay(15),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoMind.getId(), ofertaMind);

        final EventoAcademico eventoCampusGeral = criarEventoAcademico(
                26L, "Semana Acadêmica IFBA", mesFuturo.atDay(17),
                CamadaEventoEnum.GERAL_CAMPUS, TipoEventoAcademicoEnum.EVENTO_CURSO,
                null, null);

        final SessaoAula sessaoPrg04 = new SessaoAula();
        sessaoPrg04.setId(31L);
        sessaoPrg04.setCursoId(cursoAds.getId());
        sessaoPrg04.setOfertaDisciplinaId(ofertaPrg04);
        sessaoPrg04.setFaixaHorarioId(faixaNoite1.getId());
        sessaoPrg04.setDataAula(mesFuturo.atDay(14));
        sessaoPrg04.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        final OfertaDisciplina ofertaEntidade = new OfertaDisciplina();
        ofertaEntidade.setId(ofertaPrg04);
        ofertaEntidade.setDisciplinaId(700L);

        final Disciplina disciplinaPrg04 = new Disciplina();
        disciplinaPrg04.setId(700L);
        disciplinaPrg04.setCodigo("PRG04");
        disciplinaPrg04.setSigla("PRG04");
        disciplinaPrg04.setNome("Programação Web");

        final EventoPessoal eventoPessoal = new EventoPessoal();
        eventoPessoal.setId(41L);
        eventoPessoal.setUsuarioId(usuarioId);
        eventoPessoal.setCategoria(CategoriaEventoPessoalEnum.PLANO_ESTUDO_IA);
        eventoPessoal.setTitulo("Revisar Spring Boot");
        eventoPessoal.setDataEvento(mesFuturo.atDay(14));
        eventoPessoal.setHoraInicio(LocalTime.of(15, 0));
        eventoPessoal.setHoraFim(LocalTime.of(16, 30));
        eventoPessoal.setConcluido(Boolean.FALSE);
        eventoPessoal.setEditavel(Boolean.TRUE);

        final ClassroomTurma turmaClassroom = new ClassroomTurma();
        turmaClassroom.setId(81L);
        turmaClassroom.setUsuarioId(usuarioId);
        turmaClassroom.setNome("PRG04 - 2026.2");

        final ClassroomAtividade atividadeClassroom = new ClassroomAtividade();
        atividadeClassroom.setId(91L);
        atividadeClassroom.setUsuarioId(usuarioId);
        atividadeClassroom.setTurmaId(81L);
        atividadeClassroom.setTitulo("Entrega API REST");
        atividadeClassroom.setDataEntrega(OffsetDateTime.of(mesFuturo.atDay(18), LocalTime.of(22, 0), ZoneOffset.ofHours(-3)));
        atividadeClassroom.setStatusEntrega("PENDENTE");
        atividadeClassroom.setLinkClassroom("https://classroom.google.com/c/123");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(estudante));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaNoite1));
        when(perfilEstudanteRepository.findByUsuarioId(usuarioId)).thenReturn(Optional.of(perfil));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(perfilId, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(matriculaAtiva));
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of(diaSuperior, diaIntegrado));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(
                mesFuturo.atDay(1), mesFuturo.atEndOfMonth()))
                .thenReturn(List.of(
                        provaPrg04,
                        provaAdsNaoMatriculada,
                        eventoDaAds,
                        eventoDaMind,
                        provaMind,
                        eventoCampusGeral
                ));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                Set.of(ofertaPrg04), mesFuturo.atDay(1), mesFuturo.atEndOfMonth()))
                .thenReturn(List.of(sessaoPrg04));
        when(ofertaDisciplinaRepository.findAllById(Set.of(ofertaPrg04))).thenReturn(List.of(ofertaEntidade));
        when(disciplinaRepository.findAllById(Set.of(700L))).thenReturn(List.of(disciplinaPrg04));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                usuarioId, mesFuturo.atDay(1), mesFuturo.atEndOfMonth()))
                .thenReturn(List.of(eventoPessoal));
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(usuarioId), any(), any()))
                .thenReturn(List.of(atividadeClassroom));
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioId))
                .thenReturn(List.of(turmaClassroom));

        // Mesmo tentando passar cursoCodigo=MIND, estudante de ADS permanece isolado ao próprio curso
        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioId, mesFuturo.getYear(), mesFuturo.getMonthValue(), "MIND");

        assertTrue(resposta.perfilEscopoEstudante());
        assertEquals("ADS", resposta.cursoSigla());
        assertEquals("Análise e Desenvolvimento de Sistemas", resposta.cursoNome());

        final Set<String> idsRetornados = resposta.eventos().stream()
                .map(MinhaAgendaEventoDto::id)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(idsRetornados.contains("calendario-11"), "Deve conter dia da modalidade do curso ADS");
        assertFalse(idsRetornados.contains("calendario-12"), "Não deve conter dia de outra modalidade");

        assertTrue(idsRetornados.contains("evento-21"), "Deve conter prova da disciplina matriculada");
        assertFalse(idsRetornados.contains("evento-22"), "Não deve conter prova de disciplina de ADS não matriculada");
        assertTrue(idsRetornados.contains("evento-23"), "Deve conter evento geral/DA do curso ADS");
        assertFalse(idsRetornados.contains("evento-24"), "Não deve conter evento geral/DA de MIND");
        assertFalse(idsRetornados.contains("evento-25"), "Não deve conter prova de MIND");
        assertTrue(idsRetornados.contains("evento-26"), "Deve conter evento geral do campus (cursoId == null)");

        final MinhaAgendaEventoDto dtoProvaPrg04 = resposta.eventos().stream()
                .filter(e -> "evento-21".equals(e.id()))
                .findFirst()
                .orElseThrow();
        assertEquals("PRG04", dtoProvaPrg04.disciplinaCodigo(), "Prova deve expor código da disciplina");
        assertEquals("Programação Web", dtoProvaPrg04.disciplinaNome(), "Prova deve expor nome da disciplina");

        assertTrue(idsRetornados.contains("sessao-31"), "Deve conter aula da disciplina matriculada");
        assertTrue(idsRetornados.contains("pessoal-41"), "Deve conter evento pessoal do usuário logado");
        assertTrue(idsRetornados.contains("classroom-91"), "Deve conter atividade Classroom do usuário logado");
        assertEquals(6, idsRetornados.size());

        verify(sessaoAulaRepository, never()).findByDataAulaBetweenAndExcluidoEmIsNull(any(), any());
    }

    @Test
    @DisplayName("Membro de DA com PerfilEstudante ativo sem matrículas recebe zero aulas/provas de ofertas mas vê eventos do seu curso e campus")
    void deveAplicarEscopoEstudanteParaMembroDaComPerfilEstudante() {
        final Long usuarioId = 60L;
        final Long perfilId = 600L;

        final Usuario membroDa = criarUsuario(usuarioId, PapelUsuarioEnum.MEMBRO_DA);
        final PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(perfilId);
        perfil.setUsuarioId(usuarioId);
        perfil.setCursoId(cursoAds.getId());
        perfil.setAtivo(Boolean.TRUE);

        final EventoAcademico eventoDaAds = criarEventoAcademico(
                23L, "Assembleia DA ADS", mesFuturo.atDay(16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoAds.getId(), null);
        final EventoAcademico eventoMind = criarEventoAcademico(
                24L, "Evento MIND", mesFuturo.atDay(16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoMind.getId(), null);
        final EventoAcademico provaOfertaAds = criarEventoAcademico(
                25L, "Prova Oferta ADS", mesFuturo.atDay(16),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), 1001L);

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(membroDa));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of());
        when(perfilEstudanteRepository.findByUsuarioId(usuarioId)).thenReturn(Optional.of(perfil));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(perfilId, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of());
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of());
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(eventoDaAds, eventoMind, provaOfertaAds));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(usuarioId), any(), any())).thenReturn(List.of());
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(usuarioId), any(), any()))
                .thenReturn(List.of());

        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioId, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);

        assertTrue(resposta.perfilEscopoEstudante());
        assertEquals("ADS", resposta.cursoSigla());
        assertEquals(1, resposta.eventos().size());
        assertEquals("evento-23", resposta.eventos().get(0).id());
        verify(sessaoAulaRepository, never()).findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                any(), any(), any());
    }

    @Test
    @DisplayName("Super Admin mantém comportamento geral com filtro opcional por curso sem restrição de matrículas")
    void deveManterComportamentoGeralParaSuperAdmin() {
        final Long usuarioId = 70L;
        final Usuario superAdmin = criarUsuario(usuarioId, PapelUsuarioEnum.SUPER_ADMIN);

        final EventoAcademico eventoAds = criarEventoAcademico(
                21L, "Evento ADS", mesFuturo.atDay(14),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_CURSO,
                cursoAds.getId(), null);
        final EventoAcademico eventoMind = criarEventoAcademico(
                22L, "Evento MIND", mesFuturo.atDay(15),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_CURSO,
                cursoMind.getId(), null);

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(superAdmin));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of());
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of());
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(eventoAds, eventoMind));
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of());
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(usuarioId), any(), any())).thenReturn(List.of());
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(usuarioId), any(), any()))
                .thenReturn(List.of());

        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioId, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);

        assertFalse(resposta.perfilEscopoEstudante());
        assertEquals(2, resposta.eventos().size());
        verify(perfilEstudanteRepository, never()).findByUsuarioId(any());
        verify(matriculaRepository, never()).findByPerfilEstudanteIdAndStatus(any(), any());
    }

    @Test
    @DisplayName("Docente vê na Minha Agenda apenas suas sessões, eventos das suas ofertas/criados por ele, calendário institucional deduplicado da modalidade de seus cursos e seus eventos pessoais")
    void deveIsolarEstritamenteMinhaAgendaDoDocente() {
        final Long usuarioDocenteId = 71L;
        final Long perfilDocenteId = 710L;
        final Long ofertaPrg04Id = 3001L;
        final Long ofertaOutroProfId = 3002L;

        final Usuario docente = criarUsuario(usuarioDocenteId, PapelUsuarioEnum.DOCENTE);
        final PerfilDocente perfilDocente = new PerfilDocente();
        perfilDocente.setId(perfilDocenteId);
        perfilDocente.setUsuarioId(usuarioDocenteId);
        perfilDocente.setAtivo(Boolean.TRUE);

        final DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setId(1L);
        vinculoAds.setPerfilDocenteId(perfilDocenteId);
        vinculoAds.setCursoId(cursoAds.getId());
        vinculoAds.setAtivo(Boolean.TRUE);

        final OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(ofertaPrg04Id);
        ofertaPrg04.setCursoId(cursoAds.getId());
        ofertaPrg04.setDisciplinaId(901L);
        ofertaPrg04.setDocenteResponsavelId(perfilDocenteId);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        final Disciplina disciplinaPrg04 = new Disciplina();
        disciplinaPrg04.setId(901L);
        disciplinaPrg04.setSigla("PRG04");
        disciplinaPrg04.setNome("Programação Web");

        final SessaoAula minhaSessao = new SessaoAula();
        minhaSessao.setId(401L);
        minhaSessao.setCursoId(cursoAds.getId());
        minhaSessao.setOfertaDisciplinaId(ofertaPrg04Id);
        minhaSessao.setDocenteEfetivoId(perfilDocenteId);
        minhaSessao.setFaixaHorarioId(faixaNoite1.getId());
        minhaSessao.setDataAula(mesFuturo.atDay(16));
        minhaSessao.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        final EventoAcademico minhaProva = criarEventoAcademico(
                501L, "Prova PRG04", mesFuturo.atDay(17),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), ofertaPrg04Id);
        minhaProva.setCriadoPorUsuarioId(usuarioDocenteId);

        final EventoAcademico provaOutroProfAds = criarEventoAcademico(
                502L, "Prova SGT04 (Outro Docente)", mesFuturo.atDay(17),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), ofertaOutroProfId);
        provaOutroProfAds.setCriadoPorUsuarioId(999L);

        final EventoAcademico eventoMind = criarEventoAcademico(
                503L, "Evento MIND", mesFuturo.atDay(18),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_CURSO,
                cursoMind.getId(), null);
        eventoMind.setCriadoPorUsuarioId(999L);

        // Dois sábados letivos na mesma data (devem ser deduplicados para 1 só)
        final DiaCalendarioBase sabado1 = new DiaCalendarioBase();
        sabado1.setId(601L);
        sabado1.setModalidadeId(cursoAds.getModalidadeId());
        sabado1.setDataReferencia(mesFuturo.atDay(19));
        sabado1.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        sabado1.setTitulo("Sábado Letivo");

        final DiaCalendarioBase sabadoDuplicado = new DiaCalendarioBase();
        sabadoDuplicado.setId(602L);
        sabadoDuplicado.setModalidadeId(cursoAds.getModalidadeId());
        sabadoDuplicado.setDataReferencia(mesFuturo.atDay(19));
        sabadoDuplicado.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        sabadoDuplicado.setTitulo("Sábado Letivo Duplicado");

        final DiaCalendarioBase diaMindModalidade = new DiaCalendarioBase();
        diaMindModalidade.setId(603L);
        diaMindModalidade.setModalidadeId(cursoMind.getModalidadeId());
        diaMindModalidade.setDataReferencia(mesFuturo.atDay(20));
        diaMindModalidade.setTipoDia(TipoDiaCalendarioEnum.CONSELHO_CLASSE);
        diaMindModalidade.setTitulo("Conselho MIND");

        final EventoPessoal pessoalDocente = new EventoPessoal();
        pessoalDocente.setId(701L);
        pessoalDocente.setUsuarioId(usuarioDocenteId);
        pessoalDocente.setCategoria(CategoriaEventoPessoalEnum.GERAL);
        pessoalDocente.setTitulo("Reunião NDE");
        pessoalDocente.setDataEvento(mesFuturo.atDay(16));
        pessoalDocente.setConcluido(Boolean.FALSE);
        pessoalDocente.setEditavel(Boolean.TRUE);

        when(usuarioRepository.findById(usuarioDocenteId)).thenReturn(Optional.of(docente));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaNoite1));
        when(perfilDocenteRepository.findByUsuarioId(usuarioDocenteId)).thenReturn(Optional.of(perfilDocente));
        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(perfilDocenteId)).thenReturn(List.of(vinculoAds));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteId)).thenReturn(List.of(ofertaPrg04));
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of(sabado1, sabadoDuplicado, diaMindModalidade));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(minhaProva, provaOutroProfAds, eventoMind));
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(
                eq(perfilDocenteId), any(), any())).thenReturn(List.of(minhaSessao));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                eq(Set.of(ofertaPrg04Id)), any(), any())).thenReturn(List.of(minhaSessao));
        when(ofertaDisciplinaRepository.findAllById(Set.of(ofertaPrg04Id))).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepository.findAllById(Set.of(901L))).thenReturn(List.of(disciplinaPrg04));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(usuarioDocenteId), any(), any())).thenReturn(List.of(pessoalDocente));

        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioDocenteId, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);

        assertEquals(1, resposta.cursos().size(), "Docente de ADS deve ver apenas ADS");
        assertEquals("ADS", resposta.cursos().get(0).sigla());

        final Set<String> ids = resposta.eventos().stream()
                .map(MinhaAgendaEventoDto::id)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(ids.contains("sessao-401"), "Deve conter a própria sessão PRG04");
        assertTrue(ids.contains("evento-501"), "Deve conter a própria prova PRG04");
        assertTrue(ids.contains("calendario-601"), "Deve conter Sábado Letivo único da modalidade ADS");
        assertTrue(ids.contains("pessoal-701"), "Deve conter evento pessoal do docente");

        assertFalse(ids.contains("evento-502"), "Não deve conter prova de outro professor na Minha Agenda");
        assertFalse(ids.contains("evento-503"), "Não deve conter evento de MIND");
        assertFalse(ids.contains("calendario-602"), "Não deve duplicar Sábado Letivo");
        assertFalse(ids.contains("calendario-603"), "Não deve conter dia institucional de outra modalidade");
        assertEquals(4, ids.size());

        final MinhaAgendaEventoDto sessaoDto = resposta.eventos().stream()
                .filter(e -> "sessao-401".equals(e.id()))
                .findFirst()
                .orElseThrow();
        assertEquals("PRG04", sessaoDto.disciplinaCodigo());
        assertEquals("Programação Web", sessaoDto.disciplinaNome());
        assertFalse(Boolean.TRUE.equals(sessaoDto.aulaImpactada()));
        assertNull(sessaoDto.motivoImpacto());

        verify(classroomAtividadeRepository, never()).listarComDataEntregaPorUsuarioNoPeriodo(any(), any(), any());
    }

    @Test
    @DisplayName("Minha Agenda do DOCENTE oculta Sábados Letivos passados e preserva Sábados Letivos futuros")
    void deveOcultarSabadosLetivosPassadosNaMinhaAgendaDocente() {
        final Long usuarioDocenteId = 71L;
        final Long perfilDocenteId = 710L;
        final Usuario docente = criarUsuario(usuarioDocenteId, PapelUsuarioEnum.DOCENTE);

        final PerfilDocente perfilDocente = new PerfilDocente();
        perfilDocente.setId(perfilDocenteId);
        perfilDocente.setUsuarioId(usuarioDocenteId);
        perfilDocente.setAtivo(Boolean.TRUE);

        final DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setPerfilDocenteId(perfilDocenteId);
        vinculoAds.setCursoId(cursoAds.getId());
        vinculoAds.setAtivo(Boolean.TRUE);

        final LocalDate dataPassada = LocalDate.now().minusMonths(1).withDayOfMonth(10);
        final LocalDate dataFutura = LocalDate.now().plusMonths(1).withDayOfMonth(10);

        final DiaCalendarioBase sabadoPassado = new DiaCalendarioBase();
        sabadoPassado.setId(811L);
        sabadoPassado.setModalidadeId(cursoAds.getModalidadeId());
        sabadoPassado.setDataReferencia(dataPassada);
        sabadoPassado.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        sabadoPassado.setTitulo("Sábado Letivo Passado");

        final DiaCalendarioBase sabadoFuturo = new DiaCalendarioBase();
        sabadoFuturo.setId(812L);
        sabadoFuturo.setModalidadeId(cursoAds.getModalidadeId());
        sabadoFuturo.setDataReferencia(dataFutura);
        sabadoFuturo.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        sabadoFuturo.setTitulo("Sábado Letivo Futuro");

        when(usuarioRepository.findById(usuarioDocenteId)).thenReturn(Optional.of(docente));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaNoite1));
        when(perfilDocenteRepository.findByUsuarioId(usuarioDocenteId)).thenReturn(Optional.of(perfilDocente));
        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(perfilDocenteId)).thenReturn(List.of(vinculoAds));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteId)).thenReturn(List.of());
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of(sabadoPassado, sabadoFuturo));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any())).thenReturn(List.of());
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(
                eq(perfilDocenteId), any(), any())).thenReturn(List.of());
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(usuarioDocenteId), any(), any())).thenReturn(List.of());

        final MinhaAgendaMesResponseDto respostaPassado = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioDocenteId, dataPassada.getYear(), dataPassada.getMonthValue(), null);
        assertTrue(respostaPassado.eventos().stream().noneMatch(e -> "calendario-811".equals(e.id())),
                "Sábado Letivo passado não deve aparecer na Minha Agenda do docente");

        final MinhaAgendaMesResponseDto respostaFuturo = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioDocenteId, dataFutura.getYear(), dataFutura.getMonthValue(), null);
        assertTrue(respostaFuturo.eventos().stream().anyMatch(e -> "calendario-812".equals(e.id())),
                "Sábado Letivo futuro deve permanecer visível na Minha Agenda do docente");
    }

    @Test
    @DisplayName("Estudantes de ADS e MIND veem apenas eventos do próprio DA e eventos conjuntos (cursoId=null) com metadados corretos")
    void deveDiferenciarEventosDaAdsDaMindEDaConjuntoParaEstudantes() {
        final EventoAcademico eventoDaAds = criarEventoAcademico(
                101L, "Assembleia DA ADS", mesFuturo.atDay(10),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoAds.getId(), null);
        final EventoAcademico eventoDaMind = criarEventoAcademico(
                102L, "Oficina DA MIND", mesFuturo.atDay(11),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoMind.getId(), null);
        final EventoAcademico eventoDaConjunto = criarEventoAcademico(
                103L, "Integração DAs ADS + MIND", mesFuturo.atDay(12),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                null, null);

        final Usuario estudanteAds = criarUsuario(80L, PapelUsuarioEnum.ESTUDANTE);
        final PerfilEstudante perfilAds = new PerfilEstudante();
        perfilAds.setId(800L);
        perfilAds.setUsuarioId(80L);
        perfilAds.setCursoId(cursoAds.getId());
        perfilAds.setAtivo(Boolean.TRUE);

        final Usuario estudanteMind = criarUsuario(81L, PapelUsuarioEnum.ESTUDANTE);
        final PerfilEstudante perfilMind = new PerfilEstudante();
        perfilMind.setId(801L);
        perfilMind.setUsuarioId(81L);
        perfilMind.setCursoId(cursoMind.getId());
        perfilMind.setAtivo(Boolean.TRUE);

        when(usuarioRepository.findById(80L)).thenReturn(Optional.of(estudanteAds));
        when(usuarioRepository.findById(81L)).thenReturn(Optional.of(estudanteMind));
        when(perfilEstudanteRepository.findByUsuarioId(80L)).thenReturn(Optional.of(perfilAds));
        when(perfilEstudanteRepository.findByUsuarioId(81L)).thenReturn(Optional.of(perfilMind));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(800L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of());
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(801L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of());
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of());
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of());
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(eventoDaAds, eventoDaMind, eventoDaConjunto));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                any(), any(), any())).thenReturn(List.of());
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(any(), any(), any()))
                .thenReturn(List.of());

        final MinhaAgendaMesResponseDto agendaAds = minhaAgendaService.consultarMinhaAgendaMes(
                80L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);
        assertEquals(2, agendaAds.eventos().size());

        final MinhaAgendaEventoDto dtoDaAds = agendaAds.eventos().stream()
                .filter(e -> "evento-101".equals(e.id()))
                .findFirst()
                .orElseThrow();
        assertEquals("ADS", dtoDaAds.cursoSigla());
        assertEquals(Boolean.TRUE, dtoDaAds.origemEstudantilDa());
        assertEquals(Boolean.FALSE, dtoDaAds.eventoDaConjunto());
        assertEquals("CURSO", dtoDaAds.escopoDa());

        final MinhaAgendaEventoDto dtoDaConjuntoParaAds = agendaAds.eventos().stream()
                .filter(e -> "evento-103".equals(e.id()))
                .findFirst()
                .orElseThrow();
        assertNull(dtoDaConjuntoParaAds.cursoSigla());
        assertEquals(Boolean.TRUE, dtoDaConjuntoParaAds.origemEstudantilDa());
        assertEquals(Boolean.TRUE, dtoDaConjuntoParaAds.eventoDaConjunto());
        assertEquals("CONJUNTO", dtoDaConjuntoParaAds.escopoDa());

        final MinhaAgendaMesResponseDto agendaMind = minhaAgendaService.consultarMinhaAgendaMes(
                81L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);
        assertEquals(2, agendaMind.eventos().size());

        final Set<String> idsMind = agendaMind.eventos().stream()
                .map(MinhaAgendaEventoDto::id)
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(idsMind.contains("evento-102"), "Estudante de MIND deve ver DA MIND");
        assertTrue(idsMind.contains("evento-103"), "Estudante de MIND deve ver DA Conjunto");
        assertFalse(idsMind.contains("evento-101"), "Estudante de MIND não deve ver DA ADS");

        final MinhaAgendaEventoDto dtoDaMind = agendaMind.eventos().stream()
                .filter(e -> "evento-102".equals(e.id()))
                .findFirst()
                .orElseThrow();
        assertEquals("MIND", dtoDaMind.cursoSigla());
        assertEquals(Boolean.TRUE, dtoDaMind.origemEstudantilDa());
        assertEquals(Boolean.FALSE, dtoDaMind.eventoDaConjunto());
        assertEquals("CURSO", dtoDaMind.escopoDa());
    }

    @Test
    @DisplayName("Estudante sem PerfilEstudante ativo nunca recebe fallback de aulas gerais do campus/ADS")
    void deveManterEscopoEstudanteSemFallbackGeralQuandoPerfilEstudanteAusente() {
        final Long usuarioId = 82L;
        final Usuario estudanteSemPerfil = criarUsuario(usuarioId, PapelUsuarioEnum.ESTUDANTE);

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(estudanteSemPerfil));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds, cursoMind));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaNoite1));
        when(perfilEstudanteRepository.findByUsuarioId(usuarioId)).thenReturn(Optional.empty());
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of());
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of());
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(usuarioId), any(), any())).thenReturn(List.of());
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(usuarioId), any(), any()))
                .thenReturn(List.of());

        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioId, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);

        assertTrue(resposta.perfilEscopoEstudante());
        assertTrue(resposta.eventos().isEmpty());
        verify(sessaoAulaRepository, never()).findByDataAulaBetweenAndExcluidoEmIsNull(any(), any());
        verify(sessaoAulaRepository, never()).findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                any(), any(), any());
    }

    @Test
    @DisplayName("Oculta eventos passados em todos os perfis, mantendo exceção exclusiva de tarefas/atividades pendentes atrasadas para ESTUDANTE")
    void deveOcultarPassadosEmTodosPerfisEManterExcecaoExclusivaDePendenciasParaEstudante() {
        final YearMonth mesPassado = YearMonth.now(ZONA_BAHIA).minusMonths(1);
        final LocalDate dataPassada = mesPassado.atDay(10);

        final Long estudanteId = 90L;
        final Long perfilId = 900L;
        final Long adminId = 91L;

        final Usuario estudante = criarUsuario(estudanteId, PapelUsuarioEnum.ESTUDANTE);
        final Usuario admin = criarUsuario(adminId, PapelUsuarioEnum.SUPER_ADMIN);

        final PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(perfilId);
        perfil.setUsuarioId(estudanteId);
        perfil.setCursoId(cursoAds.getId());
        perfil.setAtivo(Boolean.TRUE);

        final Matricula mat = new Matricula();
        mat.setPerfilEstudanteId(perfilId);
        mat.setOfertaDisciplinaId(1001L);
        mat.setStatus(StatusMatriculaEnum.CURSANDO);

        final DiaCalendarioBase feriadoPassado = new DiaCalendarioBase();
        feriadoPassado.setId(911L);
        feriadoPassado.setModalidadeId(cursoAds.getModalidadeId());
        feriadoPassado.setDataReferencia(dataPassada);
        feriadoPassado.setTipoDia(TipoDiaCalendarioEnum.FERIADO_NACIONAL);
        feriadoPassado.setTitulo("Feriado Passado");

        final EventoAcademico provaPassada = criarEventoAcademico(
                912L, "Prova Passada", dataPassada,
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), 1001L);

        final SessaoAula aulaPassada = new SessaoAula();
        aulaPassada.setId(913L);
        aulaPassada.setCursoId(cursoAds.getId());
        aulaPassada.setOfertaDisciplinaId(1001L);
        aulaPassada.setFaixaHorarioId(faixaNoite1.getId());
        aulaPassada.setDataAula(dataPassada);
        aulaPassada.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        final EventoPessoal tarefaPendenteAtrasada = new EventoPessoal();
        tarefaPendenteAtrasada.setId(914L);
        tarefaPendenteAtrasada.setUsuarioId(estudanteId);
        tarefaPendenteAtrasada.setCategoria(CategoriaEventoPessoalEnum.MARCO_TCC);
        tarefaPendenteAtrasada.setTitulo("Entregar Pré-Projeto TCC");
        tarefaPendenteAtrasada.setDataEvento(dataPassada);
        tarefaPendenteAtrasada.setConcluido(Boolean.FALSE);

        final EventoPessoal tarefaConcluidaPassada = new EventoPessoal();
        tarefaConcluidaPassada.setId(915L);
        tarefaConcluidaPassada.setUsuarioId(estudanteId);
        tarefaConcluidaPassada.setCategoria(CategoriaEventoPessoalEnum.GERAL);
        tarefaConcluidaPassada.setTitulo("Tarefa Já Concluída");
        tarefaConcluidaPassada.setDataEvento(dataPassada);
        tarefaConcluidaPassada.setConcluido(Boolean.TRUE);

        final ClassroomAtividade atividadePendenteAtrasada = new ClassroomAtividade();
        atividadePendenteAtrasada.setId(916L);
        atividadePendenteAtrasada.setUsuarioId(estudanteId);
        atividadePendenteAtrasada.setTitulo("Lista 1 Atrasada");
        atividadePendenteAtrasada.setDataEntrega(OffsetDateTime.of(dataPassada, LocalTime.of(23, 59), ZoneOffset.ofHours(-3)));
        atividadePendenteAtrasada.setStatusEntrega("PENDENTE");

        final ClassroomAtividade atividadeEntreguePassada = new ClassroomAtividade();
        atividadeEntreguePassada.setId(917L);
        atividadeEntreguePassada.setUsuarioId(estudanteId);
        atividadeEntreguePassada.setTitulo("Lista 0 Entregue");
        atividadeEntreguePassada.setDataEntrega(OffsetDateTime.of(dataPassada, LocalTime.of(23, 59), ZoneOffset.ofHours(-3)));
        atividadeEntreguePassada.setStatusEntrega("ENTREGUE");

        final EventoPessoal tarefaAdminPassada = new EventoPessoal();
        tarefaAdminPassada.setId(918L);
        tarefaAdminPassada.setUsuarioId(adminId);
        tarefaAdminPassada.setCategoria(CategoriaEventoPessoalEnum.GERAL);
        tarefaAdminPassada.setTitulo("Lembrete Passado Admin");
        tarefaAdminPassada.setDataEvento(dataPassada);
        tarefaAdminPassada.setConcluido(Boolean.FALSE);

        when(usuarioRepository.findById(estudanteId)).thenReturn(Optional.of(estudante));
        when(usuarioRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(cursoRepository.findAll()).thenReturn(List.of(cursoAds));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaNoite1));
        when(perfilEstudanteRepository.findByUsuarioId(estudanteId)).thenReturn(Optional.of(perfil));
        when(matriculaRepository.findByPerfilEstudanteIdAndStatus(perfilId, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(mat));
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of(feriadoPassado));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(provaPassada));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(any(), any(), any()))
                .thenReturn(List.of(aulaPassada));
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(aulaPassada));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(estudanteId), any(), any()))
                .thenReturn(List.of(tarefaPendenteAtrasada, tarefaConcluidaPassada));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                eq(adminId), any(), any()))
                .thenReturn(List.of(tarefaAdminPassada));
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(estudanteId), any(), any()))
                .thenReturn(List.of(atividadePendenteAtrasada, atividadeEntreguePassada));
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(adminId), any(), any()))
                .thenReturn(List.of());
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(estudanteId)).thenReturn(List.of());

        // Estudante: apenas pendências atrasadas permanecem visíveis
        final MinhaAgendaMesResponseDto respEstudante = minhaAgendaService.consultarMinhaAgendaMes(
                estudanteId, mesPassado.getYear(), mesPassado.getMonthValue(), null);
        final Set<String> idsEstudante = respEstudante.eventos().stream()
                .map(MinhaAgendaEventoDto::id)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(idsEstudante.contains("pessoal-914"), "Estudante deve continuar vendo tarefa/TCC pendente atrasada");
        assertTrue(idsEstudante.contains("classroom-916"), "Estudante deve continuar vendo atividade Classroom PENDENTE atrasada");
        assertFalse(idsEstudante.contains("pessoal-915"), "Tarefa concluída passada deve ser ocultada");
        assertFalse(idsEstudante.contains("classroom-917"), "Atividade Classroom entregue passada deve ser ocultada");
        assertFalse(idsEstudante.contains("calendario-911"), "Feriado passado deve ser ocultado");
        assertFalse(idsEstudante.contains("evento-912"), "Prova passada deve ser ocultada");
        assertFalse(idsEstudante.contains("sessao-913"), "Aula passada deve ser ocultada");
        assertEquals(2, idsEstudante.size());

        // Não-estudante (SUPER_ADMIN): tudo passado é ocultado, inclusive tarefa pessoal não concluída
        final MinhaAgendaMesResponseDto respAdmin = minhaAgendaService.consultarMinhaAgendaMes(
                adminId, mesPassado.getYear(), mesPassado.getMonthValue(), null);
        assertTrue(respAdmin.eventos().isEmpty(), "Perfis não-estudantes não devem exibir eventos ou tarefas passadas");
    }

    private Usuario criarUsuario(final Long id, final PapelUsuarioEnum papel) {
        final Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setLogin("user" + id);
        usuario.setEmail("user" + id + "@ifba.edu.br");
        usuario.setNomeCompleto("Usuário Teste " + id);
        usuario.setPapelPrincipal(papel);
        usuario.setAtivo(Boolean.TRUE);
        return usuario;
    }

    private EventoAcademico criarEventoAcademico(
            final Long id,
            final String titulo,
            final LocalDate data,
            final CamadaEventoEnum camada,
            final TipoEventoAcademicoEnum tipo,
            final Long cursoId,
            final Long ofertaDisciplinaId) {
        final EventoAcademico evento = new EventoAcademico();
        evento.setId(id);
        evento.setTitulo(titulo);
        evento.setDataEvento(data);
        evento.setCamada(camada);
        evento.setTipoEvento(tipo);
        evento.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        evento.setCursoId(cursoId);
        evento.setOfertaDisciplinaId(ofertaDisciplinaId);
        return evento;
    }
}
