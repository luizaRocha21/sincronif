package br.com.ifba.estudante.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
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
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementação das regras de negócio para PerfilEstudante com controle de acesso por escopo
 * (Scoped RBAC) e proteção LGPD para dados sensíveis (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class PerfilEstudanteService implements PerfilEstudanteIService {

    private static final Set<PapelUsuarioEnum> PAPEIS_GESTAO_COMPLETA = Set.of(
            PapelUsuarioEnum.SUPER_ADMIN,
            PapelUsuarioEnum.ADMIN_CURSO
    );

    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final UsuarioRepository usuarioRepository;
    private final CursoRepository cursoRepository;
    private final TurmaBaseRepository turmaBaseRepository;
    private final ScopedRbacService scopedRbacService;

    @Override
    public Page<PerfilEstudante> findAll(Pageable pageable) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        validarPapelGestaoCompleta(autenticado);

        log.info("Listando perfis estudantis paginados - página: {}, tamanho: {}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return perfilEstudanteRepository.findAll(pageable);
        }

        Set<Long> cursosAdmin = obterCursosComPermissaoAdmin(autenticado.getId());
        if (cursosAdmin.isEmpty()) {
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo administrativo vigente em nenhum curso.");
        }

        return paginarPorCursos(cursosAdmin, pageable);
    }

    @Override
    public Page<PerfilEstudante> findByCursoId(Long cursoId, Pageable pageable) {
        validarCursoExistente(cursoId);
        validarGestaoCompletaNoCurso(cursoId);
        return perfilEstudanteRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    public Page<PerfilEstudante> findByTurmaBaseId(Long turmaBaseId, Pageable pageable) {
        TurmaBase turmaBase = buscarTurmaBaseExistente(turmaBaseId);
        validarGestaoCompletaNoCurso(turmaBase.getCursoId());
        return perfilEstudanteRepository.findByTurmaBaseId(turmaBaseId, pageable);
    }

    @Override
    public PerfilEstudante findById(Long id) {
        PerfilEstudante perfil = buscarPorIdInterno(id);
        validarGestaoCompletaNoCurso(perfil.getCursoId());
        return perfil;
    }

    @Override
    public PerfilEstudante findByUsuarioId(Long usuarioId) {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        PerfilEstudante perfil = perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new BusinessException(
                        "Perfil estudantil não encontrado para o usuário ID: " + usuarioId));

        if (!usuarioAutenticadoId.equals(usuarioId)) {
            validarGestaoCompletaNoCurso(perfil.getCursoId());
        }
        return perfil;
    }

    /**
     * Lista perfis estudantis para projeção minimizada docente (LGPD), validando vínculo
     * do docente ou gestor com o curso consultado.
     *
     * @param cursoId Identificador opcional do curso.
     * @param turmaBaseId Identificador opcional da turma base.
     * @param pageable Parâmetros de paginação e ordenação.
     * @return Página de perfis estudantis autorizados para visualização docente.
     */
    public Page<PerfilEstudante> findAllParaDocente(Long cursoId, Long turmaBaseId, Pageable pageable) {
        if (turmaBaseId != null) {
            TurmaBase turmaBase = buscarTurmaBaseExistente(turmaBaseId);
            if (cursoId != null && !cursoId.equals(turmaBase.getCursoId())) {
                throw new BusinessException("A turma base informada não pertence ao curso especificado.");
            }
            validarDocenteOuGestorNoCurso(turmaBase.getCursoId());
            return perfilEstudanteRepository.findByTurmaBaseId(turmaBaseId, pageable);
        }

        if (cursoId != null) {
            validarCursoExistente(cursoId);
            validarDocenteOuGestorNoCurso(cursoId);
            return perfilEstudanteRepository.findByCursoId(cursoId, pageable);
        }

        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return perfilEstudanteRepository.findAll(pageable);
        }

        Set<Long> cursosAutorizados = obterCursosDocenteOuAdmin(autenticado.getId());
        if (cursosAutorizados.isEmpty()) {
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo docente ou administrativo vigente em nenhum curso.");
        }

        return paginarPorCursos(cursosAutorizados, pageable);
    }

    /**
     * Busca um perfil estudantil para projeção minimizada docente (LGPD), validando vínculo
     * do docente ou gestor no curso do estudante.
     *
     * @param id Identificador único do perfil estudantil.
     * @return Entidade PerfilEstudante autorizada para mapeamento resumido.
     */
    public PerfilEstudante findByIdParaDocente(Long id) {
        PerfilEstudante perfil = buscarPorIdInterno(id);
        validarDocenteOuGestorNoCurso(perfil.getCursoId());
        return perfil;
    }

    /**
     * Retorna o perfil estudantil completo pertencente exclusivamente ao usuário autenticado,
     * criando-o automaticamente (UPSERT) caso ainda não exista registro em {@code perfis_estudante}.
     *
     * @return Perfil estudantil do próprio usuário autenticado.
     */
    @Transactional
    public PerfilEstudante buscarMeuPerfil() {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        return obterOuCriarPerfilEstudante(autenticado, null);
    }

    /**
     * Atualiza (ou cria automaticamente via UPSERT) exclusivamente os dados pessoais e de rotina
     * do próprio estudante autenticado, preservando intactos os vínculos institucionais
     * (curso já vinculado, turma, matrícula e flags administrativos).
     *
     * @param dadosAtualizados Dados enviados pelo estudante autenticado.
     * @return Perfil estudantil persistido e atualizado.
     */
    @Transactional
    public PerfilEstudante atualizarMeuPerfil(PerfilEstudante dadosAtualizados) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (dadosAtualizados.getUsuarioId() != null
                && dadosAtualizados.getUsuarioId() > 0
                && !dadosAtualizados.getUsuarioId().equals(autenticado.getId())) {
            throw new BusinessException(
                    "Acesso negado: o estudante só pode atualizar o próprio perfil estudantil.");
        }

        PerfilEstudante existente = obterOuCriarPerfilEstudante(autenticado, dadosAtualizados.getCursoId());

        if (dadosAtualizados.getId() != null
                && dadosAtualizados.getId() > 0
                && !dadosAtualizados.getId().equals(existente.getId())) {
            throw new BusinessException(
                    "Acesso negado: o estudante só pode atualizar o próprio perfil estudantil.");
        }

        if (dadosAtualizados.getCidadeResidencia() != null && !dadosAtualizados.getCidadeResidencia().isBlank()) {
            existente.setCidadeResidencia(dadosAtualizados.getCidadeResidencia());
        }
        if (dadosAtualizados.getUtilizaTransporteIntermunicipal() != null) {
            existente.setUtilizaTransporteIntermunicipal(dadosAtualizados.getUtilizaTransporteIntermunicipal());
        }
        if (dadosAtualizados.getTempoMedioDeslocamentoMin() != null) {
            existente.setTempoMedioDeslocamentoMin(dadosAtualizados.getTempoMedioDeslocamentoMin());
        }
        existente.setHorarioSaidaCasa(dadosAtualizados.getHorarioSaidaCasa());
        existente.setMeioTransporte(dadosAtualizados.getMeioTransporte());
        if (dadosAtualizados.getAcompanhamentoNapne() != null) {
            existente.setAcompanhamentoNapne(dadosAtualizados.getAcompanhamentoNapne());
        }
        if (dadosAtualizados.getJanelasEstudoJson() != null) {
            existente.setJanelasEstudoJson(dadosAtualizados.getJanelasEstudoJson());
        }

        normalizarCampos(existente);
        log.info("Estudante atualizando próprio perfil estudantil ID: {}", existente.getId());
        return perfilEstudanteRepository.save(existente);
    }

    /**
     * Busca em lote os cursos associados aos IDs informados para enriquecimento de DTOs sem N+1.
     *
     * @param cursoIds Coleção de identificadores de cursos.
     * @return Mapa de cursoId para {@link Curso}.
     */
    @Transactional(readOnly = true)
    public Map<Long, Curso> buscarCursosPorIds(Collection<Long> cursoIds) {
        if (cursoIds == null || cursoIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> idsLimpos = cursoIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        if (idsLimpos.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Curso> mapa = new HashMap<>();
        for (Curso curso : cursoRepository.findAllById(idsLimpos)) {
            mapa.put(curso.getId(), curso);
        }
        return mapa;
    }

    private PerfilEstudante obterOuCriarPerfilEstudante(Usuario autenticado, Long cursoIdSugerido) {
        Optional<PerfilEstudante> existenteOpt = perfilEstudanteRepository.findByUsuarioId(autenticado.getId());
        if (existenteOpt.isPresent()) {
            return existenteOpt.get();
        }

        Long cursoId = resolverCursoPadraoParaUpsert(cursoIdSugerido);
        PerfilEstudante novo = new PerfilEstudante();
        novo.setUsuarioId(autenticado.getId());
        novo.setCursoId(cursoId);
        novo.setMatriculaSuap(gerarMatriculaProvisoriaUnica(autenticado.getId()));
        novo.setSemestreIngresso(calcularSemestreCorrente());
        novo.setSemestreAtual(1);
        novo.setCidadeResidencia("Irecê");
        novo.setUtilizaTransporteIntermunicipal(Boolean.FALSE);
        novo.setTempoMedioDeslocamentoMin(15);
        novo.setAcompanhamentoNapne(Boolean.FALSE);
        novo.setEhRepresentanteTurma(Boolean.FALSE);
        novo.setAtivo(Boolean.TRUE);

        normalizarCampos(novo);
        log.info("Criando automaticamente perfil estudantil (UPSERT) para usuarioId={} cursoId={}",
                autenticado.getId(), cursoId);
        return perfilEstudanteRepository.save(novo);
    }

    private Long resolverCursoPadraoParaUpsert(Long cursoIdSugerido) {
        if (cursoIdSugerido != null && cursoIdSugerido > 0) {
            Optional<Curso> sugerido = cursoRepository.findById(cursoIdSugerido)
                    .filter(curso -> Boolean.TRUE.equals(curso.getAtivo()));
            if (sugerido.isPresent()) {
                return sugerido.get().getId();
            }
        }

        Optional<Curso> cursoAds = cursoRepository.findBySiglaIgnoreCase("ADS")
                .filter(curso -> Boolean.TRUE.equals(curso.getAtivo()));
        if (cursoAds.isPresent()) {
            return cursoAds.get().getId();
        }

        List<Curso> todos = cursoRepository.findAll();
        return todos.stream()
                .filter(curso -> Boolean.TRUE.equals(curso.getAtivo()))
                .findFirst()
                .or(() -> todos.stream().findFirst())
                .map(Curso::getId)
                .orElseThrow(() -> new BusinessException(
                        "Nenhum curso ativo cadastrado no sistema para vincular ao perfil estudantil."));
    }

    private String gerarMatriculaProvisoriaUnica(Long usuarioId) {
        String base = "EST-" + usuarioId;
        if (!perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase(base)) {
            return base;
        }
        for (int tentativa = 1; tentativa <= 50; tentativa++) {
            String candidato = (base + "-" + tentativa).toUpperCase(Locale.ROOT);
            if (!perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase(candidato)) {
                return candidato;
            }
        }
        return "EST-" + usuarioId + "-" + System.currentTimeMillis();
    }

    private String calcularSemestreCorrente() {
        LocalDate hoje = LocalDate.now();
        int semestre = hoje.getMonthValue() <= 6 ? 1 : 2;
        return hoje.getYear() + "." + semestre;
    }

    @Override
    @Transactional
    public PerfilEstudante save(PerfilEstudante perfilEstudante) {
        normalizarCampos(perfilEstudante);
        validarReferencias(perfilEstudante);
        validarGestaoCompletaNoCurso(perfilEstudante.getCursoId());

        if (perfilEstudanteRepository.existsByUsuarioId(perfilEstudante.getUsuarioId())) {
            throw new BusinessException(
                    "Já existe um perfil estudantil vinculado ao usuário ID: " + perfilEstudante.getUsuarioId());
        }

        if (perfilEstudanteRepository.existsByMatriculaSuapIgnoreCase(perfilEstudante.getMatriculaSuap())) {
            throw new BusinessException(
                    "Já existe um estudante cadastrado com a matrícula SUAP: " + perfilEstudante.getMatriculaSuap());
        }

        log.info("Salvando novo perfil estudantil para usuarioId={} cursoId={}",
                perfilEstudante.getUsuarioId(), perfilEstudante.getCursoId());
        return perfilEstudanteRepository.save(perfilEstudante);
    }

    @Override
    @Transactional
    public PerfilEstudante update(PerfilEstudante perfilEstudante) {
        PerfilEstudante existente = buscarPorIdInterno(perfilEstudante.getId());
        validarGestaoCompletaNoCurso(existente.getCursoId());

        normalizarCampos(perfilEstudante);
        validarReferencias(perfilEstudante);
        validarGestaoCompletaNoCurso(perfilEstudante.getCursoId());

        if (perfilEstudanteRepository.existsByUsuarioIdAndIdNot(
                perfilEstudante.getUsuarioId(), perfilEstudante.getId())) {
            throw new BusinessException(
                    "Já existe outro perfil estudantil vinculado ao usuário ID: " + perfilEstudante.getUsuarioId());
        }

        if (perfilEstudanteRepository.existsByMatriculaSuapIgnoreCaseAndIdNot(
                perfilEstudante.getMatriculaSuap(), perfilEstudante.getId())) {
            throw new BusinessException(
                    "Já existe outro estudante cadastrado com a matrícula SUAP: " + perfilEstudante.getMatriculaSuap());
        }

        perfilEstudante.setCriadoEm(existente.getCriadoEm());
        log.info("Atualizando perfil estudantil ID: {}", perfilEstudante.getId());
        return perfilEstudanteRepository.save(perfilEstudante);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PerfilEstudante existente = buscarPorIdInterno(id);
        validarGestaoCompletaNoCurso(existente.getCursoId());
        log.info("Removendo perfil estudantil ID: {}", id);
        perfilEstudanteRepository.delete(existente);
    }

    private PerfilEstudante buscarPorIdInterno(Long id) {
        return perfilEstudanteRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Perfil estudantil não encontrado para o ID: " + id));
    }

    private Usuario obterUsuarioAutenticadoAtivo() {
        Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        Usuario usuario = usuarioRepository.findById(usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException("Usuário autenticado não encontrado."));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }

    private void validarPapelGestaoCompleta(Usuario autenticado) {
        if (!PAPEIS_GESTAO_COMPLETA.contains(autenticado.getPapelPrincipal())) {
            log.warn("Acesso negado a dados completos de estudantes - usuarioId={}, papel={}",
                    autenticado.getId(), autenticado.getPapelPrincipal());
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN e ADMIN_CURSO podem acessar perfis estudantis completos.");
        }
    }

    private void validarGestaoCompletaNoCurso(Long cursoId) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        validarPapelGestaoCompleta(autenticado);
        scopedRbacService.validarPapelEEscopoCurso(autenticado.getId(), PAPEIS_GESTAO_COMPLETA, cursoId);

        if (!scopedRbacService.possuiPermissaoAdminCurso(autenticado.getId(), cursoId)) {
            log.warn("Acesso administrativo negado fora do escopo do curso - usuarioId={}, cursoId={}",
                    autenticado.getId(), cursoId);
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo administrativo vigente para o curso ID: " + cursoId);
        }
    }

    private void validarDocenteOuGestorNoCurso(Long cursoId) {
        Usuario autenticado = obterUsuarioAutenticadoAtivo();
        if (autenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }

        boolean autorizado = scopedRbacService.possuiPermissaoAdminCurso(autenticado.getId(), cursoId)
                || scopedRbacService.possuiPermissaoDocenteNoCurso(autenticado.getId(), cursoId);

        if (!autorizado) {
            log.warn("Acesso negado à consulta docente - usuarioId={}, cursoId={}",
                    autenticado.getId(), cursoId);
            throw new BusinessException(
                    "Acesso negado: apenas docentes ou gestores vinculados ao curso ID "
                            + cursoId + " podem realizar esta consulta.");
        }
    }

    private Set<Long> obterCursosComPermissaoAdmin(Long usuarioId) {
        return scopedRbacService.obterCursosPermitidos(usuarioId).stream()
                .filter(cId -> scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<Long> obterCursosDocenteOuAdmin(Long usuarioId) {
        return scopedRbacService.obterCursosPermitidos(usuarioId).stream()
                .filter(cId -> scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cId)
                        || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Page<PerfilEstudante> paginarPorCursos(Set<Long> cursosPermitidos, Pageable pageable) {
        if (cursosPermitidos.size() == 1) {
            return perfilEstudanteRepository.findByCursoId(cursosPermitidos.iterator().next(), pageable);
        }

        List<PerfilEstudante> filtrados = perfilEstudanteRepository.findAll(pageable.getSort()).stream()
                .filter(perfil -> perfil.getCursoId() != null && cursosPermitidos.contains(perfil.getCursoId()))
                .toList();

        if (pageable.isUnpaged()) {
            return new PageImpl<>(filtrados, pageable, filtrados.size());
        }

        int inicio = (int) Math.min(pageable.getOffset(), filtrados.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtrados.size());
        return new PageImpl<>(filtrados.subList(inicio, fim), pageable, filtrados.size());
    }

    private TurmaBase buscarTurmaBaseExistente(Long turmaBaseId) {
        if (turmaBaseId == null) {
            throw new BusinessException("Turma base não encontrada para o ID: null");
        }
        return turmaBaseRepository.findById(turmaBaseId)
                .orElseThrow(() -> new BusinessException(
                        "Turma base não encontrada para o ID: " + turmaBaseId));
    }

    private void validarReferencias(PerfilEstudante perfil) {
        if (perfil.getUsuarioId() == null || !usuarioRepository.existsById(perfil.getUsuarioId())) {
            throw new BusinessException("Usuário não encontrado para o ID: " + perfil.getUsuarioId());
        }
        validarCursoExistente(perfil.getCursoId());
        if (perfil.getTurmaBaseId() != null) {
            TurmaBase turmaBase = buscarTurmaBaseExistente(perfil.getTurmaBaseId());
            if (!turmaBase.getCursoId().equals(perfil.getCursoId())) {
                throw new BusinessException(
                        "A turma base informada não pertence ao curso especificado para o estudante.");
            }
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o ID: " + cursoId);
        }
    }

    private void normalizarCampos(PerfilEstudante perfil) {
        if (perfil.getMatriculaSuap() != null) {
            perfil.setMatriculaSuap(perfil.getMatriculaSuap().trim().toUpperCase());
        }
        if (perfil.getSemestreIngresso() != null) {
            perfil.setSemestreIngresso(perfil.getSemestreIngresso().trim());
        }
        if (perfil.getCidadeResidencia() != null) {
            perfil.setCidadeResidencia(perfil.getCidadeResidencia().trim());
        }
        if (perfil.getMeioTransporte() != null) {
            String meio = perfil.getMeioTransporte().trim();
            perfil.setMeioTransporte(meio.isEmpty() ? null : meio);
        }
    }
}
