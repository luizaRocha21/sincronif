package br.com.ifba.auditoria.service;

import br.com.ifba.auditoria.entity.AuditoriaLog;
import br.com.ifba.auditoria.repository.AuditoriaLogRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de auditoria somente leitura para API (restrita a SUPER_ADMIN e ADMIN_CURSO)
 * e append-only interno (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class AuditoriaLogService implements AuditoriaLogIService {

    private static final Set<PapelUsuarioEnum> PAPEIS_AUDITORIA = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO
    );

    private final AuditoriaLogRepository auditoriaLogRepository;
    private final UsuarioRepository usuarioRepository;
    private final ScopedRbacService scopedRbacService;

    @Override
    public Page<AuditoriaLog> findAll(Pageable pageable) {
        Usuario autenticado = validarLeituraAuditoria();
        log.info("Consultando trilha de auditoria paginada - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return auditoriaLogRepository.findAll(pageable);
        }

        Set<Long> cursosAdmin = obterCursosAdminObrigatorios(autenticado.getId());
        List<AuditoriaLog> filtrados = auditoriaLogRepository.findAll(pageable.getSort()).stream()
                .filter(registro -> registroVisivelParaAdmin(registro, autenticado.getId(), cursosAdmin))
                .toList();
        return paginarLista(filtrados, pageable);
    }

    @Override
    public Page<AuditoriaLog> findByUsuarioId(Long usuarioId, Pageable pageable) {
        Usuario autenticado = validarLeituraAuditoria();
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return auditoriaLogRepository.findByUsuarioId(usuarioId, pageable);
        }

        Set<Long> cursosAdmin = obterCursosAdminObrigatorios(autenticado.getId());
        List<AuditoriaLog> filtrados = auditoriaLogRepository.findByUsuarioId(usuarioId, Pageable.unpaged())
                .getContent().stream()
                .filter(registro -> registroVisivelParaAdmin(registro, autenticado.getId(), cursosAdmin))
                .toList();
        return paginarLista(filtrados, pageable);
    }

    @Override
    public Page<AuditoriaLog> findByCursoId(Long cursoId, Pageable pageable) {
        Usuario autenticado = validarLeituraAuditoria();
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN
                && !scopedRbacService.possuiPermissaoAdminCurso(autenticado.getId(), cursoId)) {
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo administrativo vigente para o curso ID: " + cursoId);
        }
        return auditoriaLogRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public Page<AuditoriaLog> findByAcao(AcaoAuditoriaEnum acao, Pageable pageable) {
        Usuario autenticado = validarLeituraAuditoria();
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return auditoriaLogRepository.findByAcao(acao, pageable);
        }

        Set<Long> cursosAdmin = obterCursosAdminObrigatorios(autenticado.getId());
        List<AuditoriaLog> filtrados = auditoriaLogRepository.findByAcao(acao, Pageable.unpaged())
                .getContent().stream()
                .filter(registro -> registroVisivelParaAdmin(registro, autenticado.getId(), cursosAdmin))
                .toList();
        return paginarLista(filtrados, pageable);
    }

    @Override
    public AuditoriaLog findById(Long id) {
        Usuario autenticado = validarLeituraAuditoria();
        AuditoriaLog registro = auditoriaLogRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Registro de auditoria não encontrado para o ID: " + id));

        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN) {
            Set<Long> cursosAdmin = obterCursosAdminObrigatorios(autenticado.getId());
            if (!registroVisivelParaAdmin(registro, autenticado.getId(), cursosAdmin)) {
                throw new BusinessException(
                        "Acesso negado: registro de auditoria fora do escopo administrativo do usuário.");
            }
        }
        return registro;
    }

    @Override
    @Transactional
    public AuditoriaLog registrar(
            Long usuarioId,
            Long cursoId,
            Long modalidadeId,
            AcaoAuditoriaEnum acao,
            String entidadeAfetada,
            Long registroAfetadoId,
            String ipOrigem) {
        AuditoriaLog registro = new AuditoriaLog();
        registro.setUsuarioId(usuarioId);
        registro.setCursoId(cursoId);
        registro.setModalidadeId(modalidadeId);
        registro.setAcao(acao);
        registro.setEntidadeAfetada(entidadeAfetada);
        registro.setRegistroAfetadoId(registroAfetadoId);
        registro.setIpOrigem(ipOrigem);
        registro.setDataOcorrencia(LocalDate.now());
        registro.setCriadoEm(OffsetDateTime.now());

        log.info("Registrando evento de auditoria {} em {} (ID registro: {})",
                acao, entidadeAfetada, registroAfetadoId);
        return auditoriaLogRepository.save(registro);
    }

    private Usuario validarLeituraAuditoria() {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        Usuario autenticado = usuarioRepository.findById(usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException("Usuário autenticado não encontrado."));
        if (!Boolean.TRUE.equals(autenticado.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        if (!PAPEIS_AUDITORIA.contains(autenticado.getPapelPrincipal())) {
            log.warn("Acesso negado à trilha de auditoria - usuarioId={}, papel={}",
                    autenticado.getId(), autenticado.getPapelPrincipal());
            throw new BusinessException(
                    "Acesso negado: leitura da trilha de auditoria restrita exclusivamente a SUPER_ADMIN e ADMIN_CURSO.");
        }
        return autenticado;
    }

    private Set<Long> obterCursosAdminObrigatorios(Long usuarioId) {
        Set<Long> cursosAdmin = scopedRbacService.obterCursosPermitidos(usuarioId).stream()
                .filter(cursoId -> scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (cursosAdmin.isEmpty()) {
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo administrativo vigente em nenhum curso.");
        }
        return cursosAdmin;
    }

    private boolean registroVisivelParaAdmin(AuditoriaLog registro, Long adminUsuarioId, Set<Long> cursosAdmin) {
        if (registro.getCursoId() != null) {
            return cursosAdmin.contains(registro.getCursoId());
        }
        return adminUsuarioId.equals(registro.getUsuarioId());
    }

    private Page<AuditoriaLog> paginarLista(List<AuditoriaLog> itens, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(itens, pageable, itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
    }
}
