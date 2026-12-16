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
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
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
 * validando o escopo automático para o docente autenticado (sem erro 403 por docenteId diferente)
 * e o retorno de todos os alunos ativos das ofertas do docente em eventos de abrangência CAMPUS.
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
    @DisplayName("DOCENTE autenticado ignora docenteId diferente na URL e recebe todos os alunos ativos de suas ofertas em evento CAMPUS")
    void deveIgnorarDocenteIdDiferenteERetornarTodosAlunosDoDocenteEmEventoCampus() {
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

        EventoAcademico confraternizacao = new EventoAcademico();
        confraternizacao.setId(500L);
        confraternizacao.setTitulo("Confraternização dos Cursos Superiores (DA)");
        confraternizacao.setDataEvento(LocalDate.of(2026, 12, 18));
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

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setNome("Programação Web");

        Disciplina poo = new Disciplina();
        poo.setId(12L);
        poo.setCodigo("POO");
        poo.setNome("Programação Orientada a Objetos");

        TurmaBase turma4 = new TurmaBase();
        turma4.setId(30L);
        turma4.setNome("ADS 4º Semestre");

        TurmaBase turma2 = new TurmaBase();
        turma2.setId(31L);
        turma2.setNome("ADS 2º Semestre");

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setSigla("ADS");
        ads.setNome("Análise e Desenvolvimento de Sistemas");

        Usuario uAluno1 = new Usuario();
        uAluno1.setId(101L);
        uAluno1.setNomeCompleto("Ana Clara");
        uAluno1.setAtivo(Boolean.TRUE);

        Usuario uAluno2 = new Usuario();
        uAluno2.setId(102L);
        uAluno2.setNomeCompleto("Bruno Costa");
        uAluno2.setAtivo(Boolean.TRUE);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setUsuarioId(101L);
        est1.setCursoId(1L);
        est1.setTurmaBaseId(30L);
        est1.setMatriculaSuap("20251ADS001");
        est1.setAtivo(Boolean.TRUE);

        PerfilEstudante est2 = new PerfilEstudante();
        est2.setId(1002L);
        est2.setUsuarioId(102L);
        est2.setCursoId(1L);
        est2.setTurmaBaseId(31L);
        est2.setMatriculaSuap("20251ADS002");
        est2.setAtivo(Boolean.TRUE);

        Matricula m1 = new Matricula();
        m1.setOfertaDisciplinaId(1L);
        m1.setPerfilEstudanteId(1001L);
        m1.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m2 = new Matricula();
        m2.setOfertaDisciplinaId(2L);
        m2.setPerfilEstudanteId(1002L);
        m2.setStatus(StatusMatriculaEnum.CURSANDO);

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(500L))
                .thenReturn(Optional.of(confraternizacao));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilEstudanteRepository.findAll()).thenReturn(List.of(est1, est2));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of());
        when(sessaoAulaRepository.findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(eq(100L), any()))
                .thenReturn(List.of());
        when(ofertaDisciplinaRepository.findByDocenteResponsavelIdOrDocenteApoioId(100L, 100L))
                .thenReturn(List.of(ofertaPrg04, ofertaPoo));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L, 2L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1, m2));
        when(perfilEstudanteRepository.findAllById(anyCollection())).thenReturn(List.of(est1, est2));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(uAluno1, uAluno2));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04, ofertaPoo));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04, poo));
        when(turmaBaseRepository.findAllById(anyCollection())).thenReturn(List.of(turma4, turma2));
        when(cursoRepository.findAllById(anyCollection())).thenReturn(List.of(ads));

        // Docente autenticado (id 100L) passa docenteId=999L diferente -> NÃO deve lançar 403/BusinessException
        AlunosImpactadosPorDocenteResponseDto resposta = service.listarAlunosImpactadosPorDocente(500L, 999L, 10L);

        assertEquals(100L, resposta.getDocenteId());
        assertEquals("Prof. Jonatas Ferreira Bastos", resposta.getDocenteNome());
        assertEquals("CAMPUS", resposta.getAbrangenciaImpacto());
        assertTrue(resposta.getTodosAlunosImpactados());
        assertEquals(2, resposta.getTotalAlunosImpactados());
        assertEquals(2, resposta.getAlunosImpactados().size());
        assertEquals("Ana Clara", resposta.getAlunosImpactados().get(0).getNomeCompleto());
        assertEquals("PRG04", resposta.getAlunosImpactados().get(0).getDisciplinaCodigo());
        assertEquals("Bruno Costa", resposta.getAlunosImpactados().get(1).getNomeCompleto());
        assertEquals("POO", resposta.getAlunosImpactados().get(1).getDisciplinaCodigo());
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
}
