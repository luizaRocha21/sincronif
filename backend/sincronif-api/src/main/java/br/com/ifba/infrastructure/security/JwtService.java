package br.com.ifba.infrastructure.security;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.usuario.entity.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;

/**
 * Serviço de emissão e validação de tokens JWT (HMAC-SHA256) com chave lida
 * exclusivamente de variável de ambiente ({@code JWT_SECRET}).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
public class JwtService {

    private static final String ISSUER = "sincronif-api";
    private static final String CLAIM_USUARIO_ID = "uid";
    private static final String CLAIM_PAPEL = "role";
    private static final int MIN_SECRET_LENGTH_PROD = 32;

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.security.jwt.secret:}") String jwtSecret,
            @Value("${app.security.jwt.expiration-ms:86400000}") long expirationMs,
            Environment environment) {
        this.signingKey = inicializarChaveAssinatura(jwtSecret, isPerfilProdAtivo(environment));
        this.expirationMs = expirationMs > 0 ? expirationMs : 86400000L;
    }

    /**
     * Emite um token JWT assinado com HS256 contendo identidade e papel do usuário.
     *
     * @param usuario Usuário autenticado.
     * @return Token JWT compacto.
     */
    public String gerarToken(Usuario usuario) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plusMillis(this.expirationMs);

        return Jwts.builder()
                .issuer(ISSUER)
                .subject(usuario.getLogin())
                .claim(CLAIM_USUARIO_ID, usuario.getId())
                .claim(CLAIM_PAPEL, usuario.getPapelPrincipal().name())
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .signWith(this.signingKey, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Valida assinatura, emissor e expiração do token JWT e retorna seus dados estruturados.
     *
     * @param token Token JWT sem prefixo Bearer.
     * @return Payload autenticado extraído do token.
     */
    public JwtPayload validarToken(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException("Token JWT não informado.");
        }

        try {
            Claims claims = Jwts.parser()
                    .requireIssuer(ISSUER)
                    .verifyWith(this.signingKey)
                    .build()
                    .parseSignedClaims(token.trim())
                    .getPayload();

            Long usuarioId = claims.get(CLAIM_USUARIO_ID, Long.class);
            String login = claims.getSubject();
            String papelStr = claims.get(CLAIM_PAPEL, String.class);
            Date expiracao = claims.getExpiration();

            if (usuarioId == null || login == null || login.isBlank() || papelStr == null || expiracao == null) {
                throw new BusinessException("Token JWT inválido ou com claims incompletos.");
            }
            if (!expiracao.toInstant().isAfter(Instant.now())) {
                throw new BusinessException("Token JWT expirado.");
            }

            PapelUsuarioEnum papel = PapelUsuarioEnum.valueOf(papelStr);
            return new JwtPayload(usuarioId, login, papel, expiracao.toInstant());
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("Falha na validação do token JWT: {}", ex.getMessage());
            throw new BusinessException("Token JWT inválido ou expirado.");
        }
    }

    /**
     * Extrai o token bruto de um cabeçalho HTTP {@code Authorization: Bearer <token>}.
     *
     * @param authorizationHeader Valor do cabeçalho Authorization.
     * @return Token JWT extraído.
     */
    public String extrairTokenBearer(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new BusinessException("Cabeçalho Authorization ausente ou fora do padrão Bearer.");
        }
        String token = authorizationHeader.substring(7).trim();
        if (token.isEmpty() || token.chars().anyMatch(Character::isWhitespace)) {
            throw new BusinessException("Token Bearer inválido ou vazio.");
        }
        return token;
    }

    public long getExpirationSeconds() {
        return this.expirationMs / 1000L;
    }

    private boolean isPerfilProdAtivo(Environment environment) {
        if (environment == null) {
            return false;
        }
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile != null ? profile.trim() : ""));
    }

    private SecretKey inicializarChaveAssinatura(String jwtSecret, boolean perfilProdAtivo) {
        if (perfilProdAtivo) {
            if (jwtSecret == null || jwtSecret.trim().length() < MIN_SECRET_LENGTH_PROD) {
                throw new IllegalStateException(
                        "Configuração de segurança inválida em produção: JWT_SECRET deve possuir pelo menos "
                                + MIN_SECRET_LENGTH_PROD + " caracteres.");
            }
        }

        if (jwtSecret == null || jwtSecret.isBlank()) {
            log.warn("Variável de ambiente JWT_SECRET não configurada; utilizando chave efêmera em memória para execução local.");
            byte[] chaveAleatoria = new byte[32];
            new SecureRandom().nextBytes(chaveAleatoria);
            return Keys.hmacShaKeyFor(chaveAleatoria);
        }

        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] chaveDerivada = sha256.digest(jwtSecret.getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(chaveDerivada);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Algoritmo SHA-256 indisponível na JVM.", ex);
        }
    }

    /**
     * Dados validados extraídos de um token JWT.
     */
    public record JwtPayload(
            Long usuarioId,
            String login,
            PapelUsuarioEnum papelPrincipal,
            Instant expiraEm
    ) {
    }
}
