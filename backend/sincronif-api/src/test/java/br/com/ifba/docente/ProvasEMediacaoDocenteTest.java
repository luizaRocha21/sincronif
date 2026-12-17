package br.com.ifba.docente;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.ConflitoProvaDetectadoDto;
import br.com.ifba.docente.dto.DocenteColegaDto;
import br.com.ifba.docente.dto.DocenteProvaRequestDto;
import br.com.ifba.docente.dto.DocenteProvaResponseDto;
import br.com.ifba.docente.dto.SugestaoDiaProvaItemDto;
import br.com.ifba.docente.dto.SugestaoDiasProvaResponseDto;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.DocenteProvaService;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.negociacao.dto.AbrirMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoGetResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoGetResponseDto;
import br.com.ifba.negociacao.dto.ResponderMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.entity.MensagemNegociacao;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import br.com.ifba.negociacao.repository.MensagemNegociacaoRepository;
import br.com.ifba.negociacao.repository.NegociacaoConflitoRepository;
import br.com.ifba.negociacao.service.MediacaoDocenteService;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários do Motor de Cálculo do Melhor Dia para Prova, CRUD de Provas do Docente,
 * Diretório de Colegas ({@code GET /docente/colegas}) e Fluxo Completo de Mediação
 * Professor → Professor ({@code MediacaoDocenteService}).
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class ProvasEMediacaoDocenteTest {

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PerfilDocenteRepository perfilDocenteRepository;
    @Mock private DocenteCursoRepository docenteCursoRepository;
    @Mock private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock private HorarioOfertaRepository horarioOfertaRepository;
    @Mock private DisciplinaRepository disciplinaRepository;
    @Mock private CursoRepository cursoRepository;
    @Mock private MatriculaRepository matriculaRepository;
    @Mock private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock private SessaoAulaRepository sessaoAulaRepository;
    @Mock private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock private DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    @Mock private SabadoReferenciaRepository sabadoReferenciaRepository;
    @Mock private NegociacaoConflitoRepository negociacaoRepository;
    @Mock private MensagemNegociacaoRepository mensagemRepository;
    @Mock private ScopedRbacService scopedRbacService;
    @Mock private AuditoriaLogIService auditoriaLogService;

    private DocenteProvaService docenteProvaService;
    private MediacaoDocenteService mediacaoDocenteService;

    private Usuario usuarioDocenteA;
    private Usuario usuarioDocenteB;
    private PerfilDocente docenteA;
    private PerfilDocente docenteB;
    private Curso cursoAds;
    private Disciplina discPrg04;
    private Disciplina discDiv06;
    private OfertaDisciplina ofertaPrg04;
    private OfertaDisciplina ofertaDiv06;
    private FaixaHorarioCampus faixaN12;
    private FaixaHorarioCampus faixaN34;
    private FaixaHorarioCampus faixaN56;
    private FaixaHorarioCampus faixaN36Composta;

    @BeforeEach
    void setUp() {
        docenteProvaService = new DocenteProvaService(
                usuarioRepository,
                perfilDocenteRepository,
                docenteCursoRepository,
                ofertaDisciplinaRepository,
                horarioOfertaRepository,
                disciplinaRepository,
                cursoRepository,
                matriculaRepository,
                perfilEstudanteRepository,
                sessaoAulaRepository,
                eventoAcademicoRepository,
                faixaHorarioCampusRepository,
                diaCalendarioBaseRepository,
                sabadoReferenciaRepository,
                auditoriaLogService
        );

        mediacaoDocenteService = new MediacaoDocenteService(
                negociacaoRepository,
                mensagemRepository,
                eventoAcademicoRepository,
                perfilDocenteRepository,
                usuarioRepository,
                ofertaDisciplinaRepository,
                disciplinaRepository,
                matriculaRepository,
                faixaHorarioCampusRepository,
                scopedRbacService,
                auditoriaLogService
        );

        usuarioDocenteA = criarUsuario(10L, "claudio.silva", "Cláudio Silva", PapelUsuarioEnum.DOCENTE);
        usuarioDocenteB = criarUsuario(20L, "jonatas.bastos", "Jônatas Bastos", PapelUsuarioEnum.DOCENTE);

        docenteA = criarDocente(100L, 10L, "SIAPE-100");
        docenteB = criarDocente(200L, 20L, "SIAPE-200");

        cursoAds = new Curso();
        cursoAds.setId(1L);
        cursoAds.setSigla("ADS");
        cursoAds.setNome("Análise e Desenvolvimento de Sistemas");
        cursoAds.setTurnoPadrao(TurnoEnum.NOTURNO);
        cursoAds.setAtivo(Boolean.TRUE);

        discPrg04 = new Disciplina();
        discPrg04.setId(1000L);
        discPrg04.setCursoId(1L);
        discPrg04.setCodigo("PRG04");
        discPrg04.setNome("Programação Web");

        discDiv06 = new Disciplina();
        discDiv06.setId(2000L);
        discDiv06.setCursoId(1L);
        discDiv06.setCodigo("DIV06");
        discDiv06.setNome("Dispositivos Móveis");

        ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(500L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setPeriodoLetivoId(1L);
        ofertaPrg04.setDisciplinaId(1000L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setCodigoOferta("PRG04-2026.1");
        ofertaPrg04.setSalaPadrao("Lab 02");
        ofertaPrg04.setAtiva(Boolean.TRUE);

        ofertaDiv06 = new OfertaDisciplina();
        ofertaDiv06.setId(600L);
        ofertaDiv06.setCursoId(1L);
        ofertaDiv06.setPeriodoLetivoId(1L);
        ofertaDiv06.setDisciplinaId(2000L);
        ofertaDiv06.setDocenteResponsavelId(200L);
        ofertaDiv06.setCodigoOferta("DIV06-2026.1");
        ofertaDiv06.setSalaPadrao("Lab 04");
        ofertaDiv06.setAtiva(Boolean.TRUE);

        faixaN12 = criarFaixa(1L, "N12", 1, LocalTime.of(18, 50), LocalTime.of(20, 30), 2);
        faixaN34 = criarFaixa(2L, "N34", 2, LocalTime.of(20, 40), LocalTime.of(22, 10), 2);
        faixaN56 = criarFaixa(3L, "N56", 3, LocalTime.of(22, 10), LocalTime.of(23, 0), 2);
        faixaN36Composta = criarFaixa(4L, "N36", 4, LocalTime.of(20, 40), LocalTime.of(23, 0), 4);

        lenient().when(usuarioRepository.findById(10L)).thenReturn(Optional.of(usuarioDocenteA));
        lenient().when(usuarioRepository.findById(20L)).thenReturn(Optional.of(usuarioDocenteB));
        lenient().when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(docenteA));
        lenient().when(perfilDocenteRepository.findByUsuarioId(20L)).thenReturn(Optional.of(docenteB));
        lenient().when(perfilDocenteRepository.findById(100L)).thenReturn(Optional.of(docenteA));
        lenient().when(perfilDocenteRepository.findById(200L)).thenReturn(Optional.of(docenteB));
        lenient().when(ofertaDisciplinaRepository.findById(500L)).thenReturn(Optional.of(ofertaPrg04));
        lenient().when(ofertaDisciplinaRepository.findById(600L)).thenReturn(Optional.of(ofertaDiv06));
        lenient().when(cursoRepository.findById(1L)).thenReturn(Optional.of(cursoAds));
        lenient().when(disciplinaRepository.findById(1000L)).thenReturn(Optional.of(discPrg04));
        lenient().when(disciplinaRepository.findById(2000L)).thenReturn(Optional.of(discDiv06));
        lenient().when(faixaHorarioCampusRepository.findByAtivaTrueOrderByOrdemAsc())
                .thenReturn(List.of(faixaN12, faixaN34, faixaN56, faixaN36Composta));
        lenient().when(faixaHorarioCampusRepository.findAll())
                .thenReturn(List.of(faixaN12, faixaN34, faixaN56, faixaN36Composta));
        lenient().when(faixaHorarioCampusRepository.findById(1L)).thenReturn(Optional.of(faixaN12));
        lenient().when(faixaHorarioCampusRepository.findById(2L)).thenReturn(Optional.of(faixaN34));
        lenient().when(faixaHorarioCampusRepository.existsById(1L)).thenReturn(true);
        lenient().when(faixaHorarioCampusRepository.existsById(2L)).thenReturn(true);
    }

    @Test
    void motorSugestoesDeveDetectarSobrecargaMesmoDiaExtensaoAulaSeguinteEIgnorarFeriadoEN36() {
        LocalDate proximaSegunda = LocalDate.now(ZONA_BAHIA)
                .plusDays(1)
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        LocalDate tercaFeriado = proximaSegunda.plusDays(1);
        LocalDate quarta = proximaSegunda.plusDays(2);

        // 2 alunos em PRG04 (um intermunicipal de Lapão saindo às 17:10 e um de Irecê)
        Matricula m1Prg04 = criarMatricula(1L, 500L, 1001L);
        Matricula m2Prg04 = criarMatricula(2L, 500L, 1002L);
        Matricula m1Div06 = criarMatricula(3L, 600L, 1001L);

        PerfilEstudante estInter = new PerfilEstudante();
        estInter.setId(1001L);
        estInter.setCursoId(1L);
        estInter.setCidadeResidencia("Lapão");
        estInter.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        estInter.setHorarioSaidaCasa(LocalTime.of(17, 10));
        estInter.setAtivo(Boolean.TRUE);

        PerfilEstudante estLocal = new PerfilEstudante();
        estLocal.setId(1002L);
        estLocal.setCursoId(1L);
        estLocal.setCidadeResidencia("Irecê");
        estLocal.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        estLocal.setAtivo(Boolean.TRUE);

        // PRG04 tem aula regular na Segunda N12 e Quarta N12; DIV06 tem aula na Segunda N34 (logo após N12!)
        HorarioOferta horPrg04Seg = criarHorario(1L, 500L, 1L, DiaSemanaEnum.SEGUNDA);
        HorarioOferta horPrg04Qua = criarHorario(2L, 500L, 1L, DiaSemanaEnum.QUARTA);
        HorarioOferta horDiv06Seg = criarHorario(3L, 600L, 2L, DiaSemanaEnum.SEGUNDA);

        // Prova do Prof. Jônatas Bastos (DIV06) na Segunda-feira (mesmo dia -> sobrecarga -30 pts!)
        EventoAcademico provaOutroDocente = new EventoAcademico();
        provaOutroDocente.setId(900L);
        provaOutroDocente.setCursoId(1L);
        provaOutroDocente.setOfertaDisciplinaId(600L);
        provaOutroDocente.setCriadoPorUsuarioId(20L);
        provaOutroDocente.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaOutroDocente.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaOutroDocente.setTitulo("Prova I - DIV06");
        provaOutroDocente.setDataEvento(proximaSegunda);
        provaOutroDocente.setFaixaHorarioId(2L);

        // Terça-feira é feriado institucional (deve ser excluída das sugestões)
        DiaCalendarioBase feriado = new DiaCalendarioBase();
        feriado.setPeriodoLetivoId(1L);
        feriado.setDataReferencia(tercaFeriado);
        feriado.setTipoDia(TipoDiaCalendarioEnum.FERIADO_NACIONAL);
        feriado.setEhDiaLetivo(Boolean.FALSE);

        when(matriculaRepository.findByOfertaDisciplinaIdAndStatus(500L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1Prg04, m2Prg04));
        when(matriculaRepository.findByPerfilEstudanteIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(m1Prg04, m2Prg04, m1Div06));
        when(perfilEstudanteRepository.findAllById(anyCollection()))
                .thenReturn(List.of(estInter, estLocal));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L))
                .thenReturn(List.of(ofertaPrg04));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(proximaSegunda, quarta))
                .thenReturn(List.of(provaOutroDocente));
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(proximaSegunda, quarta))
                .thenReturn(List.of());
        when(ofertaDisciplinaRepository.findAllById(anyCollection()))
                .thenReturn(List.of(ofertaPrg04, ofertaDiv06));
        when(horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(anyCollection()))
                .thenReturn(List.of(horPrg04Seg, horPrg04Qua, horDiv06Seg));
        when(disciplinaRepository.findAllById(anyCollection()))
                .thenReturn(List.of(discPrg04, discDiv06));
        when(perfilDocenteRepository.findAllById(anyCollection()))
                .thenReturn(List.of(docenteA, docenteB));
        when(usuarioRepository.findAllById(anyCollection()))
                .thenReturn(List.of(usuarioDocenteA, usuarioDocenteB));
        when(diaCalendarioBaseRepository.findByPeriodoLetivoIdAndDataReferenciaBetween(1L, proximaSegunda, quarta))
                .thenReturn(List.of(feriado));
        when(sabadoReferenciaRepository.findAll()).thenReturn(List.of());

        SugestaoDiasProvaResponseDto resp = docenteProvaService.sugerirMelhoresDiasProva(
                500L, proximaSegunda, quarta, true, 30, 10L);

        assertEquals(2, resp.getTotalAlunosMatriculados());
        assertEquals(1, resp.getTotalIntermunicipais());
        assertFalse(resp.getSugestoes().isEmpty());

        // Nenhuma sugestão deve ser da terça-feira (feriado) nem da faixa composta N36
        assertTrue(resp.getSugestoes().stream().noneMatch(s -> tercaFeriado.equals(s.getData())));
        assertTrue(resp.getSugestoes().stream().noneMatch(s -> "N36".equalsIgnoreCase(s.getFaixaHorarioCodigo())));

        // Melhor opção deve ser Quarta-feira N12 (horário regular, 0 conflitos, 100 pts, IDEAL)
        SugestaoDiaProvaItemDto melhor = resp.getSugestoes().get(0);
        assertEquals(quarta, melhor.getData());
        assertEquals("N12", melhor.getFaixaHorarioCodigo());
        assertEquals(100, melhor.getPontuacao());
        assertEquals(DocenteProvaService.CLASSIFICACAO_IDEAL, melhor.getClassificacao());
        assertEquals(LocalTime.of(17, 10), melhor.getMenorHorarioSaida());
        assertTrue(Boolean.TRUE.equals(melhor.getAproveitaDeslocamento()));

        // Segunda-feira N12 deve acusar SOBRECARGA_PROVAS_MESMO_DIA (-30) E EXTENSAO_HORARIO_AULA_SEGUINTE (-20)
        SugestaoDiaProvaItemDto segundaN12 = resp.getSugestoes().stream()
                .filter(s -> proximaSegunda.equals(s.getData()) && "N12".equals(s.getFaixaHorarioCodigo()))
                .findFirst()
                .orElseThrow();

        assertEquals(50, segundaN12.getPontuacao());
        List<ConflitoProvaDetectadoDto> conflitosSeg = segundaN12.getConflitosDetectados();
        assertTrue(conflitosSeg.stream().anyMatch(c ->
                DocenteProvaService.TIPO_CONFLITO_SOBRECARGA_MESMO_DIA.equals(c.getTipoConflito())
                        && "Prof. Jônatas Bastos".equals(c.getDocenteConflitoNome())
                        && Integer.valueOf(1).equals(c.getQtdAlunosEmComum())
                        && Long.valueOf(900L).equals(c.getEventoConflitanteId())));
        assertTrue(conflitosSeg.stream().anyMatch(c ->
                DocenteProvaService.TIPO_CONFLITO_EXTENSAO_AULA_SEGUINTE.equals(c.getTipoConflito())
                        && "DIV06".equals(c.getDisciplinaCodigo())
                        && "Prof. Jônatas Bastos".equals(c.getDocenteConflitoNome())
                        && Integer.valueOf(1).equals(c.getQtdAlunosEmComum())));
    }

    @Test
    void criarProvaDeveValidarPropriedadeESalvarRetornandoConflitosDetectados() {
        LocalDate dataProva = LocalDate.now(ZONA_BAHIA).plusDays(5);

        // Docente B tentando criar prova na oferta do Docente A -> BusinessException
        DocenteProvaRequestDto reqInvalida = new DocenteProvaRequestDto();
        reqInvalida.setOfertaDisciplinaId(500L);
        reqInvalida.setTitulo("Prova Não Autorizada");
        reqInvalida.setDataEvento(dataProva);

        assertThrows(BusinessException.class, () -> docenteProvaService.criarProva(reqInvalida, 20L));

        // Docente A criando prova na própria oferta PRG04
        DocenteProvaRequestDto reqValida = new DocenteProvaRequestDto();
        reqValida.setOfertaDisciplinaId(500L);
        reqValida.setTitulo("Avaliação I - PRG04");
        reqValida.setTipoEvento("PROVA");
        reqValida.setDataEvento(dataProva);
        reqValida.setFaixaHorarioId(1L);
        reqValida.setPesoNota(new BigDecimal("3.00"));
        reqValida.setImpactaOutrosHorarios(Boolean.FALSE);

        when(matriculaRepository.findByOfertaDisciplinaIdAndStatus(500L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of());
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(dataProva, dataProva))
                .thenReturn(List.of());
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(dataProva, dataProva))
                .thenReturn(List.of());
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04));
        when(horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(anyCollection())).thenReturn(List.of());
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(discPrg04));
        when(perfilDocenteRepository.findAllById(anyCollection())).thenReturn(List.of(docenteA));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(usuarioDocenteA));
        when(diaCalendarioBaseRepository.findByPeriodoLetivoIdAndDataReferenciaBetween(1L, dataProva, dataProva))
                .thenReturn(List.of());
        when(sabadoReferenciaRepository.findAll()).thenReturn(List.of());
        when(eventoAcademicoRepository.save(any(EventoAcademico.class))).thenAnswer(inv -> {
            EventoAcademico e = inv.getArgument(0);
            e.setId(777L);
            return e;
        });

        DocenteProvaResponseDto criada = docenteProvaService.criarProva(reqValida, 10L);

        assertEquals(777L, criada.getId());
        assertEquals(CamadaEventoEnum.DISCIPLINA, criada.getCamada());
        assertEquals(TipoEventoAcademicoEnum.PROVA_PRESENCIAL, criada.getTipoEvento());
        assertEquals(StatusEventoAcademicoEnum.CONFIRMADO, criada.getStatus());
        assertEquals("PRG04", criada.getDisciplinaCodigo());
        assertEquals("Prof. Cláudio Silva", criada.getDocenteNome());
        assertEquals("N12", criada.getFaixaHorarioCodigo());
        assertNotNull(criada.getConflitosDetectados());
        assertTrue(criada.getConflitosDetectados().isEmpty());
    }

    @Test
    void listarColegasDeveRetornarApenasOutrosDocentesAtivosDoMesmoCursoComNomesReais() {
        DocenteCurso dcA = new DocenteCurso();
        dcA.setPerfilDocenteId(100L);
        dcA.setCursoId(1L);
        dcA.setAtivo(Boolean.TRUE);

        DocenteCurso dcB = new DocenteCurso();
        dcB.setPerfilDocenteId(200L);
        dcB.setCursoId(1L);
        dcB.setAtivo(Boolean.TRUE);

        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(100L)).thenReturn(List.of(dcA));
        when(docenteCursoRepository.findByCursoIdInAndAtivoTrue(anyCollection())).thenReturn(List.of(dcA, dcB));
        when(cursoRepository.findAllById(anyCollection())).thenReturn(List.of(cursoAds));
        when(perfilDocenteRepository.findAllById(anyCollection())).thenReturn(List.of(docenteB));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(usuarioDocenteB));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(200L)).thenReturn(List.of(ofertaDiv06));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(discDiv06));

        List<DocenteColegaDto> colegas = docenteProvaService.listarColegas(10L);

        assertEquals(1, colegas.size());
        DocenteColegaDto colega = colegas.get(0);
        assertEquals(200L, colega.getId());
        assertEquals("Jônatas Bastos", colega.getNomeCompleto());
        assertEquals("Prof. Jônatas Bastos", colega.getDocenteNome());
        assertEquals(1, colega.getDisciplinas().size());
        assertEquals("DIV06", colega.getDisciplinas().get(0).getDisciplinaCodigo());
    }

    @Test
    void fluxoCompletoMediacaoProfessorProfessorDeveAtualizarCalendarioAutomaticamenteAoAceitar() {
        LocalDate dataOriginal = LocalDate.now(ZONA_BAHIA).plusDays(7);
        LocalDate dataProposta = LocalDate.now(ZONA_BAHIA).plusDays(9);
        LocalDate dataContraproposta = LocalDate.now(ZONA_BAHIA).plusDays(12);

        EventoAcademico provaPrg04 = new EventoAcademico();
        provaPrg04.setId(801L);
        provaPrg04.setCursoId(1L);
        provaPrg04.setOfertaDisciplinaId(500L);
        provaPrg04.setCriadoPorUsuarioId(10L);
        provaPrg04.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaPrg04.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaPrg04.setTitulo("Prova I - PRG04");
        provaPrg04.setDataEvento(dataOriginal);
        provaPrg04.setFaixaHorarioId(1L);

        EventoAcademico provaDiv06 = new EventoAcademico();
        provaDiv06.setId(802L);
        provaDiv06.setCursoId(1L);
        provaDiv06.setOfertaDisciplinaId(600L);
        provaDiv06.setCriadoPorUsuarioId(20L);
        provaDiv06.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaDiv06.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaDiv06.setTitulo("Prova I - DIV06");
        provaDiv06.setDataEvento(dataOriginal);
        provaDiv06.setFaixaHorarioId(2L);

        List<MensagemNegociacao> threadMsgs = new ArrayList<>();
        final NegociacaoConflito[] negHolder = new NegociacaoConflito[1];

        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(801L)).thenReturn(Optional.of(provaPrg04));
        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(802L)).thenReturn(Optional.of(provaDiv06));
        when(eventoAcademicoRepository.findAllById(anyCollection())).thenReturn(List.of(provaPrg04, provaDiv06));
        when(eventoAcademicoRepository.save(any(EventoAcademico.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04, ofertaDiv06));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(discPrg04, discDiv06));
        when(perfilDocenteRepository.findAllById(anyCollection())).thenReturn(List.of(docenteA, docenteB));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(usuarioDocenteA, usuarioDocenteB));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(
                        criarMatricula(1L, 500L, 1001L),
                        criarMatricula(2L, 500L, 1002L),
                        criarMatricula(3L, 600L, 1001L)
                ));
        when(negociacaoRepository.save(any(NegociacaoConflito.class))).thenAnswer(inv -> {
            NegociacaoConflito n = inv.getArgument(0);
            if (n.getId() == null) {
                n.setId(300L);
            }
            negHolder[0] = n;
            return n;
        });
        when(negociacaoRepository.findById(300L)).thenAnswer(inv -> Optional.ofNullable(negHolder[0]));
        when(mensagemRepository.save(any(MensagemNegociacao.class))).thenAnswer(inv -> {
            MensagemNegociacao m = inv.getArgument(0);
            m.setId((long) (threadMsgs.size() + 1));
            threadMsgs.add(m);
            return m;
        });
        when(mensagemRepository.findByNegociacaoConflitoIdOrderByCriadoEmAsc(300L)).thenReturn(threadMsgs);

        // 1. Docente A abre mediação direcionada ao Docente B
        AbrirMediacaoDocenteRequestDto abrirReq = new AbrirMediacaoDocenteRequestDto();
        abrirReq.setDocenteDestinatarioId(200L);
        abrirReq.setOfertaSolicitanteId(500L);
        abrirReq.setEventoOrigemId(801L);
        abrirReq.setEventoConflitanteId(802L);
        abrirReq.setTipoSolicitacao("REMARCAR_PROVA");
        abrirReq.setDataProposta(dataProposta);
        abrirReq.setFaixaHorarioPropostaId(2L);
        abrirReq.setMensagemInicial("Olá Prof. Jônatas, podemos remarcar para evitar duas provas no mesmo dia?");

        NegociacaoConflitoGetResponseDto aberta = mediacaoDocenteService.abrirMediacao(abrirReq, 10L);

        assertEquals(300L, aberta.getId());
        assertEquals(StatusNegociacaoConflitoEnum.ABERTA, aberta.getStatus());
        assertEquals("Prof. Cláudio Silva", aberta.getSolicitanteNome());
        assertEquals("Prof. Jônatas Bastos", aberta.getDestinatarioNome());
        assertEquals("PRG04", aberta.getDisciplinaOrigemCodigo());
        assertEquals("DIV06", aberta.getDisciplinaConflitoCodigo());
        assertEquals(1, aberta.getQtdAlunosEmComum());
        assertTrue(Boolean.TRUE.equals(aberta.getEhSolicitante()));
        assertFalse(Boolean.TRUE.equals(aberta.getPodeResponder()));
        assertEquals("N34", aberta.getFaixaHorarioPropostaCodigo());
        assertEquals(StatusEventoAcademicoEnum.EM_ALINHAMENTO, provaPrg04.getStatus());

        // Solicitante NÃO pode aceitar a própria proposta unilateralmente
        ResponderMediacaoDocenteRequestDto autoAceite = new ResponderMediacaoDocenteRequestDto();
        autoAceite.setDecisao("ACEITAR");
        assertThrows(BusinessException.class,
                () -> mediacaoDocenteService.responderMediacao(300L, autoAceite, 10L));

        // 2. Docente B envia contraproposta com nova data -> status muda para EM_DIALOGO
        MensagemNegociacaoPostRequestDto contraReq = new MensagemNegociacaoPostRequestDto();
        contraReq.setConteudo("Que tal remarcarmos para a próxima semana na faixa N34?");
        contraReq.setDataPropostaAlternativa(dataContraproposta);
        contraReq.setFaixaHorarioPropostaId(2L);
        contraReq.setEhPropostaOficial(Boolean.TRUE);

        MensagemNegociacaoGetResponseDto msgSalva = mediacaoDocenteService.adicionarMensagem(300L, contraReq, 20L);
        assertEquals("Prof. Jônatas Bastos", msgSalva.getAutorNome());
        assertEquals(StatusNegociacaoConflitoEnum.EM_DIALOGO, negHolder[0].getStatus());
        assertEquals(dataContraproposta, negHolder[0].getNovaDataProposta());

        // 3. Agora Docente A (contraparte da contraproposta do Docente B) ACEITA -> atualiza EventoAcademico!
        ResponderMediacaoDocenteRequestDto aceitarReq = new ResponderMediacaoDocenteRequestDto();
        aceitarReq.setDecisao("ACEITAR");

        NegociacaoConflitoGetResponseDto concluida = mediacaoDocenteService.responderMediacao(300L, aceitarReq, 10L);

        assertEquals(StatusNegociacaoConflitoEnum.ACORDO_ESTABELECIDO, concluida.getStatus());
        assertEquals(dataContraproposta, provaPrg04.getDataEvento());
        assertEquals(2L, provaPrg04.getFaixaHorarioId());
        assertEquals(StatusEventoAcademicoEnum.REMARCADO, provaPrg04.getStatus());
        assertFalse(Boolean.TRUE.equals(provaPrg04.getPossuiConflitoDetectado()));

        // Mensagem automática do sistema registrada na thread
        assertTrue(threadMsgs.stream().anyMatch(m ->
                m.getConteudo() != null
                        && m.getConteudo().contains("Acordo aceito por Prof. Cláudio Silva — calendário atualizado automaticamente.")));
        verify(auditoriaLogService).registrar(
                eq(10L), eq(1L), isNull(), eq(AcaoAuditoriaEnum.APROVACAO_FLUXO), eq("NegociacaoConflito"), eq(300L), isNull());
    }

    // ==================== Builders Auxiliares ====================

    private Usuario criarUsuario(Long id, String login, String nomeCompleto, PapelUsuarioEnum papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setLogin(login);
        u.setEmail(login + "@ifba.edu.br");
        u.setNomeCompleto(nomeCompleto);
        u.setPapelPrincipal(papel);
        u.setAtivo(Boolean.TRUE);
        return u;
    }

    private PerfilDocente criarDocente(Long id, Long usuarioId, String siape) {
        PerfilDocente p = new PerfilDocente();
        p.setId(id);
        p.setUsuarioId(usuarioId);
        p.setSiape(siape);
        p.setAtivo(Boolean.TRUE);
        return p;
    }

    private FaixaHorarioCampus criarFaixa(
            Long id, String codigo, int ordem, LocalTime inicio, LocalTime fim, int tempos) {
        FaixaHorarioCampus f = new FaixaHorarioCampus();
        f.setId(id);
        f.setCodigo(codigo);
        f.setTurno(TurnoEnum.NOTURNO);
        f.setOrdem(ordem);
        f.setHoraInicio(inicio);
        f.setHoraFim(fim);
        f.setQuantidadeTempos(tempos);
        f.setAtiva(Boolean.TRUE);
        return f;
    }

    private Matricula criarMatricula(Long id, Long ofertaId, Long estudanteId) {
        Matricula m = new Matricula();
        m.setId(id);
        m.setOfertaDisciplinaId(ofertaId);
        m.setPerfilEstudanteId(estudanteId);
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
