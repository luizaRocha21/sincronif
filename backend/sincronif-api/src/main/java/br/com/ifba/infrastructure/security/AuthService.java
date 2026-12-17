package br.com.ifba.infrastructure.security;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.auth.dto.GoogleLoginRequestDto;
import br.com.ifba.auth.dto.RegisterRequestDto;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.dto.LoginRequestDto;
import br.com.ifba.infrastructure.security.dto.LoginResponseDto;
import br.com.ifba.infrastructure.security.dto.TokenValidacaoResponseDto;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Serviço de autenticação com verificação BCrypt, emissão/validação JWT,
 * cadastro público seguro de estudantes (papel fixo ESTUDANTE), login via Google ID Token
 * e trilha de auditoria.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
public class AuthService implements AuthIService {

    private static final String GOOGLE_OAUTH_BASE_URL = "https://oauth2.googleapis.com";
    private static final Duration GOOGLE_TOKENINFO_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_ID_TOKEN_LENGTH = 8192;
    private static final Pattern JWT_COMPACT_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$");
    private static final Set<String> GOOGLE_ISSUERS_VALIDOS = Set.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );
    private static final Set<PapelUsuarioEnum> PAPEIS_ESTUDANTIS = Set.of(
            PapelUsuarioEnum.ESTUDANTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA
    );

    private final UsuarioRepository usuarioRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final CursoRepository cursoRepository;
    private final PasswordHashService passwordHashService;
    private final JwtService jwtService;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;
    private final WebClient googleOAuthWebClient;
    private final String googleClientId;
    private final boolean perfilProdAtivo;
    private final SecureRandom secureRandom;

    public AuthService(
            final UsuarioRepository usuarioRepository,
            final PerfilEstudanteRepository perfilEstudanteRepository,
            final CursoRepository cursoRepository,
            final PasswordHashService passwordHashService,
            final JwtService jwtService,
            final ScopedRbacService scopedRbacService,
            final AuditoriaLogIService auditoriaLogService,
            final WebClient.Builder webClientBuilder,
            @Value("${google.oauth.client-id:}") final String googleOauthClientId,
            final Environment environment) {
        this.usuarioRepository = usuarioRepository;
        this.perfilEstudanteRepository = perfilEstudanteRepository;
        this.cursoRepository = cursoRepository;
        this.passwordHashService = passwordHashService;
        this.jwtService = jwtService;
        this.scopedRbacService = scopedRbacService;
        this.auditoriaLogService = auditoriaLogService;
        this.googleOAuthWebClient = webClientBuilder.clone()
                .baseUrl(GOOGLE_OAUTH_BASE_URL)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
        this.googleClientId = (googleOauthClientId != null) ? googleOauthClientId.trim() : "";
        this.perfilProdAtivo = isPerfilProdAtivo(environment);
        this.secureRandom = new SecureRandom();
    }

    @Override
    @Transactional
    public LoginResponseDto autenticar(final LoginRequestDto request, final String ipOrigem) {
        final String identificador = request.getLogin() != null ? request.getLogin().trim() : "";
        if (identificador.isEmpty()) {
            throw new BusinessException("Credenciais inválidas.");
        }

        Optional<Usuario> optUsuario = usuarioRepository.findByLoginIgnoreCase(identificador);
        if (optUsuario.isEmpty()) {
            optUsuario = usuarioRepository.findByLogin(identificador);
        }
        if (optUsuario.isEmpty()) {
            optUsuario = usuarioRepository.findByEmailIgnoreCase(identificador);
        }
        if (optUsuario.isEmpty()) {
            optUsuario = usuarioRepository.findByEmail(identificador);
        }
        if (optUsuario.isEmpty()) {
            optUsuario = usuarioRepository.findByEmail(identificador.toLowerCase(Locale.ROOT));
        }

        if (optUsuario.isEmpty()) {
            log.warn("Tentativa de autenticação com identificador inexistente.");
            throw new BusinessException("Credenciais inválidas.");
        }

        final Usuario usuario = optUsuario.get();
        if (!passwordHashService.verificarSenha(request.getSenha(), usuario.getHashAcesso())) {
            log.warn("Tentativa de autenticação com senha incorreta - usuarioId: {}", usuario.getId());
            throw new BusinessException("Credenciais inválidas.");
        }

        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            log.warn("Tentativa de autenticação em conta inativa - usuarioId: {}", usuario.getId());
            throw new BusinessException("Credenciais inválidas.");
        }

        usuario.setUltimoLoginEm(OffsetDateTime.now());
        usuarioRepository.save(usuario);

        registrarLoginAuditoria(usuario.getId(), ipOrigem);
        garantirPerfilEstudanteSeNecessario(usuario, null, ipOrigem);

        log.info("Autenticação concluída com sucesso - usuarioId: {}", usuario.getId());
        return montarRespostaLogin(usuario);
    }

    @Override
    @Transactional
    public LoginResponseDto registrarEstudante(final RegisterRequestDto request, final String ipOrigem) {
        final String nomeCompleto = request.getNomeCompleto().trim();
        final String emailNormalizado = request.getEmail().trim().toLowerCase(Locale.ROOT);
        final Long cursoId = request.getCursoId();

        if (usuarioRepository.existsByEmailIgnoreCase(emailNormalizado)
                || usuarioRepository.existsByEmail(emailNormalizado)) {
            throw new BusinessException("Já existe uma conta cadastrada com este e-mail.");
        }

        if (cursoId != null) {
            final Curso curso = cursoRepository.findById(cursoId)
                    .orElseThrow(() -> new BusinessException("Curso não encontrado para o id: " + cursoId));
            if (!Boolean.TRUE.equals(curso.getAtivo())) {
                throw new BusinessException("O curso selecionado não está ativo para novos cadastros.");
            }
        }

        final Usuario novoUsuario = new Usuario();
        novoUsuario.setLogin(gerarLoginUnico(emailNormalizado));
        novoUsuario.setEmail(emailNormalizado);
        novoUsuario.setHashAcesso(passwordHashService.gerarHash(request.getSenha()));
        novoUsuario.setNomeCompleto(truncarTexto(nomeCompleto, 160));
        novoUsuario.setNomeExibicao(extrairNomeExibicao(nomeCompleto));
        // Segurança: papel fixo ESTUDANTE no cadastro público (nunca aceitar papel enviado pelo cliente)
        novoUsuario.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
        novoUsuario.setAtivo(Boolean.TRUE);
        novoUsuario.setUltimoLoginEm(OffsetDateTime.now());

        final Usuario salvo = usuarioRepository.save(novoUsuario);

        auditoriaLogService.registrar(
                salvo.getId(),
                cursoId,
                null,
                AcaoAuditoriaEnum.CREATE,
                "usuarios",
                salvo.getId(),
                ipOrigem
        );

        if (cursoId != null) {
            criarPerfilEstudanteBasico(salvo.getId(), cursoId, ipOrigem);
        } else {
            garantirPerfilEstudanteSeNecessario(salvo, null, ipOrigem);
        }

        registrarLoginAuditoria(salvo.getId(), ipOrigem);

        log.info("Cadastro público de estudante concluído - usuarioId={}, cursoId={}",
                salvo.getId(), cursoId);
        return montarRespostaLogin(salvo);
    }

    @Override
    @Transactional
    public LoginResponseDto autenticarComGoogle(final GoogleLoginRequestDto request, final String ipOrigem) {
        if (this.perfilProdAtivo && this.googleClientId.isEmpty()) {
            log.warn("Tentativa de login com Google em produção sem GOOGLE_CLIENT_ID configurado.");
            throw new BusinessException("O login com Google ainda não foi configurado no servidor.");
        }

        final String idTokenLimpo = validarFormatoIdToken(request.getIdToken());
        final JsonNode tokenInfo = consultarGoogleTokenInfo(idTokenLimpo);

        validarClaimsGoogle(tokenInfo);

        final String emailNormalizado = tokenInfo.path("email").asText("").trim().toLowerCase(Locale.ROOT);
        final String nomeGoogle = tokenInfo.path("name").asText("").trim();
        final String avatarGoogle = extrairAvatarSeguro(tokenInfo.path("picture").asText(""));

        Optional<Usuario> optUsuario = usuarioRepository.findByEmailIgnoreCase(emailNormalizado);
        if (optUsuario.isEmpty()) {
            optUsuario = usuarioRepository.findByEmail(emailNormalizado);
        }
        final Usuario usuarioAutenticado;

        if (optUsuario.isPresent()) {
            final Usuario existente = optUsuario.get();
            if (!Boolean.TRUE.equals(existente.getAtivo())) {
                log.warn("Tentativa de login via Google em conta inativa - usuarioId: {}", existente.getId());
                throw new BusinessException("Conta de usuário inativa.");
            }
            if ((existente.getAvatarUrl() == null || existente.getAvatarUrl().isBlank()) && avatarGoogle != null) {
                existente.setAvatarUrl(avatarGoogle);
            }
            existente.setUltimoLoginEm(OffsetDateTime.now());
            usuarioAutenticado = usuarioRepository.save(existente);
            log.info("Autenticação via Google concluída para usuário existente - usuarioId={}",
                    usuarioAutenticado.getId());
        } else {
            final String nomeFinal = !nomeGoogle.isBlank()
                    ? truncarTexto(nomeGoogle, 160)
                    : extrairNomePadraoDoEmail(emailNormalizado);

            final Usuario novoUsuario = new Usuario();
            novoUsuario.setLogin(gerarLoginUnico(emailNormalizado));
            novoUsuario.setEmail(emailNormalizado);
            novoUsuario.setHashAcesso(passwordHashService.gerarHash(gerarSenhaAleatoriaForte()));
            novoUsuario.setNomeCompleto(nomeFinal);
            novoUsuario.setNomeExibicao(extrairNomeExibicao(nomeFinal));
            novoUsuario.setAvatarUrl(avatarGoogle);
            // Segurança: novos usuários criados via Google recebem papel fixo ESTUDANTE
            novoUsuario.setPapelPrincipal(PapelUsuarioEnum.ESTUDANTE);
            novoUsuario.setAtivo(Boolean.TRUE);
            novoUsuario.setUltimoLoginEm(OffsetDateTime.now());

            usuarioAutenticado = usuarioRepository.save(novoUsuario);

            auditoriaLogService.registrar(
                    usuarioAutenticado.getId(),
                    null,
                    null,
                    AcaoAuditoriaEnum.CREATE,
                    "usuarios",
                    usuarioAutenticado.getId(),
                    ipOrigem
            );
            log.info("Novo usuário estudante provisionado via login Google - usuarioId={}",
                    usuarioAutenticado.getId());
        }

        garantirPerfilEstudanteSeNecessario(usuarioAutenticado, null, ipOrigem);
        registrarLoginAuditoria(usuarioAutenticado.getId(), ipOrigem);
        return montarRespostaLogin(usuarioAutenticado);
    }

    @Override
    public TokenValidacaoResponseDto validarTokenBearer(final String authorizationHeader) {
        final String token = jwtService.extrairTokenBearer(authorizationHeader);
        final JwtService.JwtPayload payload = jwtService.validarToken(token);

        final Usuario usuario = usuarioRepository.findById(payload.usuarioId())
                .orElseThrow(() -> new BusinessException("Usuário associado ao token não encontrado."));

        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuario.getId());
        final Set<Long> mandatosDaVigentes = scopedRbacService.obterCursosComMandatoDaVigente(usuario.getId());
        final ResumoCursoEstudante resumoCurso = resolverResumoCursoEstudante(usuario);

        return new TokenValidacaoResponseDto(
                Boolean.TRUE,
                usuario.getId(),
                usuario.getLogin(),
                usuario.getPapelPrincipal(),
                payload.expiraEm(),
                cursosPermitidos,
                mandatosDaVigentes,
                usuario.getNomeCompleto(),
                usuario.getEmail(),
                resumoCurso.cursoId(),
                resumoCurso.cursoSigla(),
                resumoCurso.cursoNome(),
                resumoCurso.cidadeResidencia()
        );
    }

    private LoginResponseDto montarRespostaLogin(final Usuario usuario) {
        final String token = jwtService.gerarToken(usuario);
        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuario.getId());
        final Set<Long> mandatosDaVigentes = scopedRbacService.obterCursosComMandatoDaVigente(usuario.getId());
        final ResumoCursoEstudante resumoCurso = resolverResumoCursoEstudante(usuario);

        return new LoginResponseDto(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                usuario.getId(),
                usuario.getLogin(),
                usuario.getNomeCompleto(),
                usuario.getPapelPrincipal(),
                cursosPermitidos,
                mandatosDaVigentes,
                resumoCurso.cursoId(),
                resumoCurso.cursoSigla(),
                resumoCurso.cursoNome(),
                resumoCurso.cidadeResidencia()
        );
    }

    private ResumoCursoEstudante resolverResumoCursoEstudante(final Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            return ResumoCursoEstudante.VAZIO;
        }
        final Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuario.getId())
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()));

        if (perfilOpt.isPresent()) {
            final PerfilEstudante perfil = perfilOpt.get();
            final String cidade = (perfil.getCidadeResidencia() != null && !perfil.getCidadeResidencia().isBlank())
                    ? perfil.getCidadeResidencia().trim()
                    : "Irecê";
            if (perfil.getCursoId() != null) {
                final Optional<Curso> cursoOpt = cursoRepository.findById(perfil.getCursoId());
                if (cursoOpt.isPresent()) {
                    final Curso curso = cursoOpt.get();
                    return new ResumoCursoEstudante(
                            curso.getId(),
                            extrairSiglaCurso(curso),
                            curso.getNome(),
                            cidade
                    );
                }
            }
            return new ResumoCursoEstudante(perfil.getCursoId(), null, null, cidade);
        }

        if (usuario.getPapelPrincipal() != null && PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
            final Optional<Curso> cursoPadraoOpt = buscarCursoPadraoAtivo();
            if (cursoPadraoOpt.isPresent()) {
                final Curso cursoPadrao = cursoPadraoOpt.get();
                return new ResumoCursoEstudante(
                        cursoPadrao.getId(),
                        extrairSiglaCurso(cursoPadrao),
                        cursoPadrao.getNome(),
                        "Irecê"
                );
            }
            return new ResumoCursoEstudante(null, null, null, "Irecê");
        }

        return ResumoCursoEstudante.VAZIO;
    }

    private void garantirPerfilEstudanteSeNecessario(
            final Usuario usuario,
            final Long cursoIdSugerido,
            final String ipOrigem) {
        if (usuario == null
                || usuario.getId() == null
                || usuario.getPapelPrincipal() == null
                || !PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
            return;
        }
        if (perfilEstudanteRepository.findByUsuarioId(usuario.getId()).isPresent()) {
            return;
        }
        final Long cursoIdResolvido = (cursoIdSugerido != null)
                ? cursoIdSugerido
                : buscarCursoPadraoAtivo().map(Curso::getId).orElse(null);
        if (cursoIdResolvido != null) {
            criarPerfilEstudanteBasico(usuario.getId(), cursoIdResolvido, ipOrigem);
        }
    }

    private Optional<Curso> buscarCursoPadraoAtivo() {
        final Optional<Curso> cursoAds = cursoRepository.findBySiglaIgnoreCase("ADS")
                .filter(curso -> Boolean.TRUE.equals(curso.getAtivo()));
        if (cursoAds.isPresent()) {
            return cursoAds;
        }
        final List<Curso> cursos = cursoRepository.findAll();
        return cursos.stream()
                .filter(curso -> Boolean.TRUE.equals(curso.getAtivo()))
                .findFirst()
                .or(() -> cursos.stream().findFirst());
    }

    private String extrairSiglaCurso(final Curso curso) {
        if (curso == null) {
            return null;
        }
        if (curso.getSigla() != null && !curso.getSigla().isBlank()) {
            return curso.getSigla().trim().toUpperCase(Locale.ROOT);
        }
        return (curso.getCodigo() != null && !curso.getCodigo().isBlank())
                ? curso.getCodigo().trim().toUpperCase(Locale.ROOT)
                : null;
    }

    private record ResumoCursoEstudante(
            Long cursoId,
            String cursoSigla,
            String cursoNome,
            String cidadeResidencia) {
        private static final ResumoCursoEstudante VAZIO = new ResumoCursoEstudante(null, null, null, null);
    }

    private void registrarLoginAuditoria(final Long usuarioId, final String ipOrigem) {
        auditoriaLogService.registrar(
                usuarioId,
                null,
                null,
                AcaoAuditoriaEnum.LOGIN,
                "usuarios",
                usuarioId,
                ipOrigem
        );
    }

    private void criarPerfilEstudanteBasico(final Long usuarioId, final Long cursoId, final String ipOrigem) {
        final PerfilEstudante perfil = new PerfilEstudante();
        perfil.setUsuarioId(usuarioId);
        perfil.setCursoId(cursoId);
        perfil.setMatriculaSuap(gerarMatriculaProvisoriaUnica(usuarioId));
        perfil.setSemestreIngresso(calcularSemestreCorrente());
        perfil.setSemestreAtual(1);
        perfil.setCidadeResidencia("Irecê");
        perfil.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        perfil.setTempoMedioDeslocamentoMin(15);
        perfil.setAcompanhamentoNapne(Boolean.FALSE);
        perfil.setEhRepresentanteTurma(Boolean.FALSE);
        perfil.setAtivo(Boolean.TRUE);

        final PerfilEstudante perfilSalvo = perfilEstudanteRepository.save(perfil);

        auditoriaLogService.registrar(
                usuarioId,
                cursoId,
                null,
                AcaoAuditoriaEnum.CREATE,
                "perfis_estudante",
                perfilSalvo.getId(),
                ipOrigem
        );
    }

    private String validarFormatoIdToken(final String idToken) {
        if (idToken == null || idToken.isBlank()) {
            throw new BusinessException("O token de identificação do Google (idToken) é obrigatório.");
        }
        final String limpo = idToken.trim();
        if (limpo.length() > MAX_ID_TOKEN_LENGTH
                || limpo.chars().anyMatch(Character::isWhitespace)
                || !JWT_COMPACT_PATTERN.matcher(limpo).matches()) {
            throw new BusinessException("Token de identificação do Google com formato inválido.");
        }
        return limpo;
    }

    private JsonNode consultarGoogleTokenInfo(final String idToken) {
        try {
            final JsonNode resposta = googleOAuthWebClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/tokeninfo")
                            .queryParam("id_token", idToken)
                            .build())
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .timeout(GOOGLE_TOKENINFO_TIMEOUT)
                    .block();

            if (resposta == null || !resposta.isObject()) {
                throw new BusinessException("Resposta inválida ao validar token do Google.");
            }
            return resposta;
        } catch (final BusinessException ex) {
            throw ex;
        } catch (final WebClientResponseException ex) {
            log.warn("Token Google rejeitado pelo endpoint tokeninfo (HTTP {}).", ex.getStatusCode().value());
            throw new BusinessException("Token do Google inválido ou expirado.");
        } catch (final Exception ex) {
            log.error("Falha ao consultar endpoint tokeninfo do Google: {}", ex.getMessage());
            throw new BusinessException("Não foi possível validar o login com o Google no momento.");
        }
    }

    private void validarClaimsGoogle(final JsonNode tokenInfo) {
        final JsonNode emailVerifiedNode = tokenInfo.path("email_verified");
        final boolean emailVerificado = emailVerifiedNode.isBoolean()
                ? emailVerifiedNode.asBoolean(false)
                : "true".equalsIgnoreCase(emailVerifiedNode.asText(""));
        if (!emailVerificado) {
            throw new BusinessException("O e-mail da conta Google precisa estar verificado.");
        }

        final String iss = tokenInfo.path("iss").asText("").trim();
        if (iss.isEmpty() || !GOOGLE_ISSUERS_VALIDOS.contains(iss)) {
            throw new BusinessException("Emissor do token do Google inválido ou ausente.");
        }

        final String sub = tokenInfo.path("sub").asText("").trim();
        if (sub.isEmpty()) {
            throw new BusinessException("Token do Google sem identificador de titular (sub).");
        }

        final String expText = tokenInfo.path("exp").asText("").trim();
        if (expText.isEmpty()) {
            throw new BusinessException("Token do Google sem data de expiração (exp).");
        }
        final long expEpochSeconds;
        try {
            expEpochSeconds = Long.parseLong(expText);
        } catch (final NumberFormatException ex) {
            throw new BusinessException("Data de expiração do token do Google inválida.");
        }
        if (expEpochSeconds <= Instant.now().getEpochSecond()) {
            throw new BusinessException("Token do Google expirado.");
        }

        if (!this.googleClientId.isEmpty()) {
            final String aud = tokenInfo.path("aud").asText("").trim();
            if (!this.googleClientId.equals(aud)) {
                log.warn("Token Google rejeitado por divergência de audience (aud).");
                throw new BusinessException("Token do Google não corresponde ao aplicativo configurado.");
            }
        }

        final String email = tokenInfo.path("email").asText("").trim();
        if (email.isBlank() || !email.contains("@")) {
            throw new BusinessException("O token do Google não forneceu um e-mail válido.");
        }
    }

    private String gerarLoginUnico(final String emailNormalizado) {
        if (emailNormalizado.length() <= 100
                && !usuarioRepository.existsByLoginIgnoreCase(emailNormalizado)
                && !usuarioRepository.existsByLogin(emailNormalizado)) {
            return emailNormalizado;
        }
        final String base = truncarTexto(emailNormalizado, 88);
        for (int tentativa = 0; tentativa < 20; tentativa++) {
            final String sufixo = "-" + gerarSufixoHex(4);
            final String candidato = base + sufixo;
            if (!usuarioRepository.existsByLoginIgnoreCase(candidato)
                    && !usuarioRepository.existsByLogin(candidato)) {
                return candidato;
            }
        }
        throw new BusinessException("Não foi possível gerar um identificador de login único.");
    }

    private String gerarMatriculaProvisoriaUnica(final Long usuarioId) {
        final String base = truncarTexto("EST-" + usuarioId, 40);
        if (!perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase(base)) {
            return base;
        }
        for (int tentativa = 0; tentativa < 20; tentativa++) {
            final String candidato = truncarTexto("EST-" + usuarioId + "-" + gerarSufixoHex(4), 40);
            if (!perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase(candidato)) {
                return candidato;
            }
        }
        throw new BusinessException("Não foi possível gerar uma matrícula provisória única para o perfil estudantil.");
    }

    private String gerarSenhaAleatoriaForte() {
        final byte[] bytesAleatorios = new byte[32];
        this.secureRandom.nextBytes(bytesAleatorios);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytesAleatorios);
    }

    private String gerarSufixoHex(final int quantidadeBytes) {
        final byte[] bytes = new byte[quantidadeBytes];
        this.secureRandom.nextBytes(bytes);
        final StringBuilder sb = new StringBuilder(quantidadeBytes * 2);
        for (final byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private String calcularSemestreCorrente() {
        final LocalDate hoje = LocalDate.now();
        final int semestre = hoje.getMonthValue() <= 6 ? 1 : 2;
        return hoje.getYear() + "." + semestre;
    }

    private String extrairNomeExibicao(final String nomeCompleto) {
        if (nomeCompleto == null || nomeCompleto.isBlank()) {
            return null;
        }
        final String limpo = nomeCompleto.trim();
        final String[] partes = limpo.split("\\s+");
        final String exibicao = (partes.length >= 2)
                ? partes[0] + " " + partes[partes.length - 1]
                : partes[0];
        return truncarTexto(exibicao, 80);
    }

    private String extrairNomePadraoDoEmail(final String emailNormalizado) {
        final int arroba = emailNormalizado.indexOf('@');
        final String parteLocal = (arroba > 0) ? emailNormalizado.substring(0, arroba) : emailNormalizado;
        return truncarTexto(parteLocal, 160);
    }

    private String extrairAvatarSeguro(final String pictureUrl) {
        if (pictureUrl == null || pictureUrl.isBlank()) {
            return null;
        }
        final String limpa = pictureUrl.trim();
        if (limpa.length() <= 500 && limpa.startsWith("https://")) {
            return limpa;
        }
        return null;
    }

    private String truncarTexto(final String texto, final int tamanhoMaximo) {
        if (texto == null) {
            return null;
        }
        return texto.length() <= tamanhoMaximo ? texto : texto.substring(0, tamanhoMaximo);
    }

    private boolean isPerfilProdAtivo(final Environment environment) {
        if (environment == null) {
            return false;
        }
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile != null ? profile.trim() : ""));
    }
}
