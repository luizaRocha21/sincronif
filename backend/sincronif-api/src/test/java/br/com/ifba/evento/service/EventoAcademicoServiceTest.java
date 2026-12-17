package br.com.ifba.evento.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.client.WebPushWebClient;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.push.service.AssinaturaPushIService;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários de {@link EventoAcademicoService} para criação, edição, exclusão e
 * validação RBAC de eventos do DA por curso (ADS/MIND) e eventos conjuntos das duas chapas.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class EventoAcademicoServiceTest {

    @Mock
    private EventoAcademicoRepository eventoAcademicoRepository;
    @Mock
    private CursoRepository cursoRepository;
    @Mock
    private OfertaDisciplinaRepository ofertaDisciplinaRepository;
    @Mock
    private TurmaBaseRepository turmaBaseRepository;
    @Mock
    private FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PerfilDocenteRepository perfilDocenteRepository;
    @Mock
    private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock
    private SessaoAulaRepository sessaoAulaRepository;
    @Mock
    private MatriculaRepository matriculaRepository;
    @Mock
    private ScopedRbacService scopedRbacService;
    @Mock
    private AssinaturaPushIService assinaturaPushService;
    @Mock
    private WebPushWebClient webPushWebClient;
    @Mock
    private AuditoriaLogIService auditoriaLogService;

    @InjectMocks
    private EventoAcademicoService eventoAcademicoService;

    @AfterEach
    void tearDown() {
        AuthContextHolder.clear();
    }

    @Test
    @DisplayName("Membro de DA com mandato vigente em ADS pode criar evento conjunto (cursoId = null)")
    void membroDaDeveCriarEventoConjuntoSemCurso() {
        final Long usuarioId = 10L;
        final Usuario membroDa = criarUsuario(usuarioId, PapelUsuarioEnum.MEMBRO_DA);
        final EventoAcademico evento = criarEventoDa(null, "Semana Integrada ADS + MIND");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(membroDa));
        when(scopedRbacService.obterCursosComMandatoDaVigente(usuarioId)).thenReturn(Set.of(1L));
        when(scopedRbacService.obterCursosComAdminVigente(usuarioId)).thenReturn(Set.of());
        when(eventoAcademicoRepository.save(any(EventoAcademico.class))).thenAnswer(inv -> {
            EventoAcademico e = inv.getArgument(0);
            e.setId(500L);
            return e;
        });

        final EventoAcademico salvo = eventoAcademicoService.save(evento, usuarioId);

        assertEquals(500L, salvo.getId());
        assertNull(salvo.getCursoId());
        assertEquals(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL, salvo.getTipoEvento());
        verify(eventoAcademicoRepository).save(any(EventoAcademico.class));
    }

    @Test
    @DisplayName("Membro de DA com mandato vigente em ADS pode criar evento do próprio curso e é bloqueado em MIND")
    void membroDaAdsPodeCriarNoProprioCursoEMindBloqueado() {
        final Long usuarioId = 11L;
        final Usuario membroDa = criarUsuario(usuarioId, PapelUsuarioEnum.MEMBRO_DA);

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(membroDa));
        when(scopedRbacService.obterCursosComMandatoDaVigente(usuarioId)).thenReturn(Set.of(1L));
        when(cursoRepository.existsById(1L)).thenReturn(true);
        when(cursoRepository.existsById(2L)).thenReturn(true);
        when(scopedRbacService.possuiPermissaoAdminCurso(usuarioId, 1L)).thenReturn(false);
        when(scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, 1L)).thenReturn(false);
        when(scopedRbacService.possuiMandatoDaVigente(usuarioId, 1L)).thenReturn(true);
        when(scopedRbacService.possuiPermissaoAdminCurso(usuarioId, 2L)).thenReturn(false);
        when(scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, 2L)).thenReturn(false);
        when(scopedRbacService.possuiMandatoDaVigente(usuarioId, 2L)).thenReturn(false);
        when(eventoAcademicoRepository.save(any(EventoAcademico.class))).thenAnswer(inv -> {
            EventoAcademico e = inv.getArgument(0);
            e.setId(501L);
            return e;
        });

        final EventoAcademico salvoAds = eventoAcademicoService.save(criarEventoDa(1L, "Assembleia DA ADS"), usuarioId);
        assertEquals(1L, salvoAds.getCursoId());

        assertThrows(BusinessException.class,
                () -> eventoAcademicoService.save(criarEventoDa(2L, "Assembleia DA MIND"), usuarioId));
    }

    @Test
    @DisplayName("Coordenação (ADMIN_CURSO vigente) pode criar evento conjunto do DA (cursoId = null)")
    void coordenacaoDeveCriarEventoConjuntoDa() {
        final Long usuarioId = 20L;
        final Usuario coord = criarUsuario(usuarioId, PapelUsuarioEnum.ADMIN_CURSO);
        final EventoAcademico evento = criarEventoDa(null, "Acolhimento Conjunto ADS + MIND");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(coord));
        when(scopedRbacService.obterCursosComMandatoDaVigente(usuarioId)).thenReturn(Set.of());
        when(scopedRbacService.obterCursosComAdminVigente(usuarioId)).thenReturn(Set.of(1L));
        when(eventoAcademicoRepository.save(any(EventoAcademico.class))).thenAnswer(inv -> {
            EventoAcademico e = inv.getArgument(0);
            e.setId(502L);
            return e;
        });

        final EventoAcademico salvo = eventoAcademicoService.save(evento, usuarioId);

        assertEquals(502L, salvo.getId());
        assertNull(salvo.getCursoId());
    }

    @Test
    @DisplayName("Estudante comum sem mandato vigente não pode criar evento conjunto do DA")
    void estudanteComumDeveSerBloqueadoEmEventoConjuntoDa() {
        final Long usuarioId = 30L;
        final Usuario estudante = criarUsuario(usuarioId, PapelUsuarioEnum.ESTUDANTE);
        final EventoAcademico evento = criarEventoDa(null, "Evento Não Autorizado");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(estudante));
        when(scopedRbacService.obterCursosComMandatoDaVigente(usuarioId)).thenReturn(Set.of());
        when(scopedRbacService.obterCursosComAdminVigente(usuarioId)).thenReturn(Set.of());

        assertThrows(BusinessException.class, () -> eventoAcademicoService.save(evento, usuarioId));
    }

    @Test
    @DisplayName("Camada 2B sem cursoId deve rejeitar tipos diferentes de EVENTO_ESTUDANTIL e vínculo a turma base")
    void camada2BSemCursoDeveExigirEventoEstudantilSemTurmaBase() {
        final Long usuarioId = 20L;
        final EventoAcademico naoDa = new EventoAcademico();
        naoDa.setCamada(CamadaEventoEnum.GERAL_CURSO);
        naoDa.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_CURSO);
        naoDa.setTitulo("Palestra Sem Curso");
        naoDa.setDataEvento(LocalDate.of(2026, 12, 15));

        assertThrows(BusinessException.class, () -> eventoAcademicoService.save(naoDa, usuarioId));

        final EventoAcademico conjuntoComTurma = criarEventoDa(null, "DA Conjunto Com Turma");
        conjuntoComTurma.setTurmaBaseId(99L);

        assertThrows(BusinessException.class, () -> eventoAcademicoService.save(conjuntoComTurma, usuarioId));
    }

    @Test
    @DisplayName("Membro de DA com mandato vigente pode consultar e excluir (soft delete) evento conjunto do DA")
    void membroDaPodeConsultarEExcluirEventoConjunto() {
        final Long usuarioId = 10L;
        AuthContextHolder.setUsuarioId(usuarioId);

        final Usuario membroDa = criarUsuario(usuarioId, PapelUsuarioEnum.MEMBRO_DA);
        final EventoAcademico existente = criarEventoDa(null, "Evento Conjunto DA");
        existente.setId(600L);

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(membroDa));
        when(eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(600L)).thenReturn(Optional.of(existente));
        when(scopedRbacService.obterCursosComMandatoDaVigente(usuarioId)).thenReturn(Set.of(1L));
        when(scopedRbacService.obterCursosComAdminVigente(usuarioId)).thenReturn(Set.of());
        when(eventoAcademicoRepository.save(any(EventoAcademico.class))).thenAnswer(inv -> inv.getArgument(0));

        eventoAcademicoService.delete(600L, usuarioId);

        assertNotNull(existente.getExcluidoEm());
        verify(eventoAcademicoRepository).save(existente);
    }

    @Test
    @DisplayName("findAll oculta eventos com data anterior a hoje (America/Bahia) e preserva eventos de hoje e futuros")
    void deveOcultarEventosPassadosNaListagemFindAll() {
        final Long usuarioId = 40L;
        AuthContextHolder.setUsuarioId(usuarioId);

        final Usuario admin = criarUsuario(usuarioId, PapelUsuarioEnum.SUPER_ADMIN);
        final LocalDate hojeBahia = LocalDate.now(ZoneId.of("America/Bahia"));

        final EventoAcademico passado = criarEventoDa(1L, "Evento Passado");
        passado.setId(701L);
        passado.setDataEvento(hojeBahia.minusDays(1));

        final EventoAcademico hoje = criarEventoDa(1L, "Evento Hoje");
        hoje.setId(702L);
        hoje.setDataEvento(hojeBahia);

        final EventoAcademico futuro = criarEventoDa(1L, "Evento Futuro");
        futuro.setId(703L);
        futuro.setDataEvento(hojeBahia.plusDays(3));

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(admin));
        when(eventoAcademicoRepository.findByExcluidoEmIsNull(Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(passado, hoje, futuro)));

        final Page<EventoAcademico> pagina = eventoAcademicoService.findAll(PageRequest.of(0, 20));
        assertEquals(2, pagina.getTotalElements());
        assertEquals(List.of(702L, 703L), pagina.getContent().stream().map(EventoAcademico::getId).toList());
    }

    private Usuario criarUsuario(final Long id, final PapelUsuarioEnum papel) {
        final Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setLogin("user" + id);
        usuario.setEmail("user" + id + "@ifba.edu.br");
        usuario.setNomeCompleto("Usuário " + id);
        usuario.setPapelPrincipal(papel);
        usuario.setAtivo(Boolean.TRUE);
        return usuario;
    }

    private EventoAcademico criarEventoDa(final Long cursoId, final String titulo) {
        final EventoAcademico evento = new EventoAcademico();
        evento.setCursoId(cursoId);
        evento.setCamada(CamadaEventoEnum.GERAL_CURSO);
        evento.setTipoEvento(TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL);
        evento.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        evento.setTitulo(titulo);
        evento.setDataEvento(LocalDate.of(2026, 12, 16));
        return evento;
    }
}
