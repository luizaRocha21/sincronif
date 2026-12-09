package br.com.ifba.mandatoda.service;

import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.mandatoda.entity.MandatoDA;
import br.com.ifba.mandatoda.repository.MandatoDARepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Implementação das regras de negócio para MandatoDA com controle de acesso por escopo
 * (padrão PRG04). Avalia vigência dinâmica por meio de {@link MandatoDA#estaVigente()}.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class MandatoDAService implements MandatoDAIService {

    private static final Set<PapelUsuarioEnum> PAPEIS_GESTAO = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO
    );

    private final MandatoDARepository mandatoDARepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final CursoRepository cursoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ScopedRbacService scopedRbacService;

    @Override
    public Page<MandatoDA> findAll(Pageable pageable) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        log.info("Listando mandatos do DA paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return mandatoDARepository.findAll(pageable);
        }

        Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(autenticado.getId());
        if (cursosPermitidos.size() == 1) {
            return mandatoDARepository.findByCursoId(cursosPermitidos.iterator().next(), pageable);
        }

        List<MandatoDA> filtrados = mandatoDARepository.findAll(pageable.getSort()).stream()
                .filter(m -> m.getCursoId() != null && cursosPermitidos.contains(m.getCursoId()))
                .toList();
        return paginarLista(filtrados, pageable);
    }

    @Override
    public Page<MandatoDA> findByCursoId(Long cursoId, Pageable pageable) {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        validarCursoExistente(cursoId);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, cursoId);
        return mandatoDARepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public Page<MandatoDA> findByPerfilEstudanteId(Long perfilEstudanteId, Pageable pageable) {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        PerfilEstudante perfil = buscarPerfilEstudanteExistente(perfilEstudanteId);
        if (!usuarioAutenticadoId.equals(perfil.getUsuarioId())) {
            scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, perfil.getCursoId());
        }
        return mandatoDARepository.findByPerfilEstudanteId(perfilEstudanteId, pageable);
    }

    @Override
    public MandatoDA findById(Long id) {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        MandatoDA mandato = buscarPorIdInterno(id);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, mandato.getCursoId());
        return mandato;
    }

    @Override
    public boolean possuiMandatoVigente(Long perfilEstudanteId, Long cursoId) {
        if (perfilEstudanteId == null || cursoId == null) {
            return false;
        }
        return mandatoDARepository
                .findByPerfilEstudanteIdAndCursoIdAndAtivoTrue(perfilEstudanteId, cursoId)
                .stream()
                .anyMatch(MandatoDA::estaVigente);
    }

    @Override
    @Transactional
    public MandatoDA save(MandatoDA mandatoDA) {
        normalizarCampos(mandatoDA);
        validarReferenciasEDatas(mandatoDA);
        validarEscritaMandatoNoCurso(mandatoDA.getCursoId());

        log.info("Salvando mandato do DA '{}' ({}) para perfil estudantil ID: {}",
                mandatoDA.getNomeGestao(), mandatoDA.getCargo(), mandatoDA.getPerfilEstudanteId());
        return mandatoDARepository.save(mandatoDA);
    }

    @Override
    @Transactional
    public MandatoDA update(MandatoDA mandatoDA) {
        MandatoDA existente = buscarPorIdInterno(mandatoDA.getId());
        validarEscritaMandatoNoCurso(existente.getCursoId());

        normalizarCampos(mandatoDA);
        validarReferenciasEDatas(mandatoDA);
        validarEscritaMandatoNoCurso(mandatoDA.getCursoId());

        mandatoDA.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando mandato do DA ID: {}", mandatoDA.getId());
        return mandatoDARepository.save(mandatoDA);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        MandatoDA existente = buscarPorIdInterno(id);
        validarEscritaMandatoNoCurso(existente.getCursoId());

        log.info("Removendo mandato do DA ID: {}", id);
        mandatoDARepository.delete(existente);
    }

    private MandatoDA buscarPorIdInterno(Long id) {
        return mandatoDARepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Mandato do Diretório Acadêmico não encontrado para o ID: " + id));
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

    private void validarEscritaMandatoNoCurso(Long cursoId) {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        scopedRbacService.validarPapelEEscopoCurso(usuarioAutenticadoId, PAPEIS_GESTAO, cursoId);

        if (!scopedRbacService.possuiPermissaoAdminCurso(usuarioAutenticadoId, cursoId)) {
            log.warn("Acesso negado na gestão de mandato DA - usuarioId={}, cursoId={}",
                    usuarioAutenticadoId, cursoId);
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN e ADMIN_CURSO do curso ID "
                            + cursoId + " podem gerenciar mandatos do Diretório Acadêmico.");
        }
    }

    private Page<MandatoDA> paginarLista(List<MandatoDA> itens, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(itens, pageable, itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
    }

    private void validarReferenciasEDatas(MandatoDA mandato) {
        buscarPerfilEstudanteExistente(mandato.getPerfilEstudanteId());
        validarCursoExistente(mandato.getCursoId());

        if (mandato.getDataInicio() == null || mandato.getDataFim() == null) {
            throw new BusinessException("As datas de início e término do mandato são obrigatórias.");
        }
        if (mandato.getDataFim().isBefore(mandato.getDataInicio())) {
            throw new BusinessException(
                    "A data de término do mandato não pode ser anterior à data de início.");
        }
    }

    private PerfilEstudante buscarPerfilEstudanteExistente(Long perfilEstudanteId) {
        if (perfilEstudanteId == null) {
            throw new BusinessException("Perfil estudantil não encontrado para o ID: null");
        }
        return perfilEstudanteRepository.findById(perfilEstudanteId)
                .orElseThrow(() -> new BusinessException(
                        "Perfil estudantil não encontrado para o ID: " + perfilEstudanteId));
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(MandatoDA mandato) {
        if (mandato.getNomeGestao() != null) {
            mandato.setNomeGestao(mandato.getNomeGestao().trim());
        }
        if (mandato.getCargo() != null) {
            mandato.setCargo(mandato.getCargo().trim());
        }
        if (mandato.getAtivo() == null) {
            mandato.setAtivo(Boolean.TRUE);
        }
    }
}
