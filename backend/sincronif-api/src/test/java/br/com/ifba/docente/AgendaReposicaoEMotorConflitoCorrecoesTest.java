package br.com.ifba.docente;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.agenda.dto.MinhaAgendaMesResponseDto;
import br.com.ifba.agenda.service.MinhaAgendaService;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.CalendarioTurmasDocenteResponseDto;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService;
import br.com.ifba.docente.service.DocenteOperacionalService;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.controller.PublicAgendaController;
import br.com.ifba.evento.dto.PublicAgendaEventoDto;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.motorconflito.dto.OpcaoSlotRanqueadoDto;
import br.com.ifba.motorconflito.dto.SugestaoSlotsResponseDto;
import br.com.ifba.motorconflito.service.MotorConflitoEReposicaoService;
import br.com.ifba.motorconflito.strategy.RegraModalidadeFactory;
import br.com.ifba.motorconflito.strategy.RegraSuperiorStrategy;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService;
import br.com.ifba.sessaoaula.service.SessaoAulaService;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Testes unitários das correções de visibilidade de aulas negadas/canceladas nos calendários,
 * filtro de elegibilidade em Reposições & Acordos e motor determinístico de ranqueamento de slots
 * ({@link MotorConflitoEReposicaoService}).
 *
 * @author Equipe SincronIF
 */
class AgendaReposicaoEMotorConflitoCorrecoesTest {

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    @AfterEach
    void limparAuthContext() {
        AuthContextHolder.clear();
    }

