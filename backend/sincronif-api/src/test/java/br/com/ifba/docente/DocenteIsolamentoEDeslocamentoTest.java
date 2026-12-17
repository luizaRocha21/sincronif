package br.com.ifba.docente;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.curso.service.CursoService;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.CalendarioTurmasDocenteResponseDto;
import br.com.ifba.docente.dto.DocenteMaterialPostRequestDto;
import br.com.ifba.docente.dto.OfertaAlunosResponseDto;
import br.com.ifba.docente.dto.SessaoAlunosHorariosResponseDto;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.DocenteOperacionalService;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.oferta.service.OfertaDisciplinaService;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.AlertaDeslocamentoRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoService;
import br.com.ifba.sessaoaula.service.SessaoAulaService;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários de isolamento estrito do perfil DOCENTE, cálculo em tempo real
 * de deslocamento e aula única, Calendário das Turmas sem duplicidade de sábados
 * e gestão segura de materiais da turma ({@code materiais_classroom}).
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class DocenteIsolamentoEDeslocamentoTest {

    @Mock
    private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock
    private HorarioOfertaRepository horarioOfertaRepository;
    @Mock
    private SessaoAulaRepository sessaoAulaRepository;
    @Mock
    private AlertaDeslocamentoRepository alertaDeslocamentoRepository;
    @Mock
    private CursoRepository cursoRepository;
    @Mock
    private ModalidadeEnsinoRepository modalidadeEnsinoRepository;
    @Mock
    private PeriodoLetivoRepository periodoLetivoRepository;
    @Mock
    private DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    @Mock
    private SabadoReferenciaRepository sabadoReferenciaRepository;
    @Mock
    private DisciplinaRepository disciplinaRepository;
    @Mock
    private TurmaBaseRepository turmaBaseRepository;
    @Mock
    private PerfilDocenteRepository perfilDocenteRepository;
    @Mock
    private DocenteCursoRepository docenteCursoRepository;
    @Mock
    private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock
    private MatriculaRepository matriculaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock
    private MaterialClassroomRepository materialClassroomRepository;
    @Mock
    private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock
    private ScopedRbacService scopedRbacService;

    @AfterEach
    void limparAuth() {
        AuthContextHolder.clear();
    }

    @Test
    @DisplayName("OfertaDisciplinaService e CursoService isolam ofertas ativas e cursos exclusivamente ao docente autenticado")
    void deveIsolarOfertasECursosDoDocente() {
        AuthContextHolder.setUsuarioId(10L);

        Usuario jonatas = criarUsuario(10L, "Jonatas Bastos", PapelUsuarioEnum.DOCENTE);
        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setAtivo(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        OfertaDisciplina ofertaPoo = new OfertaDisciplina();
        ofertaPoo.setId(2L);
        ofertaPoo.setCursoId(1L);
        ofertaPoo.setDisciplinaId(12L);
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

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04, ofertaPoo));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04, poo));

        OfertaDisciplinaService ofertaService = new OfertaDisciplinaService(
                ofertaDisciplinaRepository, horarioOfertaRepository, sessaoAulaRepository,
                cursoRepository, periodoLetivoRepository, diaCalendarioBaseRepository,
                sabadoReferenciaRepository, disciplinaRepository, turmaBaseRepository,
                perfilDocenteRepository, perfilEstudanteRepository, matriculaRepository,
                usuarioRepository);

        Page<OfertaDisciplina> page = ofertaService.findAll(PageRequest.of(0, 50));
        assertEquals(2, page.getTotalElements());
        assertEquals(2, ofertaService.listarMinhasOfertasMatriculadas().size());

        // CursoService deve retornar apenas ADS (docentes_cursos)
        DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setPerfilDocenteId(100L);
        vinculoAds.setCursoId(1L);
        vinculoAds.setAtivo(Boolean.TRUE);

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setSigla("ADS");
        ads.setNome("ADS");
        ads.setAtivo(Boolean.TRUE);

        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(100L)).thenReturn(List.of(vinculoAds));
        when(cursoRepository.findAllById(Set.of(1L))).thenReturn(List.of(ads));

        CursoService cursoService = new CursoService(
                cursoRepository, modalidadeEnsinoRepository, usuarioRepository,
                perfilDocenteRepository, docenteCursoRepository);

        Page<Curso> cursosDocente = cursoService.findAll(PageRequest.of(0, 50));
        assertEquals(1, cursosDocente.getTotalElements());
        assertEquals("ADS", cursosDocente.getContent().get(0).getSigla());
    }

    @Test
    @DisplayName("SessaoAulaService retorna apenas sessões do docente no dia e bloqueia alteração de sessão de outro professor")
    void deveIsolarSessoesDoDiaEBloquearAlteracaoDeOutroDocente() {
        AuthContextHolder.setUsuarioId(10L);
        LocalDate hoje = LocalDate.of(2026, 12, 16);

        Usuario jonatas = criarUsuario(10L, "Jonatas Bastos", PapelUsuarioEnum.DOCENTE);
        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setAtivo(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        SessaoAula sessaoJonatas = new SessaoAula();
        sessaoJonatas.setId(501L);
        sessaoJonatas.setCursoId(1L);
        sessaoJonatas.setOfertaDisciplinaId(1L);
        sessaoJonatas.setDocenteEfetivoId(100L);
        sessaoJonatas.setDataAula(hoje);
        sessaoJonatas.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula sessaoRafael = new SessaoAula();
        sessaoRafael.setId(502L);
        sessaoRafael.setCursoId(1L);
        sessaoRafael.setOfertaDisciplinaId(99L);
        sessaoRafael.setDocenteEfetivoId(200L);
        sessaoRafael.setDataAula(hoje);
        sessaoRafael.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04));
        when(sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(hoje))
                .thenReturn(List.of(sessaoJonatas, sessaoRafael));
        when(sessaoAulaRepository.findByIdAndExcluidoEmIsNull(502L)).thenReturn(Optional.of(sessaoRafael));

        AlertaDeslocamentoService alertaService = new AlertaDeslocamentoService(
                alertaDeslocamentoRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, usuarioRepository, perfilDocenteRepository,
                ofertaDisciplinaRepository);

        SessaoAulaService sessaoService = new SessaoAulaService(
                sessaoAulaRepository, alertaService, cursoRepository,
                ofertaDisciplinaRepository, horarioOfertaRepository,
                faixaHorarioCampusRepository, perfilDocenteRepository, usuarioRepository,
                perfilEstudanteRepository, matriculaRepository);

        Page<SessaoAula> sessoesDia = sessaoService.findByDataAula(hoje, PageRequest.of(0, 50));
        assertEquals(1, sessoesDia.getTotalElements());
        assertEquals(501L, sessoesDia.getContent().get(0).getId());

        assertThrows(BusinessException.class, () -> sessaoService.alterarStatus(
                502L, StatusSessaoAulaEnum.NEGADA, "Tentativa indevida"));
    }

    @Test
    @DisplayName("AlertaDeslocamentoService calcula deslocamento e aula única em tempo real sem depender de cache pré-gravado")
    void deveCalcularDeslocamentoEAulaUnicaEmTempoReal() {
        LocalDate hoje = LocalDate.of(2026, 12, 16);

        SessaoAula sessaoPrg04 = new SessaoAula();
        sessaoPrg04.setId(501L);
        sessaoPrg04.setCursoId(1L);
        sessaoPrg04.setOfertaDisciplinaId(1L);
        sessaoPrg04.setDataAula(hoje);
        sessaoPrg04.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula sessaoOutra = new SessaoAula();
        sessaoOutra.setId(502L);
        sessaoOutra.setCursoId(1L);
        sessaoOutra.setOfertaDisciplinaId(2L);
        sessaoOutra.setDataAula(hoje);
        sessaoOutra.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        // Estudante 1: tem APENAS PRG04 hoje (aula única), sai às 16:15 de João Dourado
        Matricula m1 = new Matricula();
        m1.setOfertaDisciplinaId(1L);
        m1.setPerfilEstudanteId(1001L);
        m1.setStatus(StatusMatriculaEnum.CURSANDO);

        // Estudante 2: tem PRG04 e Outra aula hoje (não é aula única), sai às 17:00
        Matricula m2a = new Matricula();
        m2a.setOfertaDisciplinaId(1L);
        m2a.setPerfilEstudanteId(1002L);
        m2a.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m2b = new Matricula();
        m2b.setOfertaDisciplinaId(2L);
        m2b.setPerfilEstudanteId(1002L);
        m2b.setStatus(StatusMatriculaEnum.CURSANDO);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setUsuarioId(2001L);
        est1.setCidadeResidencia("João Dourado");
        est1.setHorarioSaidaCasa(LocalTime.of(16, 15));
        est1.setTempoMedioDeslocamentoMin(50);
        est1.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        est1.setAtivo(Boolean.TRUE);

        PerfilEstudante est2 = new PerfilEstudante();
        est2.setId(1002L);
        est2.setUsuarioId(2002L);
        est2.setCidadeResidencia("Lapão");
        est2.setHorarioSaidaCasa(LocalTime.of(17, 0));
        est2.setTempoMedioDeslocamentoMin(35);
        est2.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        est2.setAtivo(Boolean.TRUE);

        when(sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(hoje))
                .thenReturn(List.of(sessaoPrg04, sessaoOutra));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L, 2L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1, m2a, m2b));
        when(perfilEstudanteRepository.findAllById(Set.of(1001L, 1002L)))
                .thenReturn(List.of(est1, est2));
        when(alertaDeslocamentoRepository.findByDataReferencia(hoje)).thenReturn(List.of());
        when(alertaDeslocamentoRepository.findBySessaoAulaId(any())).thenReturn(Optional.empty());

        AlertaDeslocamentoService alertaService = new AlertaDeslocamentoService(
                alertaDeslocamentoRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, usuarioRepository, perfilDocenteRepository,
                ofertaDisciplinaRepository);

        List<AlertaDeslocamento> alertas = alertaService.calcularAlertasTempoRealDoDia(hoje);
        AlertaDeslocamento alertaPrg04 = alertas.stream()
                .filter(a -> Long.valueOf(501L).equals(a.getSessaoAulaId()))
                .findFirst()
                .orElseThrow();

        assertEquals(2, alertaPrg04.getQtdAlunosTotal());
        assertEquals(2, alertaPrg04.getQtdAlunosDeslocamento());
        assertEquals(LocalTime.of(16, 15), alertaPrg04.getMenorHorarioSaida());
        assertEquals(1, alertaPrg04.getQtdAlunosAulaUnica());
        assertEquals(LocalTime.of(16, 15), alertaPrg04.getMenorSaidaAulaUnica());
        assertEquals(NivelAlertaDeslocamentoEnum.ATENCAO_AULA_UNICA, alertaPrg04.getNivelAlerta());
    }

    @Test
    @DisplayName("DocenteOperacionalService lista alunos/horários da sessão, gerencia materiais com validação de propriedade/URL e monta Calendário das Turmas sem duplicar sábado")
    void deveGerenciarMateriaisAlunosECalendarioTurmasDoDocente() {
        LocalDate hoje = LocalDate.of(2026, 12, 16);

        Usuario jonatas = criarUsuario(10L, "Jonatas Bastos", PapelUsuarioEnum.DOCENTE);
        Usuario outroProf = criarUsuario(20L, "Rafael", PapelUsuarioEnum.DOCENTE);
        Usuario aluno1 = criarUsuario(2001L, "Ana Clara", PapelUsuarioEnum.ESTUDANTE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilRafael = new PerfilDocente();
        perfilRafael.setId(200L);
        perfilRafael.setUsuarioId(20L);
        perfilRafael.setAtivo(Boolean.TRUE);

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setSigla("PRG04");
        prg04.setNome("Programação Web");

        SessaoAula sessaoPrg04 = new SessaoAula();
        sessaoPrg04.setId(501L);
        sessaoPrg04.setCursoId(1L);
        sessaoPrg04.setOfertaDisciplinaId(1L);
        sessaoPrg04.setDocenteEfetivoId(100L);
        sessaoPrg04.setDataAula(hoje);
        sessaoPrg04.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        Matricula m1 = new Matricula();
        m1.setOfertaDisciplinaId(1L);
        m1.setPerfilEstudanteId(1001L);
        m1.setStatus(StatusMatriculaEnum.CURSANDO);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setUsuarioId(2001L);
        est1.setCidadeResidencia("São Gabriel");
        est1.setHorarioSaidaCasa(LocalTime.of(16, 30));
        est1.setTempoMedioDeslocamentoMin(45);
        est1.setMeioTransporte("Ônibus intermunicipal");
        est1.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        est1.setAtivo(Boolean.TRUE);

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(outroProf));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(perfilDocenteRepository.findByUsuarioId(20L)).thenReturn(Optional.of(perfilRafael));
        when(ofertaDisciplinaRepository.findById(1L)).thenReturn(Optional.of(ofertaPrg04));
        when(disciplinaRepository.findById(11L)).thenReturn(Optional.of(prg04));
        when(sessaoAulaRepository.findByIdAndExcluidoEmIsNull(501L)).thenReturn(Optional.of(sessaoPrg04));
        when(sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(hoje)).thenReturn(List.of(sessaoPrg04));
        when(matriculaRepository.findByOfertaDisciplinaIdAndStatus(1L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(m1));
        when(perfilEstudanteRepository.findAllById(Set.of(1001L))).thenReturn(List.of(est1));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(aluno1, jonatas, outroProf));

        DocenteOperacionalService service = new DocenteOperacionalService(
                usuarioRepository, perfilDocenteRepository, docenteCursoRepository,
                cursoRepository, disciplinaRepository, ofertaDisciplinaRepository,
                horarioOfertaRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, materialClassroomRepository, eventoAcademicoRepository,
                diaCalendarioBaseRepository, sabadoReferenciaRepository,
                faixaHorarioCampusRepository, turmaBaseRepository, scopedRbacService);

        // 1. Alunos e horários da sessão
        SessaoAlunosHorariosResponseDto resumoSessao = service.listarAlunosHorariosDaSessao(501L, 10L);
        assertEquals(1, resumoSessao.getQtdAlunosTotal());
        assertEquals(1, resumoSessao.getQtdAlunosAulaUnica());
        assertEquals(LocalTime.of(16, 30), resumoSessao.getMenorHorarioSaida());
        assertEquals(1, resumoSessao.getAlunos().size());
        assertEquals("Ana Clara", resumoSessao.getAlunos().get(0).getNome());
        assertTrue(resumoSessao.getAlunos().get(0).getAulaUnicaHoje());

        // Outro docente NÃO pode acessar os alunos da sessão de Jonatas
        assertThrows(BusinessException.class, () -> service.listarAlunosHorariosDaSessao(501L, 20L));

        // 2. Publicar material válido e rejeitar URL insegura / outro docente
        DocenteMaterialPostRequestDto dtoMaterial = new DocenteMaterialPostRequestDto(
                "Slides Spring Security",
                TipoMaterialClassroomEnum.SLIDE,
                "Conteúdo detalhado sobre autenticação JWT e controle de acesso por papel.",
                null,
                "https://classroom.google.com/c/prg04/slides",
                null,
                null
        );
        when(materialClassroomRepository.existsByOfertaDisciplinaIdAndExternalActivityId(eq(1L), any()))
                .thenReturn(false);
        when(materialClassroomRepository.save(any(MaterialClassroom.class))).thenAnswer(inv -> {
            MaterialClassroom m = inv.getArgument(0);
            m.setId(88L);
            return m;
        });

        MaterialClassroom salvo = service.publicarMaterialNaOferta(1L, dtoMaterial, 10L);
        assertEquals(88L, salvo.getId());
        assertNotNull(salvo.getExternalActivityId());
        assertTrue(salvo.getExternalActivityId().startsWith("DOCENTE-"));

        // URL maliciosa javascript: bloqueada
        DocenteMaterialPostRequestDto dtoUrlInsegura = new DocenteMaterialPostRequestDto(
                "Material", TipoMaterialClassroomEnum.MATERIAL_APOIO, "Texto", null, "javascript:alert(1)", null, null);
        assertThrows(BusinessException.class, () -> service.publicarMaterialNaOferta(1L, dtoUrlInsegura, 10L));

        // Outro docente bloqueado ao publicar e ao remover
        assertThrows(BusinessException.class, () -> service.publicarMaterialNaOferta(1L, dtoMaterial, 20L));
        when(materialClassroomRepository.findById(88L)).thenReturn(Optional.of(salvo));
        assertThrows(BusinessException.class, () -> service.removerMaterialDoDocente(88L, 20L));

        service.removerMaterialDoDocente(88L, 10L);
        verify(materialClassroomRepository).delete(salvo);

        // 3. Calendário das Turmas: só ADS, sem duplicidade de Sábado Letivo, flag ehMinhaDisciplina correta
        Curso ads = new Curso();
        ads.setId(1L);
        ads.setModalidadeId(10L);
        ads.setSigla("ADS");
        ads.setNome("ADS");
        ads.setAtivo(Boolean.TRUE);

        DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setPerfilDocenteId(100L);
        vinculoAds.setCursoId(1L);
        vinculoAds.setAtivo(Boolean.TRUE);

        YearMonth mesFuturo = YearMonth.now(ZoneId.of("America/Bahia")).plusMonths(1);

        SabadoReferencia sabRef = new SabadoReferencia();
        sabRef.setId(301L);
        sabRef.setModalidadeId(10L);
        sabRef.setDataSabado(mesFuturo.atDay(19));
        sabRef.setDiaSemanaReferencia(DiaSemanaEnum.QUARTA);

        DiaCalendarioBase diaSabadoDuplicado = new DiaCalendarioBase();
        diaSabadoDuplicado.setId(302L);
        diaSabadoDuplicado.setModalidadeId(10L);
        diaSabadoDuplicado.setDataReferencia(mesFuturo.atDay(19));
        diaSabadoDuplicado.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        diaSabadoDuplicado.setTitulo("Sábado Letivo");

        EventoAcademico minhaProva = new EventoAcademico();
        minhaProva.setId(401L);
        minhaProva.setCursoId(1L);
        minhaProva.setOfertaDisciplinaId(1L);
        minhaProva.setCriadoPorUsuarioId(10L);
        minhaProva.setCamada(CamadaEventoEnum.DISCIPLINA);
        minhaProva.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        minhaProva.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        minhaProva.setTitulo("Prova PRG04");
        minhaProva.setDataEvento(mesFuturo.atDay(17));

        EventoAcademico provaOutroDocenteAds = new EventoAcademico();
        provaOutroDocenteAds.setId(402L);
        provaOutroDocenteAds.setCursoId(1L);
        provaOutroDocenteAds.setOfertaDisciplinaId(99L);
        provaOutroDocenteAds.setCriadoPorUsuarioId(20L);
        provaOutroDocenteAds.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaOutroDocenteAds.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaOutroDocenteAds.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaOutroDocenteAds.setTitulo("Prova SGT04");
        provaOutroDocenteAds.setDataEvento(mesFuturo.atDay(17));

        EventoAcademico eventoMind = new EventoAcademico();
        eventoMind.setId(403L);
        eventoMind.setCursoId(2L);
        eventoMind.setCamada(CamadaEventoEnum.GERAL_CURSO);
        eventoMind.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_CURSO);
        eventoMind.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        eventoMind.setTitulo("Evento MIND");
        eventoMind.setDataEvento(mesFuturo.atDay(18));

        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(100L)).thenReturn(List.of(vinculoAds));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04));
        when(cursoRepository.findAllById(Set.of(1L))).thenReturn(List.of(ads));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of());
        when(sabadoReferenciaRepository.findAll()).thenReturn(List.of(sabRef));
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of(diaSabadoDuplicado));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(minhaProva, provaOutroDocenteAds, eventoMind));
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of());

        CalendarioTurmasDocenteResponseDto cal = service.consultarCalendarioTurmas(
                10L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);
        assertEquals(1, cal.getCursosDisponiveis().size());
        assertEquals("ADS", cal.getCursosDisponiveis().get(0).sigla());

        long qtdSabados = cal.getEventos().stream()
                .filter(e -> mesFuturo.atDay(19).equals(e.dataEvento()))
                .count();
        assertEquals(1, qtdSabados, "Sábado Letivo não deve aparecer duplicado");

        MinhaAgendaEventoDto minhaProvaDto = cal.getEventos().stream()
                .filter(e -> "evento-401".equals(e.id())).findFirst().orElseThrow();
        MinhaAgendaEventoDto provaOutroDto = cal.getEventos().stream()
                .filter(e -> "evento-402".equals(e.id())).findFirst().orElseThrow();

        assertTrue(minhaProvaDto.ehMinhaDisciplina());
        assertFalse(provaOutroDto.ehMinhaDisciplina());
        assertTrue(cal.getEventos().stream().noneMatch(e -> "evento-403".equals(e.id())),
                "Evento de MIND não deve aparecer para docente exclusivo de ADS");
    }

    @Test
    @DisplayName("Calendário das Turmas retorna nomes reais, abrangência CAMPUS, indicador de impacto nas aulas do docente e deduplica sessão/evento redundante no mesmo slot")
    void deveEnriquecerNomesReaisAbrangenciaImpactoEDeduplicarCalendarioDocente() {
        Usuario jonatas = criarUsuario(10L, "Jonatas Ferreira Bastos", PapelUsuarioEnum.DOCENTE);
        Usuario rafael = criarUsuario(20L, "Rafael Silva", PapelUsuarioEnum.DOCENTE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setSiape("1234567");
        perfilJonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilRafael = new PerfilDocente();
        perfilRafael.setId(200L);
        perfilRafael.setUsuarioId(20L);
        perfilRafael.setSiape("7654321");
        perfilRafael.setAtivo(Boolean.TRUE);

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setModalidadeId(10L);
        ads.setSigla("ADS");
        ads.setNome("Análise e Desenvolvimento de Sistemas");
        ads.setAtivo(Boolean.TRUE);

        DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setPerfilDocenteId(100L);
        vinculoAds.setCursoId(1L);
        vinculoAds.setAtivo(Boolean.TRUE);

        TurmaBase turmaAds4 = new TurmaBase();
        turmaAds4.setId(30L);
        turmaAds4.setCursoId(1L);
        turmaAds4.setCodigo("ADS-4SEM");
        turmaAds4.setNome("ADS 4º Semestre");

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setSigla("PRG04");
        prg04.setNome("Programação Web");

        Disciplina sgt04 = new Disciplina();
        sgt04.setId(12L);
        sgt04.setCodigo("SGT04");
        sgt04.setSigla("SGT04");
        sgt04.setNome("Sistemas de Gestão");

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setTurmaBaseId(30L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        OfertaDisciplina ofertaSgt04 = new OfertaDisciplina();
        ofertaSgt04.setId(2L);
        ofertaSgt04.setCursoId(1L);
        ofertaSgt04.setDisciplinaId(12L);
        ofertaSgt04.setTurmaBaseId(30L);
        ofertaSgt04.setDocenteResponsavelId(200L);
        ofertaSgt04.setAtiva(Boolean.TRUE);

        FaixaHorarioCampus faixaN12 = new FaixaHorarioCampus();
        faixaN12.setId(1L);
        faixaN12.setCodigo("N12");
        faixaN12.setTurno(TurnoEnum.NOTURNO);
        faixaN12.setOrdem(1);
        faixaN12.setHoraInicio(LocalTime.of(19, 0));
        faixaN12.setHoraFim(LocalTime.of(20, 40));

        FaixaHorarioCampus faixaN34 = new FaixaHorarioCampus();
        faixaN34.setId(2L);
        faixaN34.setCodigo("N34");
        faixaN34.setTurno(TurnoEnum.NOTURNO);
        faixaN34.setOrdem(2);
        faixaN34.setHoraInicio(LocalTime.of(20, 50));
        faixaN34.setHoraFim(LocalTime.of(22, 30));

        // 2 estudantes ativos no campus; estudante 1001 cursa PRG04 e SGT04
        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setCursoId(1L);
        est1.setAtivo(Boolean.TRUE);

        PerfilEstudante est2 = new PerfilEstudante();
        est2.setId(1002L);
        est2.setCursoId(2L);
        est2.setAtivo(Boolean.TRUE);

        Matricula m1Prg = new Matricula();
        m1Prg.setOfertaDisciplinaId(1L);
        m1Prg.setPerfilEstudanteId(1001L);
        m1Prg.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m1Sgt = new Matricula();
        m1Sgt.setOfertaDisciplinaId(2L);
        m1Sgt.setPerfilEstudanteId(1001L);
        m1Sgt.setStatus(StatusMatriculaEnum.CURSANDO);

        YearMonth mesFuturo = YearMonth.now(ZoneId.of("America/Bahia")).plusMonths(1);

        // Dia 16: Evento geral do campus (confraternização DA conjunta) na mesma faixa N12 -> impacta aula do Jonatas em N12
        EventoAcademico eventoCampus = new EventoAcademico();
        eventoCampus.setId(601L);
        eventoCampus.setCursoId(null);
        eventoCampus.setCamada(CamadaEventoEnum.GERAL_CAMPUS);
        eventoCampus.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL);
        eventoCampus.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        eventoCampus.setTitulo("Confraternização dos Cursos Superiores (DA)");
        eventoCampus.setDataEvento(mesFuturo.atDay(16));
        eventoCampus.setFaixaHorarioId(1L);

        SessaoAula aulaDiaCampus = new SessaoAula();
        aulaDiaCampus.setId(701L);
        aulaDiaCampus.setCursoId(1L);
        aulaDiaCampus.setOfertaDisciplinaId(1L);
        aulaDiaCampus.setDocenteEfetivoId(100L);
        aulaDiaCampus.setFaixaHorarioId(1L);
        aulaDiaCampus.setDataAula(mesFuturo.atDay(16));
        aulaDiaCampus.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        // Dia 17: Prova estendida (+30min) de Rafael em N12 -> impacta aula de Jonatas em N34 com aluno em comum
        EventoAcademico provaRafaelAnterior = new EventoAcademico();
        provaRafaelAnterior.setId(602L);
        provaRafaelAnterior.setCursoId(1L);
        provaRafaelAnterior.setOfertaDisciplinaId(2L);
        provaRafaelAnterior.setCriadoPorUsuarioId(20L);
        provaRafaelAnterior.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaRafaelAnterior.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaRafaelAnterior.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaRafaelAnterior.setTitulo("Prova 1 SGT04");
        provaRafaelAnterior.setDataEvento(mesFuturo.atDay(17));
        provaRafaelAnterior.setFaixaHorarioId(1L);
        provaRafaelAnterior.setImpactaOutrosHorarios(Boolean.TRUE);
        provaRafaelAnterior.setMinutosExtensaoProva(30);

        // Sessão redundante de SGT04 no mesmo slot da Prova 1 SGT04 (deve ser deduplicada!)
        SessaoAula sessaoRedundanteSgt = new SessaoAula();
        sessaoRedundanteSgt.setId(702L);
        sessaoRedundanteSgt.setCursoId(1L);
        sessaoRedundanteSgt.setOfertaDisciplinaId(2L);
        sessaoRedundanteSgt.setDocenteEfetivoId(200L);
        sessaoRedundanteSgt.setFaixaHorarioId(1L);
        sessaoRedundanteSgt.setDataAula(mesFuturo.atDay(17));
        sessaoRedundanteSgt.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula aulaJonatasAposProva = new SessaoAula();
        aulaJonatasAposProva.setId(703L);
        aulaJonatasAposProva.setCursoId(1L);
        aulaJonatasAposProva.setOfertaDisciplinaId(1L);
        aulaJonatasAposProva.setDocenteEfetivoId(100L);
        aulaJonatasAposProva.setFaixaHorarioId(2L);
        aulaJonatasAposProva.setDataAula(mesFuturo.atDay(17));
        aulaJonatasAposProva.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        // Dia 18: Aula normal do Jonatas sem nenhum conflito -> aulaImpactada = false
        SessaoAula aulaSemImpacto = new SessaoAula();
        aulaSemImpacto.setId(704L);
        aulaSemImpacto.setCursoId(1L);
        aulaSemImpacto.setOfertaDisciplinaId(1L);
        aulaSemImpacto.setDocenteEfetivoId(100L);
        aulaSemImpacto.setFaixaHorarioId(1L);
        aulaSemImpacto.setDataAula(mesFuturo.atDay(18));
        aulaSemImpacto.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(100L)).thenReturn(List.of(vinculoAds));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04));
        when(cursoRepository.findAllById(Set.of(1L))).thenReturn(List.of(ads));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN12, faixaN34));
        when(perfilEstudanteRepository.findAll()).thenReturn(List.of(est1, est2));
        when(sabadoReferenciaRepository.findAll()).thenReturn(List.of());
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of());
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(eventoCampus, provaRafaelAnterior));
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(aulaDiaCampus, sessaoRedundanteSgt, aulaJonatasAposProva, aulaSemImpacto));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04, ofertaSgt04));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04, sgt04));
        when(turmaBaseRepository.findAllById(anyCollection())).thenReturn(List.of(turmaAds4));
        when(perfilDocenteRepository.findAllById(anyCollection())).thenReturn(List.of(perfilJonatas, perfilRafael));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(jonatas, rafael));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(m1Prg, m1Sgt));

        DocenteOperacionalService service = new DocenteOperacionalService(
                usuarioRepository, perfilDocenteRepository, docenteCursoRepository,
                cursoRepository, disciplinaRepository, ofertaDisciplinaRepository,
                horarioOfertaRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, materialClassroomRepository, eventoAcademicoRepository,
                diaCalendarioBaseRepository, sabadoReferenciaRepository,
                faixaHorarioCampusRepository, turmaBaseRepository, scopedRbacService);

        CalendarioTurmasDocenteResponseDto cal = service.consultarCalendarioTurmas(
                10L, mesFuturo.getYear(), mesFuturo.getMonthValue(), null);

        // Evento de campus tem abrangenciaImpacto = CAMPUS, todosAlunosImpactados = true e qtd = 1 (apenas est1 da aula PRG04 em N12, unificado com o modal)
        MinhaAgendaEventoDto dtoCampus = cal.getEventos().stream()
                .filter(e -> "evento-601".equals(e.id())).findFirst().orElseThrow();
        assertEquals("CAMPUS", dtoCampus.abrangenciaImpacto());
        assertTrue(dtoCampus.todosAlunosImpactados());
        assertEquals(1, dtoCampus.qtdAlunosImpactados());

        // Prova do Rafael traz nomes reais e deduplicou sessao-702 do mesmo slot
        MinhaAgendaEventoDto dtoProvaRafael = cal.getEventos().stream()
                .filter(e -> "evento-602".equals(e.id())).findFirst().orElseThrow();
        assertEquals("Prof. Rafael Silva", dtoProvaRafael.docenteNome());
        assertEquals("SGT04", dtoProvaRafael.disciplinaCodigo());
        assertEquals("Sistemas de Gestão", dtoProvaRafael.disciplinaNome());
        assertEquals("ADS 4º Semestre", dtoProvaRafael.turmaNome());
        assertTrue(cal.getEventos().stream().noneMatch(e -> "sessao-702".equals(e.id())),
                "Sessão redundante no mesmo slot da prova da mesma oferta deve ser deduplicada");

        // Aula do Jonatas no dia do evento de campus -> aulaImpactada = true (Cenário a)
        MinhaAgendaEventoDto dtoAulaCampus = cal.getEventos().stream()
                .filter(e -> "sessao-701".equals(e.id())).findFirst().orElseThrow();
        assertEquals("Prof. Jonatas Ferreira Bastos", dtoAulaCampus.docenteNome());
        assertEquals("PRG04", dtoAulaCampus.disciplinaCodigo());
        assertEquals("Programação Web", dtoAulaCampus.disciplinaNome());
        assertEquals("ADS 4º Semestre", dtoAulaCampus.turmaNome());
        assertTrue(dtoAulaCampus.aulaImpactada());
        assertEquals("Evento do campus/curso no horário: Confraternização dos Cursos Superiores (DA)",
                dtoAulaCampus.motivoImpacto());

        // Aula do Jonatas logo após prova estendida do Rafael com aluno em comum -> aulaImpactada = true (Cenário b)
        MinhaAgendaEventoDto dtoAulaAposProva = cal.getEventos().stream()
                .filter(e -> "sessao-703".equals(e.id())).findFirst().orElseThrow();
        assertTrue(dtoAulaAposProva.aulaImpactada());
        assertEquals("Extensão de Prova em SGT04 — Sistemas de Gestão (Prof. Rafael Silva) pode atrasar o início · 1 aluno(s) em comum",
                dtoAulaAposProva.motivoImpacto());

        // Aula sem conflito -> aulaImpactada = false e motivoImpacto = null
        MinhaAgendaEventoDto dtoAulaNormal = cal.getEventos().stream()
                .filter(e -> "sessao-704".equals(e.id())).findFirst().orElseThrow();
        assertFalse(dtoAulaNormal.aulaImpactada());
        assertNull(dtoAulaNormal.motivoImpacto());
    }

    @Test
    @DisplayName("Regra de impacto coerente com SUAP ignora atividade regular no mesmo horário, detecta prova remarcada fora da grade e oculta sábados letivos passados")
    void deveAplicarRegraImpactoCoerenteComSuapEOcultarSabadosLetivosPassados() {
        Usuario jonatas = criarUsuario(10L, "Jonatas Ferreira Bastos", PapelUsuarioEnum.DOCENTE);
        Usuario rafael = criarUsuario(20L, "Rafael Silva", PapelUsuarioEnum.DOCENTE);

        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setAtivo(Boolean.TRUE);

        PerfilDocente perfilRafael = new PerfilDocente();
        perfilRafael.setId(200L);
        perfilRafael.setUsuarioId(20L);
        perfilRafael.setAtivo(Boolean.TRUE);

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setModalidadeId(10L);
        ads.setSigla("ADS");
        ads.setNome("Análise e Desenvolvimento de Sistemas");
        ads.setAtivo(Boolean.TRUE);

        DocenteCurso vinculoAds = new DocenteCurso();
        vinculoAds.setPerfilDocenteId(100L);
        vinculoAds.setCursoId(1L);
        vinculoAds.setAtivo(Boolean.TRUE);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setNome("Programação Web");

        Disciplina sgt04 = new Disciplina();
        sgt04.setId(12L);
        sgt04.setCodigo("SGT04");
        sgt04.setNome("Sistemas de Gestão");

        OfertaDisciplina ofertaPrg04 = new OfertaDisciplina();
        ofertaPrg04.setId(1L);
        ofertaPrg04.setCursoId(1L);
        ofertaPrg04.setDisciplinaId(11L);
        ofertaPrg04.setDocenteResponsavelId(100L);
        ofertaPrg04.setAtiva(Boolean.TRUE);

        OfertaDisciplina ofertaSgt04 = new OfertaDisciplina();
        ofertaSgt04.setId(2L);
        ofertaSgt04.setCursoId(1L);
        ofertaSgt04.setDisciplinaId(12L);
        ofertaSgt04.setDocenteResponsavelId(200L);
        ofertaSgt04.setAtiva(Boolean.TRUE);

        FaixaHorarioCampus faixaN12 = new FaixaHorarioCampus();
        faixaN12.setId(1L);
        faixaN12.setCodigo("N12");
        faixaN12.setTurno(TurnoEnum.NOTURNO);
        faixaN12.setOrdem(1);
        faixaN12.setHoraInicio(LocalTime.of(19, 0));
        faixaN12.setHoraFim(LocalTime.of(20, 40));

        FaixaHorarioCampus faixaN34 = new FaixaHorarioCampus();
        faixaN34.setId(2L);
        faixaN34.setCodigo("N34");
        faixaN34.setTurno(TurnoEnum.NOTURNO);
        faixaN34.setOrdem(2);
        faixaN34.setHoraInicio(LocalTime.of(20, 50));
        faixaN34.setHoraFim(LocalTime.of(22, 30));

        // Grade regular de SGT04 é SEGUNDA em N34
        HorarioOferta gradeSgt04 = new HorarioOferta();
        gradeSgt04.setId(901L);
        gradeSgt04.setOfertaDisciplinaId(2L);
        gradeSgt04.setDiaSemana(DiaSemanaEnum.SEGUNDA);
        gradeSgt04.setFaixaHorarioId(2L);
        gradeSgt04.setAtivo(Boolean.TRUE);

        PerfilEstudante est1 = new PerfilEstudante();
        est1.setId(1001L);
        est1.setCursoId(1L);
        est1.setAtivo(Boolean.TRUE);

        Matricula m1Prg = new Matricula();
        m1Prg.setOfertaDisciplinaId(1L);
        m1Prg.setPerfilEstudanteId(1001L);
        m1Prg.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m1Sgt = new Matricula();
        m1Sgt.setOfertaDisciplinaId(2L);
        m1Sgt.setPerfilEstudanteId(1001L);
        m1Sgt.setStatus(StatusMatriculaEnum.CURSANDO);

        // Próximo mês para garantir sábados futuros vs passados independentes da data atual
        LocalDate mesFuturoBase = LocalDate.now().plusMonths(1).withDayOfMonth(10);
        // Ajusta para uma SEGUNDA-FEIRA do mês futuro (para o teste de atividade regular)
        LocalDate segundaFutura = mesFuturoBase.with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY));
        if (segundaFutura.getMonthValue() != mesFuturoBase.getMonthValue()) {
            segundaFutura = mesFuturoBase.with(java.time.temporal.TemporalAdjusters.previous(java.time.DayOfWeek.MONDAY));
        }
        LocalDate tercaFutura = segundaFutura.plusDays(1);
        if (tercaFutura.getMonthValue() != mesFuturoBase.getMonthValue()) {
            segundaFutura = segundaFutura.minusWeeks(1);
            tercaFutura = segundaFutura.plusDays(1);
        }

        // Dia 1 (segunda): Atividade regular (ENTREGA_TRABALHO comum) de SGT04 na mesma faixa N34 (dentro da grade) -> NÃO pode gerar impacto
        EventoAcademico atividadeRegularSgt = new EventoAcademico();
        atividadeRegularSgt.setId(801L);
        atividadeRegularSgt.setCursoId(1L);
        atividadeRegularSgt.setOfertaDisciplinaId(2L);
        atividadeRegularSgt.setCriadoPorUsuarioId(20L);
        atividadeRegularSgt.setCamada(CamadaEventoEnum.DISCIPLINA);
        atividadeRegularSgt.setTipoEvento(TipoEventoAcademicoEnum.ENTREGA_TRABALHO);
        atividadeRegularSgt.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        atividadeRegularSgt.setTitulo("Lista de Exercícios 1");
        atividadeRegularSgt.setDataEvento(segundaFutura);
        atividadeRegularSgt.setFaixaHorarioId(2L);

        SessaoAula aulaSegundaJonatas = new SessaoAula();
        aulaSegundaJonatas.setId(901L);
        aulaSegundaJonatas.setCursoId(1L);
        aulaSegundaJonatas.setOfertaDisciplinaId(1L);
        aulaSegundaJonatas.setDocenteEfetivoId(100L);
        aulaSegundaJonatas.setFaixaHorarioId(2L);
        aulaSegundaJonatas.setDataAula(segundaFutura);
        aulaSegundaJonatas.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        // Dia 2 (terça): Prova remarcada/extra de SGT04 em N12 (fora da grade regular SEGUNDA N34) no mesmo horário da aula de PRG04 -> Cenário (c)
        EventoAcademico provaRemarcadaSgt = new EventoAcademico();
        provaRemarcadaSgt.setId(802L);
        provaRemarcadaSgt.setCursoId(1L);
        provaRemarcadaSgt.setOfertaDisciplinaId(2L);
        provaRemarcadaSgt.setCriadoPorUsuarioId(20L);
        provaRemarcadaSgt.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaRemarcadaSgt.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaRemarcadaSgt.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaRemarcadaSgt.setTitulo("Prova Substitutiva SGT04");
        provaRemarcadaSgt.setDataEvento(tercaFutura);
        provaRemarcadaSgt.setFaixaHorarioId(1L);

        SessaoAula aulaTercaJonatas = new SessaoAula();
        aulaTercaJonatas.setId(902L);
        aulaTercaJonatas.setCursoId(1L);
        aulaTercaJonatas.setOfertaDisciplinaId(1L);
        aulaTercaJonatas.setDocenteEfetivoId(100L);
        aulaTercaJonatas.setFaixaHorarioId(1L);
        aulaTercaJonatas.setDataAula(tercaFutura);
        aulaTercaJonatas.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        // Sábado letivo no mês passado (deve ser ocultado) e no mês futuro (deve aparecer)
        LocalDate dataSabadoPassado = LocalDate.now().minusMonths(1).withDayOfMonth(10);
        SabadoReferencia sabadoPassado = new SabadoReferencia();
        sabadoPassado.setId(301L);
        sabadoPassado.setModalidadeId(10L);
        sabadoPassado.setDataSabado(dataSabadoPassado);
        sabadoPassado.setDiaSemanaReferencia(DiaSemanaEnum.QUARTA);

        DiaCalendarioBase diaSabadoPassado = new DiaCalendarioBase();
        diaSabadoPassado.setId(302L);
        diaSabadoPassado.setModalidadeId(10L);
        diaSabadoPassado.setDataReferencia(dataSabadoPassado.plusDays(7));
        diaSabadoPassado.setTipoDia(TipoDiaCalendarioEnum.SABADO_LETIVO);
        diaSabadoPassado.setTitulo("Sábado Letivo Passado");

        SabadoReferencia sabadoFuturo = new SabadoReferencia();
        sabadoFuturo.setId(303L);
        sabadoFuturo.setModalidadeId(10L);
        sabadoFuturo.setDataSabado(mesFuturoBase.withDayOfMonth(20));
        sabadoFuturo.setDiaSemanaReferencia(DiaSemanaEnum.SEXTA);

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(100L)).thenReturn(List.of(vinculoAds));
        when(ofertaDisciplinaRepository.findAtivasPorDocente(100L)).thenReturn(List.of(ofertaPrg04));
        when(cursoRepository.findAllById(Set.of(1L))).thenReturn(List.of(ads));
        when(faixaHorarioCampusRepository.findAll()).thenReturn(List.of(faixaN12, faixaN34));
        when(perfilEstudanteRepository.findAll()).thenReturn(List.of(est1));
        when(sabadoReferenciaRepository.findAll()).thenReturn(List.of(sabadoPassado, sabadoFuturo));
        when(diaCalendarioBaseRepository.findAll()).thenReturn(List.of(diaSabadoPassado));
        when(eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(atividadeRegularSgt, provaRemarcadaSgt));
        when(sessaoAulaRepository.findByDataAulaBetweenAndExcluidoEmIsNull(any(), any()))
                .thenReturn(List.of(aulaSegundaJonatas, aulaTercaJonatas));
        when(ofertaDisciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(ofertaPrg04, ofertaSgt04));
        when(disciplinaRepository.findAllById(anyCollection())).thenReturn(List.of(prg04, sgt04));
        when(perfilDocenteRepository.findAllById(anyCollection())).thenReturn(List.of(perfilJonatas, perfilRafael));
        when(usuarioRepository.findAllById(anyCollection())).thenReturn(List.of(jonatas, rafael));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(anyCollection(), eq(StatusMatriculaEnum.CURSANDO)))
                .thenReturn(List.of(m1Prg, m1Sgt));
        when(horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(anyCollection()))
                .thenReturn(List.of(gradeSgt04));

        DocenteOperacionalService service = new DocenteOperacionalService(
                usuarioRepository, perfilDocenteRepository, docenteCursoRepository,
                cursoRepository, disciplinaRepository, ofertaDisciplinaRepository,
                horarioOfertaRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, materialClassroomRepository, eventoAcademicoRepository,
                diaCalendarioBaseRepository, sabadoReferenciaRepository,
                faixaHorarioCampusRepository, turmaBaseRepository, scopedRbacService);

        CalendarioTurmasDocenteResponseDto calFuturo = service.consultarCalendarioTurmas(
                10L, mesFuturoBase.getYear(), mesFuturoBase.getMonthValue(), null);

        // Atividade regular no mesmo horário NÃO deve marcar aula como impactada
        MinhaAgendaEventoDto dtoSegunda = calFuturo.getEventos().stream()
                .filter(e -> "sessao-901".equals(e.id())).findFirst().orElseThrow();
        assertFalse(dtoSegunda.aulaImpactada(), "Atividade regular no mesmo horário não deve gerar falso conflito");
        assertNull(dtoSegunda.motivoImpacto());

        // Prova remarcada fora da grade regular no mesmo horário DEVE marcar aula como impactada (Cenário c)
        MinhaAgendaEventoDto dtoTerca = calFuturo.getEventos().stream()
                .filter(e -> "sessao-902".equals(e.id())).findFirst().orElseThrow();
        assertTrue(dtoTerca.aulaImpactada());
        assertEquals("Prova remarcada de SGT04 — Sistemas de Gestão (Prof. Rafael Silva) no mesmo horário · 1 aluno(s) em comum",
                dtoTerca.motivoImpacto());

        // Sábado letivo futuro permanece visível
        assertTrue(calFuturo.getEventos().stream().anyMatch(e -> "sabado-303".equals(e.id())),
                "Sábado Letivo futuro deve permanecer visível no calendário do docente");

        // Consulta no mês passado: sábados letivos passados (SabadoReferencia e DiaCalendarioBase) devem ser ocultados
        CalendarioTurmasDocenteResponseDto calPassado = service.consultarCalendarioTurmas(
                10L, dataSabadoPassado.getYear(), dataSabadoPassado.getMonthValue(), null);
        assertTrue(calPassado.getEventos().stream().noneMatch(e -> "sabado-301".equals(e.id())),
                "SabadoReferencia passado deve ser ocultado para o docente");
        assertTrue(calPassado.getEventos().stream().noneMatch(e -> "calendario-302".equals(e.id())),
                "DiaCalendarioBase SABADO_LETIVO passado deve ser ocultado para o docente");
    }

    @Test
    @DisplayName("Regra estrita de sobreposição de horário: evento DA em N12 (17:20-18:50) não impacta aulas em N34 (18:50-20:20) nem N56 (20:30-22:00)")
    void deveExigirSobreposicaoRealDeHorarioParaMarcarAulaImpactada() {
        FaixaHorarioCampus n12 = new FaixaHorarioCampus();
        n12.setId(1L);
        n12.setCodigo("N12");
        n12.setTurno(TurnoEnum.NOTURNO);
        n12.setOrdem(1);
        n12.setHoraInicio(LocalTime.of(17, 20));
        n12.setHoraFim(LocalTime.of(18, 50));

        FaixaHorarioCampus n34 = new FaixaHorarioCampus();
        n34.setId(2L);
        n34.setCodigo("N34");
        n34.setTurno(TurnoEnum.NOTURNO);
        n34.setOrdem(2);
        n34.setHoraInicio(LocalTime.of(18, 50));
        n34.setHoraFim(LocalTime.of(20, 20));

        FaixaHorarioCampus n56 = new FaixaHorarioCampus();
        n56.setId(3L);
        n56.setCodigo("N56");
        n56.setTurno(TurnoEnum.NOTURNO);
        n56.setOrdem(3);
        n56.setHoraInicio(LocalTime.of(20, 30));
        n56.setHoraFim(LocalTime.of(22, 0));

        java.util.Map<Long, FaixaHorarioCampus> faixas = java.util.Map.of(1L, n12, 2L, n34, 3L, n56);

        Curso ads = new Curso();
        ads.setId(1L);
        ads.setModalidadeId(10L);

        EventoAcademico rodaDeConversa = new EventoAcademico();
        rodaDeConversa.setId(901L);
        rodaDeConversa.setCursoId(null);
        rodaDeConversa.setCamada(CamadaEventoEnum.GERAL_CAMPUS);
        rodaDeConversa.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL);
        rodaDeConversa.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        rodaDeConversa.setTitulo("Roda de Conversa: Encerramento do Semestre (DA)");
        rodaDeConversa.setDataEvento(LocalDate.of(2026, 12, 17));
        rodaDeConversa.setFaixaHorarioId(1L);
        rodaDeConversa.setImpactaOutrosHorarios(Boolean.FALSE);
        rodaDeConversa.setMinutosExtensaoProva(0);

        EventoAcademico eventoSemFaixa = new EventoAcademico();
        eventoSemFaixa.setId(902L);
        eventoSemFaixa.setCursoId(null);
        eventoSemFaixa.setCamada(CamadaEventoEnum.GERAL_CAMPUS);
        eventoSemFaixa.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL);
        eventoSemFaixa.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        eventoSemFaixa.setTitulo("Aviso Sem Horário Definido");
        eventoSemFaixa.setDataEvento(LocalDate.of(2026, 12, 17));
        eventoSemFaixa.setFaixaHorarioId(null);

        SessaoAula aulaN12 = new SessaoAula();
        aulaN12.setId(1L);
        aulaN12.setCursoId(1L);
        aulaN12.setOfertaDisciplinaId(10L);
        aulaN12.setDocenteEfetivoId(100L);
        aulaN12.setFaixaHorarioId(1L);
        aulaN12.setDataAula(LocalDate.of(2026, 12, 17));
        aulaN12.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula aulaN34 = new SessaoAula();
        aulaN34.setId(2L);
        aulaN34.setCursoId(1L);
        aulaN34.setOfertaDisciplinaId(10L);
        aulaN34.setDocenteEfetivoId(100L);
        aulaN34.setFaixaHorarioId(2L);
        aulaN34.setDataAula(LocalDate.of(2026, 12, 17));
        aulaN34.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula aulaN56 = new SessaoAula();
        aulaN56.setId(3L);
        aulaN56.setCursoId(1L);
        aulaN56.setOfertaDisciplinaId(11L);
        aulaN56.setDocenteEfetivoId(100L);
        aulaN56.setFaixaHorarioId(3L);
        aulaN56.setDataAula(LocalDate.of(2026, 12, 17));
        aulaN56.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService.ImpactoSessaoResultado resN12 =
                br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService.avaliarImpactoSessao(
                        aulaN12, ads, faixas, List.of(rodaDeConversa, eventoSemFaixa), List.of(),
                        java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
                        java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
                        100L, 10L, Set.of(10L, 11L)
                );
        br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService.ImpactoSessaoResultado resN34 =
                br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService.avaliarImpactoSessao(
                        aulaN34, ads, faixas, List.of(rodaDeConversa, eventoSemFaixa), List.of(),
                        java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
                        java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
                        100L, 10L, Set.of(10L, 11L)
                );
        br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService.ImpactoSessaoResultado resN56 =
                br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService.avaliarImpactoSessao(
                        aulaN56, ads, faixas, List.of(rodaDeConversa, eventoSemFaixa), List.of(),
                        java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
                        java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
                        100L, 10L, Set.of(10L, 11L)
                );

        assertTrue(resN12.aulaImpactada(), "Aula em N12 (17:20-18:50) deve ser impactada por evento em N12");
        assertFalse(resN34.aulaImpactada(), "Aula em N34 (18:50-20:20) NÃO deve ser impactada por evento em N12 (17:20-18:50)");
        assertNull(resN34.motivoImpacto());
        assertFalse(resN56.aulaImpactada(), "Aula em N56 (20:30-22:00) NÃO deve ser impactada por evento em N12 (17:20-18:50)");
        assertNull(resN56.motivoImpacto());
    }

    @Test
    @DisplayName("Regra unificada de qtdAlunosImpactados: oferta própria retorna todos matriculados e evento de outro docente sem sobreposição retorna 0")
    void deveUnificarQtdAlunosImpactadosParaOfertaPropriaEOutroDocenteSemSobreposicao() {
        FaixaHorarioCampus n12 = new FaixaHorarioCampus();
        n12.setId(1L);
        n12.setCodigo("N12");
        n12.setTurno(TurnoEnum.NOTURNO);
        n12.setOrdem(1);
        n12.setHoraInicio(LocalTime.of(17, 20));
        n12.setHoraFim(LocalTime.of(18, 50));

        FaixaHorarioCampus n34 = new FaixaHorarioCampus();
        n34.setId(2L);
        n34.setCodigo("N34");
        n34.setTurno(TurnoEnum.NOTURNO);
        n34.setOrdem(2);
        n34.setHoraInicio(LocalTime.of(18, 50));
        n34.setHoraFim(LocalTime.of(20, 20));

        FaixaHorarioCampus n56 = new FaixaHorarioCampus();
        n56.setId(3L);
        n56.setCodigo("N56");
        n56.setTurno(TurnoEnum.NOTURNO);
        n56.setOrdem(3);
        n56.setHoraInicio(LocalTime.of(20, 30));
        n56.setHoraFim(LocalTime.of(22, 0));

        java.util.Map<Long, FaixaHorarioCampus> faixas = java.util.Map.of(1L, n12, 2L, n34, 3L, n56);
        LocalDate data = LocalDate.of(2026, 12, 17);

        // Oferta 1 (PRG04 - Prof. Jonatas) com 3 alunos ativos; Oferta 2 (Lab - Outro prof) e Oferta 3 (SGT05 - Outro prof)
        Set<Long> alunosPrg04 = Set.of(1001L, 1002L, 1003L);
        java.util.Map<Long, Set<Long>> estudantesPorOferta = java.util.Map.of(
                1L, alunosPrg04,
                2L, Set.of(1001L, 1002L),
                3L, Set.of(1001L, 1003L)
        );

        SessaoAula aulaJonatasN34 = new SessaoAula();
        aulaJonatasN34.setId(701L);
        aulaJonatasN34.setCursoId(1L);
        aulaJonatasN34.setOfertaDisciplinaId(1L);
        aulaJonatasN34.setDocenteEfetivoId(100L);
        aulaJonatasN34.setFaixaHorarioId(2L);
        aulaJonatasN34.setDataAula(data);
        aulaJonatasN34.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        // (a) Evento na PRÓPRIA oferta do Jonatas (PRG04 em N34) -> retorna todos os 3 alunos
        EventoAcademico apresentacaoPrg04 = new EventoAcademico();
        apresentacaoPrg04.setId(801L);
        apresentacaoPrg04.setCursoId(1L);
        apresentacaoPrg04.setOfertaDisciplinaId(1L);
        apresentacaoPrg04.setCamada(CamadaEventoEnum.DISCIPLINA);
        apresentacaoPrg04.setTipoEvento(TipoEventoAcademicoEnum.SEMINARIO);
        apresentacaoPrg04.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        apresentacaoPrg04.setTitulo("Apresentação de Projetos Finais — Programação Web");
        apresentacaoPrg04.setDataEvento(data);
        apresentacaoPrg04.setFaixaHorarioId(2L);

        // (b1) Evento de outro docente em N12 (17:20-18:50) sem extensão -> 0 impactados
        EventoAcademico labSistemasN12 = new EventoAcademico();
        labSistemasN12.setId(802L);
        labSistemasN12.setCursoId(1L);
        labSistemasN12.setOfertaDisciplinaId(2L);
        labSistemasN12.setCamada(CamadaEventoEnum.DISCIPLINA);
        labSistemasN12.setTipoEvento(TipoEventoAcademicoEnum.ENTREGA_TRABALHO);
        labSistemasN12.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        labSistemasN12.setTitulo("Laboratório de Sistemas");
        labSistemasN12.setDataEvento(data);
        labSistemasN12.setFaixaHorarioId(1L);
        labSistemasN12.setImpactaOutrosHorarios(Boolean.FALSE);
        labSistemasN12.setMinutosExtensaoProva(0);

        // (b2) Evento de outro docente em N56 (20:30-22:00) -> 0 impactados
        EventoAcademico sgt05N56 = new EventoAcademico();
        sgt05N56.setId(803L);
        sgt05N56.setCursoId(1L);
        sgt05N56.setOfertaDisciplinaId(3L);
        sgt05N56.setCamada(CamadaEventoEnum.DISCIPLINA);
        sgt05N56.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        sgt05N56.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        sgt05N56.setTitulo("Prova SGT05");
        sgt05N56.setDataEvento(data);
        sgt05N56.setFaixaHorarioId(3L);
        sgt05N56.setImpactaOutrosHorarios(Boolean.FALSE);
        sgt05N56.setMinutosExtensaoProva(0);

        int qtdPropriaOferta = br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService
                .calcularQtdAlunosImpactadosParaDocente(
                        apresentacaoPrg04, 100L, Set.of(1L), List.of(aulaJonatasN34),
                        java.util.Map.of(), faixas, estudantesPorOferta, java.util.Map.of(),
                        java.util.Map.of(), alunosPrg04, DiaSemanaEnum.QUINTA
                );
        int qtdLabN12 = br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService
                .calcularQtdAlunosImpactadosParaDocente(
                        labSistemasN12, 100L, Set.of(1L), List.of(aulaJonatasN34),
                        java.util.Map.of(), faixas, estudantesPorOferta, java.util.Map.of(),
                        java.util.Map.of(), alunosPrg04, DiaSemanaEnum.QUINTA
                );
        int qtdSgt05N56 = br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService
                .calcularQtdAlunosImpactadosParaDocente(
                        sgt05N56, 100L, Set.of(1L), List.of(aulaJonatasN34),
                        java.util.Map.of(), faixas, estudantesPorOferta, java.util.Map.of(),
                        java.util.Map.of(), alunosPrg04, DiaSemanaEnum.QUINTA
                );

        assertEquals(3, qtdPropriaOferta, "Evento da própria oferta deve contar todos os matriculados ativos");
        assertEquals(0, qtdLabN12, "Evento de outro docente em N12 sem extensão não deve impactar aula em N34");
        assertEquals(0, qtdSgt05N56, "Evento de outro docente em N56 não deve impactar aula em N34");
    }

    @Test
    @DisplayName("Transporte intermunicipal conta exclusivamente utilizaTransporteIntermunicipal=true e menorHorarioSaida prioriza intermunicipais com fallback para locais")
    void deveContarSomenteIntermunicipaisEPriorizarMenorHorarioSaidaIntermunicipal() {
        LocalDate hoje = LocalDate.of(2026, 12, 16);

        // Oferta 1: 1 aluno local de Irecê (sai 16:00, intermunicipal=false) + 1 aluno intermunicipal (sai 16:30, intermunicipal=true)
        // Oferta 2: apenas 2 alunos locais de Irecê (saem 18:00 e 18:20, intermunicipal=false) -> fallback 18:00
        SessaoAula sessaoMista = new SessaoAula();
        sessaoMista.setId(501L);
        sessaoMista.setCursoId(1L);
        sessaoMista.setOfertaDisciplinaId(1L);
        sessaoMista.setDocenteEfetivoId(100L);
        sessaoMista.setDataAula(hoje);
        sessaoMista.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        SessaoAula sessaoSoLocais = new SessaoAula();
        sessaoSoLocais.setId(502L);
        sessaoSoLocais.setCursoId(1L);
        sessaoSoLocais.setOfertaDisciplinaId(2L);
        sessaoSoLocais.setDocenteEfetivoId(100L);
        sessaoSoLocais.setDataAula(hoje);
        sessaoSoLocais.setStatus(StatusSessaoAulaEnum.CONFIRMADA);

        PerfilEstudante localCedo = new PerfilEstudante();
        localCedo.setId(1001L);
        localCedo.setUsuarioId(2001L);
        localCedo.setCidadeResidencia("Irecê");
        localCedo.setHorarioSaidaCasa(LocalTime.of(16, 0));
        localCedo.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        localCedo.setAtivo(Boolean.TRUE);

        PerfilEstudante intermunicipal = new PerfilEstudante();
        intermunicipal.setId(1002L);
        intermunicipal.setUsuarioId(2002L);
        intermunicipal.setCidadeResidencia("João Dourado");
        intermunicipal.setHorarioSaidaCasa(LocalTime.of(16, 30));
        intermunicipal.setUtilizaTransporteIntermunicipal(Boolean.TRUE);
        intermunicipal.setAtivo(Boolean.TRUE);

        PerfilEstudante localFallback1 = new PerfilEstudante();
        localFallback1.setId(1003L);
        localFallback1.setUsuarioId(2003L);
        localFallback1.setCidadeResidencia("Irecê");
        localFallback1.setHorarioSaidaCasa(LocalTime.of(18, 0));
        localFallback1.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        localFallback1.setAtivo(Boolean.TRUE);

        PerfilEstudante localFallback2 = new PerfilEstudante();
        localFallback2.setId(1004L);
        localFallback2.setUsuarioId(2004L);
        localFallback2.setCidadeResidencia("Irecê");
        localFallback2.setHorarioSaidaCasa(LocalTime.of(18, 20));
        localFallback2.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        localFallback2.setAtivo(Boolean.TRUE);

        Matricula m1 = new Matricula();
        m1.setOfertaDisciplinaId(1L);
        m1.setPerfilEstudanteId(1001L);
        m1.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m2 = new Matricula();
        m2.setOfertaDisciplinaId(1L);
        m2.setPerfilEstudanteId(1002L);
        m2.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m3 = new Matricula();
        m3.setOfertaDisciplinaId(2L);
        m3.setPerfilEstudanteId(1003L);
        m3.setStatus(StatusMatriculaEnum.CURSANDO);

        Matricula m4 = new Matricula();
        m4.setOfertaDisciplinaId(2L);
        m4.setPerfilEstudanteId(1004L);
        m4.setStatus(StatusMatriculaEnum.CURSANDO);

        when(sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(hoje))
                .thenReturn(List.of(sessaoMista, sessaoSoLocais));
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L, 2L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1, m2, m3, m4));
        when(perfilEstudanteRepository.findAllById(Set.of(1001L, 1002L, 1003L, 1004L)))
                .thenReturn(List.of(localCedo, intermunicipal, localFallback1, localFallback2));
        when(alertaDeslocamentoRepository.findByDataReferencia(hoje)).thenReturn(List.of());
        when(alertaDeslocamentoRepository.findBySessaoAulaId(any())).thenReturn(Optional.empty());

        AlertaDeslocamentoService alertaService = new AlertaDeslocamentoService(
                alertaDeslocamentoRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, usuarioRepository, perfilDocenteRepository,
                ofertaDisciplinaRepository);

        List<AlertaDeslocamento> alertas = alertaService.calcularAlertasTempoRealDoDia(hoje);
        AlertaDeslocamento alertaMista = alertas.stream()
                .filter(a -> Long.valueOf(501L).equals(a.getSessaoAulaId())).findFirst().orElseThrow();
        AlertaDeslocamento alertaSoLocais = alertas.stream()
                .filter(a -> Long.valueOf(502L).equals(a.getSessaoAulaId())).findFirst().orElseThrow();

        // Turma mista: 2 alunos totais, APENAS 1 intermunicipal, menorHorarioSaida prioriza 16:30 (ignora local 16:00)
        assertEquals(2, alertaMista.getQtdAlunosTotal());
        assertEquals(1, alertaMista.getQtdAlunosDeslocamento());
        assertEquals(LocalTime.of(16, 30), alertaMista.getMenorHorarioSaida());

        // Turma só de alunos locais: 0 intermunicipais, menorHorarioSaida faz fallback para 18:00
        assertEquals(2, alertaSoLocais.getQtdAlunosTotal());
        assertEquals(0, alertaSoLocais.getQtdAlunosDeslocamento());
        assertEquals(LocalTime.of(18, 0), alertaSoLocais.getMenorHorarioSaida());

        // Valida a mesma regra em DocenteOperacionalService.listarAlunosDaOferta (aba Turmas & Classroom)
        Usuario jonatas = criarUsuario(10L, "Jonatas Bastos", PapelUsuarioEnum.DOCENTE);
        PerfilDocente perfilJonatas = new PerfilDocente();
        perfilJonatas.setId(100L);
        perfilJonatas.setUsuarioId(10L);
        perfilJonatas.setAtivo(Boolean.TRUE);

        OfertaDisciplina ofertaMista = new OfertaDisciplina();
        ofertaMista.setId(1L);
        ofertaMista.setCursoId(1L);
        ofertaMista.setDisciplinaId(11L);
        ofertaMista.setDocenteResponsavelId(100L);
        ofertaMista.setAtiva(Boolean.TRUE);

        Disciplina prg04 = new Disciplina();
        prg04.setId(11L);
        prg04.setCodigo("PRG04");
        prg04.setNome("Programação Web");

        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(jonatas));
        when(perfilDocenteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfilJonatas));
        when(ofertaDisciplinaRepository.findById(1L)).thenReturn(Optional.of(ofertaMista));
        when(disciplinaRepository.findById(11L)).thenReturn(Optional.of(prg04));
        when(matriculaRepository.findByOfertaDisciplinaIdAndStatus(1L, StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1, m2));
        when(perfilEstudanteRepository.findAllById(Set.of(1001L, 1002L)))
                .thenReturn(List.of(localCedo, intermunicipal));
        when(usuarioRepository.findAllById(Set.of(2001L, 2002L)))
                .thenReturn(List.of(
                        criarUsuario(2001L, "Aluno Local", PapelUsuarioEnum.ESTUDANTE),
                        criarUsuario(2002L, "Aluno Intermunicipal", PapelUsuarioEnum.ESTUDANTE)
                ));

        DocenteOperacionalService opService = new DocenteOperacionalService(
                usuarioRepository, perfilDocenteRepository, docenteCursoRepository,
                cursoRepository, disciplinaRepository, ofertaDisciplinaRepository,
                horarioOfertaRepository, sessaoAulaRepository, matriculaRepository,
                perfilEstudanteRepository, materialClassroomRepository, eventoAcademicoRepository,
                diaCalendarioBaseRepository, sabadoReferenciaRepository,
                faixaHorarioCampusRepository, turmaBaseRepository, scopedRbacService);

        OfertaAlunosResponseDto alunosOferta = opService.listarAlunosDaOferta(1L, hoje, 10L);
        assertEquals(2, alunosOferta.getQtdAlunosTotal());
        assertEquals(1, alunosOferta.getQtdAlunosDeslocamento());
        assertEquals(LocalTime.of(16, 30), alunosOferta.getMenorHorarioSaida());
    }

    private Usuario criarUsuario(Long id, String nome, PapelUsuarioEnum papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setLogin("user" + id);
        u.setEmail("user" + id + "@ifba.edu.br");
        u.setNomeCompleto(nome);
        u.setPapelPrincipal(papel);
        u.setAtivo(Boolean.TRUE);
        return u;
    }
}
