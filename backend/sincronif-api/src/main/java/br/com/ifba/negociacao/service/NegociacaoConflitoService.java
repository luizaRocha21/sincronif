package br.com.ifba.negociacao.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.negociacao.dto.ConcluirNegociacaoRequestDto;
import br.com.ifba.negociacao.entity.MensagemNegociacao;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import br.com.ifba.negociacao.repository.MensagemNegociacaoRepository;
import br.com.ifba.negociacao.repository.NegociacaoConflitoRepository;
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
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Implementação do serviço de threads contextualizadas de {@link NegociacaoConflito}
 * e {@link MensagemNegociacao}, mantendo os eventos envolvidos em {@code EM_ALINHAMENTO}
 * durante o diálogo e concluindo a negociação de forma transacional atualizando os status
 * e eventuais novas datas dos eventos (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class NegociacaoConflitoService implements NegociacaoConflitoIService {

    private static final String ENTIDADE_AUDITORIA = "NegociacaoConflito";

    private static final EnumSet<StatusNegociacaoConflitoEnum> STATUS_ABERTOS = EnumSet.of(
            StatusNegociacaoConflitoEnum.ABERTA,
            StatusNegociacaoConflitoEnum.EM_DIALOGO,
            StatusNegociacaoConflitoEnum.ESCALADA_COORDENACAO
    );

    private static final EnumSet<StatusNegociacaoConflitoEnum> STATUS_FINAIS = EnumSet.of(
            StatusNegociacaoConflitoEnum.ACORDO_ESTABELECIDO,
            StatusNegociacaoConflitoEnum.RESOLVIDA,
            StatusNegociacaoConflitoEnum.ENCERRADA_SEM_ACORDO
    );

    private final NegociacaoConflitoRepository negociacaoRepository;
    private final MensagemNegociacaoRepository mensagemRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final CursoRepository cursoRepository;
    private final TurmaBaseRepository turmaBaseRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final UsuarioRepository usuarioRepository;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    @Transactional(readOnly = true)
    public Page<NegociacaoConflito> findAll(Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        log.info("Listando negociações de conflito paginadas: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return negociacaoRepository.findAll(pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<NegociacaoConflito> todas = negociacaoRepository.findAll(pageable.getSort());
        return filtrarEPaginarPorCursos(todas, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NegociacaoConflito> findByCursoId(Long cursoId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        validarCursoExistente(cursoId);
        validarAcessoLeituraCurso(usuarioAutenticadoId, cursoId);
        return negociacaoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NegociacaoConflito> findByEventoPrincipalId(Long eventoPrincipalId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return negociacaoRepository.findByEventoPrincipalId(eventoPrincipalId, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<NegociacaoConflito> lista = negociacaoRepository
                .findByEventoPrincipalId(eventoPrincipalId, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NegociacaoConflito> findByStatus(StatusNegociacaoConflitoEnum status, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return negociacaoRepository.findByStatus(status, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<NegociacaoConflito> lista = negociacaoRepository
                .findByStatus(status, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarPorCursos(lista, cursosPermitidos, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public NegociacaoConflito findById(Long id) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        NegociacaoConflito negociacao = negociacaoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Negociação de conflito não encontrada para o id: " + id));
        validarAcessoLeituraCurso(usuarioAutenticadoId, negociacao.getCursoId());
        return negociacao;
    }

    /**
     * Abre uma thread contextualizada de negociação para um evento em alinhamento,
     * colocando automaticamente o evento principal (e o conflitante, se informado)
     * em {@link StatusEventoAcademicoEnum#EM_ALINHAMENTO}.
     */
    @Override
    @Transactional
    public NegociacaoConflito save(NegociacaoConflito negociacao, Long usuarioAutenticadoId) {
        validarParticipacaoCurso(usuarioAutenticadoId, negociacao.getCursoId(), true);
        normalizarNegociacao(negociacao);
        validarIntegridadeNegociacao(negociacao);

        EventoAcademico eventoPrincipal = eventoAcademicoRepository
                .findByIdAndExcluidoEmIsNull(negociacao.getEventoPrincipalId())
                .orElseThrow(() -> new BusinessException(
                        "Evento principal não encontrado para o id: " + negociacao.getEventoPrincipalId()));

        if (eventoPrincipal.getStatus() == StatusEventoAcademicoEnum.CANCELADO) {
            throw new BusinessException(
                    "Não é possível abrir negociação para um evento com status CANCELADO.");
        }
        if (eventoPrincipal.getCursoId() != null
                && !eventoPrincipal.getCursoId().equals(negociacao.getCursoId())) {
            throw new BusinessException("O evento principal informado não pertence ao curso da negociação.");
        }

        if (negociacaoRepository.existsByEventoPrincipalIdAndStatusIn(
                eventoPrincipal.getId(), STATUS_ABERTOS)) {
            throw new BusinessException(
                    "Já existe uma thread de negociação aberta para o evento principal id: "
                            + eventoPrincipal.getId());
        }

        // Garante transição contextualizada do evento principal para EM_ALINHAMENTO
        if (eventoPrincipal.getStatus() != StatusEventoAcademicoEnum.EM_ALINHAMENTO) {
            eventoPrincipal.setStatus(StatusEventoAcademicoEnum.EM_ALINHAMENTO);
        }
        eventoPrincipal.setPossuiConflitoDetectado(Boolean.TRUE);
        eventoAcademicoRepository.save(eventoPrincipal);

        if (negociacao.getEventoConflitanteId() != null) {
            if (negociacao.getEventoConflitanteId().equals(eventoPrincipal.getId())) {
                throw new BusinessException(
                        "O evento conflitante não pode ser o mesmo que o evento principal.");
            }
            EventoAcademico eventoConflitante = eventoAcademicoRepository
                    .findByIdAndExcluidoEmIsNull(negociacao.getEventoConflitanteId())
                    .orElseThrow(() -> new BusinessException(
                            "Evento conflitante não encontrado para o id: "
                                    + negociacao.getEventoConflitanteId()));
            validarParticipacaoCurso(usuarioAutenticadoId, eventoConflitante.getCursoId(), true);
            if (eventoConflitante.getStatus() != StatusEventoAcademicoEnum.CANCELADO) {
                eventoConflitante.setStatus(StatusEventoAcademicoEnum.EM_ALINHAMENTO);
                eventoConflitante.setPossuiConflitoDetectado(Boolean.TRUE);
                eventoAcademicoRepository.save(eventoConflitante);
            }
        }

        negociacao.setIniciadaPorUsuarioId(usuarioAutenticadoId);
        negociacao.setStatus(StatusNegociacaoConflitoEnum.ABERTA);
        negociacao.setResolvidaEm(null);

        NegociacaoConflito salva = negociacaoRepository.save(negociacao);
        log.info("Thread de negociação aberta id={} eventoPrincipalId={} eventoConflitanteId={} autorId={}",
                salva.getId(), salva.getEventoPrincipalId(),
                salva.getEventoConflitanteId(), usuarioAutenticadoId);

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
    public void update(NegociacaoConflito negociacao, Long usuarioAutenticadoId) {
        if (negociacao.getId() == null) {
            throw new BusinessException(
                    "O identificador da negociação de conflito é obrigatório para atualização.");
        }
        NegociacaoConflito existente = findById(negociacao.getId());
        validarPermissaoConclusaoOuGestao(usuarioAutenticadoId, existente.getCursoId());
        if (negociacao.getCursoId() != null && !negociacao.getCursoId().equals(existente.getCursoId())) {
            validarPermissaoConclusaoOuGestao(usuarioAutenticadoId, negociacao.getCursoId());
        }

        if (STATUS_FINAIS.contains(existente.getStatus())) {
            throw new BusinessException(
                    "Não é possível alterar uma negociação de conflito já concluída.");
        }
        if (STATUS_FINAIS.contains(negociacao.getStatus())) {
            throw new BusinessException(
                    "Utilize o endpoint POST /negociacoes-conflito/{id}/concluir para encerrar transacionalmente a negociação.");
        }

        normalizarNegociacao(negociacao);
        validarIntegridadeNegociacao(negociacao);

        negociacao.setIniciadaPorUsuarioId(existente.getIniciadaPorUsuarioId());
        negociacao.setCriadoEm(existente.getCriadoEm());
        negociacao.setResolvidaEm(existente.getResolvidaEm());
        negociacaoRepository.save(negociacao);

        log.info("Negociação de conflito atualizada id={} status={} por usuarioId={}",
                negociacao.getId(), negociacao.getStatus(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                negociacao.getCursoId(),
                null,
                AcaoAuditoriaEnum.UPDATE,
                ENTIDADE_AUDITORIA,
                negociacao.getId(),
                null
        );
    }

    @Override
    @Transactional
    public void delete(Long id, Long usuarioAutenticadoId) {
        NegociacaoConflito existente = findById(id);
        validarPermissaoConclusaoOuGestao(usuarioAutenticadoId, existente.getCursoId());
        negociacaoRepository.delete(existente);
        log.info("Negociação de conflito removida id={} por usuarioId={}", id, usuarioAutenticadoId);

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

    @Override
    @Transactional(readOnly = true)
    public Page<MensagemNegociacao> listarMensagens(
            Long negociacaoId, Pageable pageable, Long usuarioAutenticadoId) {
        NegociacaoConflito negociacao = findById(negociacaoId);
        validarAcessoLeituraCurso(usuarioAutenticadoId, negociacao.getCursoId());
        return mensagemRepository.findByNegociacaoConflitoIdOrderByCriadoEmAsc(negociacaoId, pageable);
    }

    @Override
    @Transactional
    public MensagemNegociacao adicionarMensagem(
            Long negociacaoId, MensagemNegociacao mensagem, Long usuarioAutenticadoId) {
        NegociacaoConflito negociacao = findById(negociacaoId);
        if (!STATUS_ABERTOS.contains(negociacao.getStatus())) {
            throw new BusinessException(
                    "Não é possível enviar mensagens em uma negociação já concluída (status: "
                            + negociacao.getStatus() + ").");
        }
        validarParticipacaoCurso(usuarioAutenticadoId, negociacao.getCursoId(), false);

        if (mensagem.getConteudo() == null || mensagem.getConteudo().isBlank()) {
            throw new BusinessException("O conteúdo da mensagem de negociação é obrigatório.");
        }

        mensagem.setNegociacaoConflitoId(negociacaoId);
        mensagem.setAutorUsuarioId(usuarioAutenticadoId);
        mensagem.setConteudo(mensagem.getConteudo().trim());
        if (mensagem.getEhPropostaOficial() == null) {
            mensagem.setEhPropostaOficial(Boolean.FALSE);
        }

        MensagemNegociacao salva = mensagemRepository.save(mensagem);

        boolean alterouNegociacao = false;
        if (negociacao.getStatus() == StatusNegociacaoConflitoEnum.ABERTA) {
            negociacao.setStatus(StatusNegociacaoConflitoEnum.EM_DIALOGO);
            alterouNegociacao = true;
        }
        if (Boolean.TRUE.equals(salva.getEhPropostaOficial())
                && salva.getDataPropostaAlternativa() != null) {
            negociacao.setNovaDataProposta(salva.getDataPropostaAlternativa());
            alterouNegociacao = true;
        }
        if (alterouNegociacao) {
            negociacaoRepository.save(negociacao);
        }

        log.info("Mensagem id={} adicionada à negociação id={} por usuarioId={} oficial={}",
                salva.getId(), negociacaoId, usuarioAutenticadoId, salva.getEhPropostaOficial());
        return salva;
    }

    /**
     * Conclui transacionalmente a thread de negociação, atualizando atomicamente o status
     * (e eventual nova data/faixa em caso de {@code REMARCADO}) do evento principal e do
     * evento conflitante, registrando parecer oficial de encerramento e auditoria.
     */
    @Override
    @Transactional
    public ConclusaoNegociacaoResultado concluir(
            Long negociacaoId, ConcluirNegociacaoRequestDto request, Long usuarioAutenticadoId) {
        NegociacaoConflito negociacao = findById(negociacaoId);
        validarPermissaoConclusaoOuGestao(usuarioAutenticadoId, negociacao.getCursoId());

        if (!STATUS_ABERTOS.contains(negociacao.getStatus())) {
            throw new BusinessException(
                    "Esta negociação de conflito já foi concluída anteriormente (status: "
                            + negociacao.getStatus() + ").");
        }
        if (request.getStatusFinalNegociacao() == null
                || !STATUS_FINAIS.contains(request.getStatusFinalNegociacao())) {
            throw new BusinessException(
                    "Status final inválido. Valores permitidos: ACORDO_ESTABELECIDO, RESOLVIDA ou ENCERRADA_SEM_ACORDO.");
        }
        if (request.getStatusEventoPrincipal() == null
                || request.getStatusEventoPrincipal() == StatusEventoAcademicoEnum.EM_ALINHAMENTO) {
            throw new BusinessException(
                    "Ao concluir a negociação, o evento principal deve sair do status EM_ALINHAMENTO (ex.: CONFIRMADO, REMARCADO ou CANCELADO).");
        }

        EventoAcademico eventoPrincipal = eventoAcademicoRepository
                .findByIdAndExcluidoEmIsNull(negociacao.getEventoPrincipalId())
                .orElseThrow(() -> new BusinessException(
                        "Evento principal não encontrado para o id: " + negociacao.getEventoPrincipalId()));

        boolean conflitoResolvido =
                request.getStatusFinalNegociacao() != StatusNegociacaoConflitoEnum.ENCERRADA_SEM_ACORDO;

        aplicarAtualizacaoEvento(
                eventoPrincipal,
                request.getStatusEventoPrincipal(),
                request.getNovaDataEventoPrincipal() != null
                        ? request.getNovaDataEventoPrincipal()
                        : negociacao.getNovaDataProposta(),
                request.getNovaFaixaHorarioEventoPrincipalId(),
                conflitoResolvido
        );
        EventoAcademico principalSalvo = eventoAcademicoRepository.save(eventoPrincipal);

        EventoAcademico conflitanteSalvo = null;
        if (negociacao.getEventoConflitanteId() != null) {
            EventoAcademico eventoConflitante = eventoAcademicoRepository
                    .findByIdAndExcluidoEmIsNull(negociacao.getEventoConflitanteId())
                    .orElseThrow(() -> new BusinessException(
                            "Evento conflitante não encontrado para o id: "
                                    + negociacao.getEventoConflitanteId()));

            StatusEventoAcademicoEnum novoStatusConflitante = request.getStatusEventoConflitante() != null
                    ? request.getStatusEventoConflitante()
                    : (eventoConflitante.getStatus() == StatusEventoAcademicoEnum.EM_ALINHAMENTO
                            ? StatusEventoAcademicoEnum.CONFIRMADO
                            : eventoConflitante.getStatus());

            if (novoStatusConflitante == StatusEventoAcademicoEnum.EM_ALINHAMENTO) {
                throw new BusinessException(
                        "O evento conflitante não pode permanecer em EM_ALINHAMENTO após conclusão da negociação.");
            }

            aplicarAtualizacaoEvento(
                    eventoConflitante,
                    novoStatusConflitante,
                    request.getNovaDataEventoConflitante(),
                    request.getNovaFaixaHorarioEventoConflitanteId(),
                    conflitoResolvido
            );
            conflitanteSalvo = eventoAcademicoRepository.save(eventoConflitante);
        }

        negociacao.setStatus(request.getStatusFinalNegociacao());
        negociacao.setMediadorUsuarioId(usuarioAutenticadoId);
        negociacao.setResolvidaEm(OffsetDateTime.now());
        if (request.getNovaDataEventoPrincipal() != null) {
            negociacao.setNovaDataProposta(request.getNovaDataEventoPrincipal());
        }
        NegociacaoConflito negociacaoSalva = negociacaoRepository.save(negociacao);

        MensagemNegociacao mensagemEncerramento = null;
        if (request.getParecerConclusao() != null && !request.getParecerConclusao().isBlank()) {
            MensagemNegociacao msg = new MensagemNegociacao();
            msg.setNegociacaoConflitoId(negociacaoSalva.getId());
            msg.setAutorUsuarioId(usuarioAutenticadoId);
            msg.setConteudo(request.getParecerConclusao().trim());
            msg.setDataPropostaAlternativa(request.getNovaDataEventoPrincipal());
            msg.setEhPropostaOficial(Boolean.TRUE);
            mensagemEncerramento = mensagemRepository.save(msg);
        }

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                negociacaoSalva.getCursoId(),
                null,
                conflitoResolvido ? AcaoAuditoriaEnum.APROVACAO_FLUXO : AcaoAuditoriaEnum.REJEICAO_FLUXO,
                ENTIDADE_AUDITORIA,
                negociacaoSalva.getId(),
                null
        );

        log.info("Negociação id={} concluída transacionalmente com status={} eventoPrincipal={}({}) por usuarioId={}",
                negociacaoSalva.getId(),
                negociacaoSalva.getStatus(),
                principalSalvo.getId(),
                principalSalvo.getStatus(),
                usuarioAutenticadoId);

        return new ConclusaoNegociacaoResultado(
                negociacaoSalva,
                principalSalvo,
                conflitanteSalvo,
                mensagemEncerramento
        );
    }

    private void aplicarAtualizacaoEvento(
            EventoAcademico evento,
            StatusEventoAcademicoEnum novoStatus,
            LocalDate novaData,
            Long novaFaixaHorarioId,
            boolean conflitoResolvido) {
        if (novoStatus == StatusEventoAcademicoEnum.REMARCADO) {
            if (novaData == null) {
                throw new BusinessException(
                        "A nova data é obrigatória ao atualizar o evento id=" + evento.getId()
                                + " para o status REMARCADO.");
            }
            evento.setDataEvento(novaData);
        } else if (novaData != null) {
            evento.setDataEvento(novaData);
        }

        if (novaFaixaHorarioId != null) {
            if (!faixaHorarioCampusRepository.existsById(novaFaixaHorarioId)) {
                throw new BusinessException(
                        "Faixa de horário não encontrada para o id: " + novaFaixaHorarioId);
            }
            evento.setFaixaHorarioId(novaFaixaHorarioId);
        }

        evento.setStatus(novoStatus);
        evento.setPossuiConflitoDetectado(!conflitoResolvido);
    }

    private void normalizarNegociacao(NegociacaoConflito negociacao) {
        if (negociacao.getMotivoConflito() != null) {
            negociacao.setMotivoConflito(negociacao.getMotivoConflito().trim());
        }
    }

    private void validarIntegridadeNegociacao(NegociacaoConflito negociacao) {
        validarCursoExistente(negociacao.getCursoId());
        if (negociacao.getTurmaBaseId() != null
                && !turmaBaseRepository.existsById(negociacao.getTurmaBaseId())) {
            throw new BusinessException(
                    "Turma base não encontrada para o id: " + negociacao.getTurmaBaseId());
        }
        if (negociacao.getMediadorUsuarioId() != null
                && !usuarioRepository.existsById(negociacao.getMediadorUsuarioId())) {
            throw new BusinessException(
                    "Usuário mediador não encontrado para o id: " + negociacao.getMediadorUsuarioId());
        }
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
    }

    private void validarAcessoLeituraCurso(Long usuarioId, Long cursoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        if (!scopedRbacService.possuiAcessoAoCurso(usuarioId, cursoId)) {
            throw new BusinessException(
                    "Acesso negado: usuário não possui vínculo com o curso ID: " + cursoId);
        }
    }

    private void validarParticipacaoCurso(Long usuarioId, Long cursoId, boolean aberturaThread) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        boolean autorizado = scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)
                || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId)
                || scopedRbacService.possuiMandatoDaVigente(usuarioId, cursoId)
                || (usuario.getPapelPrincipal() == PapelUsuarioEnum.REPRESENTANTE_TURMA
                        && scopedRbacService.possuiAcessoAoCurso(usuarioId, cursoId));
        if (!autorizado) {
            throw new BusinessException(aberturaThread
                    ? "Acesso negado: apenas docente, coordenador, representante de turma, mandato DA vigente ou SUPER_ADMIN pode abrir negociação de conflito."
                    : "Acesso negado: apenas participantes autorizados do curso podem enviar mensagens nesta negociação.");
        }
    }

    private void validarPermissaoConclusaoOuGestao(Long usuarioId, Long cursoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        boolean autorizado = scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)
                || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId);
        if (!autorizado) {
            throw new BusinessException(
                    "Acesso negado: apenas docente vinculado ao curso, coordenador do curso ou SUPER_ADMIN pode concluir ou gerenciar esta negociação.");
        }
    }

    private Page<NegociacaoConflito> filtrarEPaginarPorCursos(
            List<NegociacaoConflito> itens, Set<Long> cursosPermitidos, Pageable pageable) {
        if (itens == null || itens.isEmpty() || cursosPermitidos == null || cursosPermitidos.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        final Set<Long> cursosAutorizados = Set.copyOf(cursosPermitidos);
        List<NegociacaoConflito> filtrados = itens.stream()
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
