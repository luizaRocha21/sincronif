package br.com.ifba.infrastructure.security;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.auth.dto.GoogleLoginRequestDto;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.dto.LoginRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginResponseDto;
import br.com.ifba.infrastructure.security.dto.TokenValidacaoResponseDto;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Testes unitários do {@link AuthService} garantindo inclusão de {@code cursoSigla} e
 * {@code cursoNome} nas respostas de autenticação e validação de sessão para estudantes.
 *
 * @author Equipe SincronIF
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceCursoSiglaTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PerfilEstudanteRepository perfilEstudanteRepository;
    @Mock
    private CursoRepository cursoRepository;
    @Mock
    private PasswordHashService passwordHashService;
    @Mock
    private JwtService jwtService;
    @Mock
    private ScopedRbacService scopedRbacService;
    @Mock
    private AuditoriaLogIService auditoriaLogService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                usuarioRepository,
                perfilEstudanteRepository,
                cursoRepository,
                passwordHashService,
                jwtService,
                scopedRbacService,
                auditoriaLogService,
                WebClient.builder(),
                "",
                new MockEnvironment()
        );
    }

    @Test
    @DisplayName("Login e /auth/validar retornam cursoId, cursoSigla e cursoNome quando usuário possui PerfilEstudante ativo")
    void deveRetornarCursoSiglaENomeParaEstudante() {
        final Usuario estudante = new Usuario();
        estudante.setId(10L);
        estudante.setLogin("aluno.ads");
        estudante.setEmail("aluno.ads@ifba.edu.br");
        estudante.setNomeCompleto("Aluno Teste ADS");
        estudante.setHashAcesso("$2a$10$hashfake");
        estudante.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        estudante.setAtivo(Boolean.TRUE);

        final PerfilEstudante perfil = new PerfilEstudante();
        perfil.setId(100L);
        perfil.setUsuarioId(10L);
        perfil.setCursoId(1L);
        perfil.setCidadeResidencia("Lapão");
        perfil.setAtivo(Boolean.TRUE);

        final Curso cursoAds = new Curso();
        cursoAds.setId(1L);
        cursoAds.setCodigo("ADS");
        cursoAds.setSigla("ADS");
        cursoAds.setNome("Análise e Desenvolvimento de Sistemas");

        when(usuarioRepository.findByLogin("aluno.ads")).thenReturn(Optional.of(estudante));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(estudante));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passwordHashService.verificarSenha("senha123", "$2a$10$hashfake")).thenReturn(true);
        when(jwtService.gerarToken(estudante)).thenReturn("jwt-token-ads");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);
        when(jwtService.extrairTokenBearer("Bearer jwt-token-ads")).thenReturn("jwt-token-ads");
        when(jwtService.validarToken("jwt-token-ads")).thenReturn(
                new JwtService.JwtPayload(10L, "aluno.ads", PapelUsuarioEnum.ESTUDANTE, Instant.now().plusSeconds(3600)));
        when(scopedRbacService.obterCursosPermitidos(10L)).thenReturn(Set.of(1L));
        when(scopedRbacService.obterCursosComMandatoDaVigente(10L)).thenReturn(Set.of());
        when(perfilEstudanteRepository.findByUsuarioId(10L)).thenReturn(Optional.of(perfil));
        when(cursoRepository.findById(1L)).thenReturn(Optional.of(cursoAds));

        final LoginRequestDto request = new LoginRequestDto();
        request.setLogin("aluno.ads");
        request.setSenha("senha123");

        final LoginResponseDto loginResp = authService.autenticar(request, "127.0.0.1");
        assertEquals(1L, loginResp.getCursoId());
        assertEquals("ADS", loginResp.getCursoSigla());
        assertEquals("Análise e Desenvolvimento de Sistemas", loginResp.getCursoNome());
        assertEquals("Lapão", loginResp.getCidadeResidencia());
        assertEquals("aluno.ads", loginResp.getLogin());

        final TokenValidacaoResponseDto validarResp = authService.validarTokenBearer("Bearer jwt-token-ads");
        assertTrue(validarResp.getValido());
        assertEquals(1L, validarResp.getCursoId());
        assertEquals("ADS", validarResp.getCursoSigla());
        assertEquals("Análise e Desenvolvimento de Sistemas", validarResp.getCursoNome());
        assertEquals("Lapão", validarResp.getCidadeResidencia());
        assertEquals("Aluno Teste ADS", validarResp.getNomeCompleto());
        assertEquals("aluno.ads@ifba.edu.br", validarResp.getEmail());
    }

    @Test
    @DisplayName("Validação de sessão para docente sem PerfilEstudante retorna cursoSigla, cursoNome e cidadeResidencia nulos")
    void deveRetornarCursoNuloParaUsuarioSemPerfilEstudante() {
        final Usuario docente = new Usuario();
        docente.setId(20L);
        docente.setLogin("prof.ifba");
        docente.setEmail("prof@ifba.edu.br");
        docente.setNomeCompleto("Docente IFBA");
        docente.setPapelPrincipal(PapelUsuarioEnum.DOCENTE);
        docente.setAtivo(Boolean.TRUE);

        when(jwtService.extrairTokenBearer("Bearer jwt-docente")).thenReturn("jwt-docente");
        when(jwtService.validarToken("jwt-docente")).thenReturn(
                new JwtService.JwtPayload(20L, "prof.ifba", PapelUsuarioEnum.DOCENTE, Instant.now().plusSeconds(3600)));
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(docente));
        when(scopedRbacService.obterCursosPermitidos(20L)).thenReturn(Set.of(1L, 2L));
        when(scopedRbacService.obterCursosComMandatoDaVigente(20L)).thenReturn(Set.of());
        when(perfilEstudanteRepository.findByUsuarioId(20L)).thenReturn(Optional.empty());

        final TokenValidacaoResponseDto validarResp = authService.validarTokenBearer("Bearer jwt-docente");
        assertTrue(validarResp.getValido());
        assertEquals(20L, validarResp.getUsuarioId());
        assertEquals(PapelUsuarioEnum.DOCENTE, validarResp.getPapelPrincipal());
        assertNull(validarResp.getCursoId());
        assertNull(validarResp.getCursoSigla());
        assertNull(validarResp.getCursoNome());
        assertNull(validarResp.getCidadeResidencia());
    }

    @Test
    @DisplayName("Autenticação aceita tanto login quanto e-mail completo em qualquer capitalização (case-insensitive)")
    void deveAutenticarComLoginOuEmailCaseInsensitive() {
        final Usuario gabriel = new Usuario();
        gabriel.setId(11L);
        gabriel.setLogin("gabriel.santos");
        gabriel.setEmail("gabriel.santos@aluno.ifba.edu.br");
        gabriel.setNomeCompleto("Gabriel Santos");
        gabriel.setHashAcesso("$2a$10$hashgabriel");
        gabriel.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        gabriel.setAtivo(Boolean.TRUE);

        when(usuarioRepository.findByLoginIgnoreCase("GABRIEL.SANTOS")).thenReturn(Optional.of(gabriel));
        when(usuarioRepository.findByLoginIgnoreCase("Gabriel.Santos@ALUNO.IFBA.EDU.BR")).thenReturn(Optional.empty());
        when(usuarioRepository.findByLogin("Gabriel.Santos@ALUNO.IFBA.EDU.BR")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmailIgnoreCase("Gabriel.Santos@ALUNO.IFBA.EDU.BR")).thenReturn(Optional.of(gabriel));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passwordHashService.verificarSenha("Ifba@2026", "$2a$10$hashgabriel")).thenReturn(true);
        when(jwtService.gerarToken(gabriel)).thenReturn("jwt-gabriel");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);
        when(scopedRbacService.obterCursosPermitidos(11L)).thenReturn(Set.of(1L));
        when(scopedRbacService.obterCursosComMandatoDaVigente(11L)).thenReturn(Set.of());
        when(perfilEstudanteRepository.findByUsuarioId(11L)).thenReturn(Optional.empty());

        final LoginRequestDto reqLogin = new LoginRequestDto();
        reqLogin.setLogin("  GABRIEL.SANTOS  ");
        reqLogin.setSenha("Ifba@2026");

        final LoginResponseDto respLogin = authService.autenticar(reqLogin, "127.0.0.1");
        assertEquals(11L, respLogin.getUsuarioId());
        assertEquals("gabriel.santos", respLogin.getLogin());

        final LoginRequestDto reqEmail = new LoginRequestDto();
        reqEmail.setLogin("Gabriel.Santos@ALUNO.IFBA.EDU.BR");
        reqEmail.setSenha("Ifba@2026");

        final LoginResponseDto respEmail = authService.autenticar(reqEmail, "127.0.0.1");
        assertEquals(11L, respEmail.getUsuarioId());
        assertEquals("gabriel.santos", respEmail.getLogin());
    }

    @Test
    @DisplayName("Login com Google rejeita e-mail em texto puro ou token fora do padrão JWT compacto")
    void deveRejeitarEmailEmTextoPuroNoLoginGoogle() {
        final GoogleLoginRequestDto reqEmailPuro = new GoogleLoginRequestDto("gabriel.santos@aluno.ifba.edu.br");
        assertThrows(BusinessException.class,
                () -> authService.autenticarComGoogle(reqEmailPuro, "127.0.0.1"));
    }

    @Test
    @DisplayName("JwtAuthenticationInterceptor bloqueia rota protegida com X-User-Email/query email sem Bearer JWT válido")
    void deveBloquearAutenticacaoPorCabecalhoOuQueryEmailSemBearerJwt() throws Exception {
        final JwtService jwtServiceReal = new JwtService(
                "chave-secreta-de-teste-com-mais-de-32-caracteres-2026",
                3600000L,
                new MockEnvironment()
        );
        final JwtAuthenticationInterceptor interceptor = new JwtAuthenticationInterceptor(
                jwtServiceReal, usuarioRepository, new ObjectMapper());

        final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/estudantes/meu-perfil");
        request.addHeader("X-User-Email", "gabriel.santos@aluno.ifba.edu.br");
        request.addHeader("X-User-Login", "gabriel.santos");
        request.setParameter("email", "gabriel.santos@aluno.ifba.edu.br");
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean permitido = interceptor.preHandle(request, response, new Object());

        assertFalse(permitido);
        assertEquals(401, response.getStatus());
        assertNull(AuthContextHolder.getUsuarioId());
    }
}
