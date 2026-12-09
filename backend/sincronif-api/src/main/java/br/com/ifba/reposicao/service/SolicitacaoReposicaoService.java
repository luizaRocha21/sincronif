package br.com.ifba.reposicao.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.reposicao.entity.SolicitacaoReposicao;
import br.com.ifba.reposicao.repository.SolicitacaoReposicaoRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Implementação do serviço de {@link SolicitacaoReposicao} para opções nível {@code AMARELO},
 * com validação de integridade, RBAC escopado por curso e trilha de auditoria (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class SolicitacaoReposicaoService implements SolicitacaoReposicaoIService {

    private static final String ENTIDADE_AUDITORIA = "SolicitacaoReposicao";

    private static final EnumSet<StatusFluxoAprovacaoEnum> STATUS_FINAIS = EnumSet.of(
            StatusFluxoAprovacaoEnum.APROVADA,
            StatusFluxoAprovacaoEnum.REJEITADA,
            StatusFluxoAprovacaoEnum.CANCELADA
    );

    private final SolicitacaoReposicaoRepository solicitacaoRepository;
    private final CursoRepository cursoRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final UsuarioRepository usuarioRepository;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitacaoReposicao> findAll(Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        log.info("Listando solicitações de reposição paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return solicitacaoRepository.findAll(pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<SolicitacaoReposicao> todas = solicitacaoRepository.findAll(pageable.getSort());
        return filtrarEPaginarPorCursos(todas, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitacaoReposicao> findByCursoId(Long cursoId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        validarCursoExistente(cursoId);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, cursoId);
        return solicitacaoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitacaoReposicao> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        if (ofertaDisciplinaId == null) {
            throw new BusinessException("Oferta de disciplina não encontrada para o id: null");
        }
        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId));
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, oferta.getCursoId());
        return solicitacaoRepository.findByOfertaDisciplinaId(ofertaDisciplinaId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitacaoReposicao> findByDocenteSolicitanteId(Long docenteSolicitanteId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        if (docenteSolicitanteId == null || !perfilDocenteRepository.existsById(docenteSolicitanteId)) {
            throw new BusinessException(
                    "Docente solicitante não encontrado para o id: " + docenteSolicitanteId);
        }

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return solicitacaoRepository.findByDocenteSolicitanteId(docenteSolicitanteId, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<SolicitacaoReposicao> lista = solicitacaoRepository
                .findByDocenteSolicitanteId(docenteSolicitanteId, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitacaoReposicao> findByStatus(StatusFluxoAprovacaoEnum status, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return solicitacaoRepository.findByStatus(status, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<SolicitacaoReposicao> lista = solicitacaoRepository
                .findByStatus(status, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public SolicitacaoReposicao findById(Long id) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        SolicitacaoReposicao solicitacao = solicitacaoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Solicitação de reposição não encontrada para o id: " + id));
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, solicitacao.getCursoId());
        return solicitacao;
    }

    @Override
    @Transactional
    public SolicitacaoReposicao save(SolicitacaoReposicao solicitacao, Long usuarioAutenticadoId) {
        validarPermissaoDocenteOuGestor(
                usuarioAutenticadoId, solicitacao.getCursoId(), solicitacao.getDocenteSolicitanteId());
        normalizarCampos(solicitacao);
        validarNivelAmarelo(solicitacao);
        validarIntegridade(solicitacao);

        solicitacao.setSessaoGeradaId(null);
        solicitacao.setCoordenadorAprovadorId(null);
        solicitacao.setStatus(StatusFluxoAprovacaoEnum.PENDENTE_TURMA);
        solicitacao.setVotosFavoraveisTurma(0);
        solicitacao.setVotosContrariosTurma(0);
        solicitacao.setParecerFinal(null);

        SolicitacaoReposicao salva = solicitacaoRepository.save(solicitacao);
        log.info("Solicitação de reposição AMARELO criada id={} cursoId={} ofertaId={} data={} por usuarioId={}",
                salva.getId(), salva.getCursoId(), salva.getOfertaDisciplinaId(),
                salva.getDataSugerida(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                salva.getCursoId(),
                null,
                AcaoAuditoriaEnum.CREATE,
                ENTIDADE_AUDITORIA,
                salva.getId(),
                null
        );
        return salva;
    }

    @Override
    @Transactional
    public void update(SolicitacaoReposicao solicitacao, Long usuarioAutenticadoId) {
        if (solicitacao.getId() == null) {
            throw new BusinessException(
                    "O identificador da solicitação de reposição é obrigatório para atualização.");
        }
        SolicitacaoReposicao existente = findById(solicitacao.getId());
        validarPermissaoDocenteOuGestor(
                usuarioAutenticadoId, existente.getCursoId(), existente.getDocenteSolicitanteId());
        if (solicitacao.getCursoId() != null && !solicitacao.getCursoId().equals(existente.getCursoId())) {
            validarPermissaoDocenteOuGestor(
                    usuarioAutenticadoId, solicitacao.getCursoId(), solicitacao.getDocenteSolicitanteId());
        } else if (solicitacao.getDocenteSolicitanteId() != null
                && !solicitacao.getDocenteSolicitanteId().equals(existente.getDocenteSolicitanteId())) {
            validarPermissaoDocenteOuGestor(
                    usuarioAutenticadoId, existente.getCursoId(), solicitacao.getDocenteSolicitanteId());
        }

        if (STATUS_FINAIS.contains(existente.getStatus()) || existente.getSessaoGeradaId() != null) {
            throw new BusinessException(
                    "Não é possível alterar uma solicitação de reposição já finalizada ou com sessão gerada.");
        }
        if (solicitacao.getStatus() == StatusFluxoAprovacaoEnum.APROVADA) {
            throw new BusinessException(
                    "A aprovação de opção nível AMARELO com geração da sessão REPOSICAO deve ser concluída via POST /acordos-liberacao/{id}/aceitar.");
        }

        normalizarCampos(solicitacao);
        validarNivelAmarelo(solicitacao);
        validarIntegridade(solicitacao);

        solicitacao.setSessaoGeradaId(existente.getSessaoGeradaId());
        solicitacao.setCriadoEm(existente.getCriadoEm());
        solicitacaoRepository.save(solicitacao);

        log.info("Solicitação de reposição atualizada id={} status={} por usuarioId={}",
                solicitacao.getId(), solicitacao.getStatus(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                solicitacao.getCursoId(),
                null,
                AcaoAuditoriaEnum.UPDATE,
                ENTIDADE_AUDITORIA,
                solicitacao.getId(),
                null
        );
    }

    @Override
    @Transactional
    public void delete(Long id, Long usuarioAutenticadoId) {
        SolicitacaoReposicao existente = findById(id);
        validarPermissaoDocenteOuGestor(
                usuarioAutenticadoId, existente.getCursoId(), existente.getDocenteSolicitanteId());

        if (existente.getStatus() == StatusFluxoAprovacaoEnum.APROVADA
                || existente.getSessaoGeradaId() != null) {
            throw new BusinessException(
                    "Não é possível remover uma solicitação de reposição já aprovada com sessão gerada.");
        }

        solicitacaoRepository.delete(existente);
        log.info("Solicitação de reposição removida id={} por usuarioId={}", id, usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                existente.getCursoId(),
                null,
                AcaoAuditoriaEnum.SOFT_DELETE,
                ENTIDADE_AUDITORIA,
                id,
                null
        );
    }

    private void normalizarCampos(SolicitacaoReposicao solicitacao) {
        if (solicitacao.getClassificacaoSlot() == null) {
            solicitacao.setClassificacaoSlot(ClassificacaoSlotEnum.AMARELO);
        }
        if (solicitacao.getJustificativa() != null) {
            solicitacao.setJustificativa(solicitacao.getJustificativa().trim());
        }
        if (solicitacao.getParecerFinal() != null) {
            solicitacao.setParecerFinal(solicitacao.getParecerFinal().trim());
        }
        if (solicitacao.getVotosFavoraveisTurma() == null) {
            solicitacao.setVotosFavoraveisTurma(0);
        }
        if (solicitacao.getVotosContrariosTurma() == null) {
            solicitacao.setVotosContrariosTurma(0);
        }
    }

    private void validarNivelAmarelo(SolicitacaoReposicao solicitacao) {
        if (solicitacao.getClassificacaoSlot() != ClassificacaoSlotEnum.AMARELO) {
            throw new BusinessException(
                    "Solicitações formais de reposição com fluxo de acordo aplicam-se exclusivamente a opções nível AMARELO.");
        }
    }

    private void validarIntegridade(SolicitacaoReposicao solicitacao) {
        validarCursoExistente(solicitacao.getCursoId());

        if (solicitacao.getOfertaDisciplinaId() == null
                || !ofertaDisciplinaRepository.existsById(solicitacao.getOfertaDisciplinaId())) {
            throw new BusinessException(
                    "Oferta de disciplina não encontrada para o id: " + solicitacao.getOfertaDisciplinaId());
        }
        if (solicitacao.getDocenteSolicitanteId() == null
                || !perfilDocenteRepository.existsById(solicitacao.getDocenteSolicitanteId())) {
            throw new BusinessException(
                    "Docente solicitante não encontrado para o id: " + solicitacao.getDocenteSolicitanteId());
        }
        if (solicitacao.getFaixaHorarioSugeridaId() == null
                || !faixaHorarioCampusRepository.existsById(solicitacao.getFaixaHorarioSugeridaId())) {
            throw new BusinessException(
                    "Faixa de horário sugerida não encontrada para o id: "
                            + solicitacao.getFaixaHorarioSugeridaId());
        }
        if (solicitacao.getSessaoAulaPerdidaId() != null) {
            SessaoAula sessaoPerdida = sessaoAulaRepository
                    .findByIdAndExcluidoEmIsNull(solicitacao.getSessaoAulaPerdidaId())
                    .orElseThrow(() -> new BusinessException(
                            "Sessão de aula perdida não encontrada para o id: "
                                    + solicitacao.getSessaoAulaPerdidaId()));
            if (!solicitacao.getCursoId().equals(sessaoPerdida.getCursoId())) {
                throw new BusinessException(
                        "A sessão de aula perdida informada não pertence ao curso da solicitação.");
            }
        }
        if (solicitacao.getRepresentanteValidadorId() != null
                && !perfilEstudanteRepository.existsById(solicitacao.getRepresentanteValidadorId())) {
            throw new BusinessException(
                    "Representante validador não encontrado para o id: "
                            + solicitacao.getRepresentanteValidadorId());
        }
        if (solicitacao.getCoordenadorAprovadorId() != null
                && !usuarioRepository.existsById(solicitacao.getCoordenadorAprovadorId())) {
            throw new BusinessException(
                    "Coordenador aprovador não encontrado para o id: "
                            + solicitacao.getCoordenadorAprovadorId());
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
    }

    private void validarPermissaoDocenteOuGestor(
            Long usuarioId, Long cursoId, Long docenteSolicitanteId) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)) {
            return;
        }
        if (scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId)) {
            PerfilDocente docenteAutenticado = perfilDocenteRepository.findByUsuarioId(usuarioId)
                    .orElseThrow(() -> new BusinessException(
                            "Perfil docente não encontrado para o usuário autenticado."));
            if (docenteSolicitanteId != null
                    && !docenteAutenticado.getId().equals(docenteSolicitanteId)) {
                throw new BusinessException(
                        "Acesso negado: um docente só pode gerenciar solicitações de reposição em seu próprio nome.");
            }
            return;
        }
        throw new BusinessException(
                "Acesso negado: apenas docente vinculado ao curso, coordenador do curso ou SUPER_ADMIN pode gerenciar solicitações de reposição.");
    }

    private Page<SolicitacaoReposicao> filtrarEPaginarPorCursos(
            List<SolicitacaoReposicao> itens, Set<Long> cursosPermitidos, Pageable pageable) {
        if (itens == null || itens.isEmpty() || cursosPermitidos == null || cursosPermitidos.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        final Set<Long> cursosAutorizados = Set.copyOf(cursosPermitidos);
        List<SolicitacaoReposicao> filtrados = itens.stream()
                .filter(item -> item.getCursoId() != null && cursosAutorizados.contains(item.getCursoId()))
                .toList();

        if (pageable.isUnpaged()) {
            return new PageImpl<>(filtrados, pageable, filtrados.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), filtrados.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtrados.size());
        return new PageImpl<>(filtrados.subList(inicio, fim), pageable, filtrados.size());
    }

    private Usuario obterUsuarioAtivo(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException(
                        "Usuário autenticado não encontrado para o id: " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }
}
