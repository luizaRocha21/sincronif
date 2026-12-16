package br.com.ifba.docente;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.curso.service.CursoService;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.CalendarioTurmasDocenteResponseDto;
import br.com.ifba.docente.dto.DocenteMaterialPostRequestDto;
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
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.modalidade.repository.ModalidadeEnsinoRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
                faixaHorarioCampusRepository, perfilDocenteRepository, usuarioRepository);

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
        when(matriculaRepository.findByOfertaDisciplinaIdInAndStatus(Set.of(1L), StatusMatriculaEnum.CURSANDO))
                .thenReturn(List.of(m1));
        when(perfilEstudanteRepository.findAllById(Set.of(1001L))).thenReturn(List.of(est1));
        when(usuarioRepository.findAllById(Set.of(2001L))).thenReturn(List.of(aluno1));

        DocenteOperacionalService service = new DocenteOperacionalService(
                usuarioRepository, perfilDocenteRepository, docenteCursoRepository,
                cursoRepository, disciplinaRepository, ofertaDisciplinaRepository,
                sessaoAulaRepository, matriculaRepository, perfilEstudanteRepository,
                materialClassroomRepository, eventoAcademicoRepository,
                diaCalendarioBaseRepository, sabadoReferenciaRepository,
                faixaHorarioCampusRepository, scopedRbacService);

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

        SabadoReferencia sabRef = new SabadoReferencia();
        sabRef.setId(301L);
        sabRef.setModalidadeId(10L);
        sabRef.setDataSabado(LocalDate.of(2026, 12, 19));
        sabRef.setDiaSemanaReferencia(DiaSemanaEnum.QUARTA);

        DiaCalendarioBase diaSabadoDuplicado = new DiaCalendarioBase();
        diaSabadoDuplicado.setId(302L);
        diaSabadoDuplicado.setModalidadeId(10L);
        diaSabadoDuplicado.setDataReferencia(LocalDate.of(2026, 12, 19));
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
        minhaProva.setDataEvento(LocalDate.of(2026, 12, 17));

        EventoAcademico provaOutroDocenteAds = new EventoAcademico();
        provaOutroDocenteAds.setId(402L);
        provaOutroDocenteAds.setCursoId(1L);
        provaOutroDocenteAds.setOfertaDisciplinaId(99L);
        provaOutroDocenteAds.setCriadoPorUsuarioId(20L);
        provaOutroDocenteAds.setCamada(CamadaEventoEnum.DISCIPLINA);
        provaOutroDocenteAds.setTipoEvento(TipoEventoAcademicoEnum.PROVA_PRESENCIAL);
        provaOutroDocenteAds.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        provaOutroDocenteAds.setTitulo("Prova SGT04");
        provaOutroDocenteAds.setDataEvento(LocalDate.of(2026, 12, 17));

        EventoAcademico eventoMind = new EventoAcademico();
        eventoMind.setId(403L);
        eventoMind.setCursoId(2L);
        eventoMind.setCamada(CamadaEventoEnum.GERAL_CURSO);
        eventoMind.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_CURSO);
        eventoMind.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        eventoMind.setTitulo("Evento MIND");
        eventoMind.setDataEvento(LocalDate.of(2026, 12, 18));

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

        CalendarioTurmasDocenteResponseDto cal = service.consultarCalendarioTurmas(10L, 2026, 12, null);
        assertEquals(1, cal.getCursosDisponiveis().size());
        assertEquals("ADS", cal.getCursosDisponiveis().get(0).sigla());

        long qtdSabados = cal.getEventos().stream()
                .filter(e -> LocalDate.of(2026, 12, 19).equals(e.dataEvento()))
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
