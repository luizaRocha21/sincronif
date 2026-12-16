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
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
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

    @InjectMocks
    private MinhaAgendaService minhaAgendaService;

    private Curso cursoAds;
    private Curso cursoMind;
    private FaixaHorarioCampus faixaNoite1;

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
        diaSuperior.setDataReferencia(LocalDate.of(2026, 12, 19));
        diaSuperior.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        diaSuperior.setTitulo("Sábado Letivo Superior");

        final DiaCalendarioBase diaIntegrado = new DiaCalendarioBase();
        diaIntegrado.setId(12L);
        diaIntegrado.setModalidadeId(20L);
        diaIntegrado.setDataReferencia(LocalDate.of(2026, 12, 19));
        diaIntegrado.setTipoDia(TipoDiaCalendarioEnum.CONSELHO_CLASSE);
        diaIntegrado.setTitulo("Conselho Integrado");

        final EventoAcademico provaPrg04 = criarEventoAcademico(
                21L, "Prova PRG04", LocalDate.of(2026, 12, 14),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), ofertaPrg04);

        final EventoAcademico provaAdsNaoMatriculada = criarEventoAcademico(
                22L, "Prova Disciplina Não Matriculada", LocalDate.of(2026, 12, 15),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoAds.getId(), ofertaNaoMatriculadaAds);

        final EventoAcademico eventoDaAds = criarEventoAcademico(
                23L, "Roda de Conversa DA ADS", LocalDate.of(2026, 12, 16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoAds.getId(), null);

        final EventoAcademico eventoDaMind = criarEventoAcademico(
                24L, "Palestra MIND", LocalDate.of(2026, 12, 16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoMind.getId(), null);

        final EventoAcademico provaMind = criarEventoAcademico(
                25L, "Prova Prática MIND", LocalDate.of(2026, 12, 15),
                CamadaEventoEnum.DISCIPLINA, TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
                cursoMind.getId(), ofertaMind);

        final EventoAcademico eventoCampusGeral = criarEventoAcademico(
                26L, "Semana Acadêmica IFBA", LocalDate.of(2026, 12, 17),
                CamadaEventoEnum.GERAL_CAMPUS, TipoEventoAcademicoEnum.EVENTO_CURSO,
                null, null);

        final SessaoAula sessaoPrg04 = new SessaoAula();
        sessaoPrg04.setId(31L);
        sessaoPrg04.setCursoId(cursoAds.getId());
        sessaoPrg04.setOfertaDisciplinaId(ofertaPrg04);
        sessaoPrg04.setFaixaHorarioId(faixaNoite1.getId());
        sessaoPrg04.setDataAula(LocalDate.of(2026, 12, 14));
        sessaoPrg04.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        final OfertaDisciplina ofertaEntidade = new OfertaDisciplina();
        ofertaEntidade.setId(ofertaPrg04);
        ofertaEntidade.setDisciplinaId(700L);

        final Disciplina disciplinaPrg04 = new Disciplina();
        disciplinaPrg04.setId(700L);
        disciplinaPrg04.setSigla("PRG04");
        disciplinaPrg04.setNome("Programação Web");

        final EventoPessoal eventoPessoal = new EventoPessoal();
        eventoPessoal.setId(41L);
        eventoPessoal.setUsuarioId(usuarioId);
        eventoPessoal.setCategoria(CategoriaEventoPessoalEnum.PLANO_ESTUDO_IA);
        eventoPessoal.setTitulo("Revisar Spring Boot");
        eventoPessoal.setDataEvento(LocalDate.of(2026, 12, 14));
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
        atividadeClassroom.setDataEntrega(OffsetDateTime.of(2026, 12, 18, 22, 0, 0, 0, ZoneOffset.ofHours(-3)));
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
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(
                        provaPrg04,
                        provaAdsNaoMatriculada,
                        eventoDaAds,
                        eventoDaMind,
                        provaMind,
                        eventoCampusGeral
                ));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                Set.of(ofertaPrg04), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(sessaoPrg04));
        when(ofertaDisciplinaRepository.findAllById(Set.of(ofertaPrg04))).thenReturn(List.of(ofertaEntidade));
        when(disciplinaRepository.findAllById(Set.of(700L))).thenReturn(List.of(disciplinaPrg04));
        when(eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                usuarioId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(eventoPessoal));
        when(classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(eq(usuarioId), any(), any()))
                .thenReturn(List.of(atividadeClassroom));
        when(classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioId))
                .thenReturn(List.of(turmaClassroom));

        // Mesmo tentando passar cursoCodigo=MIND, estudante de ADS permanece isolado ao próprio curso
        final MinhaAgendaMesResponseDto resposta = minhaAgendaService.consultarMinhaAgendaMes(
                usuarioId, 2026, 12, "MIND");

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
                23L, "Assembleia DA ADS", LocalDate.of(2026, 12, 16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoAds.getId(), null);
        final EventoAcademico eventoMind = criarEventoAcademico(
                24L, "Evento MIND", LocalDate.of(2026, 12, 16),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoMind.getId(), null);
        final EventoAcademico provaOfertaAds = criarEventoAcademico(
                25L, "Prova Oferta ADS", LocalDate.of(2026, 12, 16),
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
                usuarioId, 2026, 12, null);

        assertTrue(resposta.perfilEscopoEstudante());
        assertEquals("ADS", resposta.cursoSigla());
        assertEquals(1, resposta.eventos().size());
        assertEquals("evento-23", resposta.eventos().get(0).id());
        verify(sessaoAulaRepository, never()).findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                any(), any(), any());
    }

    @Test
    @DisplayName("Docente mantém comportamento geral com filtro opcional por curso sem restrição de matrículas")
    void deveManterComportamentoGeralParaDocente() {
        final Long usuarioId = 70L;
        final Usuario docente = criarUsuario(usuarioId, PapelUsuarioEnum.DOCENTE);

        final EventoAcademico eventoAds = criarEventoAcademico(
                21L, "Evento ADS", LocalDate.of(2026, 12, 14),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_CURSO,
                cursoAds.getId(), null);
        final EventoAcademico eventoMind = criarEventoAcademico(
                22L, "Evento MIND", LocalDate.of(2026, 12, 15),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_CURSO,
                cursoMind.getId(), null);

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(docente));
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
                usuarioId, 2026, 12, null);

        assertFalse(resposta.perfilEscopoEstudante());
        assertEquals(2, resposta.eventos().size());
        verify(perfilEstudanteRepository, never()).findByUsuarioId(any());
        verify(matriculaRepository, never()).findByPerfilEstudanteIdAndStatus(any(), any());
    }

    @Test
    @DisplayName("Estudantes de ADS e MIND veem apenas eventos do próprio DA e eventos conjuntos (cursoId=null) com metadados corretos")
    void deveDiferenciarEventosDaAdsDaMindEDaConjuntoParaEstudantes() {
        final EventoAcademico eventoDaAds = criarEventoAcademico(
                101L, "Assembleia DA ADS", LocalDate.of(2026, 12, 10),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoAds.getId(), null);
        final EventoAcademico eventoDaMind = criarEventoAcademico(
                102L, "Oficina DA MIND", LocalDate.of(2026, 12, 11),
                CamadaEventoEnum.GERAL_CURSO, TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL,
                cursoMind.getId(), null);
        final EventoAcademico eventoDaConjunto = criarEventoAcademico(
                103L, "Integração DAs ADS + MIND", LocalDate.of(2026, 12, 12),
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

        final MinhaAgendaMesResponseDto agendaAds = minhaAgendaService.consultarMinhaAgendaMes(80L, 2026, 12, null);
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

        final MinhaAgendaMesResponseDto agendaMind = minhaAgendaService.consultarMinhaAgendaMes(81L, 2026, 12, null);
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
