package br.com.ifba.infrastructure.security;

import br.com.ifba.admincurso.entity.VinculoAdminCurso;
import br.com.ifba.admincurso.repository.VinculoAdminCursoRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.mandatoda.entity.MandatoDA;
import br.com.ifba.mandatoda.repository.MandatoDARepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Serviço de controle de acesso baseado em papel e escopo (Scoped RBAC).
 * Valida simultaneamente o papel do usuário ({@link PapelUsuarioEnum}), seus vínculos
 * de curso (admin/docente/estudante) e a vigência automática de mandatos do DA.
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class ScopedRbacService {

    private final UsuarioRepository usuarioRepository;
    private final VinculoAdminCursoRepository vinculoAdminCursoRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MandatoDARepository mandatoDARepository;

    /**
     * Valida se o usuário possui um dos papéis permitidos e escopo autorizado no curso informado.
     *
     * @param usuarioId Identificador do usuário autenticado.
     * @param papeisPermitidos Conjunto de papéis autorizados para a operação.
     * @param cursoId Identificador do curso alvo da operação (pode ser {@code null} para escopo global).
     */
    public void validarPapelEEscopoCurso(
            Long usuarioId,
            Set<PapelUsuarioEnum> papeisPermitidos,
            Long cursoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }

        if (papeisPermitidos == null || papeisPermitidos.isEmpty()) {
            log.warn("Acesso negado: conjunto de papéis permitidos vazio - usuarioId: {}", usuarioId);
            throw new BusinessException("Acesso negado: perfil de usuário sem permissão para esta operação.");
        }

        if (cursoId == null) {
            if (!papeisPermitidos.contains(usuario.getPapelPrincipal())) {
                log.warn("Acesso negado por papel insuficiente em escopo global - usuarioId: {}, papel: {}",
                        usuarioId, usuario.getPapelPrincipal());
                throw new BusinessException("Acesso negado: perfil de usuário sem permissão para esta operação.");
            }
            return;
        }

        boolean autorizadoNoCurso = papeisPermitidos.stream()
                .anyMatch(papel -> possuiPapelAtivoNoCurso(usuario, papel, cursoId));

        if (!autorizadoNoCurso) {
            log.warn("Acesso negado por ausência de vínculo ativo compatível com os papéis exigidos - usuarioId: {}, cursoId: {}, papeisExigidos: {}",
                    usuarioId, cursoId, papeisPermitidos);
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo ou mandato vigente com papel autorizado para o curso ID: " + cursoId);
        }
    }

    private boolean possuiPapelAtivoNoCurso(Usuario usuario, PapelUsuarioEnum papel, Long cursoId) {
        if (papel == null || cursoId == null) {
            return false;
        }
        return switch (papel) {
            case SUPER_ADMIN -> usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN;
            case ADMIN_CURSO -> possuiPermissaoAdminCurso(usuario.getId(), cursoId);
            case DOCENTE -> possuiPermissaoDocenteNoCurso(usuario.getId(), cursoId);
            case MEMBRO_DA -> possuiMandatoDaVigente(usuario.getId(), cursoId);
            case ESTUDANTE -> possuiVinculoEstudanteNoCurso(usuario.getId(), cursoId);
            case REPRESENTANTE_TURMA -> usuario.getPapelPrincipal() == PapelUsuarioEnum.REPRESENTANTE_TURMA
                    && possuiVinculoEstudanteNoCurso(usuario.getId(), cursoId);
        };
    }

    /**
     * Valida acesso do usuário ao escopo de um curso específico, lançando {@link BusinessException} se negado.
     *
     * @param usuarioId Identificador do usuário.
     * @param cursoId Identificador do curso.
     */
    public void validarAcessoAoCurso(Long usuarioId, Long cursoId) {
        if (!possuiAcessoAoCurso(usuarioId, cursoId)) {
            throw new BusinessException(
                    "Acesso negado: usuário não autorizado para o escopo do curso ID: " + cursoId);
        }
    }

    /**
     * Verifica se o usuário possui acesso válido ao curso por qualquer vínculo ativo ou mandato vigente.
     *
     * @param usuarioId Identificador do usuário.
     * @param cursoId Identificador do curso.
     * @return {@code true} se autorizado.
     */
    public boolean possuiAcessoAoCurso(Long usuarioId, Long cursoId) {
        if (usuarioId == null || cursoId == null) {
            return false;
        }

        Optional<Usuario> optUsuario = usuarioRepository.findById(usuarioId);
        if (optUsuario.isEmpty() || !Boolean.TRUE.equals(optUsuario.get().getAtivo())) {
            return false;
        }

        Usuario usuario = optUsuario.get();
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return true;
        }

        return possuiPermissaoAdminCurso(usuarioId, cursoId)
                || possuiPermissaoDocenteNoCurso(usuarioId, cursoId)
                || possuiMandatoDaVigente(usuarioId, cursoId)
                || possuiVinculoEstudanteNoCurso(usuarioId, cursoId);
    }

    /**
     * Verifica se o usuário é SUPER_ADMIN ou possui vínculo administrativo vigente no curso.
     *
     * @param usuarioId Identificador do usuário.
     * @param cursoId Identificador do curso.
     * @return {@code true} se autorizado como administrador do curso.
     */
    public boolean possuiPermissaoAdminCurso(Long usuarioId, Long cursoId) {
        if (usuarioId == null || cursoId == null) {
            return false;
        }

        Optional<Usuario> optUsuario = usuarioRepository.findById(usuarioId);
        if (optUsuario.isEmpty() || !Boolean.TRUE.equals(optUsuario.get().getAtivo())) {
            return false;
        }
        if (optUsuario.get().getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return true;
        }

        return vinculoAdminCursoRepository.findByUsuarioIdAndCursoId(usuarioId, cursoId)
                .map(VinculoAdminCurso::estaVigente)
                .orElse(false);
    }

    /**
     * Verifica se o usuário possui perfil docente ativo vinculado ao curso informado (N:N).
     *
     * @param usuarioId Identificador do usuário.
     * @param cursoId Identificador do curso.
     * @return {@code true} se docente ativo no curso.
     */
    public boolean possuiPermissaoDocenteNoCurso(Long usuarioId, Long cursoId) {
        if (usuarioId == null || cursoId == null) {
            return false;
        }

        return perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()))
                .map(perfil -> docenteCursoRepository
                        .existsByPerfilDocenteIdAndCursoIdAndAtivoTrue(perfil.getId(), cursoId))
                .orElse(false);
    }

    /**
     * Verifica se o usuário possui mandato do Diretório Acadêmico vigente no curso informado.
     * A permissão expira automaticamente assim que {@link MandatoDA#estaVigente()} retornar {@code false}.
     *
     * @param usuarioId Identificador do usuário.
     * @param cursoId Identificador do curso.
     * @return {@code true} se houver mandato ativo e vigente.
     */
    public boolean possuiMandatoDaVigente(Long usuarioId, Long cursoId) {
        if (usuarioId == null || cursoId == null) {
            return false;
        }

        return perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()))
                .map(perfil -> mandatoDARepository
                        .findByPerfilEstudanteIdAndCursoIdAndAtivoTrue(perfil.getId(), cursoId)
                        .stream()
                        .anyMatch(MandatoDA::estaVigente))
                .orElse(false);
    }

    /**
     * Retorna todos os IDs de cursos nos quais o usuário possui algum escopo ativo/vigente.
     *
     * @param usuarioId Identificador do usuário.
     * @return Conjunto imutável de IDs de cursos permitidos.
     */
    public Set<Long> obterCursosPermitidos(Long usuarioId) {
        if (usuarioId == null) {
            return Collections.emptySet();
        }

        Optional<Usuario> optUsuario = usuarioRepository.findById(usuarioId);
        if (optUsuario.isEmpty() || !Boolean.TRUE.equals(optUsuario.get().getAtivo())) {
            return Collections.emptySet();
        }

        Set<Long> cursosPermitidos = new LinkedHashSet<>();

        vinculoAdminCursoRepository.findByUsuarioIdAndAtivoTrue(usuarioId).stream()
                .filter(VinculoAdminCurso::estaVigente)
                .map(VinculoAdminCurso::getCursoId)
                .forEach(cursosPermitidos::add);

        Optional<PerfilDocente> perfilDocente = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()));
        perfilDocente.ifPresent(docente ->
                docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(docente.getId()).stream()
                        .map(DocenteCurso::getCursoId)
                        .forEach(cursosPermitidos::add)
        );

        Optional<PerfilEstudante> perfilEstudante = perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()));
        perfilEstudante.ifPresent(estudante -> {
            if (estudante.getCursoId() != null) {
                cursosPermitidos.add(estudante.getCursoId());
            }
            mandatoDARepository.findByPerfilEstudanteIdAndAtivoTrue(estudante.getId()).stream()
                    .filter(MandatoDA::estaVigente)
                    .map(MandatoDA::getCursoId)
                    .forEach(cursosPermitidos::add);
        });

        return Collections.unmodifiableSet(cursosPermitidos);
    }

    /**
     * Retorna os IDs de cursos em que o usuário possui mandato do DA atualmente vigente.
     *
     * @param usuarioId Identificador do usuário.
     * @return Conjunto imutável de IDs de cursos com mandato DA vigente.
     */
    public Set<Long> obterCursosComMandatoDaVigente(Long usuarioId) {
        if (usuarioId == null) {
            return Collections.emptySet();
        }

        return perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()))
                .map(estudante -> {
                    Set<Long> cursos = new LinkedHashSet<>();
                    mandatoDARepository.findByPerfilEstudanteIdAndAtivoTrue(estudante.getId()).stream()
                            .filter(MandatoDA::estaVigente)
                            .map(MandatoDA::getCursoId)
                            .forEach(cursos::add);
                    return Collections.unmodifiableSet(cursos);
                })
                .orElse(Collections.emptySet());
    }

    /**
     * Retorna os IDs de cursos em que o usuário possui vínculo administrativo (coordenação) vigente.
     *
     * @param usuarioId Identificador do usuário.
     * @return Conjunto imutável de IDs de cursos com vínculo administrativo vigente.
     */
    public Set<Long> obterCursosComAdminVigente(Long usuarioId) {
        if (usuarioId == null) {
            return Collections.emptySet();
        }

        Optional<Usuario> optUsuario = usuarioRepository.findById(usuarioId);
        if (optUsuario.isEmpty() || !Boolean.TRUE.equals(optUsuario.get().getAtivo())) {
            return Collections.emptySet();
        }

        Set<Long> cursos = new LinkedHashSet<>();
        vinculoAdminCursoRepository.findByUsuarioIdAndAtivoTrue(usuarioId).stream()
                .filter(VinculoAdminCurso::estaVigente)
                .map(VinculoAdminCurso::getCursoId)
                .forEach(cursos::add);
        return Collections.unmodifiableSet(cursos);
    }

    private boolean possuiVinculoEstudanteNoCurso(Long usuarioId, Long cursoId) {
        return perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()))
                .map(perfil -> cursoId.equals(perfil.getCursoId()))
                .orElse(false);
    }

    private Usuario obterUsuarioAtivo(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o ID: " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }
}
