package br.com.ifba.push.service;

import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.push.entity.AssinaturaPush;
import br.com.ifba.push.repository.AssinaturaPushRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Implementação do serviço de regras de negócio para AssinaturaPush com validação estrita
 * de endpoint HTTPS público e isolamento de titularidade derivado exclusivamente do JWT
 * (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class AssinaturaPushService implements AssinaturaPushIService {

    private final AssinaturaPushRepository assinaturaPushRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<AssinaturaPush> findAll(Pageable pageable) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        log.info("Listando assinaturas push paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return assinaturaPushRepository.findAll(pageable);
        }
        return assinaturaPushRepository.findByUsuarioId(autenticado.getId(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AssinaturaPush> findByUsuarioId(Long usuarioId, Pageable pageable) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN
                && !autenticado.getId().equals(usuarioId)) {
            throw new BusinessException(
                    "Acesso negado: o usuário só pode consultar as próprias assinaturas Web Push.");
        }
        if (usuarioId == null || !usuarioRepository.existsById(usuarioId)) {
            throw new BusinessException("Usuário não encontrado para o id: " + usuarioId);
        }
        return assinaturaPushRepository.findByUsuarioId(usuarioId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssinaturaPush> findAtivasByUsuarioId(Long usuarioId) {
        if (usuarioId == null) {
            return List.of();
        }
        return assinaturaPushRepository.findByUsuarioIdAndAtivaTrue(usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public AssinaturaPush findById(Long id) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        AssinaturaPush assinatura = assinaturaPushRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Assinatura push não encontrada para o id: " + id));
        validarTitularidadeOuSuperAdmin(autenticado, assinatura.getUsuarioId());
        return assinatura;
    }

    @Override
    @Transactional
    public AssinaturaPush save(AssinaturaPush assinatura) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN) {
            if (assinatura.getUsuarioId() != null && !autenticado.getId().equals(assinatura.getUsuarioId())) {
                throw new BusinessException(
                        "Acesso negado: o usuário só pode registrar assinatura Web Push para a própria conta.");
            }
            assinatura.setUsuarioId(autenticado.getId());
        }
        normalizarCampos(assinatura);
        validarRegrasNegocio(assinatura, false);
        log.info("Registrando assinatura push para usuarioId={}", assinatura.getUsuarioId());
        return assinaturaPushRepository.save(assinatura);
    }

    @Override
    @Transactional
    public void update(AssinaturaPush assinatura) {
        if (assinatura.getId() == null) {
            throw new BusinessException(
                    "O identificador da assinatura push é obrigatório para atualização.");
        }
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        AssinaturaPush existente = assinaturaPushRepository.findById(assinatura.getId())
                .orElseThrow(() -> new BusinessException(
                        "Assinatura push não encontrada para o id: " + assinatura.getId()));
        validarTitularidadeOuSuperAdmin(autenticado, existente.getUsuarioId());
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN) {
            if (assinatura.getUsuarioId() != null && !autenticado.getId().equals(assinatura.getUsuarioId())) {
                throw new BusinessException(
                        "Acesso negado: não é permitido transferir assinatura Web Push para outro usuário.");
            }
            assinatura.setUsuarioId(autenticado.getId());
        }

        normalizarCampos(assinatura);
        validarRegrasNegocio(assinatura, true);
        assinatura.setCriadoEm(existente.getCriadoEm());
        assinatura.setUltimoEnvioEm(existente.getUltimoEnvioEm());

        log.info("Atualizando assinatura push id={} para usuarioId={}",
                assinatura.getId(), assinatura.getUsuarioId());
        assinaturaPushRepository.save(assinatura);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        AssinaturaPush existente = assinaturaPushRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Assinatura push não encontrada para o id: " + id));
        validarTitularidadeOuSuperAdmin(autenticado, existente.getUsuarioId());
        log.info("Removendo assinatura push id={}", existente.getId());
        assinaturaPushRepository.delete(existente);
    }

    @Override
    @Transactional
    public void registrarEnvio(Long assinaturaId) {
        assinaturaPushRepository.findById(assinaturaId).ifPresent(assinatura -> {
            assinatura.setUltimoEnvioEm(OffsetDateTime.now());
            assinaturaPushRepository.save(assinatura);
        });
    }

    private Usuario obterUsuarioAutenticadoAtivo() {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        Usuario autenticado = usuarioRepository.findById(usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException("Usuário autenticado não encontrado."));
        if (!Boolean.TRUE.equals(autenticado.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return autenticado;
    }

    private void validarTitularidadeOuSuperAdmin(Usuario autenticado, Long titularUsuarioId) {
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN
                && !autenticado.getId().equals(titularUsuarioId)) {
            throw new BusinessException(
                    "Acesso negado: o usuário só pode gerenciar as próprias assinaturas Web Push.");
        }
    }

    private void normalizarCampos(AssinaturaPush assinatura) {
        if (assinatura.getEndpoint() != null) {
            assinatura.setEndpoint(assinatura.getEndpoint().trim());
        }
        if (assinatura.getP256dhKey() != null) {
            assinatura.setP256dhKey(assinatura.getP256dhKey().trim());
        }
        if (assinatura.getAuthKey() != null) {
            assinatura.setAuthKey(assinatura.getAuthKey().trim());
        }
        if (assinatura.getDispositivoApelido() != null) {
            assinatura.setDispositivoApelido(assinatura.getDispositivoApelido().trim());
        }
    }

    private void validarRegrasNegocio(AssinaturaPush assinatura, boolean isUpdate) {
        if (assinatura.getUsuarioId() == null || !usuarioRepository.existsById(assinatura.getUsuarioId())) {
            throw new BusinessException("Usuário não encontrado para o id: " + assinatura.getUsuarioId());
        }

        validarEndpointSeguro(assinatura.getEndpoint());

        boolean endpointDuplicado = isUpdate
                ? assinaturaPushRepository.existsByEndpointAndIdNot(assinatura.getEndpoint(), assinatura.getId())
                : assinaturaPushRepository.existsByEndpoint(assinatura.getEndpoint());

        if (endpointDuplicado) {
            throw new BusinessException("Já existe uma assinatura push cadastrada para o endpoint informado.");
        }
    }

    /**
     * Valida que o endpoint Web Push utiliza HTTPS e não aponta para hosts locais ou redes privadas.
     *
     * @param endpoint URL de destino do serviço Web Push.
     */
    public static void validarEndpointSeguro(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            throw new BusinessException("O endpoint Web Push é obrigatório.");
        }
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("O endpoint Web Push informado não é uma URL válida.");
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new BusinessException("O endpoint Web Push deve utilizar protocolo HTTPS.");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BusinessException("O endpoint Web Push deve possuir um host válido.");
        }

        String hostLower = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(hostLower)
                || hostLower.endsWith(".localhost")
                || hostLower.endsWith(".local")
                || hostLower.endsWith(".internal")
                || "127.0.0.1".equals(hostLower)
                || "::1".equals(hostLower)
                || "169.254.169.254".equals(hostLower)) {
            throw new BusinessException("O endpoint Web Push não pode apontar para endereços locais ou privados.");
        }

        try {
            InetAddress[] enderecos = InetAddress.getAllByName(host);
            for (InetAddress addr : enderecos) {
                if (addr.isAnyLocalAddress()
                        || addr.isLoopbackAddress()
                        || addr.isLinkLocalAddress()
                        || addr.isSiteLocalAddress()
                        || addr.isMulticastAddress()) {
                    throw new BusinessException(
                            "O endpoint Web Push resolve para um endereço de rede privado ou não permitido.");
                }
            }
        } catch (UnknownHostException ex) {
            // Host externo ainda não resolvível em ambiente isolado: checagem sintática de IP literal abaixo
            if (ehIpPrivadoLiteral(hostLower)) {
                throw new BusinessException(
                        "O endpoint Web Push não pode apontar para endereços IP privados ou reservados.");
            }
        }
    }

    private static boolean ehIpPrivadoLiteral(String host) {
        return host.startsWith("10.")
                || host.startsWith("127.")
                || host.startsWith("169.254.")
                || host.startsWith("192.168.")
                || host.matches("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*");
    }
}
