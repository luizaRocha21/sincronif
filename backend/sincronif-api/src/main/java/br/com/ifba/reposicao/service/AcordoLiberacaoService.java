package br.com.ifba.reposicao.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.client.WebPushPayload;
import br.com.ifba.client.WebPushWebClient;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusFluxoAprovacaoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.push.entity.AssinaturaPush;
import br.com.ifba.push.service.AssinaturaPushIService;
import br.com.ifba.reposicao.dto.AceitarAcordoLiberacaoRequestDto;
import br.com.ifba.reposicao.entity.AcordoLiberacao;
import br.com.ifba.reposicao.entity.SolicitacaoReposicao;
import br.com.ifba.reposicao.repository.AcordoLiberacaoRepository;
import br.com.ifba.reposicao.repository.SolicitacaoReposicaoRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService;
import br.com.ifba.sessaoaula.service.SessaoAulaIService;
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
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Implementação do serviço de {@link AcordoLiberacao} para opções nível {@code AMARELO}.
 * Ao aceitar o acordo via {@link #aceitarAcordo}, cria automaticamente a {@link SessaoAula}
 * com status {@code REPOSICAO}, vincula em {@code sessaoGeradaId} (no acordo e na solicitação
 * vinculada, quando houver), recalcula cascata RF12 e notifica via Web Push (sem PII)
 * docentes envolvidos, representante e estudantes matriculados (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class AcordoLiberacaoService implements AcordoLiberacaoIService {

    private static final String ENTIDADE_AUDITORIA = "AcordoLiberacao";
    private static final String TIPO_LIBERACAO_HORARIO = "LIBERACAO_HORARIO";

    private static final EnumSet<StatusFluxoAprovacaoEnum> STATUS_FINAIS = EnumSet.of(
            StatusFluxoAprovacaoEnum.APROVADA,
            StatusFluxoAprovacaoEnum.REJEITADA,
            StatusFluxoAprovacaoEnum.CANCELADA
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_JA_INATIVA = EnumSet.of(
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private final AcordoLiberacaoRepository acordoRepository;
    private final SolicitacaoReposicaoRepository solicitacaoRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final SessaoAulaIService sessaoAulaService;
    private final AlertaDeslocamentoIService alertaDeslocamentoService;
    private final CursoRepository cursoRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MatriculaRepository matriculaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ScopedRbacService scopedRbacService;
    private final AssinaturaPushIService assinaturaPushService;
    private final WebPushWebClient webPushWebClient;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    @Transactional(readOnly = true)
    public Page<AcordoLiberacao> findAll(Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        log.info("Listando acordos de liberação paginados: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return acordoRepository.findAll(pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<AcordoLiberacao> todos = acordoRepository.findAll(pageable.getSort());
        return filtrarEPaginarPorCursos(todos, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AcordoLiberacao> findByCursoId(Long cursoId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        validarCursoExistente(cursoId);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, cursoId);
        return acordoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AcordoLiberacao> findBySessaoAulaId(Long sessaoAulaId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return acordoRepository.findBySessaoAulaId(sessaoAulaId, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<AcordoLiberacao> lista = acordoRepository
                .findBySessaoAulaId(sessaoAulaId, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AcordoLiberacao> findBySolicitacaoReposicaoId(Long solicitacaoReposicaoId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return acordoRepository.findBySolicitacaoReposicaoId(solicitacaoReposicaoId, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<AcordoLiberacao> lista = acordoRepository
                .findBySolicitacaoReposicaoId(solicitacaoReposicaoId, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AcordoLiberacao> findByStatus(StatusFluxoAprovacaoEnum status, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return acordoRepository.findByStatus(status, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<AcordoLiberacao> lista = acordoRepository
                .findByStatus(status, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public AcordoLiberacao findById(Long id) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        AcordoLiberacao acordo = acordoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Acordo de liberação não encontrado para o id: " + id));
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, acordo.getCursoId());
        return acordo;
    }

    @Override
    @Transactional
    public AcordoLiberacao save(AcordoLiberacao acordo, Long usuarioAutenticadoId) {
        validarPermissaoGestaoOuDocente(usuarioAutenticadoId, acordo.getCursoId());
        normalizarCampos(acordo);
        validarIntegridade(acordo);

        acordo.setSessaoGeradaId(null);
        acordo.setStatus(StatusFluxoAprovacaoEnum.PENDENTE_TURMA);
        acordo.setAssinadoDocenteEm(null);
        acordo.setAssinadoRepresentanteEm(null);

        AcordoLiberacao salvo = acordoRepository.save(acordo);
        log.info("Acordo de liberação criado id={} cursoId={} sessaoAulaId={} solicitacaoId={} por usuarioId={}",
                salvo.getId(), salvo.getCursoId(), salvo.getSessaoAulaId(),
                salvo.getSolicitacaoReposicaoId(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                salvo.getCursoId(),
                null,
                AcaoAuditoriaEnum.CREATE,
                ENTIDADE_AUDITORIA,
                salvo.getId(),
                null
        );
        return salvo;
    }

    @Override
    @Transactional
    public void update(AcordoLiberacao acordo, Long usuarioAutenticadoId) {
        if (acordo.getId() == null) {
            throw new BusinessException(
                    "O identificador do acordo de liberação é obrigatório para atualização.");
        }
        AcordoLiberacao existente = findById(acordo.getId());
        validarPermissaoGestaoOuDocente(usuarioAutenticadoId, existente.getCursoId());
        if (acordo.getCursoId() != null && !acordo.getCursoId().equals(existente.getCursoId())) {
            validarPermissaoGestaoOuDocente(usuarioAutenticadoId, acordo.getCursoId());
        }

        if (STATUS_FINAIS.contains(existente.getStatus()) || existente.getSessaoGeradaId() != null) {
            throw new BusinessException(
                    "Não é possível alterar um acordo de liberação já finalizado ou com sessão gerada.");
        }
        if (acordo.getStatus() == StatusFluxoAprovacaoEnum.APROVADA) {
            throw new BusinessException(
                    "Utilize o endpoint POST /acordos-liberacao/{id}/aceitar para aceitar o acordo, gerar a sessão REPOSICAO e notificar os envolvidos.");
        }

        normalizarCampos(acordo);
        validarIntegridade(acordo);

        acordo.setSessaoGeradaId(existente.getSessaoGeradaId());
        acordo.setAssinadoDocenteEm(existente.getAssinadoDocenteEm());
        acordo.setAssinadoRepresentanteEm(existente.getAssinadoRepresentanteEm());
        acordo.setCriadoEm(existente.getCriadoEm());
        acordoRepository.save(acordo);

        log.info("Acordo de liberação atualizado id={} status={} por usuarioId={}",
                acordo.getId(), acordo.getStatus(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                acordo.getCursoId(),
                null,
                AcaoAuditoriaEnum.UPDATE,
                ENTIDADE_AUDITORIA,
                acordo.getId(),
                null
        );
    }

    @Override
    @Transactional
    public void delete(Long id, Long usuarioAutenticadoId) {
        AcordoLiberacao existente = findById(id);
        validarPermissaoGestaoOuDocente(usuarioAutenticadoId, existente.getCursoId());

        if (existente.getStatus() == StatusFluxoAprovacaoEnum.APROVADA
                || existente.getSessaoGeradaId() != null) {
            throw new BusinessException(
                    "Não é possível remover um acordo de liberação já aceito com sessão gerada.");
        }

        acordoRepository.delete(existente);
        log.info("Acordo de liberação removido id={} por usuarioId={}", id, usuarioAutenticadoId);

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

    /**
     * Aceita transacionalmente um acordo de liberação nível {@code AMARELO}, criando
     * automaticamente uma {@link SessaoAula} com status {@code REPOSICAO}, vinculando-a em
     * {@code sessaoGeradaId} (no acordo e na solicitação vinculada, quando presente),
     * atualizando a sessão cedida para {@code LIBERADA_ACORDO} quando aplicável e
     * notificando os envolvidos via {@link WebPushWebClient}.
     */
    @Override
    @Transactional
    public AceiteAcordoLiberacaoResultado aceitarAcordo(
            Long acordoId,
            AceitarAcordoLiberacaoRequestDto request,
            Long usuarioAutenticadoId) {
        AcordoLiberacao acordo = findById(acordoId);
        Usuario usuarioAutenticado = validarPermissaoAceite(usuarioAutenticadoId, acordo);

        if (acordo.getStatus() == StatusFluxoAprovacaoEnum.APROVADA
                || acordo.getSessaoGeradaId() != null) {
            throw new BusinessException(
                    "Este acordo de liberação já foi aceito e já possui sessão de reposição vinculada.");
        }
        if (acordo.getStatus() == StatusFluxoAprovacaoEnum.REJEITADA
                || acordo.getStatus() == StatusFluxoAprovacaoEnum.CANCELADA) {
            throw new BusinessException(
                    "Não é possível aceitar um acordo de liberação com status " + acordo.getStatus() + ".");
        }

        SessaoAula sessaoReferencia = sessaoAulaRepository
                .findByIdAndExcluidoEmIsNull(acordo.getSessaoAulaId())
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula de referência não encontrada para o id: "
                                + acordo.getSessaoAulaId()));

        SolicitacaoReposicao solicitacao = null;
        if (acordo.getSolicitacaoReposicaoId() != null) {
            solicitacao = solicitacaoRepository.findById(acordo.getSolicitacaoReposicaoId())
                    .orElseThrow(() -> new BusinessException(
                            "Solicitação de reposição vinculada não encontrada para o id: "
                                    + acordo.getSolicitacaoReposicaoId()));
            if (solicitacao.getClassificacaoSlot() != ClassificacaoSlotEnum.AMARELO) {
                throw new BusinessException(
                        "O aceite de acordo de liberação aplica-se exclusivamente a solicitações nível AMARELO.");
            }
            if (STATUS_FINAIS.contains(solicitacao.getStatus())
                    || solicitacao.getSessaoGeradaId() != null) {
                throw new BusinessException(
                        "A solicitação de reposição vinculada já foi finalizada ou já possui sessão gerada.");
            }
        }

        Long ofertaReposicaoId = solicitacao != null
                ? solicitacao.getOfertaDisciplinaId()
                : sessaoReferencia.getOfertaDisciplinaId();
        LocalDate dataReposicao = (solicitacao != null && solicitacao.getDataSugerida() != null)
                ? solicitacao.getDataSugerida()
                : acordo.getDataAcordo();
        Long faixaReposicaoId = resolverFaixaReposicaoId(acordo, solicitacao, sessaoReferencia);
        Long docenteEfetivoId = resolverDocenteEfetivoId(acordo, solicitacao);

        if (TIPO_LIBERACAO_HORARIO.equalsIgnoreCase(acordo.getTipoAcordo())
                && !STATUS_SESSAO_JA_INATIVA.contains(sessaoReferencia.getStatus())
                && (!sessaoReferencia.getOfertaDisciplinaId().equals(ofertaReposicaoId)
                        || !sessaoReferencia.getDataAula().equals(dataReposicao)
                        || !sessaoReferencia.getFaixaHorarioId().equals(faixaReposicaoId))) {
            sessaoReferencia.setStatus(StatusSessaoAulaEnum.LIBERADA_ACORDO);
            sessaoReferencia.setConfirmadaPeloDocente(Boolean.FALSE);
            sessaoReferencia.setMotivoAlteracao(
                    "Horário liberado mediante acordo de liberação #" + acordo.getId());
            sessaoAulaRepository.save(sessaoReferencia);
            alertaDeslocamentoService.recalcularCascataDoDia(sessaoReferencia.getDataAula());
        }

        SessaoAula novaSessao = montarSessaoReposicao(
                acordo,
                sessaoReferencia,
                ofertaReposicaoId,
                dataReposicao,
                faixaReposicaoId,
                docenteEfetivoId,
                request
        );
        SessaoAula sessaoGerada = sessaoAulaService.save(novaSessao);

        OffsetDateTime agora = OffsetDateTime.now();
        acordo.setSessaoGeradaId(sessaoGerada.getId());
        acordo.setStatus(StatusFluxoAprovacaoEnum.APROVADA);
        registrarAssinaturasAceite(acordo, usuarioAutenticado, agora);
        AcordoLiberacao acordoSalvo = acordoRepository.save(acordo);

        SolicitacaoReposicao solicitacaoSalva = null;
        if (solicitacao != null) {
            solicitacao.setSessaoGeradaId(sessaoGerada.getId());
            solicitacao.setStatus(StatusFluxoAprovacaoEnum.APROVADA);
            if (request != null && request.getParecerFinal() != null && !request.getParecerFinal().isBlank()) {
                solicitacao.setParecerFinal(request.getParecerFinal().trim());
            }
            if (usuarioAutenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                    || scopedRbacService.possuiPermissaoAdminCurso(
                            usuarioAutenticadoId, acordo.getCursoId())) {
                solicitacao.setCoordenadorAprovadorId(usuarioAutenticadoId);
            }
            solicitacaoSalva = solicitacaoRepository.save(solicitacao);
        }

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                acordoSalvo.getCursoId(),
                null,
                AcaoAuditoriaEnum.APROVACAO_FLUXO,
                ENTIDADE_AUDITORIA,
                acordoSalvo.getId(),
                null
        );

        Set<Long> usuariosEnvolvidosIds = coletarUsuariosEnvolvidos(
                acordoSalvo, solicitacaoSalva, sessaoReferencia, sessaoGerada);
        int totalPushEnviados = notificarEnvolvidos(acordoSalvo, sessaoGerada, usuariosEnvolvidosIds);

        log.info("Acordo de liberação id={} aceito por usuarioId={}: sessaoGeradaId={} (REPOSICAO), envolvidos={}, pushes={}",
                acordoSalvo.getId(), usuarioAutenticadoId, sessaoGerada.getId(),
                usuariosEnvolvidosIds.size(), totalPushEnviados);

        return new AceiteAcordoLiberacaoResultado(
                acordoSalvo,
                solicitacaoSalva,
                sessaoGerada,
                new ArrayList<>(usuariosEnvolvidosIds),
                totalPushEnviados
        );
    }

    private Long resolverFaixaReposicaoId(
            AcordoLiberacao acordo,
            SolicitacaoReposicao solicitacao,
            SessaoAula sessaoReferencia) {
        if (acordo.getFaixaHorarioReposicaoId() != null) {
            return acordo.getFaixaHorarioReposicaoId();
        }
        if (solicitacao != null && solicitacao.getFaixaHorarioSugeridaId() != null) {
            return solicitacao.getFaixaHorarioSugeridaId();
        }
        return sessaoReferencia.getFaixaHorarioId();
    }

    private Long resolverDocenteEfetivoId(AcordoLiberacao acordo, SolicitacaoReposicao solicitacao) {
        if (acordo.getDocenteReceptorId() != null) {
            return acordo.getDocenteReceptorId();
        }
        if (solicitacao != null && solicitacao.getDocenteSolicitanteId() != null) {
            return solicitacao.getDocenteSolicitanteId();
        }
        return acordo.getDocenteCedenteId();
    }

    private SessaoAula montarSessaoReposicao(
            AcordoLiberacao acordo,
            SessaoAula sessaoReferencia,
            Long ofertaReposicaoId,
            LocalDate dataReposicao,
            Long faixaReposicaoId,
            Long docenteEfetivoId,
            AceitarAcordoLiberacaoRequestDto request) {
        SessaoAula nova = new SessaoAula();
        nova.setCursoId(acordo.getCursoId());
        nova.setOfertaDisciplinaId(ofertaReposicaoId);
        nova.setHorarioOfertaId(null);
        nova.setFaixaHorarioId(faixaReposicaoId);
        nova.setDocenteEfetivoId(docenteEfetivoId);
        nova.setDataAula(dataReposicao);
        nova.setStatus(StatusSessaoAulaEnum.REPOSICAO);
        nova.setConfirmadaPeloDocente(Boolean.TRUE);

        String sala = (request != null && request.getSalaUtilizada() != null
                && !request.getSalaUtilizada().isBlank())
                ? request.getSalaUtilizada().trim()
                : sessaoReferencia.getSalaUtilizada();
        nova.setSalaUtilizada(sala);

        String conteudo = (request != null && request.getConteudoProgramatico() != null
                && !request.getConteudoProgramatico().isBlank())
                ? request.getConteudoProgramatico().trim()
                : "Reposição confirmada via acordo de liberação #" + acordo.getId();
        nova.setConteudoProgramatico(conteudo);

        String observacao = (request != null && request.getObservacaoEstudantes() != null
                && !request.getObservacaoEstudantes().isBlank())
                ? request.getObservacaoEstudantes().trim()
                : acordo.getAtividadeCompensatoria();
        nova.setObservacaoEstudantes(observacao);

        nova.setMotivoAlteracao(
                "Sessão de reposição gerada automaticamente pelo aceite do acordo #" + acordo.getId());
        return nova;
    }

    private void registrarAssinaturasAceite(
            AcordoLiberacao acordo, Usuario usuarioAutenticado, OffsetDateTime agora) {
        boolean ehGestor = usuarioAutenticado.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || scopedRbacService.possuiPermissaoAdminCurso(
                        usuarioAutenticado.getId(), acordo.getCursoId());

        Optional<PerfilDocente> docente = perfilDocenteRepository
                .findByUsuarioId(usuarioAutenticado.getId());
        Optional<PerfilEstudante> estudante = perfilEstudanteRepository
                .findByUsuarioId(usuarioAutenticado.getId());

        if (ehGestor || docente.isPresent()) {
            if (acordo.getAssinadoDocenteEm() == null) {
                acordo.setAssinadoDocenteEm(agora);
            }
        }
        if (ehGestor || estudante.isPresent()) {
            if (acordo.getAssinadoRepresentanteEm() == null) {
                acordo.setAssinadoRepresentanteEm(agora);
            }
        }
    }

    private Set<Long> coletarUsuariosEnvolvidos(
            AcordoLiberacao acordo,
            SolicitacaoReposicao solicitacao,
            SessaoAula sessaoReferencia,
            SessaoAula sessaoGerada) {
        Set<Long> usuarioIds = new LinkedHashSet<>();

        adicionarUsuarioDoDocente(usuarioIds, acordo.getDocenteCedenteId());
        adicionarUsuarioDoDocente(usuarioIds, acordo.getDocenteReceptorId());
        if (solicitacao != null) {
            adicionarUsuarioDoDocente(usuarioIds, solicitacao.getDocenteSolicitanteId());
            adicionarUsuarioDoEstudante(usuarioIds, solicitacao.getRepresentanteValidadorId());
        }
        adicionarUsuarioDoEstudante(usuarioIds, acordo.getRepresentanteTurmaId());

        Set<Long> ofertasImpactadas = new LinkedHashSet<>();
        ofertasImpactadas.add(sessaoGerada.getOfertaDisciplinaId());
        if (sessaoReferencia.getOfertaDisciplinaId() != null) {
            ofertasImpactadas.add(sessaoReferencia.getOfertaDisciplinaId());
        }

        List<Matricula> matriculasAtivas = matriculaRepository
                .findByOfertaDisciplinaIdInAndStatus(ofertasImpactadas, StatusMatriculaEnum.CURSANDO);
        Set<Long> perfisEstudantesIds = new LinkedHashSet<>();
        for (Matricula matricula : matriculasAtivas) {
            if (!Boolean.FALSE.equals(matricula.getNotificacaoPushAtiva())
                    && matricula.getPerfilEstudanteId() != null) {
                perfisEstudantesIds.add(matricula.getPerfilEstudanteId());
            }
        }

        if (!perfisEstudantesIds.isEmpty()) {
            for (PerfilEstudante perfil : perfilEstudanteRepository.findAllById(perfisEstudantesIds)) {
                if (perfil.getUsuarioId() != null) {
                    usuarioIds.add(perfil.getUsuarioId());
                }
            }
        }
        return usuarioIds;
    }

    private void adicionarUsuarioDoDocente(Set<Long> destino, Long perfilDocenteId) {
        if (perfilDocenteId == null) {
            return;
        }
        perfilDocenteRepository.findById(perfilDocenteId)
                .map(PerfilDocente::getUsuarioId)
                .ifPresent(destino::add);
    }

    private void adicionarUsuarioDoEstudante(Set<Long> destino, Long perfilEstudanteId) {
        if (perfilEstudanteId == null) {
            return;
        }
        perfilEstudanteRepository.findById(perfilEstudanteId)
                .map(PerfilEstudante::getUsuarioId)
                .ifPresent(destino::add);
    }

    private int notificarEnvolvidos(
            AcordoLiberacao acordo, SessaoAula sessaoGerada, Set<Long> usuarioIds) {
        if (usuarioIds.isEmpty()) {
            return 0;
        }

        // Payload estritamente sem PII estudantil (LGPD)
        WebPushPayload payload = new WebPushPayload(
                "Reposição confirmada por acordo",
                "Acordo de liberação aprovado: sessão de reposição agendada para "
                        + sessaoGerada.getDataAula() + ".",
                sessaoGerada.getId(),
                "reposicao-acordo-" + acordo.getId()
        );

        int enviados = 0;
        for (Long usuarioId : usuarioIds) {
            List<AssinaturaPush> assinaturas = assinaturaPushService.findAtivasByUsuarioId(usuarioId);
            for (AssinaturaPush assinatura : assinaturas) {
                if (webPushWebClient.enviarNotificacao(assinatura, payload)) {
                    assinaturaPushService.registrarEnvio(assinatura.getId());
                    enviados++;
                }
            }
        }
        return enviados;
    }

    private void normalizarCampos(AcordoLiberacao acordo) {
        if (acordo.getTipoAcordo() == null || acordo.getTipoAcordo().isBlank()) {
            acordo.setTipoAcordo(TIPO_LIBERACAO_HORARIO);
        } else {
            acordo.setTipoAcordo(acordo.getTipoAcordo().trim().toUpperCase());
        }
        if (acordo.getAtividadeCompensatoria() != null) {
            acordo.setAtividadeCompensatoria(acordo.getAtividadeCompensatoria().trim());
        }
    }

    private void validarIntegridade(AcordoLiberacao acordo) {
        validarCursoExistente(acordo.getCursoId());

        SessaoAula sessaoReferencia = sessaoAulaRepository
                .findByIdAndExcluidoEmIsNull(acordo.getSessaoAulaId())
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula de referência não encontrada para o id: "
                                + acordo.getSessaoAulaId()));
        if (!acordo.getCursoId().equals(sessaoReferencia.getCursoId())) {
            throw new BusinessException(
                    "A sessão de aula de referência não pertence ao curso informado no acordo.");
        }

        if (acordo.getDocenteCedenteId() == null
                || !perfilDocenteRepository.existsById(acordo.getDocenteCedenteId())) {
            throw new BusinessException(
                    "Docente cedente não encontrado para o id: " + acordo.getDocenteCedenteId());
        }
        if (acordo.getDocenteReceptorId() != null
                && !perfilDocenteRepository.existsById(acordo.getDocenteReceptorId())) {
            throw new BusinessException(
                    "Docente receptor não encontrado para o id: " + acordo.getDocenteReceptorId());
        }
        if (acordo.getRepresentanteTurmaId() != null
                && !perfilEstudanteRepository.existsById(acordo.getRepresentanteTurmaId())) {
            throw new BusinessException(
                    "Representante de turma não encontrado para o id: "
                            + acordo.getRepresentanteTurmaId());
        }
        if (acordo.getFaixaHorarioReposicaoId() != null
                && !faixaHorarioCampusRepository.existsById(acordo.getFaixaHorarioReposicaoId())) {
            throw new BusinessException(
                    "Faixa de horário de reposição não encontrada para o id: "
                            + acordo.getFaixaHorarioReposicaoId());
        }

        if (acordo.getSolicitacaoReposicaoId() != null) {
            SolicitacaoReposicao solicitacao = solicitacaoRepository
                    .findById(acordo.getSolicitacaoReposicaoId())
                    .orElseThrow(() -> new BusinessException(
                            "Solicitação de reposição não encontrada para o id: "
                                    + acordo.getSolicitacaoReposicaoId()));
            if (!acordo.getCursoId().equals(solicitacao.getCursoId())) {
                throw new BusinessException(
                        "A solicitação de reposição informada não pertence ao curso do acordo.");
            }
            if (solicitacao.getClassificacaoSlot() != ClassificacaoSlotEnum.AMARELO) {
                throw new BusinessException(
                        "Acordos de liberação só podem ser vinculados a solicitações nível AMARELO.");
            }
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
    }

    private void validarPermissaoGestaoOuDocente(Long usuarioId, Long cursoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)
                || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId)) {
            return;
        }
        throw new BusinessException(
                "Acesso negado: apenas docente vinculado ao curso, coordenador do curso ou SUPER_ADMIN pode gerenciar acordos de liberação.");
    }

    private Usuario validarPermissaoAceite(Long usuarioId, AcordoLiberacao acordo) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || scopedRbacService.possuiPermissaoAdminCurso(usuarioId, acordo.getCursoId())) {
            return usuario;
        }

        Optional<PerfilDocente> perfilDocente = perfilDocenteRepository.findByUsuarioId(usuarioId);
        if (perfilDocente.isPresent()
                && scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, acordo.getCursoId())) {
            Long docenteId = perfilDocente.get().getId();
            if (docenteId.equals(acordo.getDocenteCedenteId())
                    || docenteId.equals(acordo.getDocenteReceptorId())) {
                return usuario;
            }
        }

        Optional<PerfilEstudante> perfilEstudante = perfilEstudanteRepository.findByUsuarioId(usuarioId);
        if (perfilEstudante.isPresent()
                && scopedRbacService.possuiAcessoAoCurso(usuarioId, acordo.getCursoId())
                && perfilEstudante.get().getId().equals(acordo.getRepresentanteTurmaId())) {
            return usuario;
        }

        throw new BusinessException(
                "Acesso negado: apenas docente envolvido no acordo, representante de turma designado, coordenador do curso ou SUPER_ADMIN pode aceitar este acordo de liberação.");
    }

    private Page<AcordoLiberacao> filtrarEPaginarPorCursos(
            List<AcordoLiberacao> itens, Set<Long> cursosPermitidos, Pageable pageable) {
        if (itens == null || itens.isEmpty() || cursosPermitidos == null || cursosPermitidos.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        final Set<Long> cursosAutorizados = Set.copyOf(cursosPermitidos);
        List<AcordoLiberacao> filtrados = itens.stream()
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
