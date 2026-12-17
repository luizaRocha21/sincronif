package br.com.ifba.negociacao.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.PerfilDocenteService;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusNegociacaoConflitoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.negociacao.dto.AbrirMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoGetResponseDto;
import br.com.ifba.negociacao.dto.MensagemNegociacaoPostRequestDto;
import br.com.ifba.negociacao.dto.NegociacaoConflitoGetResponseDto;
import br.com.ifba.negociacao.dto.ResponderMediacaoDocenteRequestDto;
import br.com.ifba.negociacao.entity.MensagemNegociacao;
import br.com.ifba.negociacao.entity.NegociacaoConflito;
import br.com.ifba.negociacao.repository.MensagemNegociacaoRepository;
import br.com.ifba.negociacao.repository.NegociacaoConflitoRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Implementação do fluxo completo de Mediação Professor → Professor reutilizando as tabelas
 * existentes {@code negociacoes_conflito} e {@code mensagens_negociacao} sem alteração de schema.
 * <p>
 * Garante validação estrita de participantes via JWT, enriquecimento com nomes reais da tabela
 * {@code usuarios}, cálculo de alunos em comum entre disciplinas e atualização automática do
 * {@link EventoAcademico} quando o acordo é aceito.
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class MediacaoDocenteService implements MediacaoDocenteIService {

    public static final String TIPO_REMARCAR_PROVA = "REMARCAR_PROVA";
    public static final String TIPO_EXTENSAO_HORARIO = "EXTENSAO_HORARIO";
    public static final String TIPO_CONFLITO_MESMO_DIA = "CONFLITO_MESMO_DIA";
    public static final String TIPO_ACORDO_LIBERACAO = "ACORDO_LIBERACAO";

    private static final Set<String> TIPOS_SOLICITACAO_VALIDOS = Set.of(
            TIPO_REMARCAR_PROVA,
            TIPO_EXTENSAO_HORARIO,
            TIPO_CONFLITO_MESMO_DIA,
            TIPO_ACORDO_LIBERACAO
    );

    private static final EnumSet<StatusNegociacaoConflitoEnum> STATUS_ABERTOS = EnumSet.of(
            StatusNegociacaoConflitoEnum.ABERTA,
            StatusNegociacaoConflitoEnum.EM_DIALOGO,
            StatusNegociacaoConflitoEnum.ESCALADA_COORDENACAO
    );

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");
    private static final String ENTIDADE_AUDITORIA = "NegociacaoConflito";
    private static final Pattern PADRAO_META = Pattern.compile("\\s*\\[META:([^\\]]+)\\]\\s*$");
    private static final Pattern PADRAO_FAIXA_MSG = Pattern.compile("\\s*\\[FAIXA:(\\d+)\\]\\s*$");

    private final NegociacaoConflitoRepository negociacaoRepository;
    private final MensagemNegociacaoRepository mensagemRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final UsuarioRepository usuarioRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final MatriculaRepository matriculaRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;

    // ==================== 1. Abrir Mediação Professor → Professor ====================

    @Override
    @Transactional
    public NegociacaoConflitoGetResponseDto abrirMediacao(
            AbrirMediacaoDocenteRequestDto dto, Long usuarioAutenticadoId) {
        if (dto == null) {
            throw new BusinessException("Os dados da solicitação de mediação são obrigatórios.");
        }
        Usuario usuarioSolicitante = obterUsuarioAtivo(usuarioAutenticadoId);
        PerfilDocente docenteSolicitante = resolverDocenteAtivo(usuarioAutenticadoId);

        PerfilDocente docenteDestinatario = resolverDocenteDestinatario(dto);
        if (docenteSolicitante.getId().equals(docenteDestinatario.getId())
                || usuarioSolicitante.getId().equals(docenteDestinatario.getUsuarioId())) {
            throw new BusinessException("Não é possível abrir uma mediação tendo você mesmo como destinatário.");
        }

        // Validar oferta do solicitante se informada
        OfertaDisciplina ofertaSolicitante = null;
        if (dto.getOfertaSolicitanteId() != null) {
            ofertaSolicitante = ofertaDisciplinaRepository.findById(dto.getOfertaSolicitanteId())
                    .orElseThrow(() -> new BusinessException(
                            "Oferta do docente solicitante não encontrada para o id: "
                                    + dto.getOfertaSolicitanteId()));
            boolean pertenceSolicitante = docenteSolicitante.getId().equals(ofertaSolicitante.getDocenteResponsavelId())
                    || docenteSolicitante.getId().equals(ofertaSolicitante.getDocenteApoioId());
            if (!pertenceSolicitante) {
                throw new BusinessException(
                        "Acesso negado: a oferta informada não pertence ao docente solicitante.");
            }
        }

        // Resolver eventoPrincipal e eventoConflitante (tabela exige evento_principal_id NOT NULL)
        EventoAcademico eventoPrincipal = resolverEventoPrincipalParaAbertura(dto, ofertaSolicitante);
        if (eventoPrincipal.getStatus() == StatusEventoAcademicoEnum.CANCELADO) {
            throw new BusinessException("Não é possível abrir mediação para um evento cancelado.");
        }

        EventoAcademico eventoConflitante = null;
        if (dto.getEventoOrigemId() != null && dto.getEventoConflitanteId() != null) {
            if (dto.getEventoOrigemId().equals(dto.getEventoConflitanteId())) {
                throw new BusinessException(
                        "O evento conflitante não pode ser o mesmo que o evento de origem.");
            }
            eventoConflitante = eventoAcademicoRepository
                    .findByIdAndExcluidoEmIsNull(dto.getEventoConflitanteId())
                    .orElseThrow(() -> new BusinessException(
                            "Evento conflitante não encontrado para o id: " + dto.getEventoConflitanteId()));
        }

        if (dto.getFaixaHorarioPropostaId() != null
                && !faixaHorarioCampusRepository.existsById(dto.getFaixaHorarioPropostaId())) {
            throw new BusinessException(
                    "Faixa de horário proposta não encontrada para o id: " + dto.getFaixaHorarioPropostaId());
        }

        Long cursoId = resolverCursoIdMediacao(eventoPrincipal, ofertaSolicitante, eventoConflitante);
        if (cursoId == null) {
            throw new BusinessException(
                    "Não foi possível determinar o curso vinculado à mediação. Informe uma oferta ou evento de curso.");
        }

        String tipoSolicitacao = normalizarTipoSolicitacao(
                dto.getTipoSolicitacao(), dto.getDataProposta(), dto.getMinutosExtensaoProposto());
        String mensagemLimpa = dto.getMensagemInicial().trim();
        Integer extMin = dto.getMinutosExtensaoProposto() != null
                ? Math.max(0, dto.getMinutosExtensaoProposto())
                : null;

        MetadadosMediacao meta = new MetadadosMediacao(
                tipoSolicitacao,
                dto.getFaixaHorarioPropostaId(),
                ofertaSolicitante != null ? ofertaSolicitante.getId() : eventoPrincipal.getOfertaDisciplinaId(),
                extMin,
                docenteDestinatario.getId()
        );

        // Colocar eventoPrincipal em EM_ALINHAMENTO (e marcar conflito detectado)
        eventoPrincipal.setStatus(StatusEventoAcademicoEnum.EM_ALINHAMENTO);
        eventoPrincipal.setPossuiConflitoDetectado(Boolean.TRUE);
        eventoAcademicoRepository.save(eventoPrincipal);

        if (eventoConflitante != null && eventoConflitante.getStatus() != StatusEventoAcademicoEnum.CANCELADO) {
            eventoConflitante.setPossuiConflitoDetectado(Boolean.TRUE);
            eventoAcademicoRepository.save(eventoConflitante);
        }

        NegociacaoConflito negociacao = new NegociacaoConflito();
        negociacao.setCursoId(cursoId);
        negociacao.setTurmaBaseId(eventoPrincipal.getTurmaBaseId() != null
                ? eventoPrincipal.getTurmaBaseId()
                : (ofertaSolicitante != null ? ofertaSolicitante.getTurmaBaseId() : null));
        negociacao.setEventoPrincipalId(eventoPrincipal.getId());
        negociacao.setEventoConflitanteId(eventoConflitante != null ? eventoConflitante.getId() : null);
        negociacao.setIniciadaPorUsuarioId(usuarioSolicitante.getId());
        negociacao.setMediadorUsuarioId(docenteDestinatario.getUsuarioId());
        negociacao.setDataConflito(eventoPrincipal.getDataEvento() != null
                ? eventoPrincipal.getDataEvento()
                : LocalDate.now(ZONA_BAHIA));
        negociacao.setNovaDataProposta(dto.getDataProposta());
        negociacao.setMotivoConflito(comporMotivoComMeta(mensagemLimpa, meta));
        negociacao.setStatus(StatusNegociacaoConflitoEnum.ABERTA);
        negociacao.setResolvidaEm(null);

        NegociacaoConflito salva = negociacaoRepository.save(negociacao);

        // Registrar mensagem inicial na thread
        MensagemNegociacao msgInicial = new MensagemNegociacao();
        msgInicial.setNegociacaoConflitoId(salva.getId());
        msgInicial.setAutorUsuarioId(usuarioSolicitante.getId());
        msgInicial.setConteudo(comporConteudoMensagemComFaixa(mensagemLimpa, dto.getFaixaHorarioPropostaId()));
        msgInicial.setDataPropostaAlternativa(dto.getDataProposta());
        msgInicial.setEhPropostaOficial(dto.getDataProposta() != null || dto.getFaixaHorarioPropostaId() != null);
        mensagemRepository.save(msgInicial);

        log.info("Mediação docente aberta id={} solicitanteUsuarioId={} destinatarioUsuarioId={} tipo={}",
                salva.getId(), usuarioSolicitante.getId(), docenteDestinatario.getUsuarioId(), tipoSolicitacao);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                salva.getCursoId(),
                null,
                AcaoAuditoriaEnum.CREATE,
                ENTIDADE_AUDITORIA,
                salva.getId(),
                null
        );

        return enriquecerNegociacoes(List.of(salva), usuarioAutenticadoId).get(0);
    }

    // ==================== 2. Listagem Enriquecida ====================

    @Override
    @Transactional(readOnly = true)
    public List<NegociacaoConflitoGetResponseDto> listarMinhasMediacoes(
            Long usuarioAutenticadoId, String statusFiltro) {
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        StatusNegociacaoConflitoEnum statusEnum = parseStatusFiltro(statusFiltro);

        List<NegociacaoConflito> negociacoes;
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            negociacoes = negociacaoRepository.findAll();
        } else if (usuario.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO) {
            Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
            negociacoes = negociacaoRepository.findAll().stream()
                    .filter(n -> n.getCursoId() != null && cursosPermitidos.contains(n.getCursoId()))
                    .toList();
        } else {
            // DOCENTE (ou outros participantes): todas onde é solicitante OU destinatário
            Map<Long, NegociacaoConflito> unicas = new LinkedHashMap<>();
            List<NegociacaoConflito> diretas = negociacaoRepository
                    .findByIniciadaPorUsuarioIdOrMediadorUsuarioIdOrderByAtualizadoEmDesc(
                            usuarioAutenticadoId, usuarioAutenticadoId);
            if (diretas != null) {
                for (NegociacaoConflito n : diretas) {
                    if (n.getId() != null) {
                        unicas.put(n.getId(), n);
                    }
                }
            }

            // Também inclui negociações legadas (mediadorUsuarioId == null) cujo evento principal ou
            // conflitante pertença a uma oferta ativa do docente autenticado
            PerfilDocente meuPerfil = perfilDocenteRepository.findByUsuarioId(usuarioAutenticadoId)
                    .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                    .orElse(null);
            if (meuPerfil != null) {
                Set<Long> minhasOfertasIds = ofertaDisciplinaRepository.findAtivasPorDocente(meuPerfil.getId()).stream()
                        .map(OfertaDisciplina::getId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                if (!minhasOfertasIds.isEmpty()) {
                    List<NegociacaoConflito> todas = negociacaoRepository.findAll();
                    Set<Long> eventoIdsSemMediador = new HashSet<>();
                    for (NegociacaoConflito n : todas) {
                        if (n.getId() != null && !unicas.containsKey(n.getId()) && n.getMediadorUsuarioId() == null) {
                            if (n.getEventoPrincipalId() != null) {
                                eventoIdsSemMediador.add(n.getEventoPrincipalId());
                            }
                            if (n.getEventoConflitanteId() != null) {
                                eventoIdsSemMediador.add(n.getEventoConflitanteId());
                            }
                        }
                    }
                    if (!eventoIdsSemMediador.isEmpty()) {
                        Map<Long, EventoAcademico> evMap = eventoAcademicoRepository
                                .findAllById(eventoIdsSemMediador).stream()
                                .filter(e -> e.getId() != null)
                                .collect(Collectors.toMap(EventoAcademico::getId, Function.identity(), (a, b) -> a));
                        for (NegociacaoConflito n : todas) {
                            if (n.getId() == null || unicas.containsKey(n.getId()) || n.getMediadorUsuarioId() != null) {
                                continue;
                            }
                            EventoAcademico ep = n.getEventoPrincipalId() != null
                                    ? evMap.get(n.getEventoPrincipalId())
                                    : null;
                            EventoAcademico ec = n.getEventoConflitanteId() != null
                                    ? evMap.get(n.getEventoConflitanteId())
                                    : null;
                            boolean envolveMinhaOferta = (ep != null && ep.getOfertaDisciplinaId() != null
                                    && minhasOfertasIds.contains(ep.getOfertaDisciplinaId()))
                                    || (ec != null && ec.getOfertaDisciplinaId() != null
                                    && minhasOfertasIds.contains(ec.getOfertaDisciplinaId()));
                            if (envolveMinhaOferta) {
                                unicas.put(n.getId(), n);
                            }
                        }
                    }
                }
            }
            negociacoes = new ArrayList<>(unicas.values());
        }

        List<NegociacaoConflito> filtradas = negociacoes.stream()
                .filter(n -> statusEnum == null || n.getStatus() == statusEnum)
                .sorted(Comparator.comparing(
                        NegociacaoConflito::getAtualizadoEm,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        return enriquecerNegociacoes(filtradas, usuarioAutenticadoId);
    }

    @Override
    @Transactional(readOnly = true)
    public NegociacaoConflitoGetResponseDto buscarMediacaoEnriquecidaPorId(
            Long negociacaoId, Long usuarioAutenticadoId) {
        NegociacaoConflito negociacao = negociacaoRepository.findById(negociacaoId)
                .orElseThrow(() -> new BusinessException(
                        "Negociação de conflito não encontrada para o id: " + negociacaoId));
        validarAcessoLeituraParticipante(negociacao, usuarioAutenticadoId);
        return enriquecerNegociacoes(List.of(negociacao), usuarioAutenticadoId).get(0);
    }

    // ==================== 3. Mensagens & Contrapropostas ====================

    @Override
    @Transactional
    public MensagemNegociacaoGetResponseDto adicionarMensagem(
            Long negociacaoId, MensagemNegociacaoPostRequestDto dto, Long usuarioAutenticadoId) {
        Usuario autor = obterUsuarioAtivo(usuarioAutenticadoId);
        NegociacaoConflito negociacao = negociacaoRepository.findById(negociacaoId)
                .orElseThrow(() -> new BusinessException(
                        "Negociação de conflito não encontrada para o id: " + negociacaoId));

        if (!STATUS_ABERTOS.contains(negociacao.getStatus())) {
            throw new BusinessException(
                    "Não é possível enviar mensagens em uma negociação já concluída (status: "
                            + negociacao.getStatus() + ").");
        }
        validarParticipanteAutorizado(negociacao, usuarioAutenticadoId);

        if (dto == null || dto.getConteudo() == null || dto.getConteudo().isBlank()) {
            throw new BusinessException("O conteúdo da mensagem de negociação é obrigatório.");
        }

        FaixaHorarioCampus faixaProposta = null;
        if (dto.getFaixaHorarioPropostaId() != null) {
            faixaProposta = faixaHorarioCampusRepository.findById(dto.getFaixaHorarioPropostaId())
                    .orElseThrow(() -> new BusinessException(
                            "Faixa de horário proposta não encontrada para o id: "
                                    + dto.getFaixaHorarioPropostaId()));
        }

        String textoLimpo = dto.getConteudo().trim();
        boolean ehProposta = Boolean.TRUE.equals(dto.getEhPropostaOficial())
                || dto.getDataPropostaAlternativa() != null
                || dto.getFaixaHorarioPropostaId() != null;

        MensagemNegociacao msg = new MensagemNegociacao();
        msg.setNegociacaoConflitoId(negociacaoId);
        msg.setAutorUsuarioId(usuarioAutenticadoId);
        msg.setConteudo(comporConteudoMensagemComFaixa(textoLimpo, dto.getFaixaHorarioPropostaId()));
        msg.setDataPropostaAlternativa(dto.getDataPropostaAlternativa());
        msg.setEhPropostaOficial(ehProposta);
        MensagemNegociacao salva = mensagemRepository.save(msg);

        boolean alterou = false;
        if (negociacao.getStatus() == StatusNegociacaoConflitoEnum.ABERTA) {
            negociacao.setStatus(StatusNegociacaoConflitoEnum.EM_DIALOGO);
            alterou = true;
        }
        if (dto.getDataPropostaAlternativa() != null) {
            negociacao.setNovaDataProposta(dto.getDataPropostaAlternativa());
            alterou = true;
        }
        if (dto.getFaixaHorarioPropostaId() != null) {
            MetadadosMediacao metaAtual = extrairMetadados(negociacao.getMotivoConflito());
            MetadadosMediacao metaAtualizado = new MetadadosMediacao(
                    metaAtual.tipoSolicitacao(),
                    dto.getFaixaHorarioPropostaId(),
                    metaAtual.ofertaSolicitanteId(),
                    metaAtual.minutosExtensaoProposto(),
                    metaAtual.docenteDestinatarioId()
            );
            negociacao.setMotivoConflito(
                    comporMotivoComMeta(limparMotivoSemMeta(negociacao.getMotivoConflito()), metaAtualizado));
            alterou = true;
        }
        if (alterou) {
            negociacaoRepository.save(negociacao);
        }

        log.info("Mensagem/contraproposta id={} registrada na negociação id={} por usuarioId={}",
                salva.getId(), negociacaoId, usuarioAutenticadoId);

        Map<Long, Usuario> usuariosMap = Map.of(autor.getId(), autor);
        Map<Long, FaixaHorarioCampus> faixasMap = faixaProposta != null
                ? Map.of(faixaProposta.getId(), faixaProposta)
                : Map.of();
        return mapearMensagemEnriquecida(salva, usuariosMap, faixasMap);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MensagemNegociacaoGetResponseDto> listarMensagensEnriquecidas(
            Long negociacaoId, Long usuarioAutenticadoId) {
        NegociacaoConflito negociacao = negociacaoRepository.findById(negociacaoId)
                .orElseThrow(() -> new BusinessException(
                        "Negociação de conflito não encontrada para o id: " + negociacaoId));
        validarAcessoLeituraParticipante(negociacao, usuarioAutenticadoId);

        List<MensagemNegociacao> mensagens =
                mensagemRepository.findByNegociacaoConflitoIdOrderByCriadoEmAsc(negociacaoId);
        if (mensagens == null || mensagens.isEmpty()) {
            return List.of();
        }
        Set<Long> autorIds = mensagens.stream()
                .map(MensagemNegociacao::getAutorUsuarioId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Usuario> usuariosPorId = autorIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(autorIds).stream()
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));
        Map<Long, FaixaHorarioCampus> faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));

        return mensagens.stream()
                .map(m -> mapearMensagemEnriquecida(m, usuariosPorId, faixasPorId))
                .toList();
    }

    // ==================== 4. Responder Mediação (ACEITAR / RECUSAR / CANCELAR) ====================

    @Override
    @Transactional
    public NegociacaoConflitoGetResponseDto responderMediacao(
            Long negociacaoId, ResponderMediacaoDocenteRequestDto dto, Long usuarioAutenticadoId) {
        if (dto == null || dto.getDecisao() == null || dto.getDecisao().isBlank()) {
            throw new BusinessException(
                    "A decisão da mediação é obrigatória (ACEITAR, RECUSAR ou CANCELAR).");
        }
        Usuario usuarioRespondente = obterUsuarioAtivo(usuarioAutenticadoId);
        NegociacaoConflito negociacao = negociacaoRepository.findById(negociacaoId)
                .orElseThrow(() -> new BusinessException(
                        "Negociação de conflito não encontrada para o id: " + negociacaoId));

        if (!STATUS_ABERTOS.contains(negociacao.getStatus())) {
            throw new BusinessException(
                    "Esta mediação já foi encerrada anteriormente (status: " + negociacao.getStatus() + ").");
        }

        String decisao = dto.getDecisao().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACEITAR", "RECUSAR", "CANCELAR").contains(decisao)) {
            throw new BusinessException(
                    "Decisão inválida: '" + dto.getDecisao() + "'. Valores aceitos: ACEITAR, RECUSAR ou CANCELAR.");
        }

        boolean ehAdmin = usuarioRespondente.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN
                || (usuarioRespondente.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO
                        && scopedRbacService.possuiPermissaoAdminCurso(usuarioAutenticadoId, negociacao.getCursoId()));
        boolean ehSolicitante = usuarioAutenticadoId.equals(negociacao.getIniciadaPorUsuarioId());

        List<MensagemNegociacao> historico =
                mensagemRepository.findByNegociacaoConflitoIdOrderByCriadoEmAsc(negociacaoId);

        if ("CANCELAR".equals(decisao)) {
            if (!ehSolicitante && !ehAdmin) {
                throw new BusinessException(
                        "Acesso negado: apenas o docente solicitante (ou coordenação) pode cancelar esta mediação.");
            }
        } else {
            validarParticipanteAutorizado(negociacao, usuarioAutenticadoId);
            boolean podeResponder = ehAdmin || calcularPodeResponder(negociacao, historico, usuarioAutenticadoId);
            if (!podeResponder) {
                throw new BusinessException(
                        "Aguardando resposta do outro docente: apenas o destinatário da proposta atual pode aceitar ou recusar.");
            }
        }

        MetadadosMediacao meta = extrairMetadados(negociacao.getMotivoConflito());
        EventoAcademico eventoPrincipal = eventoAcademicoRepository
                .findByIdAndExcluidoEmIsNull(negociacao.getEventoPrincipalId())
                .orElseThrow(() -> new BusinessException(
                        "Evento acadêmico principal não encontrado para o id: " + negociacao.getEventoPrincipalId()));
        EventoAcademico eventoConflitante = negociacao.getEventoConflitanteId() != null
                ? eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(negociacao.getEventoConflitanteId())
                        .orElse(null)
                : null;

        String nomeDocente = PerfilDocenteService.formatarNomeDocenteReal(usuarioRespondente);
        if (nomeDocente == null || nomeDocente.isBlank()) {
            nomeDocente = "Prof. " + usuarioRespondente.getLogin();
        }
        String comentarioOpcional = (dto.getMensagem() != null && !dto.getMensagem().isBlank())
                ? " Observação: " + dto.getMensagem().trim()
                : "";

        if ("ACEITAR".equals(decisao)) {
            LocalDate dataEfetiva = dto.getDataConfirmada() != null
                    ? dto.getDataConfirmada()
                    : negociacao.getNovaDataProposta();
            Long faixaEfetivaId = dto.getFaixaHorarioConfirmadaId() != null
                    ? dto.getFaixaHorarioConfirmadaId()
                    : meta.faixaHorarioPropostaId();
            Integer minutosExtEfetivo = dto.getMinutosExtensaoConfirmado() != null
                    ? dto.getMinutosExtensaoConfirmado()
                    : meta.minutosExtensaoProposto();

            if (faixaEfetivaId != null && !faixaHorarioCampusRepository.existsById(faixaEfetivaId)) {
                throw new BusinessException(
                        "Faixa de horário confirmada não encontrada para o id: " + faixaEfetivaId);
            }

            boolean ehExtensao = TIPO_EXTENSAO_HORARIO.equalsIgnoreCase(meta.tipoSolicitacao());
            boolean mudouData = dataEfetiva != null && !dataEfetiva.equals(eventoPrincipal.getDataEvento());
            boolean mudouFaixa = faixaEfetivaId != null && !faixaEfetivaId.equals(eventoPrincipal.getFaixaHorarioId());

            if (ehExtensao) {
                eventoPrincipal.setImpactaOutrosHorarios(Boolean.TRUE);
                int minutosAtuais = eventoPrincipal.getMinutosExtensaoProva() != null
                        ? eventoPrincipal.getMinutosExtensaoProva()
                        : 0;
                int minutosNovos = (minutosExtEfetivo != null && minutosExtEfetivo > 0)
                        ? minutosExtEfetivo
                        : Math.max(minutosAtuais, 30);
                eventoPrincipal.setMinutosExtensaoProva(minutosNovos);
            }
            if (dataEfetiva != null) {
                eventoPrincipal.setDataEvento(dataEfetiva);
            }
            if (faixaEfetivaId != null) {
                eventoPrincipal.setFaixaHorarioId(faixaEfetivaId);
            }
            eventoPrincipal.setStatus((mudouData || mudouFaixa)
                    ? StatusEventoAcademicoEnum.REMARCADO
                    : StatusEventoAcademicoEnum.CONFIRMADO);
            eventoPrincipal.setPossuiConflitoDetectado(Boolean.FALSE);
            eventoAcademicoRepository.save(eventoPrincipal);

            if (eventoConflitante != null) {
                eventoConflitante.setPossuiConflitoDetectado(Boolean.FALSE);
                if (eventoConflitante.getStatus() == StatusEventoAcademicoEnum.EM_ALINHAMENTO) {
                    eventoConflitante.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
                }
                eventoAcademicoRepository.save(eventoConflitante);
            }

            negociacao.setStatus(StatusNegociacaoConflitoEnum.ACORDO_ESTABELECIDO);
            negociacao.setResolvidaEm(OffsetDateTime.now());
            if (dataEfetiva != null) {
                negociacao.setNovaDataProposta(dataEfetiva);
            }
            if (negociacao.getMediadorUsuarioId() == null) {
                negociacao.setMediadorUsuarioId(usuarioAutenticadoId);
            }
            negociacaoRepository.save(negociacao);

            MensagemNegociacao msgSistema = new MensagemNegociacao();
            msgSistema.setNegociacaoConflitoId(negociacao.getId());
            msgSistema.setAutorUsuarioId(usuarioAutenticadoId);
            msgSistema.setConteudo("Acordo aceito por " + nomeDocente
                    + " — calendário atualizado automaticamente." + comentarioOpcional);
            msgSistema.setDataPropostaAlternativa(dataEfetiva);
            msgSistema.setEhPropostaOficial(Boolean.TRUE);
            mensagemRepository.save(msgSistema);

            auditoriaLogService.registrar(
                    usuarioAutenticadoId,
                    negociacao.getCursoId(),
                    null,
                    AcaoAuditoriaEnum.APROVACAO_FLUXO,
                    ENTIDADE_AUDITORIA,
                    negociacao.getId(),
                    null
            );

            log.info("Acordo aceito na mediação id={} por usuarioId={} eventoPrincipalId={} novaData={} novoStatus={}",
                    negociacao.getId(), usuarioAutenticadoId, eventoPrincipal.getId(),
                    eventoPrincipal.getDataEvento(), eventoPrincipal.getStatus());
        } else {
            // RECUSAR ou CANCELAR
            if (eventoPrincipal.getStatus() == StatusEventoAcademicoEnum.EM_ALINHAMENTO) {
                eventoPrincipal.setStatus(StatusEventoAcademicoEnum.PREVISTO);
                eventoAcademicoRepository.save(eventoPrincipal);
            }
            if (eventoConflitante != null
                    && eventoConflitante.getStatus() == StatusEventoAcademicoEnum.EM_ALINHAMENTO) {
                eventoConflitante.setStatus(StatusEventoAcademicoEnum.PREVISTO);
                eventoAcademicoRepository.save(eventoConflitante);
            }

            negociacao.setStatus(StatusNegociacaoConflitoEnum.ENCERRADA_SEM_ACORDO);
            negociacao.setResolvidaEm(OffsetDateTime.now());
            negociacaoRepository.save(negociacao);

            String textoSistema = "CANCELAR".equals(decisao)
                    ? "Solicitação cancelada por " + nomeDocente + "." + comentarioOpcional
                    : "Proposta recusada por " + nomeDocente + "." + comentarioOpcional;

            MensagemNegociacao msgSistema = new MensagemNegociacao();
            msgSistema.setNegociacaoConflitoId(negociacao.getId());
            msgSistema.setAutorUsuarioId(usuarioAutenticadoId);
            msgSistema.setConteudo(textoSistema);
            msgSistema.setEhPropostaOficial(Boolean.FALSE);
            mensagemRepository.save(msgSistema);

            auditoriaLogService.registrar(
                    usuarioAutenticadoId,
                    negociacao.getCursoId(),
                    null,
                    AcaoAuditoriaEnum.REJEICAO_FLUXO,
                    ENTIDADE_AUDITORIA,
                    negociacao.getId(),
                    null
            );

            log.info("Mediação id={} encerrada com decisão={} por usuarioId={}",
                    negociacao.getId(), decisao, usuarioAutenticadoId);
        }

        return enriquecerNegociacoes(List.of(negociacao), usuarioAutenticadoId).get(0);
    }

    // ==================== 5. Enriquecimento em Lote ====================

    @Override
    @Transactional(readOnly = true)
    public List<NegociacaoConflitoGetResponseDto> enriquecerNegociacoes(
            List<NegociacaoConflito> negociacoes, Long usuarioAutenticadoId) {
        if (negociacoes == null || negociacoes.isEmpty()) {
            return List.of();
        }

        Set<Long> eventoIds = new HashSet<>();
        Set<Long> usuarioIds = new HashSet<>();
        Set<Long> ofertaIds = new HashSet<>();
        Map<Long, MetadadosMediacao> metaPorNegociacaoId = new HashMap<>();
        Map<Long, List<MensagemNegociacao>> mensagensPorNegociacaoId = new HashMap<>();

        for (NegociacaoConflito n : negociacoes) {
            if (n.getEventoPrincipalId() != null) {
                eventoIds.add(n.getEventoPrincipalId());
            }
            if (n.getEventoConflitanteId() != null) {
                eventoIds.add(n.getEventoConflitanteId());
            }
            if (n.getIniciadaPorUsuarioId() != null) {
                usuarioIds.add(n.getIniciadaPorUsuarioId());
            }
            if (n.getMediadorUsuarioId() != null) {
                usuarioIds.add(n.getMediadorUsuarioId());
            }
            MetadadosMediacao meta = extrairMetadados(n.getMotivoConflito());
            metaPorNegociacaoId.put(n.getId(), meta);
            if (meta.ofertaSolicitanteId() != null) {
                ofertaIds.add(meta.ofertaSolicitanteId());
            }
            if (n.getId() != null) {
                List<MensagemNegociacao> msgs =
                        mensagemRepository.findByNegociacaoConflitoIdOrderByCriadoEmAsc(n.getId());
                mensagensPorNegociacaoId.put(n.getId(), msgs != null ? msgs : List.of());
                if (msgs != null) {
                    msgs.stream().map(MensagemNegociacao::getAutorUsuarioId)
                            .filter(Objects::nonNull).forEach(usuarioIds::add);
                }
            }
        }

        Map<Long, EventoAcademico> eventosPorId = eventoIds.isEmpty()
                ? Map.of()
                : eventoAcademicoRepository.findAllById(eventoIds).stream()
                        .filter(e -> e.getId() != null)
                        .collect(Collectors.toMap(EventoAcademico::getId, Function.identity(), (a, b) -> a));

        eventosPorId.values().stream()
                .map(EventoAcademico::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .forEach(ofertaIds::add);

        Map<Long, OfertaDisciplina> ofertasPorId = ofertaIds.isEmpty()
                ? Map.of()
                : ofertaDisciplinaRepository.findAllById(ofertaIds).stream()
                        .filter(o -> o.getId() != null)
                        .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));

        Set<Long> disciplinaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(d -> d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        // Perfis docentes dos participantes + donos das ofertas envolvidas
        Set<Long> perfilDocenteIds = new HashSet<>();
        ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteResponsavelId)
                .filter(Objects::nonNull).forEach(perfilDocenteIds::add);
        metaPorNegociacaoId.values().stream().map(MetadadosMediacao::docenteDestinatarioId)
                .filter(Objects::nonNull).forEach(perfilDocenteIds::add);

        Map<Long, PerfilDocente> perfisPorId = perfilDocenteIds.isEmpty()
                ? new HashMap<>()
                : new HashMap<>(perfilDocenteRepository.findAllById(perfilDocenteIds).stream()
                        .filter(p -> p.getId() != null)
                        .collect(Collectors.toMap(PerfilDocente::getId, Function.identity(), (a, b) -> a)));

        Map<Long, PerfilDocente> perfisPorUsuarioId = new HashMap<>();
        for (PerfilDocente p : perfisPorId.values()) {
            if (p.getUsuarioId() != null) {
                perfisPorUsuarioId.put(p.getUsuarioId(), p);
                usuarioIds.add(p.getUsuarioId());
            }
        }
        for (Long uid : new HashSet<>(usuarioIds)) {
            if (!perfisPorUsuarioId.containsKey(uid)) {
                perfilDocenteRepository.findByUsuarioId(uid).ifPresent(p -> {
                    perfisPorId.put(p.getId(), p);
                    perfisPorUsuarioId.put(uid, p);
                });
            }
        }

        Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(usuarioIds).stream()
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

        Map<Long, FaixaHorarioCampus> faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));

        Map<Long, Set<Long>> estudantesPorOferta = mapearEstudantesPorOferta(ofertaIds);

        List<NegociacaoConflitoGetResponseDto> resultado = new ArrayList<>();
        for (NegociacaoConflito n : negociacoes) {
            MetadadosMediacao meta = metaPorNegociacaoId.getOrDefault(n.getId(), MetadadosMediacao.VAZIO);
            EventoAcademico ep = n.getEventoPrincipalId() != null ? eventosPorId.get(n.getEventoPrincipalId()) : null;
            EventoAcademico ec = n.getEventoConflitanteId() != null ? eventosPorId.get(n.getEventoConflitanteId()) : null;

            Long ofertaOrigemId = meta.ofertaSolicitanteId() != null
                    ? meta.ofertaSolicitanteId()
                    : (ep != null ? ep.getOfertaDisciplinaId() : null);
            Long ofertaConflitoId = (ec != null && ec.getOfertaDisciplinaId() != null)
                    ? ec.getOfertaDisciplinaId()
                    : (ep != null && !Objects.equals(ep.getOfertaDisciplinaId(), ofertaOrigemId)
                            ? ep.getOfertaDisciplinaId()
                            : null);

            OfertaDisciplina ofertaOrigem = ofertaOrigemId != null ? ofertasPorId.get(ofertaOrigemId) : null;
            OfertaDisciplina ofertaConflito = ofertaConflitoId != null ? ofertasPorId.get(ofertaConflitoId) : null;
            Disciplina discOrigem = (ofertaOrigem != null && ofertaOrigem.getDisciplinaId() != null)
                    ? disciplinasPorId.get(ofertaOrigem.getDisciplinaId())
                    : null;
            Disciplina discConflito = (ofertaConflito != null && ofertaConflito.getDisciplinaId() != null)
                    ? disciplinasPorId.get(ofertaConflito.getDisciplinaId())
                    : null;

            // Solicitante
            Usuario uSolicitante = n.getIniciadaPorUsuarioId() != null
                    ? usuariosPorId.get(n.getIniciadaPorUsuarioId())
                    : null;
            PerfilDocente pSolicitante = n.getIniciadaPorUsuarioId() != null
                    ? perfisPorUsuarioId.get(n.getIniciadaPorUsuarioId())
                    : null;

            // Destinatário
            Long destUsuarioId = n.getMediadorUsuarioId();
            PerfilDocente pDestinatario = destUsuarioId != null
                    ? perfisPorUsuarioId.get(destUsuarioId)
                    : (meta.docenteDestinatarioId() != null ? perfisPorId.get(meta.docenteDestinatarioId()) : null);
            if (pDestinatario == null && ofertaConflito != null && ofertaConflito.getDocenteResponsavelId() != null) {
                pDestinatario = perfisPorId.get(ofertaConflito.getDocenteResponsavelId());
            }
            if (destUsuarioId == null && pDestinatario != null) {
                destUsuarioId = pDestinatario.getUsuarioId();
            }
            Usuario uDestinatario = destUsuarioId != null ? usuariosPorId.get(destUsuarioId) : null;

            // Alunos em comum
            int qtdEmComum = calcularAlunosEmComum(ofertaOrigemId, ofertaConflitoId, estudantesPorOferta);

            List<MensagemNegociacao> msgs = mensagensPorNegociacaoId.getOrDefault(n.getId(), List.of());
            List<MensagemNegociacaoGetResponseDto> msgsDtos = msgs.stream()
                    .map(m -> mapearMensagemEnriquecida(m, usuariosPorId, faixasPorId))
                    .toList();

            boolean ehSolicitante = usuarioAutenticadoId != null
                    && usuarioAutenticadoId.equals(n.getIniciadaPorUsuarioId());
            boolean ehDestinatario = usuarioAutenticadoId != null
                    && usuarioAutenticadoId.equals(destUsuarioId)
                    && !ehSolicitante;
            boolean podeResponder = usuarioAutenticadoId != null
                    && calcularPodeResponder(n, msgs, usuarioAutenticadoId);

            FaixaHorarioCampus faixaProposta = meta.faixaHorarioPropostaId() != null
                    ? faixasPorId.get(meta.faixaHorarioPropostaId())
                    : null;

            NegociacaoConflitoGetResponseDto dto = new NegociacaoConflitoGetResponseDto();
            dto.setId(n.getId());
            dto.setCursoId(n.getCursoId());
            dto.setTurmaBaseId(n.getTurmaBaseId());
            dto.setEventoPrincipalId(n.getEventoPrincipalId());
            dto.setEventoConflitanteId(n.getEventoConflitanteId());
            dto.setIniciadaPorUsuarioId(n.getIniciadaPorUsuarioId());
            dto.setMediadorUsuarioId(destUsuarioId);
            dto.setDataConflito(n.getDataConflito());
            dto.setNovaDataProposta(n.getNovaDataProposta());
            dto.setMotivoConflito(limparMotivoSemMeta(n.getMotivoConflito()));
            dto.setStatus(n.getStatus());
            dto.setResolvidaEm(n.getResolvidaEm());
            dto.setCriadoEm(n.getCriadoEm());
            dto.setAtualizadoEm(n.getAtualizadoEm());

            dto.setDocenteSolicitanteId(pSolicitante != null ? pSolicitante.getId() : null);
            dto.setSolicitanteNome(formatarNomeParticipante(uSolicitante));
            dto.setDocenteDestinatarioId(pDestinatario != null ? pDestinatario.getId() : null);
            dto.setDestinatarioNome(formatarNomeParticipante(uDestinatario));
            dto.setEhSolicitante(ehSolicitante);
            dto.setEhDestinatario(ehDestinatario);
            dto.setPodeResponder(podeResponder);
            dto.setTipoSolicitacao(meta.tipoSolicitacao() != null
                    ? meta.tipoSolicitacao()
                    : (n.getNovaDataProposta() != null ? TIPO_REMARCAR_PROVA : TIPO_CONFLITO_MESMO_DIA));
            dto.setEventoPrincipalTitulo(ep != null ? ep.getTitulo() : null);
            dto.setEventoConflitanteTitulo(ec != null ? ec.getTitulo() : null);
            dto.setOfertaSolicitanteId(ofertaOrigemId);
            dto.setDisciplinaOrigemCodigo(discOrigem != null
                    ? discOrigem.getCodigo()
                    : (ofertaOrigem != null ? ofertaOrigem.getCodigoOferta() : null));
            dto.setDisciplinaOrigemNome(discOrigem != null ? discOrigem.getNome() : null);
            dto.setDisciplinaConflitoCodigo(discConflito != null
                    ? discConflito.getCodigo()
                    : (ofertaConflito != null ? ofertaConflito.getCodigoOferta() : null));
            dto.setDisciplinaConflitoNome(discConflito != null ? discConflito.getNome() : null);
            dto.setQtdAlunosEmComum(qtdEmComum);
            dto.setDataProposta(n.getNovaDataProposta());
            dto.setFaixaHorarioPropostaId(meta.faixaHorarioPropostaId());
            dto.setFaixaHorarioPropostaCodigo(faixaProposta != null ? faixaProposta.getCodigo() : null);
            dto.setMinutosExtensaoProposto(meta.minutosExtensaoProposto());
            dto.setMensagens(msgsDtos);

            resultado.add(dto);
        }

        return resultado;
    }

    // ==================== Auxiliares ====================

    private boolean calcularPodeResponder(
            NegociacaoConflito negociacao, List<MensagemNegociacao> msgs, Long usuarioId) {
        if (usuarioId == null || !STATUS_ABERTOS.contains(negociacao.getStatus())) {
            return false;
        }
        boolean ehSolicitante = usuarioId.equals(negociacao.getIniciadaPorUsuarioId());
        boolean ehDestinatario = usuarioId.equals(negociacao.getMediadorUsuarioId()) && !ehSolicitante;
        if (!ehSolicitante && !ehDestinatario) {
            return false;
        }
        // Se houve contraproposta oficial posterior à mensagem inicial, quem pode responder é a contraparte
        // de quem enviou a última proposta oficial
        if (msgs != null && msgs.size() > 1) {
            for (int i = msgs.size() - 1; i >= 1; i--) {
                MensagemNegociacao m = msgs.get(i);
                if (Boolean.TRUE.equals(m.getEhPropostaOficial()) && m.getAutorUsuarioId() != null) {
                    return !usuarioId.equals(m.getAutorUsuarioId());
                }
            }
        }
        return ehDestinatario;
    }

    private void validarParticipanteAutorizado(NegociacaoConflito negociacao, Long usuarioId) {
        Usuario u = obterUsuarioAtivo(usuarioId);
        if (u.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        if (usuarioId.equals(negociacao.getIniciadaPorUsuarioId())
                || usuarioId.equals(negociacao.getMediadorUsuarioId())) {
            return;
        }
        if (scopedRbacService.possuiPermissaoAdminCurso(usuarioId, negociacao.getCursoId())) {
            return;
        }
        // Caso legado onde mediadorUsuarioId era null: verifica se o docente é dono do evento principal/conflitante
        PerfilDocente perfil = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElse(null);
        if (perfil != null && negociacao.getMediadorUsuarioId() == null) {
            Set<Long> minhasOfertas = ofertaDisciplinaRepository.findAtivasPorDocente(perfil.getId()).stream()
                    .map(OfertaDisciplina::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            EventoAcademico ep = negociacao.getEventoPrincipalId() != null
                    ? eventoAcademicoRepository.findById(negociacao.getEventoPrincipalId()).orElse(null)
                    : null;
            EventoAcademico ec = negociacao.getEventoConflitanteId() != null
                    ? eventoAcademicoRepository.findById(negociacao.getEventoConflitanteId()).orElse(null)
                    : null;
            if ((ep != null && minhasOfertas.contains(ep.getOfertaDisciplinaId()))
                    || (ec != null && minhasOfertas.contains(ec.getOfertaDisciplinaId()))) {
                return;
            }
        }
        throw new BusinessException(
                "Acesso negado: apenas os docentes participantes desta mediação ou a coordenação do curso podem interagir.");
    }

    private void validarAcessoLeituraParticipante(NegociacaoConflito negociacao, Long usuarioId) {
        Usuario u = obterUsuarioAtivo(usuarioId);
        if (u.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        if (usuarioId.equals(negociacao.getIniciadaPorUsuarioId())
                || usuarioId.equals(negociacao.getMediadorUsuarioId())) {
            return;
        }
        if (scopedRbacService.possuiAcessoAoCurso(usuarioId, negociacao.getCursoId())) {
            return;
        }
        throw new BusinessException("Acesso negado à mediação informada.");
    }

    private PerfilDocente resolverDocenteDestinatario(AbrirMediacaoDocenteRequestDto dto) {
        if (dto.getDocenteDestinatarioId() != null) {
            PerfilDocente perfil = perfilDocenteRepository.findById(dto.getDocenteDestinatarioId())
                    .orElseGet(() -> perfilDocenteRepository.findByUsuarioId(dto.getDocenteDestinatarioId())
                            .orElseThrow(() -> new BusinessException(
                                    "Docente destinatário não encontrado para o id: "
                                            + dto.getDocenteDestinatarioId())));
            if (!Boolean.TRUE.equals(perfil.getAtivo())) {
                throw new BusinessException("O docente destinatário informado está inativo.");
            }
            return perfil;
        }
        if (dto.getDestinatarioUsuarioId() != null) {
            PerfilDocente perfil = perfilDocenteRepository.findByUsuarioId(dto.getDestinatarioUsuarioId())
                    .orElseThrow(() -> new BusinessException(
                            "Perfil docente destinatário não encontrado para o usuário id: "
                                    + dto.getDestinatarioUsuarioId()));
            if (!Boolean.TRUE.equals(perfil.getAtivo())) {
                throw new BusinessException("O docente destinatário informado está inativo.");
            }
            return perfil;
        }
        // Fallback: se eventoConflitanteId foi informado, resolve o docente responsável pela oferta conflitante
        if (dto.getEventoConflitanteId() != null) {
            EventoAcademico ec = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(dto.getEventoConflitanteId())
                    .orElse(null);
            if (ec != null && ec.getOfertaDisciplinaId() != null) {
                OfertaDisciplina of = ofertaDisciplinaRepository.findById(ec.getOfertaDisciplinaId()).orElse(null);
                if (of != null && of.getDocenteResponsavelId() != null) {
                    return perfilDocenteRepository.findById(of.getDocenteResponsavelId())
                            .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                            .orElseThrow(() -> new BusinessException(
                                    "Docente responsável pelo evento conflitante não encontrado."));
                }
            }
        }
        throw new BusinessException("Informe o docente destinatário (docenteDestinatarioId) para abrir a mediação.");
    }

    private EventoAcademico resolverEventoPrincipalParaAbertura(
            AbrirMediacaoDocenteRequestDto dto, OfertaDisciplina ofertaSolicitante) {
        if (dto.getEventoOrigemId() != null) {
            return eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(dto.getEventoOrigemId())
                    .orElseThrow(() -> new BusinessException(
                            "Evento de origem não encontrado para o id: " + dto.getEventoOrigemId()));
        }
        if (dto.getEventoConflitanteId() != null) {
            return eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(dto.getEventoConflitanteId())
                    .orElseThrow(() -> new BusinessException(
                            "Evento conflitante não encontrado para o id: " + dto.getEventoConflitanteId()));
        }
        if (ofertaSolicitante != null) {
            LocalDate hoje = LocalDate.now(ZONA_BAHIA);
            List<EventoAcademico> eventosOferta = eventoAcademicoRepository
                    .findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(ofertaSolicitante.getId());
            if (eventosOferta != null) {
                for (EventoAcademico ev : eventosOferta) {
                    if (ev.getStatus() != StatusEventoAcademicoEnum.CANCELADO
                            && ev.getDataEvento() != null
                            && !ev.getDataEvento().isBefore(hoje)) {
                        return ev;
                    }
                }
            }
        }
        throw new BusinessException(
                "Informe o evento de origem (eventoOrigemId) ou o evento conflitante (eventoConflitanteId) para abrir a mediação.");
    }

    private Long resolverCursoIdMediacao(
            EventoAcademico ep, OfertaDisciplina ofertaSolicitante, EventoAcademico ec) {
        if (ep != null && ep.getCursoId() != null) {
            return ep.getCursoId();
        }
        if (ofertaSolicitante != null && ofertaSolicitante.getCursoId() != null) {
            return ofertaSolicitante.getCursoId();
        }
        if (ec != null && ec.getCursoId() != null) {
            return ec.getCursoId();
        }
        return null;
    }

    private String normalizarTipoSolicitacao(
            String bruto, LocalDate dataProposta, Integer minutosExtensao) {
        if (bruto == null || bruto.isBlank()) {
            if (minutosExtensao != null && minutosExtensao > 0) {
                return TIPO_EXTENSAO_HORARIO;
            }
            return dataProposta != null ? TIPO_REMARCAR_PROVA : TIPO_CONFLITO_MESMO_DIA;
        }
        String norm = bruto.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (!TIPOS_SOLICITACAO_VALIDOS.contains(norm)) {
            throw new BusinessException(
                    "Tipo de solicitação inválido: '" + bruto
                            + "'. Valores aceitos: REMARCAR_PROVA, EXTENSAO_HORARIO, CONFLITO_MESMO_DIA ou ACORDO_LIBERACAO.");
        }
        return norm;
    }

    private StatusNegociacaoConflitoEnum parseStatusFiltro(String statusBruto) {
        if (statusBruto == null || statusBruto.isBlank()) {
            return null;
        }
        String norm = statusBruto.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if ("TODAS".equals(norm) || "TODOS".equals(norm) || "ALL".equals(norm)) {
            return null;
        }
        if ("EM_NEGOCIACAO".equals(norm)) {
            return StatusNegociacaoConflitoEnum.EM_DIALOGO;
        }
        if ("ACEITA".equals(norm) || "ACEITO".equals(norm)) {
            return StatusNegociacaoConflitoEnum.ACORDO_ESTABELECIDO;
        }
        if ("RECUSADA".equals(norm) || "CANCELADA".equals(norm)) {
            return StatusNegociacaoConflitoEnum.ENCERRADA_SEM_ACORDO;
        }
        try {
            return StatusNegociacaoConflitoEnum.valueOf(norm);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Status de negociação inválido: '" + statusBruto + "'.");
        }
    }

    private MensagemNegociacaoGetResponseDto mapearMensagemEnriquecida(
            MensagemNegociacao m,
            Map<Long, Usuario> usuariosPorId,
            Map<Long, FaixaHorarioCampus> faixasPorId) {
        Long faixaId = extrairFaixaIdMensagem(m.getConteudo());
        FaixaHorarioCampus faixa = faixaId != null ? faixasPorId.get(faixaId) : null;
        Usuario autor = m.getAutorUsuarioId() != null ? usuariosPorId.get(m.getAutorUsuarioId()) : null;

        MensagemNegociacaoGetResponseDto dto = new MensagemNegociacaoGetResponseDto();
        dto.setId(m.getId());
        dto.setNegociacaoConflitoId(m.getNegociacaoConflitoId());
        dto.setAutorUsuarioId(m.getAutorUsuarioId());
        dto.setConteudo(limparConteudoMensagemSemFaixa(m.getConteudo()));
        dto.setDataPropostaAlternativa(m.getDataPropostaAlternativa());
        dto.setEhPropostaOficial(m.getEhPropostaOficial());
        dto.setCriadoEm(m.getCriadoEm());
        dto.setAutorNome(formatarNomeParticipante(autor));
        dto.setFaixaHorarioPropostaId(faixaId);
        dto.setFaixaHorarioPropostaCodigo(faixa != null ? faixa.getCodigo() : null);
        return dto;
    }

    private Map<Long, Set<Long>> mapearEstudantesPorOferta(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Set<Long>> mapa = new HashMap<>();
        List<Matricula> matriculas = matriculaRepository
                .findByOfertaDisciplinaIdInAndStatus(ofertaIds, StatusMatriculaEnum.CURSANDO);
        if (matriculas != null) {
            for (Matricula m : matriculas) {
                if (m.getOfertaDisciplinaId() != null && m.getPerfilEstudanteId() != null) {
                    mapa.computeIfAbsent(m.getOfertaDisciplinaId(), k -> new HashSet<>())
                            .add(m.getPerfilEstudanteId());
                }
            }
        }
        return mapa;
    }

    private int calcularAlunosEmComum(
            Long ofertaOrigemId, Long ofertaConflitoId, Map<Long, Set<Long>> estudantesPorOferta) {
        Set<Long> alunosOrigem = ofertaOrigemId != null
                ? estudantesPorOferta.getOrDefault(ofertaOrigemId, Set.of())
                : Set.of();
        if (ofertaConflitoId == null || ofertaConflitoId.equals(ofertaOrigemId)) {
            return alunosOrigem.size();
        }
        Set<Long> alunosConflito = estudantesPorOferta.getOrDefault(ofertaConflitoId, Set.of());
        if (alunosOrigem.isEmpty() || alunosConflito.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Long id : alunosOrigem) {
            if (alunosConflito.contains(id)) {
                count++;
            }
        }
        return count;
    }

    private String formatarNomeParticipante(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE) {
            return PerfilDocenteService.formatarNomeDocenteReal(usuario);
        }
        if (usuario.getNomeCompleto() != null && !usuario.getNomeCompleto().isBlank()) {
            return usuario.getNomeCompleto().trim();
        }
        if (usuario.getNomeExibicao() != null && !usuario.getNomeExibicao().isBlank()) {
            return usuario.getNomeExibicao().trim();
        }
        return usuario.getLogin();
    }

    private Usuario obterUsuarioAtivo(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário autenticado não encontrado."));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }

    private PerfilDocente resolverDocenteAtivo(Long usuarioId) {
        PerfilDocente perfil = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new BusinessException(
                        "Acesso restrito a docentes com perfil ativo cadastrado."));
        if (!Boolean.TRUE.equals(perfil.getAtivo())) {
            throw new BusinessException("Perfil docente inativo.");
        }
        return perfil;
    }

    // ==================== Serialização Leve de Metadados (Sem Alterar Schema DB) ====================

    private static String comporMotivoComMeta(String textoLimpo, MetadadosMediacao meta) {
        String base = textoLimpo != null ? textoLimpo.trim() : "";
        List<String> pares = new ArrayList<>();
        if (meta.tipoSolicitacao() != null) {
            pares.add("tipo=" + meta.tipoSolicitacao());
        }
        if (meta.faixaHorarioPropostaId() != null) {
            pares.add("faixaId=" + meta.faixaHorarioPropostaId());
        }
        if (meta.ofertaSolicitanteId() != null) {
            pares.add("ofertaId=" + meta.ofertaSolicitanteId());
        }
        if (meta.minutosExtensaoProposto() != null) {
            pares.add("extMin=" + meta.minutosExtensaoProposto());
        }
        if (meta.docenteDestinatarioId() != null) {
            pares.add("destDocId=" + meta.docenteDestinatarioId());
        }
        if (pares.isEmpty()) {
            return base;
        }
        return base + "\n[META:" + String.join(";", pares) + "]";
    }

    private static String limparMotivoSemMeta(String motivoBruto) {
        if (motivoBruto == null) {
            return null;
        }
        return PADRAO_META.matcher(motivoBruto).replaceFirst("").trim();
    }

    private static MetadadosMediacao extrairMetadados(String motivoBruto) {
        if (motivoBruto == null) {
            return MetadadosMediacao.VAZIO;
        }
        Matcher matcher = PADRAO_META.matcher(motivoBruto);
        if (!matcher.find()) {
            return MetadadosMediacao.VAZIO;
        }
        String tipo = null;
        Long faixaId = null;
        Long ofertaId = null;
        Integer extMin = null;
        Long destDocId = null;
        for (String par : matcher.group(1).split(";")) {
            String[] kv = par.split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            String k = kv[0].trim();
            String v = kv[1].trim();
            try {
                switch (k) {
                    case "tipo" -> tipo = v;
                    case "faixaId" -> faixaId = Long.parseLong(v);
                    case "ofertaId" -> ofertaId = Long.parseLong(v);
                    case "extMin" -> extMin = Integer.parseInt(v);
                    case "destDocId" -> destDocId = Long.parseLong(v);
                    default -> {
                    }
                }
            } catch (NumberFormatException ignored) {
                // Ignora token malformado sem quebrar leitura de registros legados
            }
        }
        return new MetadadosMediacao(tipo, faixaId, ofertaId, extMin, destDocId);
    }

    private static String comporConteudoMensagemComFaixa(String textoLimpo, Long faixaId) {
        if (faixaId == null) {
            return textoLimpo;
        }
        return textoLimpo + "\n[FAIXA:" + faixaId + "]";
    }

    private static Long extrairFaixaIdMensagem(String conteudo) {
        if (conteudo == null) {
            return null;
        }
        Matcher matcher = PADRAO_FAIXA_MSG.matcher(conteudo);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String limparConteudoMensagemSemFaixa(String conteudo) {
        if (conteudo == null) {
            return null;
        }
        return PADRAO_FAIXA_MSG.matcher(conteudo).replaceFirst("").trim();
    }

    private record MetadadosMediacao(
            String tipoSolicitacao,
            Long faixaHorarioPropostaId,
            Long ofertaSolicitanteId,
            Integer minutosExtensaoProposto,
            Long docenteDestinatarioId
    ) {
        static final MetadadosMediacao VAZIO = new MetadadosMediacao(null, null, null, null, null);
    }
}
