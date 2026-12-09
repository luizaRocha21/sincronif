package br.com.ifba.admincurso.service;

import br.com.ifba.admincurso.entity.VinculoAdminCurso;
import br.com.ifba.admincurso.repository.VinculoAdminCursoRepository;
import br.com.ifba.curso.repository.CursoRepository;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação das regras de negócio para VinculoAdminCurso com controle de acesso
 * baseado em papel e escopo (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class VinculoAdminCursoService implements VinculoAdminCursoIService {

    private static final Set<PapelUsuarioEnum> PAPEIS_CONSULTA = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO
    );

    private final VinculoAdminCursoRepository vinculoAdminCursoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CursoRepository cursoRepository;
    private final ScopedRbacService scopedRbacService;

    @Override
    public Page<VinculoAdminCurso> findAll(Pageable pageable) {
        Usuario autenticado = validarConsultaPermitida();
        log.info("Listando vínculos de administradores de curso paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return vinculoAdminCursoRepository.findAll(pageable);
        }

        Set<Long> cursosAdmin = obterCursosAdminDoUsuario(autenticado.getId());
        List<VinculoAdminCurso> filtrados = vinculoAdminCursoRepository.findAll(pageable.getSort()).stream()
                .filter(v -> autenticado.getId().equals(v.getUsuarioId())
                        || (v.getCursoId() != null && cursosAdmin.contains(v.getCursoId())))
                .toList();
        return paginarLista(filtrados, pageable);
    }

    @Override
    public Page<VinculoAdminCurso> findByUsuarioId(Long usuarioId, Pageable pageable) {
        Usuario autenticado = validarConsultaPermitida();
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN
                && !autenticado.getId().equals(usuarioId)) {
            throw new BusinessException(
                    "Acesso negado: ADMIN_CURSO só pode consultar os próprios vínculos administrativos.");
        }
        validarUsuarioExistente(usuarioId);
        return vinculoAdminCursoRepository.findByUsuarioId(usuarioId, pageable);
    }

    @Override
    public Page<VinculoAdminCurso> findByCursoId(Long cursoId, Pageable pageable) {
        Usuario autenticado = validarConsultaPermitida();
        validarCursoExistente(cursoId);
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN
                && !scopedRbacService.possuiPermissaoAdminCurso(autenticado.getId(), cursoId)) {
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo administrativo vigente para o curso ID: " + cursoId);
        }
        return vinculoAdminCursoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public VinculoAdminCurso findById(Long id) {
        Usuario autenticado = validarConsultaPermitida();
        VinculoAdminCurso vinculo = buscarPorIdInterno(id);

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return vinculo;
        }

        boolean autorizado = autenticado.getId().equals(vinculo.getUsuarioId())
                || scopedRbacService.possuiPermissaoAdminCurso(autenticado.getId(), vinculo.getCursoId());
        if (!autorizado) {
            throw new BusinessException(
                    "Acesso negado: vínculo administrativo fora do escopo do curso do usuário.");
        }
        return vinculo;
    }

    @Override
    @Transactional
    public VinculoAdminCurso save(VinculoAdminCurso vinculoAdminCurso) {
        validarSuperAdmin();
        normalizarCampos(vinculoAdminCurso);
        validarReferenciasEDatas(vinculoAdminCurso);

        if (vinculoAdminCursoRepository.existsByUsuarioIdAndCursoId(
                vinculoAdminCurso.getUsuarioId(), vinculoAdminCurso.getCursoId())) {
            throw new BusinessException(
                    "O usuário informado já possui vínculo administrativo para este curso.");
        }

        log.info("Salvando vínculo de administrador de curso para usuário ID {} no curso ID {}",
                vinculoAdminCurso.getUsuarioId(), vinculoAdminCurso.getCursoId());
        return vinculoAdminCursoRepository.save(vinculoAdminCurso);
    }

    @Override
    @Transactional
    public VinculoAdminCurso update(VinculoAdminCurso vinculoAdminCurso) {
        validarSuperAdmin();
        VinculoAdminCurso existente = buscarPorIdInterno(vinculoAdminCurso.getId());
        normalizarCampos(vinculoAdminCurso);
        validarReferenciasEDatas(vinculoAdminCurso);

        if (vinculoAdminCursoRepository.existsByUsuarioIdAndCursoIdAndIdNot(
                vinculoAdminCurso.getUsuarioId(),
                vinculoAdminCurso.getCursoId(),
                vinculoAdminCurso.getId())) {
            throw new BusinessException(
                    "Já existe outro vínculo administrativo entre o usuário e o curso informados.");
        }

        vinculoAdminCurso.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando vínculo de administrador de curso ID: {}", vinculoAdminCurso.getId());
        return vinculoAdminCursoRepository.save(vinculoAdminCurso);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        validarSuperAdmin();
        VinculoAdminCurso existente = buscarPorIdInterno(id);
        log.info("Removendo vínculo de administrador de curso ID: {}", id);
        vinculoAdminCursoRepository.delete(existente);
    }

    private VinculoAdminCurso buscarPorIdInterno(Long id) {
        return vinculoAdminCursoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Vínculo de administrador de curso não encontrado para o ID: " + id));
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

    private void validarSuperAdmin() {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (autenticado.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN) {
            log.warn("Tentativa não autorizada de gestão de vínculo ADMIN_CURSO - usuarioId={}, papel={}",
                    autenticado.getId(), autenticado.getPapelPrincipal());
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN pode criar, alterar ou revogar vínculos de ADMIN_CURSO.");
        }
    }

    private Usuario validarConsultaPermitida() {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (!PAPEIS_CONSULTA.contains(autenticado.getPapelPrincipal())) {
            log.warn("Acesso negado à consulta de vínculos ADMIN_CURSO - usuarioId={}, papel={}",
                    autenticado.getId(), autenticado.getPapelPrincipal());
            throw new BusinessException(
                    "Acesso negado: consulta de vínculos administrativos permitida apenas a SUPER_ADMIN e ADMIN_CURSO.");
        }
        return autenticado;
    }

    private Set<Long> obterCursosAdminDoUsuario(Long usuarioId) {
        return scopedRbacService.obterCursosPermitidos(usuarioId).stream()
                .filter(cursoId -> scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Page<VinculoAdminCurso> paginarLista(List<VinculoAdminCurso> itens, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(itens, pageable, itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
    }

    private void validarReferenciasEDatas(VinculoAdminCurso vinculo) {
        validarUsuarioExistente(vinculo.getUsuarioId());
        validarCursoExistente(vinculo.getCursoId());

        if (vinculo.getDataFim() != null && vinculo.getDataInicio() != null
                && vinculo.getDataFim().isBefore(vinculo.getDataInicio())) {
            throw new BusinessException(
                    "A data de término do vínculo administrativo não pode ser anterior à data de início.");
        }
    }

    private void validarUsuarioExistente(Long usuarioId) {
        if (usuarioId == null || !usuarioRepository.existsById(usuarioId)) {
            throw new BusinessException("Usuário não encontrado para o ID: " + usuarioId);
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(VinculoAdminCurso vinculo) {
        if (vinculo.getCargo() == null || vinculo.getCargo().isBlank()) {
            vinculo.setCargo("COORDENADOR_CURSO");
        } else {
            vinculo.setCargo(vinculo.getCargo().trim().toUpperCase());
        }
        if (vinculo.getPortariaDesignacao() != null) {
            vinculo.setPortariaDesignacao(vinculo.getPortariaDesignacao().trim());
        }
        if (vinculo.getDataInicio() == null) {
            vinculo.setDataInicio(LocalDate.now());
        }
        if (vinculo.getAtivo() == null) {
            vinculo.setAtivo(Boolean.TRUE);
        }
    }
}
