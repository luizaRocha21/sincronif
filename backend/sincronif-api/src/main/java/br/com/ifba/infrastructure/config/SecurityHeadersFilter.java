package br.com.ifba.infrastructure.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtro global responsável por aplicar cabeçalhos defensivos de segurança HTTP
 * em todas as respostas da API SincronIF e desabilitar cache para respostas autenticadas.
 *
 * @author Equipe SincronIF
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    private static final String PERMISSIONS_POLICY_VALUE = "geolocation=(), microphone=(), camera=()";

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain) throws ServletException, IOException {

        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", PERMISSIONS_POLICY_VALUE);

        final String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        final boolean requisicaoAutenticada = (authorizationHeader != null && !authorizationHeader.isBlank())
                || request.getAttribute("usuarioAutenticadoId") != null;

        if (requisicaoAutenticada) {
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        }

        filterChain.doFilter(request, response);

        if (!requisicaoAutenticada
                && request.getAttribute("usuarioAutenticadoId") != null
                && !response.isCommitted()) {
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        }
    }
}