    @Test
    @DisplayName("Aulas NEGADAS/CANCELADAS futuras permanecem visíveis na Agenda Pública, Minha Agenda (Docente e Estudante) e Mediação & Provas com categoria AULA_CANCELADA e comentarioDocente")
    void deveManterAulasNegadasVisiveisEmTodosOsCalendariosComMotivo() {
        YearMonth mesFuturo = YearMonth.now(ZONA_BAHIA).plusMonths(1);
        LocalDate dataFutura = mesFuturo.atDay(15);
        String motivoCancelamento = "Professor em congresso institucional";

        Curso cursoAds = new Curso();
        cursoAds.setId(1L);
        cursoAds.setModalidadeId(10L);
        cursoAds.setCodigo("ADS");
        cursoAds.setSigla("ADS");
        cursoAds.setNome("Análise e Desenvolvimento de Sistemas");
        cursoAds.setTurnoPadrao(TurnoEnum.NOTURNO);
        cursoAds.setAtivo(Boolean.TRUE);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCursoId(1L);
        prg04.setCodigo("PRG04");
        prg04.setSigla("PRG04");
        prg04.setNome("Programação IV");

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(101L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDocenteResponsavelId(200L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        FaixaHorarioCampus faixaN56 = criarFaixa(3L, "N56", TurnoEnum.NOTURNO, 3,
                LocalTime.of(20, 30), LocalTime.of(22, 0), 2);

        SessaoAula sessaoNegada = new SessaoAula();
        sessaoNegada.setId(901L);
        sessaoNegada.setCursoId(1L);
        sessaoNegada.setOfertaDisciplinaId(101L);
        sessaoNegada.setFaixaHorarioId(3L);
        sessaoNegada.setDocenteEfetivoId(200L);
        sessaoNegada.setDataAula(dataFutura);
        sessaoNegada.setStatus(StatusSessaoAulaEnum.NEGADA);
        sessaoNegada.setComentarioDocente(motivoCancelamento);

        // 1) Agenda Pública
        EventoAcademicoRepository eventoRepo = mock(EventoAcademicoRepository.class);
        SessaoAulaRepository sessaoRepo = mock(SessaoAulaRepository.class);
        DiaCalendarioBaseRepository diaBaseRepo = mock(DiaCalendarioBaseRepository.class);
        OfertaDisciplinaRepository ofertaRepo = mock(OfertaDisciplinaRepository.class);
        DisciplinaRepository disciplinaRepo = mock(DisciplinaRepository.class);
        CursoRepository cursoRepo = mock(CursoRepository.class);
        FaixaHorarioCampusRepository faixaRepo = mock(FaixaHorarioCampusRepository.class);

        when(cursoRepo.findAll()).thenReturn(List.of(cursoAds));
        when(faixaRepo.findAll()).thenReturn(List.of(faixaN56));
        when(diaBaseRepo.findAll()).thenReturn(List.of());
        when(eventoRepo.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any())).thenReturn(List.of());
        when(sessaoRepo.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any())).thenReturn(List.of(sessaoNegada));
        when(ofertaRepo.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepo.findAllById(anyCollection())).thenReturn(List.of(prg04));

        PublicAgendaController publicController = new PublicAgendaController(
                eventoRepo, sessaoRepo, diaBaseRepo, ofertaRepo, disciplinaRepo, cursoRepo, faixaRepo);

        ResponseEntity<PublicAgendaController.PublicAgendaMesResponseDto> respPublica =
                publicController.consultarAgendaMes(mesFuturo.getYear(), mesFuturo.getMonthValue(), "ADS");
        assertNotNull(respPublica.getBody());
        PublicAgendaEventoDto itemPublico = respPublica.getBody().eventos().stream()
                .filter(e -> "sessao-901".equals(e.id()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Sessão NEGADA futura deve aparecer na Agenda Pública"));
        assertEquals("NEGADA", itemPublico.status());
        assertEquals("AULA_CANCELADA", itemPublico.categoria());
        assertEquals(motivoCancelamento, itemPublico.comentarioDocente());
        assertEquals(motivoCancelamento, itemPublico.descricao());

        // 2) Minha Agenda do Docente e do Estudante
        UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);
        PerfilEstudanteRepository perfilEstRepo = mock(PerfilEstudanteRepository.class);
        PerfilDocenteRepository perfilDocRepo = mock(PerfilDocenteRepository.class);
        DocenteCursoRepository docenteCursoRepo = mock(DocenteCursoRepository.class);
        MatriculaRepository matriculaRepo = mock(MatriculaRepository.class);
        HorarioOfertaRepository horarioOfertaRepo = mock(HorarioOfertaRepository.class);
        EventoPessoalRepository eventoPessoalRepo = mock(EventoPessoalRepository.class);
        ClassroomAtividadeRepository classroomAtivRepo = mock(ClassroomAtividadeRepository.class);
        ClassroomTurmaRepository classroomTurmaRepo = mock(ClassroomTurmaRepository.class);
        TurmaBaseRepository turmaBaseRepo = mock(TurmaBaseRepository.class);

        Usuario uDocente = criarUsuario(10L, "jonatas.bastos", PapelUsuarioEnum.DOCENTE);
        PerfilDocente perfilDoc = new PerfilDocente();
        perfilDoc.setId(200L);
        perfilDoc.setUsuarioId(10L);
        perfilDoc.setAtivo(Boolean.TRUE);

        DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setPerfilDocenteId(200L);
        vinculoAds.setCursoId(1L);
        vinculoAds.setAtivo(Boolean.TRUE);

        Usuario uEstudante = criarUsuario(20L, "tiago.prado", PapelUsuarioEnum.ESTUDANTE);
        PerfilEstudante perfilEst = new PerfilEstudante();
        perfilEst.setId(300L);
        perfilEst.setUsuarioId(20L);
        perfilEst.setCursoId(1L);
        perfilEst.setAtivo(Boolean.TRUE);

        Matricula matAtiva = new Matricula();
        matAtiva.setId(1L);
        matAtiva.setPerfilEstudanteId(300L);
        matAtiva.setOfertaDisciplinaId(101L);
        matAtiva.setStatus(StatusMatriculaEnum.CURSANDO);

        when(usuarioRepo.findById(10L)).thenReturn(Optional.of(uDocente));
        when(usuarioRepo.findById(20L)).thenReturn(Optional.of(uEstudante));
        when(usuarioRepo.findAllById(anyCollection())).thenReturn(List.of(uDocente, uEstudante));
        when(perfilDocRepo.findByUsuarioId(10L)).thenReturn(Optional.of(perfilDoc));
        when(perfilDocRepo.findAllById(anyCollection())).thenReturn(List.of(perfilDoc));
        when(docenteCursoRepo.findByPerfilDocenteIdAndAtivoTrue(200L)).thenReturn(List.of(vinculoAds));
        when(ofertaRepo.findAtivasPorDocente(200L)).thenReturn(List.of(ofertaPrg04));
        when(perfilEstRepo.findByUsuarioId(20L)).thenReturn(Optional.of(perfilEst));
        when(matriculaRepo.findByPerfilEstudanteIdAndStatus(300L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(matAtiva));
        when(matriculaRepo.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(matAtiva));
        when(sessaoRepo.findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(eq(200L), any(), any()))
                .thenReturn(List.of(sessaoNegada));
        when(sessaoRepo.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(anyCollection(), any(), any()))
                .thenReturn(List.of(sessaoNegada));
        when(eventoPessoalRepo.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(any(), any(), any()))
                .thenReturn(List.of());
        when(classroomAtivRepo.listarComDataEntregaPorUsuarioNoPeriodo(any(), any(), any())).thenReturn(List.of());
        when(classroomTurmaRepo.findByUsuarioIdOrderByNomeAsc(any())).thenReturn(List.of());
        when(turmaBaseRepo.findAllById(anyCollection())).thenReturn(List.of());
        when(horarioOfertaRepo.findByOfertaDisciplinaIdInAndAtivoTrue(anyCollection())).thenReturn(List.of());

        MinhaAgendaService minhaAgendaService = new MinhaAgendaService(
                usuarioRepo, perfilEstRepo, perfilDocRepo, docenteCursoRepo, matriculaRepo,
                eventoRepo, sessaoRepo, diaBaseRepo, ofertaRepo, horarioOfertaRepo,
                disciplinaRepo, cursoRepo, faixaRepo, eventoPessoalRepo,
                classroomAtivRepo, classroomTurmaRepo, turmaBaseRepo);

        MinhaAgendaMesResponseDto agendaDocente = minhaAgendaService.consultarMinhaAgendaMes(
                10L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);
        MinhaAgendaEventoDto itemDocente = agendaDocente.eventos().stream()
                .filter(e -> "sessao-901".equals(e.id()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Sessão NEGADA futura deve aparecer na Minha Agenda do Docente"));
        assertEquals("NEGADA", itemDocente.status());
        assertEquals("AULA_CANCELADA", itemDocente.categoria());
        assertEquals(motivoCancelamento, itemDocente.comentarioDocente());
        assertEquals(Boolean.FALSE, itemDocente.aulaImpactada());

        MinhaAgendaMesResponseDto agendaEstudante = minhaAgendaService.consultarMinhaAgendaMes(
                20L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);
        MinhaAgendaEventoDto itemEstudante = agendaEstudante.eventos().stream()
                .filter(e -> "sessao-901".equals(e.id()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Sessão NEGADA futura deve aparecer na Minha Agenda do Estudante"));
        assertEquals("NEGADA", itemEstudante.status());
        assertEquals("AULA_CANCELADA", itemEstudante.categoria());
        assertEquals(motivoCancelamento, itemEstudante.comentarioDocente());

        // 3) Calendário das Turmas (Mediação & Provas)
        MaterialClassroomRepository materialRepo = mock(MaterialClassroomRepository.class);
        SabadoReferenciaRepository sabadoRepo = mock(SabadoReferenciaRepository.class);
        ScopedRbacService rbacService = mock(ScopedRbacService.class);
        when(sabadoRepo.findAll()).thenReturn(List.of());

        DocenteOperacionalService docenteOpService = new DocenteOperacionalService(
                usuarioRepo, perfilDocRepo, docenteCursoRepo, cursoRepo, disciplinaRepo,
                ofertaRepo, horarioOfertaRepo, sessaoRepo, matriculaRepo, perfilEstRepo,
                materialRepo, eventoRepo, diaBaseRepo, sabadoRepo, faixaRepo,
                turmaBaseRepo, rbacService);

        CalendarioTurmasDocenteResponseDto calTurmas = docenteOpService.consultarCalendarioTurmas(
                10L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);
        MinhaAgendaEventoDto itemMediacao = calTurmas.getEventos().stream()
                .filter(e -> "sessao-901".equals(e.id()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Sessão NEGADA futura deve aparecer em Mediação & Provas"));
        assertEquals("NEGADA", itemMediacao.status());
        assertEquals("AULA_CANCELADA", itemMediacao.categoria());
        assertEquals(motivoCancelamento, itemMediacao.comentarioDocente());
        assertEquals(Boolean.FALSE, itemMediacao.aulaImpactada());
    }

    @Test
    @DisplayName("Reposições & Acordos: findAll do docente retorna passadas APENAS NEGADA/CANCELADA, futuras elegíveis, e enriquecimento inclui disciplinaCodigo e faixaHorario formatada")
    void deveFiltrarSessoesElegiveisParaReposicaoEEnriquecerFaixaHorario() {
        LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        LocalDate passado = hoje.minusDays(5);
        LocalDate futuro = hoje.plusDays(4);

        Usuario uDocente = criarUsuario(10L, "jonatas.bastos", PapelUsuarioEnum.DOCENTE);
        PerfilDocente perfilDoc = new PerfilDocente();
        perfilDoc.setId(200L);
        perfilDoc.setUsuarioId(10L);
        perfilDoc.setAtivo(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(101L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDocenteResponsavelId(200L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCursoId(1L);
        prg04.setCodigo("PRG04");
        prg04.setSigla("PRG04");
        prg04.setNome("Programação IV");

        FaixaHorarioCampus faixaN56 = criarFaixa(3L, "N56", TurnoEnum.NOTURNO, 3,
                LocalTime.of(20, 30), LocalTime.of(22, 0), 2);

        SessaoAula passadaConfirmada = criarSessao(1L, 1L, 101L, 3L, 200L, passado, StatusSessaoAulaEnum.CONFIRMADA);
        SessaoAula passadaPendente = criarSessao(2L, 1L, 101L, 3L, 200L, passado, StatusSessaoAulaEnum.PENDENTE);
        SessaoAula passadaNegada = criarSessao(3L, 1L, 101L, 3L, 200L, passado, StatusSessaoAulaEnum.NEGADA);
        passadaNegada.setComentarioDocente("Atestado médico");
        SessaoAula passadaCancelada = criarSessao(4L, 1L, 101L, 3L, 200L, passado, StatusSessaoAulaEnum.CANCELADA_DOCENTE);
        SessaoAula hojePendente = criarSessao(5L, 1L, 101L, 3L, 200L, hoje, StatusSessaoAulaEnum.PENDENTE);
        SessaoAula futuraConfirmada = criarSessao(6L, 1L, 101L, 3L, 200L, futuro, StatusSessaoAulaEnum.CONFIRMADA);
        SessaoAula futuraAssincrona = criarSessao(7L, 1L, 101L, 3L, 200L, futuro, StatusSessaoAulaEnum.ASSINCRONA);

        SessaoAulaRepository sessaoRepo = mock(SessaoAulaRepository.class);
        AlertaDeslocamentoIService alertaService = mock(AlertaDeslocamentoIService.class);
        CursoRepository cursoRepo = mock(CursoRepository.class);
        OfertaDisciplinaRepository ofertaRepo = mock(OfertaDisciplinaRepository.class);
        HorarioOfertaRepository horarioOfertaRepo = mock(HorarioOfertaRepository.class);
        FaixaHorarioCampusRepository faixaRepo = mock(FaixaHorarioCampusRepository.class);
        PerfilDocenteRepository perfilDocRepo = mock(PerfilDocenteRepository.class);
        UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);
        PerfilEstudanteRepository perfilEstRepo = mock(PerfilEstudanteRepository.class);
        MatriculaRepository matriculaRepo = mock(MatriculaRepository.class);

        when(usuarioRepo.findById(10L)).thenReturn(Optional.of(uDocente));
        when(perfilDocRepo.findByUsuarioId(10L)).thenReturn(Optional.of(perfilDoc));
        when(ofertaRepo.findAtivasPorDocente(200L)).thenReturn(List.of(ofertaPrg04));
        when(sessaoRepo.findByExcluidoEmIsNull(Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(
                passadaConfirmada, passadaPendente, passadaNegada, passadaCancelada,
                hojePendente, futuraConfirmada, futuraAssincrona
        )));

        AuthContextHolder.setUsuarioId(10L);
        SessaoAulaService sessaoService = new SessaoAulaService(
                sessaoRepo, alertaService, cursoRepo, ofertaRepo, horarioOfertaRepo,
                faixaRepo, perfilDocRepo, usuarioRepo, perfilEstRepo, matriculaRepo);

        Page<SessaoAula> resultado = sessaoService.findAll(PageRequest.of(0, 100));
        Set<Long> idsRetornados = resultado.getContent().stream()
                .map(SessaoAula::getId)
                .collect(Collectors.toSet());

        assertTrue(idsRetornados.contains(3L), "Aula passada NEGADA deve ser elegível para reposição");
        assertTrue(idsRetornados.contains(4L), "Aula passada CANCELADA_DOCENTE deve ser elegível para reposição");
        assertTrue(idsRetornados.contains(5L), "Aula de hoje PENDENTE deve ser elegível para remarcação");
        assertTrue(idsRetornados.contains(6L), "Aula futura CONFIRMADA deve ser elegível para remarcação");
        assertFalse(idsRetornados.contains(1L), "Aula passada CONFIRMADA NUNCA deve aparecer no seletor de reposição");
        assertFalse(idsRetornados.contains(2L), "Aula passada PENDENTE NUNCA deve aparecer no seletor de reposição");
        assertFalse(idsRetornados.contains(7L), "Aula futura ASSINCRONA não entra como aula presencial a repor");

        // Verifica enriquecimento com faixaHorario formatada e disciplinaCodigo/Nome
        DisciplinaRepository disciplinaRepo = mock(DisciplinaRepository.class);
        TurmaBaseRepository turmaBaseRepo = mock(TurmaBaseRepository.class);
        EventoAcademicoRepository eventoRepo = mock(EventoAcademicoRepository.class);
        DiaCalendarioBaseRepository diaBaseRepo = mock(DiaCalendarioBaseRepository.class);
        SabadoReferenciaRepository sabadoRepo = mock(SabadoReferenciaRepository.class);

        when(eventoRepo.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any())).thenReturn(List.of());
        when(diaBaseRepo.findAll()).thenReturn(List.of());
        when(faixaRepo.findAll()).thenReturn(List.of(faixaN56));
        when(ofertaRepo.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepo.findAllById(anyCollection())).thenReturn(List.of(prg04));
        when(turmaBaseRepo.findAllById(anyCollection())).thenReturn(List.of());
        when(perfilDocRepo.findAllById(anyCollection())).thenReturn(List.of(perfilDoc));
        when(usuarioRepo.findAllById(anyCollection())).thenReturn(List.of(uDocente));
        when(matriculaRepo.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of());

        DocenteImpactoEnriquecimentoService enriqService = new DocenteImpactoEnriquecimentoService(
                ofertaRepo, horarioOfertaRepo, disciplinaRepo, turmaBaseRepo, perfilDocRepo,
                usuarioRepo, perfilEstRepo, matriculaRepo, eventoRepo, diaBaseRepo,
                sabadoRepo, sessaoRepo, faixaRepo, cursoRepo);

        SessaoAulaGetResponseDto dtoNegada = new SessaoAulaGetResponseDto();
        dtoNegada.setId(passadaNegada.getId());
        dtoNegada.setCursoId(passadaNegada.getCursoId());
        dtoNegada.setOfertaDisciplinaId(passadaNegada.getOfertaDisciplinaId());
        dtoNegada.setFaixaHorarioId(passadaNegada.getFaixaHorarioId());
        dtoNegada.setDocenteEfetivoId(passadaNegada.getDocenteEfetivoId());
        dtoNegada.setDataAula(passadaNegada.getDataAula());
        dtoNegada.setStatus(passadaNegada.getStatus());
        dtoNegada.setComentarioDocente(passadaNegada.getComentarioDocente());

        enriqService.enriquecerSessoesDto(List.of(passadaNegada), List.of(dtoNegada), 10L);

        assertEquals("PRG04", dtoNegada.getDisciplinaCodigo());
        assertEquals("Programação IV", dtoNegada.getDisciplinaNome());
        assertEquals("N56", dtoNegada.getFaixaHorarioCodigo());
        assertEquals("N56 · 20:30-22:00", dtoNegada.getFaixaHorario());
        assertEquals("Atestado médico", dtoNegada.getComentarioDocente());
        assertEquals(Boolean.FALSE, dtoNegada.getAulaImpactada());
    }

    @Test
    @DisplayName("MotorConflitoEReposicaoService: descarta N36, bloqueia choque docente POO e aula regular própria, penaliza choque em horarios_oferta de SGT05 e prova no mesmo dia, e bonifica intermunicipais já no campus")
    void deveRanquearSlotsDeReposicaoEProvaComTodasAsFontesReais() {
        // Próxima semana útil inteira (segunda a quarta) para controle exato dos dias da semana
        LocalDate segunda = LocalDate.now(ZONA_BAHIA)
                .plusWeeks(2)
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        LocalDate terca = segunda.plusDays(1);
        LocalDate quarta = segunda.plusDays(2);

        Curso cursoAds = new Curso();
        cursoAds.setId(1L);
        cursoAds.setModalidadeId(10L);
        cursoAds.setCodigo("ADS");
        cursoAds.setSigla("ADS");
        cursoAds.setNome("ADS");
        cursoAds.setTurnoPadrao(TurnoEnum.NOTURNO);
        cursoAds.setAtivo(Boolean.TRUE);

        PeriodoLetivo periodo = new PeriodoLetivo();
        periodo.setId(50L);
        periodo.setModalidadeId(10L);
        periodo.setDataInicio(segunda.minusMonths(1));
        periodo.setDataFim(segunda.plusMonths(3));

        // Faixas: N12, N34, N56 oficiais + N36 composta (4 tempos, 18:50-22:00) que DEVE ser descartada
        FaixaHorarioCampus fN12 = criarFaixa(1L, "N12", TurnoEnum.NOTURNO, 1,
                LocalTime.of(17, 20), LocalTime.of(18, 50), 2);
        FaixaHorarioCampus fN34 = criarFaixa(2L, "N34", TurnoEnum.NOTURNO, 2,
                LocalTime.of(18, 50), LocalTime.of(20, 20), 2);
        FaixaHorarioCampus fN56 = criarFaixa(3L, "N56", TurnoEnum.NOTURNO, 3,
                LocalTime.of(20, 30), LocalTime.of(22, 0), 2);
        FaixaHorarioCampus fN36Composta = criarFaixa(4L, "N36", TurnoEnum.NOTURNO, 4,
                LocalTime.of(18, 50), LocalTime.of(22, 0), 4);

        // Ofertas: 101=PRG04 (alvo), 102=SGT05 (outra disciplina dos alunos), 103=POO (outra disciplina do mesmo docente)
        OfertaDisciplina ofertaPrg04 = criarOferta(101L, 1L, 50L, 11L, 200L);
        OfertaDisciplina ofertaSgt05 = criarOferta(102L, 1L, 50L, 12L, 201L);
        OfertaDisciplina ofertaPoo = criarOferta(103L, 1L, 50L, 13L, 200L);

        Disciplina dPrg04 = criarDisciplina(11L, "PRG04", "Programação IV");
        Disciplina dSgt05 = criarDisciplina(12L, "SGT05", "Sistemas de Gestão");
        Disciplina dPoo = criarDisciplina(13L, "POO", "Programação Orientada a Objetos");

        // 2 estudantes matriculados em PRG04:
        // - Estudante 1 (intermunicipal, sai 16:00) faz PRG04 + SGT05
        // - Estudante 2 (local) faz apenas PRG04
        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(301L);
        est1.setUsuarioId(31L);
        est1.setCursoId(1L);
        est1.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        est1.setHorarioSaidaCasa(LocalTime.of(16, 0));
        est1.setAtivo(Boolean.TRUE);

        PerfilEstudante est2 = new PerfilEstudante();
        est2.setId(302L);
        est2.setUsuarioId(32L);
        est2.setCursoId(1L);
        est2.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        est2.setAtivo(Boolean.TRUE);

        Matricula m1Prg = criarMatricula(1L, 301L, 101L);
        Matricula m2Prg = criarMatricula(2L, 302L, 101L);
        Matricula m1Sgt = criarMatricula(3L, 301L, 102L);

        // Grade semanal regular (horarios_oferta):
        // - PRG04 (alvo): SEGUNDA N12 (deve ser bloqueado em reposição, mas liberado em modoProva)
        // - POO (mesmo docente 200): SEGUNDA N34 (deve ser bloqueado para o docente em ambos os modos)
        // - SGT05 (aluno 1 matriculado): TERÇA N12 (gera choque parcial 1/2 aluno na terça N12, mas deixa aluno 1 JÁ NO CAMPUS na terça N34/N56!)
        // - QUARTA: ninguém tem aula (aluno 1 intermunicipal teria deslocamento extra!)
        HorarioOferta hPrgSegN12 = criarHorario(1L, 101L, 1L, DiaSemanaEnum.SEGUNDA);
        HorarioOferta hPooSegN34 = criarHorario(2L, 103L, 2L, DiaSemanaEnum.SEGUNDA);
        HorarioOferta hSgtTerN12 = criarHorario(3L, 102L, 1L, DiaSemanaEnum.TERCA);

        // Evento acadêmico: Prova CONFIRMADA de SGT05 na QUARTA (para aluno 1 -> penalidade de prova no mesmo dia)
        EventoAcademico provaSgtQuarta = new EventoAcademico();
        provaSgtQuarta.setId(701L);
        provaSgtQuarta.setCursoId(1L);
        provaSgtQuarta.setOfertaDisciplinaId(102L);
        provaSgtQuarta.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaSgtQuarta.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaSgtQuarta.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaSgtQuarta.setTitulo("Prova I SGT05");
        provaSgtQuarta.setDataEvento(quarta);
        provaSgtQuarta.setFaixaHorarioId(1L);

        // Sessão de origem (semana anterior) a repor
        SessaoAula sessaoOrigem = criarSessao(800L, 1L, 101L, 1L, 200L,
                segunda.minusWeeks(1), StatusSessaoAulaEnum.NEGADA);

        // Mocks
        EventoAcademicoRepository eventoRepo = mock(EventoAcademicoRepository.class);
        SessaoAulaRepository sessaoRepo = mock(SessaoAulaRepository.class);
        OfertaDisciplinaRepository ofertaRepo = mock(OfertaDisciplinaRepository.class);
        HorarioOfertaRepository horarioOfertaRepo = mock(HorarioOfertaRepository.class);
        MatriculaRepository matriculaRepo = mock(MatriculaRepository.class);
        PerfilEstudanteRepository perfilEstRepo = mock(PerfilEstudanteRepository.class);
        PerfilDocenteRepository perfilDocRepo = mock(PerfilDocenteRepository.class);
        UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);
        CursoRepository cursoRepo = mock(CursoRepository.class);
        DisciplinaRepository disciplinaRepo = mock(DisciplinaRepository.class);
        TurmaBaseRepository turmaBaseRepo = mock(TurmaBaseRepository.class);
        PeriodoLetivoRepository periodoRepo = mock(PeriodoLetivoRepository.class);
        DiaCalendarioBaseRepository diaBaseRepo = mock(DiaCalendarioBaseRepository.class);
        SabadoReferenciaRepository sabadoRepo = mock(SabadoReferenciaRepository.class);
        FaixaHorarioCampusRepository faixaRepo = mock(FaixaHorarioCampusRepository.class);
        EventoPessoalRepository eventoPessoalRepo = mock(EventoPessoalRepository.class);
        RegraModalidadeFactory regraFactory = mock(RegraModalidadeFactory.class);
        ScopedRbacService rbacService = mock(ScopedRbacService.class);

        when(sessaoRepo.findByIdAndExcluidoEmIsNull(800L)).thenReturn(Optional.of(sessaoOrigem));
        when(ofertaRepo.findById(101L)).thenReturn(Optional.of(ofertaPrg04));
        when(cursoRepo.findById(1L)).thenReturn(Optional.of(cursoAds));
        when(periodoRepo.findById(50L)).thenReturn(Optional.of(periodo));
        when(regraFactory.obterPorModalidadeId(10L)).thenReturn(new RegraSuperiorStrategy());
        when(faixaRepo.findAll()).thenReturn(List.of(fN12, fN34, fN56, fN36Composta));
        when(horarioOfertaRepo.findByOfertaDisciplinaIdAndAtivoTrue(101L)).thenReturn(List.of(hPrgSegN12));
        when(horarioOfertaRepo.findByOfertaDisciplinaIdInAndAtivoTrue(anyCollection()))
                .thenReturn(List.of(hPrgSegN12, hPooSegN34, hSgtTerN12));
        when(diaBaseRepo.findByPeriodoLetivoIdAndDataReferenciaBetween(eq(50L), any(), any())).thenReturn(List.of());
        when(sabadoRepo.findByPeriodoLetivoIdAndDataSabadoBetween(eq(50L), any(), any())).thenReturn(List.of());
        when(matriculaRepo.findByOfertaDisciplinaIdAndStatus(101L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1Prg, m2Prg));
        when(matriculaRepo.findByPerfilEstudanteIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(m1Prg, m2Prg, m1Sgt));
        when(matriculaRepo.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(m1Prg, m2Prg, m1Sgt));
        when(perfilEstRepo.findAllById(anyCollection())).thenReturn(List.of(est1, est2));
        when(ofertaRepo.findAtivasPorDocente(200L)).thenReturn(List.of(ofertaPrg04, ofertaPoo));
        when(ofertaRepo.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04, ofertaSgt05, ofertaPoo));
        when(disciplinaRepo.findAllById(anyCollection())).thenReturn(List.of(dPrg04, dSgt05, dPoo));
        when(sessaoRepo.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any())).thenReturn(List.of());
        when(sessaoRepo.findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(eq(200L), any(), any()))
                .thenReturn(List.of());
        when(eventoRepo.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(provaSgtQuarta));
        when(eventoRepo.findByOfertaDisciplinaIdAndTipoEventoAndExcluidoEmIsNullOrderByDataEventoAsc(
                eq(101L), eq(TipoEventoAcademicoEnum.PROVA_PRESENCIAL)))
                .thenReturn(List.of());
        when(perfilDocRepo.findById(200L)).thenReturn(Optional.empty());

        Usuario uDocente = criarUsuario(10L, "jonatas.bastos", PapelUsuarioEnum.DOCENTE);
        when(usuarioRepo.findById(10L)).thenReturn(Optional.of(uDocente));
        when(rbacService.possuiPermissaoDocenteNoCurso(10L, 1L)).thenReturn(true);

        MotorConflitoEReposicaoService motor = new MotorConflitoEReposicaoService(
                eventoRepo, sessaoRepo, ofertaRepo, horarioOfertaRepo, matriculaRepo,
                perfilEstRepo, perfilDocRepo, usuarioRepo, cursoRepo, disciplinaRepo,
                turmaBaseRepo, periodoRepo, diaBaseRepo, sabadoRepo, faixaRepo,
                eventoPessoalRepo, regraFactory, rbacService);

        // Executa REPOSIÇÃO na janela segunda..quarta
        SugestaoSlotsResponseDto respReposicao = motor.calcularOpcoesReposicao(800L, segunda, quarta, 20, 10L);
        List<OpcaoSlotRanqueadoDto> opcoes = respReposicao.getOpcoes();

        // 1) Faixa composta N36 NUNCA deve ser sugerida
        assertTrue(opcoes.stream().noneMatch(o -> "N36".equals(o.getFaixaHorarioCodigo())),
                "Faixa composta N36 (4 tempos) nunca deve ser sugerida");

        // 2) Segunda N12 (aula regular de PRG04) e Segunda N34 (aula regular de POO do mesmo docente) devem ser excluídas
        assertTrue(opcoes.stream().noneMatch(o -> segunda.equals(o.getData()) && "N12".equals(o.getFaixaHorarioCodigo())),
                "Reposição não pode sobrepor o horário regular ativo da própria disciplina (PRG04)");
        assertTrue(opcoes.stream().noneMatch(o -> segunda.equals(o.getData()) && "N34".equals(o.getFaixaHorarioCodigo())),
                "Slot em que o docente leciona POO na grade regular deve ser bloqueado");

        // 3) Terça N34 (100% livre + aluno intermunicipal JÁ NO CAMPUS por causa de SGT05 em N12) deve ser top-ranked VERDE!
        OpcaoSlotRanqueadoDto tercaN34 = opcoes.stream()
                .filter(o -> terca.equals(o.getData()) && "N34".equals(o.getFaixaHorarioCodigo()))
                .findFirst()
                .orElseThrow();
        assertEquals(ClassificacaoSlotEnum.VERDE, tercaN34.getClassificacao());
        assertEquals(2, tercaN34.getQtdAlunosLivres());
        assertEquals(0, tercaN34.getQtdAlunosComConflito());
        assertEquals(1, tercaN34.getQtdIntermunicipaisJaNoCampus());
        assertEquals(0, tercaN34.getQtdIntermunicipaisDeslocamentoExtra());
        assertEquals(terca, opcoes.get(0).getData(),
                "Dia em que o aluno intermunicipal já está no campus e 100% livre deve ficar no topo do ranking");

        // 4) Terça N12 tem conflito com SGT05 para 1 de 2 alunos -> NUNCA VERDE, score penalizado, lista SGT05 e fica abaixo dos slots sem conflito
        OpcaoSlotRanqueadoDto tercaN12 = opcoes.stream()
                .filter(o -> terca.equals(o.getData()) && "N12".equals(o.getFaixaHorarioCodigo()))
                .findFirst()
                .orElseThrow();
        assertEquals(ClassificacaoSlotEnum.AMARELO, tercaN12.getClassificacao());
        assertTrue(tercaN12.getScore() < 75, "Slot com conflito de aluno nunca pode ter score >= 75 ou 100/100");
        assertEquals(1, tercaN12.getQtdAlunosComConflito());
        assertEquals(1, tercaN12.getQtdAlunosLivres());
        assertTrue(tercaN12.getDisciplinasConflitantes().contains("SGT05"),
                "Deve listar SGT05 como disciplina conflitante");
        int idxTercaN34 = opcoes.indexOf(tercaN34);
        int idxTercaN12 = opcoes.indexOf(tercaN12);
        assertTrue(idxTercaN34 < idxTercaN12, "Slots 100% livres devem aparecer estritamente antes de slots com conflito");

        // 5) Quarta N34 tem prova de SGT05 no mesmo dia E gera deslocamento extra para intermunicipal (saída 16:00)
        OpcaoSlotRanqueadoDto quartaN34 = opcoes.stream()
                .filter(o -> quarta.equals(o.getData()) && "N34".equals(o.getFaixaHorarioCodigo()))
                .findFirst()
                .orElseThrow();
        assertEquals(ClassificacaoSlotEnum.AMARELO, quartaN34.getClassificacao());
        assertEquals(1, quartaN34.getQtdProvasNoMesmoDia());
        assertEquals(1, quartaN34.getQtdIntermunicipaisDeslocamentoExtra());
        assertEquals(LocalTime.of(16, 0), quartaN34.getMenorHorarioSaida());
        assertTrue(quartaN34.getMotivos().stream().anyMatch(m -> m.contains("1 aluno(s) já têm prova de SGT05 neste dia")),
                "Motivo deve detalhar explicitamente a prova de SGT05 no mesmo dia");
        assertTrue(tercaN34.getScore() > quartaN34.getScore(),
                "Terça livre sem deslocamento extra deve superar quarta com prova no mesmo dia e viagem exclusiva");

        // 6) Modo PROVA: Segunda N12 (horário regular de PRG04) É permitido e lidera o ranking, enquanto Segunda N34 (POO) continua bloqueado
        SugestaoSlotsResponseDto respProva = motor.sugerirMelhoresDatasProva(101L, segunda, quarta, 20, 10L);
        assertTrue(respProva.getOpcoes().stream()
                        .anyMatch(o -> segunda.equals(o.getData()) && "N12".equals(o.getFaixaHorarioCodigo())),
                "No modo prova, o horário regular da própria disciplina deve ser elegível");
        assertTrue(respProva.getOpcoes().stream()
                        .noneMatch(o -> segunda.equals(o.getData()) && "N34".equals(o.getFaixaHorarioCodigo())),
                "No modo prova, o horário de POO do mesmo docente continua bloqueado");
    }

    private Usuario criarUsuario(Long id, String login, PapelUsuarioEnum papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setLogin(login);
        u.setEmail(login + "@ifba.edu.br");
        u.setNomeCompleto("Usuário " + login);
        u.setPapelPrincipal(papel);
        u.setAtivo(Boolean.TRUE);
        return u;
    }

    private FaixaHorarioCampus criarFaixa(
            Long id, String codigo, TurnoEnum turno, int ordem,
            LocalTime inicio, LocalTime fim, int tempos) {
        FaixaHorarioCampus f = new FaixaHorarioCampus();
        f.setId(id);
        f.setCodigo(codigo);
        f.setTurno(turno);
        f.setOrdem(ordem);
        f.setHoraInicio(inicio);
        f.setHoraFim(fim);
        f.setQuantidadeTempos(tempos);
        f.setAtiva(Boolean.TRUE);
        return f;
    }

    private SessaoAula criarSessao(
            Long id, Long cursoId, Long ofertaId, Long faixaId, Long docenteId,
            LocalDate data, StatusSessaoAulaEnum status) {
        SessaoAula s = new SessaoAula();
        s.setId(id);
        s.setCursoId(cursoId);
        s.setOfertaDisciplinaId(ofertaId);
        s.setFaixaHorarioId(faixaId);
        s.setDocenteEfetivoId(docenteId);
        s.setDataAula(data);
        s.setStatus(status);
        return s;
    }

    private OfertaDisciplina criarOferta(Long id, Long cursoId, Long periodoId, Long discId, Long docenteId) {
        OfertaDisciplina o = new OfertaDisciplina();
        o.setId(id);
        o.setCursoId(cursoId);
        o.setPeriodoLetivoId(periodoId);
        o.setDisciplinaId(discId);
        o.setDocenteResponsavelId(docenteId);
        o.setAtiva(Boolean.TRUE);
        return o;
    }

    private Disciplina criarDisciplina(Long id, String codigo, String nome) {
        Disciplina d = new Disciplina();
        d.setId(id);
        d.setCursoId(1L);
        d.setCodigo(codigo);
        d.setSigla(codigo);
        d.setNome(nome);
        return d;
    }

    private Matricula criarMatricula(Long id, Long perfilEstudanteId, Long ofertaId) {
        Matricula m = new Matricula();
        m.setId(id);
        m.setPerfilEstudanteId(perfilEstudanteId);
        m.setOfertaDisciplinaId(ofertaId);
        m.setStatus(StatusMatriculaEnum.CURSANDO);
        return m;
    }

    private HorarioOferta criarHorario(Long id, Long ofertaId, Long faixaId, DiaSemanaEnum dia) {
        HorarioOferta h = new HorarioOferta();
        h.setId(id);
        h.setOfertaDisciplinaId(ofertaId);
        h.setFaixaHorarioId(faixaId);
        h.setDiaSemana(dia);
        h.setAtivo(Boolean.TRUE);
        return h;
    }
}
