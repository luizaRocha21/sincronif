package br.com.ifba.motorconflito.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.motorconflito.dto.AlunosImpactadosPorDocenteResponseDto;
import br.com.ifba.motorconflito.strategy.RegraModalidadeFactory;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Testes unitários do RF14 ({@link MotorConflitoEReposicaoService#listarAlunosImpactadosPorDocente})
 * validando o escopo automático para o docente autenticado (ignorando docenteId externo),
 * a regra estrita de sobreposição de horário e a exceção de extensão de prova na faixa anterior.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class MotorConflitoRf14DocenteTest {

    @Mock
    private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock
    private SessaoAulaRepository sessaoAulaRepository;
    @Mock
    private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock
    private HorarioOfertaRepository horarioOfertaRepository;
    @Mock
    private MatriculaRepository matriculaRepository;
    @Mock
    private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock
    private PerfilDocenteRepository perfilDocenteRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private CursoRepository cursoRepository;
    @Mock
    private DisciplinaRepository disciplinaRepository;
    @Mock
    private TurmaBaseRepository turmaBaseRepository;
    @Mock
    private PeriodoLetivoRepository periodoLetivoRepository;
    @Mock
    private DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    @Mock
    private SabadoReferenciaRepository sabadoReferenciaRepository;
    @Mock
    private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock
    private EventoPessoalRepository eventoPessoalRepository;
    @Mock
    private RegraModalidadeFactory regraModalidadeFactory;
    @Mock
    private ScopedRbacService scopedRbacService;

    @InjectMocks
    private MotorConflitoEReposicaoService service;

    @Test
    @DisplayName("DOCENTE ignora docenteId externo e recebe apenas alunos com aula em horário sobreposto ao evento CAMPUS")
    void deveIgnorarDocenteIdExternoERetornarApenasAlunosComSobreposicaoDeHorario() {
        Usuario jonatas = new Usuario();
        jonatas.setId(10L);
        jonatas.setNomeCompleto("Jonatas Ferreira Bastos");
        jonatas.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        jonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setSiape("1234567");
        perfilJonatas.setAtivo(Boolean.TRUE);

        FaixaHorarioCampus faixaN12 = criarFaixa(1L, "N12", 1, LocalTime.of(17, 20), LocalTime.of(18, 50));
        FaixaHorarioCampus faixaN34 = criarFaixa(2L, "N34", 2, LocalTime.of(18, 50), LocalTime.of(20, 20));
        FaixaHorarioCampus faixaN56 = criarFaixa(3L, "N56", 3, LocalTime.of(20, 30), LocalTime.of(22, 0));

        // Evento CAMPUS em N34 (18:50-20:20) -> sobrepõe PRG04 (N34), NÃO sobrepõe POO (N56)
        EventoAcademico confraternizacao = new EventoAcademico();
        confraternizacao.setId(500L);
        confraternizacao.setTitulo("Confraternização dos Cursos Superiores (DA)");
        confraternizacao.setDataEvento(LocalDate.of(2026, 12, 18));
        confraternizacao.setFaixaHorarioId(2L);
        confraternizacao.setCursoId(null);
        confraternizacao.setCamada(CamadaEventoEnum.GERAL_CAMPUS);
        confraternizacao.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL);
        confraternizacao.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setTurmaBaseId(30L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        OfertaDisciplina ofertaPoo = new OfertaDisciplina();
        ofertaPoo.setId(2L);
        ofertaPoo.setCursoId(1L);
        ofertaPoo.setDisciplinaId(12L);
        ofertaPoo.setTurmaBaseId(31L);
        ofertaPoo.setDocenteResponsavelId(100L);
        ofertaPoo.setAtiva(Boolean.TRUE);

        SessaoAula sessaoPrg04N34 = new SessaoAula();
        sessaoPrg04N34.setId(701L);
        sessaoPrg04N34.setCursoId(1L);
        sessaoPrg04N34.setOfertaDisciplinaId(1L);
        sessaoPrg04N34.setDocenteEfetivoId(100L);
        sessaoPrg04N34.setFaixaHorarioId(2L);
        sessaoPrg04N34.setDataAula(LocalDate.of(2026, 12, 18));
        sessaoPrg04N34.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula sessaoPooN56 = new SessaoAula();
        sessaoPooN56.setId(702L);
        sessaoPooN56.setCursoId(1L);
        sessaoPooN56.setOfertaDisciplinaId(2L);
        sessaoPooN56.setDocenteEfetivoId(100L);
        sessaoPooN56.setFaixaHorarioId(3L);
        sessaoPooN56.setDataAula(LocalDate.of(2026, 12, 18));
        sessaoPooN56.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setNome("Programação Web");

        TurmaBase turma5 = new TurmaBase();
        turma5.setId(30L);
        turma5.setNome("ADS 5º Semestre");

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setSigla("ADS");
        ads.setNome("Análise e Desenvolvimento de Sistemas");

        Usuario uAluno1 = new Usuario();
        uAluno1.setId(101L);
        uAluno1.setNomeCompleto("Ana Clara");
        uAluno1.setAtivo(Boolean.TRUE);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setUsuarioId(101L);
        est1.setCursoId(1L);
        est1.setTurmaBaseId(30L);
        est1.setMatriculaSuap("20241ADS001");
        est1.setAtivo(Boolean.TRUE);

        PerfilEstudante est2 = new PerfilEstudante();
        est2.setId(1002L);
        est2.setUsuarioId(102L);
        est2.setCursoId(1L);
        est2.setTurmaBaseId(31L);
        est2.setMatriculaSuap("20251ADS001");
        est2.setAtivo(Boolean.TRUE);

        Matricula m1 = new Matricula();
        m1.setOfertaDisciplinaId(1L);
        m1.setPerfilEstudanteId(1001L);
        m1.setStatus(StatusMatriculaEnum.CURSANDO);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(500L))
                .thenReturn(Optional.of(confraternizacao));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilEstudanteRepository.findAll()).thenReturn(List.of(est1, est2));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN12, faixaN34, faixaN56));
        when(ofertaDisciplinaRepository.findByDocenteResponsavelIdOrDocenteApoioId(100L, 100L))
                .thenReturn(List.of(ofertaPrg04, ofertaPoo));
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(eq(100L), any()))
                .thenReturn(List.of(sessaoPrg04N34, sessaoPooN56));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                anyCollection(), any(), any())).thenReturn(List.of());
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1));
        when(perfilEstudanteRepository.findAllById(anyCollection())).thenReturn(List.of(est1));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(uAluno1));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04));
        when(turmaBaseRepository.findAllById(anyCollection())).thenReturn(List.of(turma5));
        when(cursoRepository.findAllById(anyCollection())).thenReturn(List.of(ads));

        // Docente autenticado (id 100L) passa docenteId=999L diferente -> NÃO lança 403 e retorna apenas PRG04 (N34)
        AlunosImpactadosPorDocenteResponseDto resposta = service.listarAlunosImpactadosPorDocente(500L, 999L, 10L);

        assertEquals(100L, resposta.getDocenteId());
        assertEquals("Prof. Jonatas Ferreira Bastos", resposta.getDocenteNome());
        assertEquals("CAMPUS", resposta.getAbrangenciaImpacto());
        assertTrue(resposta.getTodosAlunosImpactados());
        assertEquals(1, resposta.getTotalAlunosImpactados());
        assertEquals(1, resposta.getAlunosImpactados().size());
        assertEquals("Ana Clara", resposta.getAlunosImpactados().get(0).getNomeCompleto());
        assertEquals("PRG04", resposta.getAlunosImpactados().get(0).getDisciplinaCodigo());
        assertTrue(resposta.getAlunosImpactados().get(0).getMesmoHorarioEvento());
    }

    @Test
    @DisplayName("Evento DA em N12 (17:20-18:50) sem sobreposição com N34/N56 retorna zero estudantes impactados")
    void deveRetornarZeroImpactadosQuandoEventoEmOutraFaixaSemSobreposicao() {
        Usuario jonatas = new Usuario();
        jonatas.setId(10L);
        jonatas.setNomeCompleto("Jonatas Ferreira Bastos");
        jonatas.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        jonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setSiape("1234567");
        perfilJonatas.setAtivo(Boolean.TRUE);

        FaixaHorarioCampus faixaN12 = criarFaixa(1L, "N12", 1, LocalTime.of(17, 20), LocalTime.of(18, 50));
        FaixaHorarioCampus faixaN34 = criarFaixa(2L, "N34", 2, LocalTime.of(18, 50), LocalTime.of(20, 20));

        EventoAcademico rodaConversa = new EventoAcademico();
        rodaConversa.setId(502L);
        rodaConversa.setTitulo("Roda de Conversa: Encerramento do Semestre (DA)");
        rodaConversa.setDataEvento(LocalDate.of(2026, 12, 17));
        rodaConversa.setFaixaHorarioId(1L);
        rodaConversa.setCursoId(null);
        rodaConversa.setCamada(CamadaEventoEnum.GERAL_CAMPUS);
        rodaConversa.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL);
        rodaConversa.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        rodaConversa.setImpactaOutrosHorarios(Boolean.FALSE);
        rodaConversa.setMinutosExtensaoProva(0);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        SessaoAula sessaoPrg04N34 = new SessaoAula();
        sessaoPrg04N34.setId(703L);
        sessaoPrg04N34.setCursoId(1L);
        sessaoPrg04N34.setOfertaDisciplinaId(1L);
        sessaoPrg04N34.setDocenteEfetivoId(100L);
        sessaoPrg04N34.setFaixaHorarioId(2L);
        sessaoPrg04N34.setDataAula(LocalDate.of(2026, 12, 17));
        sessaoPrg04N34.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(502L))
                .thenReturn(Optional.of(rodaConversa));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilEstudanteRepository.findAll()).thenReturn(List.of());
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN12, faixaN34));
        when(ofertaDisciplinaRepository.findByDocenteResponsavelIdOrDocenteApoioId(100L, 100L))
                .thenReturn(List.of(ofertaPrg04));
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(eq(100L), any()))
                .thenReturn(List.of(sessaoPrg04N34));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                anyCollection(), any(), any())).thenReturn(List.of());

        AlunosImpactadosPorDocenteResponseDto resposta = service.listarAlunosImpactadosPorDocente(502L, 100L, 10L);

        assertEquals(0, resposta.getTotalAlunosImpactados());
        assertEquals(0, resposta.getQtdAlunosImpactados());
        assertTrue(resposta.getAlunosImpactados().isEmpty());
    }

    @Test
    @DisplayName("Exceção de faixa anterior: prova com extensão em N12 impacta alunos da aula seguinte em N34")
    void deveRetornarImpactadosQuandoProvaComExtensaoNaFaixaImediatamenteAnterior() {
        Usuario jonatas = new Usuario();
        jonatas.setId(10L);
        jonatas.setNomeCompleto("Jonatas Ferreira Bastos");
        jonatas.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        jonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setSiape("1234567");
        perfilJonatas.setAtivo(Boolean.TRUE);

        FaixaHorarioCampus faixaN12 = criarFaixa(1L, "N12", 1, LocalTime.of(17, 20), LocalTime.of(18, 50));
        FaixaHorarioCampus faixaN34 = criarFaixa(2L, "N34", 2, LocalTime.of(18, 50), LocalTime.of(20, 20));
        FaixaHorarioCampus faixaN56 = criarFaixa(3L, "N56", 3, LocalTime.of(20, 30), LocalTime.of(22, 0));

        EventoAcademico provaAnterior = new EventoAcademico();
        provaAnterior.setId(503L);
        provaAnterior.setTitulo("Prova 1 SGT04");
        provaAnterior.setDataEvento(LocalDate.of(2026, 12, 17));
        provaAnterior.setFaixaHorarioId(1L);
        provaAnterior.setCursoId(1L);
        provaAnterior.setOfertaDisciplinaId(2L);
        provaAnterior.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaAnterior.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaAnterior.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaAnterior.setImpactaOutrosHorarios(Boolean.TRUE);
        provaAnterior.setMinutosExtensaoProva(30);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        SessaoAula sessaoPrg04N34 = new SessaoAula();
        sessaoPrg04N34.setId(704L);
        sessaoPrg04N34.setCursoId(1L);
        sessaoPrg04N34.setOfertaDisciplinaId(1L);
        sessaoPrg04N34.setDocenteEfetivoId(100L);
        sessaoPrg04N34.setFaixaHorarioId(2L);
        sessaoPrg04N34.setDataAula(LocalDate.of(2026, 12, 17));
        sessaoPrg04N34.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setNome("Programação Web");

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setSigla("ADS");

        Usuario uAluno1 = new Usuario();
        uAluno1.setId(101L);
        uAluno1.setNomeCompleto("Ana Clara");
        uAluno1.setAtivo(Boolean.TRUE);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setUsuarioId(101L);
        est1.setCursoId(1L);
        est1.setMatriculaSuap("20241ADS001");
        est1.setAtivo(Boolean.TRUE);

        Matricula mProva = new Matricula();
        mProva.setOfertaDisciplinaId(2L);
        mProva.setPerfilEstudanteId(1001L);
        mProva.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula mPrg = new Matricula();
        mPrg.setOfertaDisciplinaId(1L);
        mPrg.setPerfilEstudanteId(1001L);
        mPrg.setStatus(StatusMatriculaEnum.CURSANDO);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(503L))
                .thenReturn(Optional.of(provaAnterior));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(perfilJonatas));
        when(matriculaRepository.findByOfertaDisciplinaIdAndStatus(2L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(mProva));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN12, faixaN34, faixaN56));
        when(ofertaDisciplinaRepository.findByDocenteResponsavelIdOrDocenteApoioId(100L, 100L))
                .thenReturn(List.of(ofertaPrg04));
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(eq(100L), any()))
                .thenReturn(List.of(sessaoPrg04N34));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                anyCollection(), any(), any())).thenReturn(List.of());
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(mPrg));
        when(perfilEstudanteRepository.findAllById(anyCollection())).thenReturn(List.of(est1));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(uAluno1));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04));
        when(cursoRepository.findAllById(anyCollection())).thenReturn(List.of(ads));

        AlunosImpactadosPorDocenteResponseDto resposta = service.listarAlunosImpactadosPorDocente(503L, 100L, 10L);

        assertEquals(1, resposta.getTotalAlunosImpactados());
        assertEquals("Ana Clara", resposta.getAlunosImpactados().get(0).getNomeCompleto());
        assertTrue(resposta.getAlunosImpactados().get(0).getMesmoHorarioEvento());
    }

    @Test
    @DisplayName("Estudante sem perfil docente continua bloqueado ao tentar consultar RF14")
    void deveBloquearEstudanteNaConsultaRf14() {
        Usuario estudante = new Usuario();
        estudante.setId(50L);
        estudante.setNomeCompleto("Estudante Comum");
        estudante.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        estudante.setAtivo(Boolean.TRUE);

        EventoAcademico evento = new EventoAcademico();
        evento.setId(501L);
        evento.setCursoId(1L);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(501L))
                .thenReturn(Optional.of(evento));
        when(usuarioRepository.findById(50L)).thenReturn(Optional.of(estudante));
        when(scopedRbacService.possuiPermissaoAdminCurso(50L, 1L)).thenReturn(false);
        when(perfilDocenteRepository.findByUsuarioId(50L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.listarAlunosImpactadosPorDocente(501L, 100L, 50L)
        );
        assertTrue(ex.getMessage().contains("Acesso negado"));
    }

    @Test
    @DisplayName("Evento da PRÓPRIA oferta do docente retorna todos os matriculados ativos com mesmoHorario=true e faixa N34")
    void deveRetornarTodosEstudantesQuandoEventoPertenceAOfertaDoProprioDocente() {
        Usuario jonatas = new Usuario();
        jonatas.setId(10L);
        jonatas.setNomeCompleto("Jonatas Ferreira Bastos");
        jonatas.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        jonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setSiape("1234567");
        perfilJonatas.setAtivo(Boolean.TRUE);

        FaixaHorarioCampus faixaN34 = criarFaixa(2L, "N34", 2, LocalTime.of(18, 50), LocalTime.of(20, 20));

        EventoAcademico apresentacaoPrg04 = new EventoAcademico();
        apresentacaoPrg04.setId(510L);
        apresentacaoPrg04.setTitulo("Apresentação de Projetos Finais — Programação Web");
        apresentacaoPrg04.setDataEvento(LocalDate.of(2026, 12, 17));
        apresentacaoPrg04.setFaixaHorarioId(2L);
        apresentacaoPrg04.setCursoId(1L);
        apresentacaoPrg04.setOfertaDisciplinaId(1L);
        apresentacaoPrg04.setCamada(CamadaEventoEnum.DISCIPLINA);
        apresentacaoPrg04.setTipoEvento(TipoEventoAcademicoEnum.SEMINARIO);
        apresentacaoPrg04.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setTurmaBaseId(30L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setNome("Programação Web");

        TurmaBase turma5 = new TurmaBase();
        turma5.setId(30L);
        turma5.setNome("ADS 5º Semestre");

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setSigla("ADS");

        Usuario u1 = new Usuario();
        u1.setId(101L);
        u1.setNomeCompleto("Ana Clara");
        u1.setAtivo(Boolean.TRUE);

        Usuario u2 = new Usuario();
        u2.setId(102L);
        u2.setNomeCompleto("Bruno Silva");
        u2.setAtivo(Boolean.TRUE);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setUsuarioId(101L);
        est1.setCursoId(1L);
        est1.setTurmaBaseId(30L);
        est1.setMatriculaSuap("20241ADS001");
        est1.setAtivo(Boolean.TRUE);

        PerfilEstudante est2 = new PerfilEstudante();
        est2.setId(1002L);
        est2.setUsuarioId(102L);
        est2.setCursoId(1L);
        est2.setTurmaBaseId(30L);
        est2.setMatriculaSuap("20241ADS002");
        est2.setAtivo(Boolean.TRUE);

        Matricula m1 = new Matricula();
        m1.setOfertaDisciplinaId(1L);
        m1.setPerfilEstudanteId(1001L);
        m1.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m2 = new Matricula();
        m2.setOfertaDisciplinaId(1L);
        m2.setPerfilEstudanteId(1002L);
        m2.setStatus(StatusMatriculaEnum.CURSANDO);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(510L))
                .thenReturn(Optional.of(apresentacaoPrg04));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(perfilJonatas));
        when(ofertaDisciplinaRepository.findByDocenteResponsavelIdOrDocenteApoioId(100L, 100L))
                .thenReturn(List.of(ofertaPrg04));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN34));
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(eq(100L), any()))
                .thenReturn(List.of());
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                anyCollection(), any(), any())).thenReturn(List.of());
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1, m2));
        when(perfilEstudanteRepository.findAllById(anyCollection())).thenReturn(List.of(est1, est2));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(u1, u2));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04));
        when(turmaBaseRepository.findAllById(anyCollection())).thenReturn(List.of(turma5));
        when(cursoRepository.findAllById(anyCollection())).thenReturn(List.of(ads));

        AlunosImpactadosPorDocenteResponseDto resposta = service.listarAlunosImpactadosPorDocente(510L, 100L, 10L);

        assertEquals(2, resposta.getTotalAlunosImpactados());
        assertEquals(2, resposta.getQtdAlunosImpactados());
        assertEquals(2, resposta.getAlunosImpactados().size());
        assertTrue(resposta.getAlunosImpactados().stream().allMatch(a -> Boolean.TRUE.equals(a.getMesmoHorarioEvento())));
        assertTrue(resposta.getAlunosImpactados().stream().allMatch(a -> "N34".equals(a.getFaixaHorarioCodigo())));
    }

    @Test
    @DisplayName("Evento de OUTRO docente em faixa sem sobreposição (N56 enquanto docente dá aula em N34) retorna lista vazia")
    void deveRetornarListaVaziaQuandoEventoDeOutroDocenteNaoSobrepoeAula() {
        Usuario jonatas = new Usuario();
        jonatas.setId(10L);
        jonatas.setNomeCompleto("Jonatas Ferreira Bastos");
        jonatas.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        jonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setSiape("1234567");
        perfilJonatas.setAtivo(Boolean.TRUE);

        FaixaHorarioCampus faixaN34 = criarFaixa(2L, "N34", 2, LocalTime.of(18, 50), LocalTime.of(20, 20));
        FaixaHorarioCampus faixaN56 = criarFaixa(3L, "N56", 3, LocalTime.of(20, 30), LocalTime.of(22, 0));

        EventoAcademico provaSgt05 = new EventoAcademico();
        provaSgt05.setId(511L);
        provaSgt05.setTitulo("Prova SGT05");
        provaSgt05.setDataEvento(LocalDate.of(2026, 12, 17));
        provaSgt05.setFaixaHorarioId(3L);
        provaSgt05.setCursoId(1L);
        provaSgt05.setOfertaDisciplinaId(99L);
        provaSgt05.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaSgt05.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaSgt05.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaSgt05.setImpactaOutrosHorarios(Boolean.FALSE);
        provaSgt05.setMinutosExtensaoProva(0);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        SessaoAula sessaoPrg04N34 = new SessaoAula();
        sessaoPrg04N34.setId(705L);
        sessaoPrg04N34.setCursoId(1L);
        sessaoPrg04N34.setOfertaDisciplinaId(1L);
        sessaoPrg04N34.setDocenteEfetivoId(100L);
        sessaoPrg04N34.setFaixaHorarioId(2L);
        sessaoPrg04N34.setDataAula(LocalDate.of(2026, 12, 17));
        sessaoPrg04N34.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        Matricula mSgt = new Matricula();
        mSgt.setOfertaDisciplinaId(99L);
        mSgt.setPerfilEstudanteId(1001L);
        mSgt.setStatus(StatusMatriculaEnum.CURSANDO);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(511L))
                .thenReturn(Optional.of(provaSgt05));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(perfilJonatas));
        when(ofertaDisciplinaRepository.findByDocenteResponsavelIdOrDocenteApoioId(100L, 100L))
                .thenReturn(List.of(ofertaPrg04));
        when(matriculaRepository.findByOfertaDisciplinaIdAndStatus(99L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(mSgt));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN34, faixaN56));
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(eq(100L), any()))
                .thenReturn(List.of(sessaoPrg04N34));
        when(sessaoAulaRepository.findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                anyCollection(), any(), any())).thenReturn(List.of());

        AlunosImpactadosPorDocenteResponseDto resposta = service.listarAlunosImpactadosPorDocente(511L, 100L, 10L);

        assertEquals(0, resposta.getTotalAlunosImpactados());
        assertEquals(0, resposta.getQtdAlunosImpactados());
        assertTrue(resposta.getAlunosImpactados().isEmpty());
    }

    private FaixaHorarioCampus criarFaixa(Long id, String codigo, int ordem, LocalTime inicio, LocalTime fim) {
        FaixaHorarioCampus faixa = new FaixaHorarioCampus();
        faixa.setId(id);
        faixa.setCodigo(codigo);
        faixa.setTurno(TurnoEnum.NOTURNO);
        faixa.setOrdem(ordem);
        faixa.setHoraInicio(inicio);
        faixa.setHoraFim(fim);
        return faixa;
    }
}
