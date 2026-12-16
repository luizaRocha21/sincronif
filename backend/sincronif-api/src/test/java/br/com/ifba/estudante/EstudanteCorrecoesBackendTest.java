package br.com.ifba.estudante;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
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
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.PasswordHashService;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.dto.MinhaMatriculaResponseDto;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.matricula.service.MatriculaService;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.pessoal.dto.EventoPessoalAtualizarPorIdRequestDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.pessoal.service.EventoPessoalService;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
}
