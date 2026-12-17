package br.com.ifba.infrastructure.security;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Interceptador HTTP global de autenticação JWT da API SincronIF (padrão PRG04).
 * Valida o cabeçalho {@code Authorization: Bearer <token>} via {@link JwtService} em todas
 * as rotas protegidas, populando {@link AuthContextHolder} e o atributo
 * {@code usuarioAutenticadoId} do {@link HttpServletRequest}, além de restringir operações
 * de escrita nos endpoints de estrutura acadêmica a {@code SUPER_ADMIN} e {@code ADMIN_CURSO}.
 *
 * @author Equipe SincronIF
 */
@Component
@RequiredArgsConstructor
@Log4j2
public class JwtAuthenticationInterceptor implements HandlerInterceptor {

    public static final String ATTR_USUARIO_AUTENTICADO_ID = "usuarioAutenticadoId";

    private static final Set<String> METODOS_ESCRITA = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final Set<PapelUsuarioEnum> PAPEIS_ESTRUTURA_ACADEMICA = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO
    );

    private static final List<String> PREFIXOS_ESTRUTURA_ACADEMICA = List.of(
            "/cursos",
            "/disciplinas",
            "/docentes",
            "/docentes-cursos",
            "/ofertas-disciplina",
            "/horarios-oferta",
            "/periodos-letivos",
            "/dias-calendario-base",
            "/sabados-referencia",
            "/subperiodos-letivos",
            "/modalidades",
            "/faixas-horario",
            "/turmas-base"
    );

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Object handler) throws Exception {
        AuthContextHolder.clear();

        final String caminho = extrairCaminhoRelativo(request);
        if (HttpMethod.OPTIONS.matches(request.getMethod()) || ehRotaPublica(request.getMethod(), caminho)) {
            return true;
        }

        final String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        final Long usuarioId;
        try {
            final String token = jwtService.extrairTokenBearer(authorizationHeader);
            final JwtService.JwtPayload payload = jwtService.validarToken(token);
            usuarioId = payload.usuarioId();

            if (usuarioId == null) {
                responderErroJson(response, HttpStatus.UNAUTHORIZED,
                        "Token JWT inválido ou sem identificação do usuário.");
                return false;
            }
        } catch (final BusinessException ex) {
            log.warn("Requisição não autorizada em {} {}: {}",
                    request.getMethod(), caminho, ex.getMessage());
            responderErroJson(response, HttpStatus.UNAUTHORIZED, ex.getMessage());
            return false;
        } catch (final Exception ex) {
            log.warn("Falha inesperada na autenticação JWT em {} {}",
                    request.getMethod(), caminho);
            responderErroJson(response, HttpStatus.UNAUTHORIZED,
                    "Token de autenticação inválido ou ausente.");
            return false;
        }

        if (ehEscritaEstruturaAcademica(request.getMethod(), caminho)) {
            final Optional<Usuario> optUsuario = usuarioRepository.findById(usuarioId);
            if (optUsuario.isEmpty() || !Boolean.TRUE.equals(optUsuario.get().getAtivo())) {
                log.warn("Acesso bloqueado na estrutura acadêmica para usuário inativo/inexistente - usuarioId={}",
                        usuarioId);
                responderErroJson(response, HttpStatus.UNAUTHORIZED,
                        "Conta de usuário inativa ou não encontrada.");
                return false;
            }

            final PapelUsuarioEnum papel = optUsuario.get().getPapelPrincipal();
            if (papel == null || !PAPEIS_ESTRUTURA_ACADEMICA.contains(papel)) {
                log.warn("Acesso negado (403) na escrita de estrutura acadêmica em {} {} - usuarioId={}, papel={}",
                        request.getMethod(), caminho, usuarioId, papel);
                responderErroJson(response, HttpStatus.FORBIDDEN,
                        "Acesso negado: apenas SUPER_ADMIN ou ADMIN_CURSO podem alterar a estrutura acadêmica.");
                return false;
            }
        }

        AuthContextHolder.setUsuarioId(usuarioId);
        request.setAttribute(ATTR_USUARIO_AUTENTICADO_ID, usuarioId);
        return true;
    }

    @Override
    public void afterCompletion(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Object handler,
            final Exception ex) {
        AuthContextHolder.clear();
    }

    private String extrairCaminhoRelativo(final HttpServletRequest request) {
        final String requestUri = request.getRequestURI();
        final String contextPath = request.getContextPath();
        String caminho = (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath))
                ? requestUri.substring(contextPath.length())
                : requestUri;
        if (caminho == null || caminho.isEmpty()) {
            return "/";
        }
        final int indiceMatriz = caminho.indexOf(';');
        if (indiceMatriz >= 0) {
            caminho = caminho.substring(0, indiceMatriz);
        }
        caminho = caminho.replaceAll("/{2,}", "/");
        if (caminho.length() > 1 && caminho.endsWith("/")) {
            caminho = caminho.substring(0, caminho.length() - 1);
        }
        return caminho;
    }

    private boolean ehRotaPublica(final String metodoHttp, final String caminho) {
        if (caminho == null || caminho.contains("..")) {
            return false;
        }
        if (HttpMethod.GET.matches(metodoHttp) || HttpMethod.HEAD.matches(metodoHttp)) {
            if ("/".equals(caminho) || "/health".equals(caminho)) {
                return true;
            }
            if (HttpMethod.GET.matches(metodoHttp) && "/public/agenda-mes".equals(caminho)) {
                return true;
            }
        }
        if (HttpMethod.POST.matches(metodoHttp)) {
            return "/auth/login".equals(caminho)
                    || "/auth/register".equals(caminho)
                    || "/auth/google".equals(caminho);
        }
        return false;
    }

    private boolean ehEscritaEstruturaAcademica(final String metodoHttp, final String caminho) {
        if (metodoHttp == null || caminho == null || !METODOS_ESCRITA.contains(metodoHttp.toUpperCase())) {
            return false;
        }
        return PREFIXOS_ESTRUTURA_ACADEMICA.stream()
                .anyMatch(prefixo -> caminho.equals(prefixo) || caminho.startsWith(prefixo + "/"));
    }

    private void responderErroJson(
            final HttpServletResponse response,
            final HttpStatus status,
            final String mensagem) throws IOException {
        AuthContextHolder.clear();

        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", (mensagem != null && !mensagem.isBlank()) ? mensagem : status.getReasonPhrase());

        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
