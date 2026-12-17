package br.com.ifba.evento.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.client.WebPushPayload;
import br.com.ifba.client.WebPushWebClient;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.push.entity.AssinaturaPush;
import br.com.ifba.push.service.AssinaturaPushIService;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de regras de negócio de {@link EventoAcademico} (padrão PRG04).
 * <p>
 * Regras aplicadas:
 * <ul>
 *     <li>Estudante comum não pode escrever nas Camadas 1 (GERAL_CAMPUS), 2B (GERAL_CURSO) ou 3 (DISCIPLINA).</li>
 *     <li>MandatoDA vigente pode escrever somente eventos estudantis ({@code EVENTO_ESTUDANTIL}) na Camada 2B do seu curso ou em formato conjunto (sem curso definido, válido para ADS e MIND).</li>
 *     <li>Provas presenciais ({@code PROVA_PRESENCIAL}) ou eventos com {@code impactaOutrosHorarios = true}
 *         propagam automaticamente nas consultas da Camada 2B.</li>
 *     <li>Soft delete via {@code excluidoEm} em todas as operações de leitura e exclusão.</li>
 *     <li>Extensão de prova (+20/+30 min) notifica via {@link WebPushWebClient} os docentes do horário
 *         seguinte que possuam alunos em comum, contendo apenas contagens agregadas (LGPD).</li>
 * </ul>
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class EventoAcademicoService implements EventoAcademicoIService {

    private static final String ENTIDADE_AUDITORIA = "EventoAcademico";
    private static final Set<Integer> EXTENSOES_PROVA_PERMITIDAS = Set.of(20, 30);
    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    private static final EnumSet<PapelUsuarioEnum> PAPEIS_ESTUDANTIS = EnumSet.of(
            PapelUsuarioEnum.ESTUDANTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_INATIVOS = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final CursoRepository cursoRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final TurmaBaseRepository turmaBaseRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final MatriculaRepository matriculaRepository;
    private final ScopedRbacService scopedRbacService;
    private final AssinaturaPushIService assinaturaPushService;
    private final WebPushWebClient webPushWebClient;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    @Transactional(readOnly = true)
    public Page<EventoAcademico> findAll(Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        log.info("Listando eventos acadêmicos ativos paginados: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            List<EventoAcademico> todos = eventoAcademicoRepository
                    .findByExcluidoEmIsNull(Pageable.unpaged())
                    .getContent();
            return filtrarNaoPassadosEPaginar(todos, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<EventoAcademico> todos = eventoAcademicoRepository
                .findByExcluidoEmIsNull(Pageable.unpaged())
                .getContent();
        return filtrarEPaginarEventos(todos, cursosPermitidos, true, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventoAcademico> findByCursoId(Long cursoId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        validarCursoExistente(cursoId);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, cursoId);
        List<EventoAcademico> doCurso = eventoAcademicoRepository
                .findByCursoIdAndExcluidoEmIsNull(cursoId, Pageable.unpaged())
                .getContent();
        return filtrarNaoPassadosEPaginar(doCurso, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventoAcademico> findByCamada(CamadaEventoEnum camada, Pageable pageable) {
        if (camada == null) {
            return findAll(pageable);
        }
        if (camada == CamadaEventoEnum.GERAL_CURSO) {
            return findCamada2B(null, null, null, pageable);
        }

        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            List<EventoAcademico> lista = eventoAcademicoRepository
                    .findByCamadaAndExcluidoEmIsNull(camada, Pageable.unpaged())
                    .getContent();
            return filtrarNaoPassadosEPaginar(lista, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<EventoAcademico> lista = eventoAcademicoRepository
                .findByCamadaAndExcluidoEmIsNull(camada, Pageable.unpaged())
                .getContent();
        return filtrarEPaginarEventos(lista, cursosPermitidos, true, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventoAcademico> findByCursoIdAndCamada(
            Long cursoId, CamadaEventoEnum camada, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        validarCursoExistente(cursoId);
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, cursoId);
        if (camada == null) {
            List<EventoAcademico> doCurso = eventoAcademicoRepository
                    .findByCursoIdAndExcluidoEmIsNull(cursoId, Pageable.unpaged())
                    .getContent();
            return filtrarNaoPassadosEPaginar(doCurso, pageable);
        }
        if (camada == CamadaEventoEnum.GERAL_CURSO) {
            return findCamada2B(cursoId, null, null, pageable);
        }
        List<EventoAcademico> lista = eventoAcademicoRepository
                .findByCursoIdAndCamadaAndExcluidoEmIsNull(cursoId, camada, Pageable.unpaged())
                .getContent();
        return filtrarNaoPassadosEPaginar(lista, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventoAcademico> findByOfertaDisciplinaId(Long ofertaDisciplinaId, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        if (ofertaDisciplinaId == null) {
            throw new BusinessException("Oferta de disciplina não encontrada para o id: null");
        }
        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId));
        scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, oferta.getCursoId());
        List<EventoAcademico> lista = eventoAcademicoRepository
                .findByOfertaDisciplinaIdAndExcluidoEmIsNull(ofertaDisciplinaId, Pageable.unpaged())
                .getContent();
        return filtrarNaoPassadosEPaginar(lista, pageable);
    }

    /**
     * Consulta eventos da Camada 2B (GERAL_CURSO) propagando automaticamente provas presenciais
     * e eventos da Camada 3 marcados com {@code impactaOutrosHorarios = true}.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<EventoAcademico> findCamada2B(
            Long cursoId, LocalDate dataInicio, LocalDate dataFim, Pageable pageable) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        if (cursoId != null) {
            validarCursoExistente(cursoId);
            scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, cursoId);
        }

        boolean possuiPeriodo = dataInicio != null || dataFim != null;
        if (possuiPeriodo) {
            if (dataInicio == null || dataFim == null) {
                throw new BusinessException(
                        "Informe dataInicio e dataFim em conjunto para filtrar a Camada 2B por período.");
            }
            if (dataFim.isBefore(dataInicio)) {
                throw new BusinessException(
                        "A data final do período não pode ser anterior à data inicial.");
            }
        }

        log.info("Consultando eventos da Camada 2B (com propagação automática) cursoId={} periodo={}..{}",
                cursoId, dataInicio, dataFim);

        if (cursoId != null && possuiPeriodo) {
            List<EventoAcademico> lista = eventoAcademicoRepository
                    .findCamada2BByCursoIdAndPeriodo(cursoId, dataInicio, dataFim, Pageable.unpaged())
                    .getContent();
            return filtrarNaoPassadosEPaginar(lista, pageable);
        }
        if (cursoId != null) {
            List<EventoAcademico> lista = eventoAcademicoRepository
                    .findCamada2BByCursoId(cursoId, Pageable.unpaged())
                    .getContent();
            return filtrarNaoPassadosEPaginar(lista, pageable);
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            List<EventoAcademico> lista = possuiPeriodo
                    ? eventoAcademicoRepository.findCamada2BAllByPeriodo(dataInicio, dataFim, Pageable.unpaged()).getContent()
                    : eventoAcademicoRepository.findCamada2BAll(Pageable.unpaged()).getContent();
            return filtrarNaoPassadosEPaginar(lista, pageable);
        }

        final Set<Long> cursosPermitidos = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
        List<EventoAcademico> lista = possuiPeriodo
                ? eventoAcademicoRepository.findCamada2BAllByPeriodo(dataInicio, dataFim, Pageable.unpaged()).getContent()
                : eventoAcademicoRepository.findCamada2BAll(Pageable.unpaged()).getContent();
        return filtrarEPaginarEventos(lista, cursosPermitidos, false, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public EventoAcademico findById(Long id) {
        final Long usuarioAutenticadoId = AuthContextHolder.getUsuarioIdObrigatorio();
        final Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        EventoAcademico evento = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(id)
                .orElseThrow(() -> new BusinessException(
                        "Evento acadêmico não encontrado para o id: " + id));

        if (usuario.getPapelPrincipal() != PapelUsuarioEnum.SUPER_ADMIN) {
            if (evento.getCursoId() != null) {
                scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, evento.getCursoId());
            } else if (evento.getCamada() != CamadaEventoEnum.GERAL_CAMPUS && !ehEventoConjuntoDa(evento)) {
                throw new BusinessException(
                        "Acesso negado: usuário não autorizado a consultar este evento acadêmico.");
            }
        }
        return evento;
    }

    @Override
    @Transactional
    public EventoAcademico save(EventoAcademico evento, Long usuarioAutenticadoId) {
        normalizarCampos(evento);
        validarIntegridadeDominio(evento);
        validarPermissaoEscrita(usuarioAutenticadoId, evento);

        evento.setCriadoPorUsuarioId(usuarioAutenticadoId);
        evento.setExcluidoEm(null);

        EventoAcademico salvo = eventoAcademicoRepository.save(evento);
        log.info("Evento acadêmico criado id={} camada={} tipo={} cursoId={} autorId={}",
                salvo.getId(), salvo.getCamada(), salvo.getTipoEvento(),
                salvo.getCursoId(), usuarioAutenticadoId);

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
    public void update(EventoAcademico evento, Long usuarioAutenticadoId) {
        if (evento.getId() == null) {
            throw new BusinessException("O identificador do evento acadêmico é obrigatório para atualização.");
        }
        EventoAcademico existente = findById(evento.getId());

        // Garante permissão sobre o evento atual (impede alterar evento de camada/curso/tipo alheio)
        validarPermissaoEscrita(usuarioAutenticadoId, existente);

        normalizarCampos(evento);
        validarIntegridadeDominio(evento);

        // Garante permissão também sobre o estado destino (impede escalonamento de camada ou tipo)
        validarPermissaoEscrita(usuarioAutenticadoId, evento);

        evento.setCriadoPorUsuarioId(existente.getCriadoPorUsuarioId());
        evento.setCriadoEm(existente.getCriadoEm());
        evento.setExcluidoEm(null);

        eventoAcademicoRepository.save(evento);
        log.info("Evento acadêmico atualizado id={} camada={} status={} por usuarioId={}",
                evento.getId(), evento.getCamada(), evento.getStatus(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                evento.getCursoId(),
                null,
                AcaoAuditoriaEnum.UPDATE,
                ENTIDADE_AUDITORIA,
                evento.getId(),
                null
        );
    }

    /**
     * Realiza exclusão lógica (soft delete) preenchendo {@code excluidoEm} após validar permissão de escrita.
     *
     * @param id Identificador único do evento acadêmico.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     */
    @Override
    @Transactional
    public void delete(Long id, Long usuarioAutenticadoId) {
        EventoAcademico existente = findById(id);
        validarPermissaoEscrita(usuarioAutenticadoId, existente);

        existente.setExcluidoEm(OffsetDateTime.now());
        eventoAcademicoRepository.save(existente);
        log.info("Soft delete aplicado ao evento acadêmico id={} por usuarioId={}",
                existente.getId(), usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                existente.getCursoId(),
                null,
                AcaoAuditoriaEnum.SOFT_DELETE,
                ENTIDADE_AUDITORIA,
                existente.getId(),
                null
        );
    }

    /**
     * Estende a duração de uma prova presencial em +20 ou +30 minutos, marca
     * {@code impactaOutrosHorarios = true} e dispara notificações Web Push (via {@link WebPushWebClient})
     * para os docentes do horário seguinte que possuam estudantes em comum com a prova.
     *
     * @param id Identificador único do evento de prova.
     * @param minutosExtensao Acréscimo permitido: 20 ou 30 minutos.
     * @param justificativa Observação opcional da extensão.
     * @param usuarioAutenticadoId Identificador do docente/coordenador/admin autenticado.
     * @return Resultado consolidado com o evento atualizado e docentes notificados.
     */
    @Override
    @Transactional
    public ExtensaoProvaResultado estenderProva(
            Long id, Integer minutosExtensao, String justificativa, Long usuarioAutenticadoId) {
        if (minutosExtensao == null || !EXTENSOES_PROVA_PERMITIDAS.contains(minutosExtensao)) {
            throw new BusinessException(
                    "A extensão de prova deve ser exatamente de 20 ou 30 minutos.");
        }

        EventoAcademico prova = findById(id);
        validarPermissaoExtensaoProva(usuarioAutenticadoId, prova);

        if (!prova.ehProva()) {
            throw new BusinessException(
                    "Apenas eventos do tipo PROVA_PRESENCIAL podem ter o horário estendido.");
        }
        if (prova.getStatus() == StatusEventoAcademicoEnum.CANCELADO) {
            throw new BusinessException(
                    "Não é possível estender uma prova que já está com status CANCELADO.");
        }
        if (prova.getFaixaHorarioId() == null) {
            throw new BusinessException(
                    "A prova precisa possuir uma faixa de horário vinculada para notificar o horário seguinte.");
        }

        FaixaHorarioCampus faixaAtual = faixaHorarioCampusRepository.findById(prova.getFaixaHorarioId())
                .orElseThrow(() -> new BusinessException(
                        "Faixa de horário não encontrada para o id: " + prova.getFaixaHorarioId()));

        int extensaoAnterior = prova.getMinutosExtensaoProva() != null ? prova.getMinutosExtensaoProva() : 0;
        int novoTotalExtensao = extensaoAnterior + minutosExtensao;

        prova.setMinutosExtensaoProva(novoTotalExtensao);
        prova.setImpactaOutrosHorarios(Boolean.TRUE);
        EventoAcademico atualizada = eventoAcademicoRepository.save(prova);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                atualizada.getCursoId(),
                null,
                AcaoAuditoriaEnum.UPDATE,
                ENTIDADE_AUDITORIA,
                atualizada.getId(),
                null
        );

        List<FaixaHorarioCampus> faixasSeguintes = localizarFaixasHorarioSeguintes(faixaAtual);
        String faixaSeguinteCodigo = faixasSeguintes.isEmpty()
                ? null
                : faixasSeguintes.stream()
                        .map(FaixaHorarioCampus::getCodigo)
                        .collect(Collectors.joining(", "));

        Set<Long> estudantesDaProva = obterEstudantesParticipantesProva(atualizada);
        List<DocenteNotificadoExtensaoResultado> notificacoes = new ArrayList<>();
        Set<Long> docentesImpactadosIds = new LinkedHashSet<>();
        int totalPushEnviados = 0;

        if (!faixasSeguintes.isEmpty() && !estudantesDaProva.isEmpty()) {
            Map<Long, FaixaHorarioCampus> faixasSeguintesPorId = faixasSeguintes.stream()
                    .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity()));

            List<SessaoAula> sessoesSeguintes = sessaoAulaRepository
                    .findByDataAulaAndExcluidoEmIsNull(atualizada.getDataEvento())
                    .stream()
                    .filter(s -> faixasSeguintesPorId.containsKey(s.getFaixaHorarioId()))
                    .filter(s -> !STATUS_SESSAO_INATIVOS.contains(s.getStatus()))
                    .filter(s -> atualizada.getOfertaDisciplinaId() == null
                            || !atualizada.getOfertaDisciplinaId().equals(s.getOfertaDisciplinaId()))
                    .toList();

            if (!sessoesSeguintes.isEmpty()) {
                Set<Long> ofertasSeguintesIds = sessoesSeguintes.stream()
                        .map(SessaoAula::getOfertaDisciplinaId)
                        .collect(Collectors.toSet());

                Map<Long, Set<Long>> estudantesPorOfertaSeguinte = new HashMap<>();
                for (Matricula matricula : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                        ofertasSeguintesIds, StatusMatriculaEnum.CURSANDO)) {
                    estudantesPorOfertaSeguinte
                            .computeIfAbsent(matricula.getOfertaDisciplinaId(), k -> new HashSet<>())
                            .add(matricula.getPerfilEstudanteId());
                }

                String justificativaLimpa = justificativa != null && !justificativa.isBlank()
                        ? justificativa.trim()
                        : null;

                for (SessaoAula sessaoSeguinte : sessoesSeguintes) {
                    Set<Long> estudantesSessaoSeguinte = estudantesPorOfertaSeguinte
                            .getOrDefault(sessaoSeguinte.getOfertaDisciplinaId(), Set.of());

                    int qtdAlunosEmComum = contarIntersecao(estudantesDaProva, estudantesSessaoSeguinte);
                    if (qtdAlunosEmComum <= 0) {
                        continue;
                    }

                    Optional<PerfilDocente> docenteOpt =
                            perfilDocenteRepository.findById(sessaoSeguinte.getDocenteEfetivoId());
                    if (docenteOpt.isEmpty()) {
                        continue;
                    }

                    PerfilDocente docente = docenteOpt.get();
                    docentesImpactadosIds.add(docente.getId());

                    FaixaHorarioCampus faixaSeguinte = faixasSeguintesPorId.get(sessaoSeguinte.getFaixaHorarioId());
                    String codigoFaixa = faixaSeguinte != null ? faixaSeguinte.getCodigo() : "";

                    WebPushPayload payload = montarPayloadExtensaoProva(
                            atualizada,
                            minutosExtensao,
                            novoTotalExtensao,
                            sessaoSeguinte.getId(),
                            codigoFaixa,
                            qtdAlunosEmComum,
                            justificativaLimpa
                    );

                    List<AssinaturaPush> assinaturas =
                            assinaturaPushService.findAtivasByUsuarioId(docente.getUsuarioId());

                    boolean algumPushEnviado = false;
                    for (AssinaturaPush assinatura : assinaturas) {
                        boolean enviado = webPushWebClient.enviarNotificacao(assinatura, payload);
                        if (enviado) {
                            assinaturaPushService.registrarEnvio(assinatura.getId());
                            algumPushEnviado = true;
                            totalPushEnviados++;
                        }
                    }

                    notificacoes.add(new DocenteNotificadoExtensaoResultado(
                            docente.getId(),
                            docente.getUsuarioId(),
                            sessaoSeguinte.getId(),
                            sessaoSeguinte.getOfertaDisciplinaId(),
                            codigoFaixa,
                            qtdAlunosEmComum,
                            algumPushEnviado
                    ));
                }
            }
        }

        log.info("Prova id={} estendida em +{} min (total={} min) por usuarioId={}: {} docente(s) impactado(s), {} push(es) enviado(s).",
                atualizada.getId(), minutosExtensao, novoTotalExtensao,
                usuarioAutenticadoId, docentesImpactadosIds.size(), totalPushEnviados);

        return new ExtensaoProvaResultado(
                atualizada,
                minutosExtensao,
                novoTotalExtensao,
                faixaSeguinteCodigo,
                docentesImpactadosIds.size(),
                totalPushEnviados,
                notificacoes
        );
    }

    private void normalizarCampos(EventoAcademico evento) {
        if (evento.getTitulo() != null) {
            evento.setTitulo(evento.getTitulo().trim());
        }
        if (evento.getLocalEvento() != null) {
            evento.setLocalEvento(evento.getLocalEvento().trim());
        }
        if (evento.getDescricao() != null) {
            evento.setDescricao(evento.getDescricao().trim());
        }
        if (evento.getStatus() == null) {
            evento.setStatus(StatusEventoAcademicoEnum.PREVISTO);
        }
        if (evento.getImpactaOutrosHorarios() == null) {
            evento.setImpactaOutrosHorarios(Boolean.FALSE);
        }
        if (evento.getMinutosExtensaoProva() == null) {
            evento.setMinutosExtensaoProva(0);
        }
        if (evento.getPossuiConflitoDetectado() == null) {
            evento.setPossuiConflitoDetectado(Boolean.FALSE);
        }
    }

    private void validarIntegridadeDominio(EventoAcademico evento) {
        if (evento.getCamada() == null) {
            throw new BusinessException("A camada do evento acadêmico é obrigatória.");
        }
        if (evento.getTipoEvento() == null) {
            throw new BusinessException("O tipo do evento acadêmico é obrigatório.");
        }
        if (evento.getMinutosExtensaoProva() < 0) {
            throw new BusinessException("Os minutos de extensão de prova não podem ser negativos.");
        }
        if (evento.getMinutosExtensaoProva() > 0 && !evento.ehProva()) {
            throw new BusinessException(
                    "Somente eventos do tipo PROVA_PRESENCIAL podem possuir minutos de extensão de prova.");
        }

        if (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS) {
            if (evento.getOfertaDisciplinaId() != null) {
                throw new BusinessException(
                        "Eventos da Camada 1 (GERAL_CAMPUS) não podem ser vinculados a uma oferta de disciplina.");
            }
            if (evento.getCursoId() != null) {
                validarCursoExistente(evento.getCursoId());
            }
        } else if (evento.getCamada() == CamadaEventoEnum.GERAL_CURSO) {
            if (evento.getCursoId() == null) {
                if (evento.getTipoEvento() != TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL) {
                    throw new BusinessException(
                            "O identificador do curso é obrigatório para eventos da Camada 2B (GERAL_CURSO), exceto eventos conjuntos do Diretório Acadêmico (EVENTO_ESTUDANTIL).");
                }
                if (evento.getTurmaBaseId() != null) {
                    throw new BusinessException(
                            "Eventos conjuntos do Diretório Acadêmico (sem curso definido) não podem ser vinculados a uma turma base específica.");
                }
            } else {
                validarCursoExistente(evento.getCursoId());
            }
            if (evento.getOfertaDisciplinaId() != null) {
                throw new BusinessException(
                        "Eventos vinculados a uma oferta de disciplina devem ser registrados na Camada 3 (DISCIPLINA).");
            }
        } else if (evento.getCamada() == CamadaEventoEnum.DISCIPLINA) {
            if (evento.getCursoId() == null) {
                throw new BusinessException(
                        "O identificador do curso é obrigatório para eventos da Camada 3 (DISCIPLINA).");
            }
            validarCursoExistente(evento.getCursoId());
            if (evento.getOfertaDisciplinaId() == null) {
                throw new BusinessException(
                        "O identificador da oferta de disciplina é obrigatório para eventos da Camada 3 (DISCIPLINA).");
            }
            OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(evento.getOfertaDisciplinaId())
                    .orElseThrow(() -> new BusinessException(
                            "Oferta de disciplina não encontrada para o id: " + evento.getOfertaDisciplinaId()));
            if (!evento.getCursoId().equals(oferta.getCursoId())) {
                throw new BusinessException(
                        "A oferta de disciplina informada não pertence ao curso especificado.");
            }
        }

        if (evento.getTurmaBaseId() != null) {
            TurmaBase turma = turmaBaseRepository.findById(evento.getTurmaBaseId())
                    .orElseThrow(() -> new BusinessException(
                            "Turma base não encontrada para o id: " + evento.getTurmaBaseId()));
            if (evento.getCursoId() != null && !evento.getCursoId().equals(turma.getCursoId())) {
                throw new BusinessException("A turma base informada não pertence ao curso do evento.");
            }
        }

        if (evento.getFaixaHorarioId() != null
                && !faixaHorarioCampusRepository.existsById(evento.getFaixaHorarioId())) {
            throw new BusinessException(
                    "Faixa de horário do campus não encontrada para o id: " + evento.getFaixaHorarioId());
        }
    }

    /**
     * Valida autorização de escrita nas Camadas 1 (GERAL_CAMPUS), 2B (GERAL_CURSO) e 3 (DISCIPLINA):
     * <ul>
     *     <li>SUPER_ADMIN escreve em todas as camadas.</li>
     *     <li>ADMIN_CURSO (vigente) e DOCENTE (ativo) escrevem nas Camadas 2B e 3 do seu curso.</li>
     *     <li>MandatoDA vigente escreve apenas eventos estudantis ({@code EVENTO_ESTUDANTIL}) na Camada 2B do seu curso.</li>
     *     <li>Estudante comum não possui permissão de escrita em nenhuma das Camadas 1 a 3.</li>
     * </ul>
     */
    private void validarPermissaoEscrita(Long usuarioId, EventoAcademico evento) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }

        CamadaEventoEnum camada = evento.getCamada();
        Long cursoId = evento.getCursoId();
        Set<Long> cursosComMandatoDa = scopedRbacService.obterCursosComMandatoDaVigente(usuarioId);
        boolean ehMandatoDaVigenteEmAlgumCurso = !cursosComMandatoDa.isEmpty();

        if (camada == CamadaEventoEnum.GERAL_CAMPUS) {
            if (ehMandatoDaVigenteEmAlgumCurso) {
                throw new BusinessException(
                        "Acesso negado: mandato do Diretório Acadêmico pode escrever apenas eventos estudantis na Camada 2B do seu curso.");
            }
            if (PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
                throw new BusinessException(
                        "Acesso negado: estudante comum não possui permissão de escrita nas Camadas 1 a 3.");
            }
            throw new BusinessException(
                    "Acesso negado: apenas SUPER_ADMIN possui permissão de escrita na Camada 1 (GERAL_CAMPUS).");
        }

        if (camada == CamadaEventoEnum.GERAL_CURSO) {
            if (cursoId == null) {
                if (evento.getTipoEvento() != TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL) {
                    throw new BusinessException(
                            "Acesso negado: apenas eventos estudantis conjuntos (EVENTO_ESTUDANTIL) podem ser cadastrados na Camada 2B sem curso específico.");
                }
                boolean ehAdminCursoVigenteEmAlgumCurso = !scopedRbacService
                        .obterCursosComAdminVigente(usuarioId)
                        .isEmpty();
                if (ehAdminCursoVigenteEmAlgumCurso || ehMandatoDaVigenteEmAlgumCurso) {
                    return;
                }
                if (PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
                    throw new BusinessException(
                            "Acesso negado: estudante comum sem mandato vigente do Diretório Acadêmico não pode cadastrar eventos conjuntos.");
                }
                throw new BusinessException(
                        "Acesso negado: apenas mandato vigente do Diretório Acadêmico, coordenação de curso ou SUPER_ADMIN pode cadastrar evento conjunto do DA.");
            }

            if (scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)
                    || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId)) {
                return;
            }
            if (scopedRbacService.possuiMandatoDaVigente(usuarioId, cursoId)) {
                if (evento.getTipoEvento() != TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL) {
                    throw new BusinessException(
                            "Acesso negado: mandato do Diretório Acadêmico vigente só pode escrever eventos estudantis (EVENTO_ESTUDANTIL) na Camada 2B do seu curso.");
                }
                return;
            }
            if (ehMandatoDaVigenteEmAlgumCurso) {
                throw new BusinessException(
                        "Acesso negado: mandato do Diretório Acadêmico só pode escrever eventos estudantis na Camada 2B do seu próprio curso ou em formato conjunto (sem curso específico).");
            }
            if (PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
                throw new BusinessException(
                        "Acesso negado: estudante comum não possui permissão de escrita nas Camadas 1 a 3.");
            }
            throw new BusinessException(
                    "Acesso negado: usuário sem permissão de escrita na Camada 2B para o curso ID: " + cursoId);
        }

        if (camada == CamadaEventoEnum.DISCIPLINA) {
            if (scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)
                    || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId)) {
                return;
            }
            if (ehMandatoDaVigenteEmAlgumCurso) {
                throw new BusinessException(
                        "Acesso negado: mandato do Diretório Acadêmico pode escrever apenas eventos estudantis na Camada 2B do seu curso e não na Camada 3 (DISCIPLINA).");
            }
            if (PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
                throw new BusinessException(
                        "Acesso negado: estudante comum não possui permissão de escrita nas Camadas 1 a 3.");
            }
            throw new BusinessException(
                    "Acesso negado: usuário sem permissão de escrita na Camada 3 (DISCIPLINA) para o curso ID: " + cursoId);
        }
    }

    private void validarPermissaoExtensaoProva(Long usuarioId, EventoAcademico prova) {
        Usuario usuario = obterUsuarioAtivo(usuarioId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        Long cursoId = prova.getCursoId();
        boolean autorizado = cursoId != null && (
                scopedRbacService.possuiPermissaoAdminCurso(usuarioId, cursoId)
                        || scopedRbacService.possuiPermissaoDocenteNoCurso(usuarioId, cursoId)
        );
        if (!autorizado) {
            throw new BusinessException(
                    "Acesso negado: apenas docente vinculado ao curso, coordenador do curso ou SUPER_ADMIN pode estender o horário de uma prova.");
        }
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

    private Page<EventoAcademico> filtrarNaoPassadosEPaginar(
            List<EventoAcademico> eventos, Pageable pageable) {
        if (eventos == null || eventos.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        final LocalDate hojeBahia = LocalDate.now(ZONA_BAHIA);
        List<EventoAcademico> filtrados = eventos.stream()
                .filter(evento -> evento != null
                        && (evento.getDataEvento() == null || !evento.getDataEvento().isBefore(hojeBahia)))
                .toList();
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(filtrados, Pageable.unpaged(), filtrados.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), filtrados.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtrados.size());
        return new PageImpl<>(filtrados.subList(inicio, fim), pageable, filtrados.size());
    }

    private Page<EventoAcademico> filtrarEPaginarEventos(
            List<EventoAcademico> eventos,
            Set<Long> cursosPermitidos,
            boolean permitirGeralCampusSemCurso,
            Pageable pageable) {
        if (eventos == null || eventos.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        final LocalDate hojeBahia = LocalDate.now(ZONA_BAHIA);
        final Set<Long> cursosAutorizados = cursosPermitidos != null ? Set.copyOf(cursosPermitidos) : Set.of();
        final boolean incluirGeralCampus = permitirGeralCampusSemCurso;

        List<EventoAcademico> filtrados = eventos.stream()
                .filter(evento -> evento != null
                        && (evento.getDataEvento() == null || !evento.getDataEvento().isBefore(hojeBahia)))
                .filter(evento -> {
                    if (evento.getCursoId() != null) {
                        return cursosAutorizados.contains(evento.getCursoId());
                    }
                    if (ehEventoConjuntoDa(evento)) {
                        return true;
                    }
                    return incluirGeralCampus && evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS;
                })
                .toList();

        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(filtrados, Pageable.unpaged(), filtrados.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), filtrados.size());
        int fim = Math.min(inicio + pageable.getPageSize(), filtrados.size());
        return new PageImpl<>(filtrados.subList(inicio, fim), pageable, filtrados.size());
    }

    private boolean ehEventoConjuntoDa(EventoAcademico evento) {
        return evento != null
                && evento.getCamada() == CamadaEventoEnum.GERAL_CURSO
                && evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL
                && evento.getCursoId() == null;
    }

    private void validarCursoExistente(Long cursoId) {
        if (cursoId == null || !cursoRepository.existsById(cursoId)) {
            throw new BusinessException("Curso não encontrado para o id: " + cursoId);
        }
    }

    private List<FaixaHorarioCampus> localizarFaixasHorarioSeguintes(FaixaHorarioCampus faixaAtual) {
        List<FaixaHorarioCampus> candidatas = faixaHorarioCampusRepository.findAll().stream()
                .filter(f -> Boolean.TRUE.equals(f.getAtiva()))
                .filter(f -> !f.getId().equals(faixaAtual.getId()))
                .filter(f -> f.getHoraInicio() != null
                        && faixaAtual.getHoraFim() != null
                        && !f.getHoraInicio().isBefore(faixaAtual.getHoraFim()))
                .sorted(Comparator.comparing(FaixaHorarioCampus::getHoraInicio)
                        .thenComparing(FaixaHorarioCampus::getOrdem))
                .toList();

        if (candidatas.isEmpty()) {
            return List.of();
        }

        LocalTime menorHoraInicioSeguinte = candidatas.get(0).getHoraInicio();
        return candidatas.stream()
                .filter(f -> menorHoraInicioSeguinte.equals(f.getHoraInicio()))
                .toList();
    }

    private Set<Long> obterEstudantesParticipantesProva(EventoAcademico prova) {
        if (prova.getOfertaDisciplinaId() != null) {
            return matriculaRepository
                    .findByOfertaDisciplinaIdAndStatus(prova.getOfertaDisciplinaId(), StatusMatriculaEnum.CURSANDO)
                    .stream()
                    .map(Matricula::getPerfilEstudanteId)
                    .collect(Collectors.toSet());
        }
        if (prova.getTurmaBaseId() != null) {
            return perfilEstudanteRepository
                    .findByTurmaBaseId(prova.getTurmaBaseId(), Pageable.unpaged())
                    .stream()
                    .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                    .map(PerfilEstudante::getId)
                    .collect(Collectors.toSet());
        }
        return Set.of();
    }

    private int contarIntersecao(Set<Long> conjuntoA, Set<Long> conjuntoB) {
        if (conjuntoA.isEmpty() || conjuntoB.isEmpty()) {
            return 0;
        }
        Set<Long> menor = conjuntoA.size() <= conjuntoB.size() ? conjuntoA : conjuntoB;
        Set<Long> maior = menor == conjuntoA ? conjuntoB : conjuntoA;
        int count = 0;
        for (Long id : menor) {
            if (maior.contains(id)) {
                count++;
            }
        }
        return count;
    }

    private WebPushPayload montarPayloadExtensaoProva(
            EventoAcademico prova,
            int minutosAdicionados,
            int minutosExtensaoTotal,
            Long sessaoSeguinteId,
            String faixaSeguinteCodigo,
            int qtdAlunosEmComum,
            String justificativa) {
        String titulo = "SincronIF — Extensão de prova no horário anterior";
        String sufixoJustificativa = justificativa != null ? " Motivo: " + justificativa : "";
        String mensagem = String.format(
                "A prova \"%s\" foi estendida em +%d min (total: +%d min). %d estudante(s) em comum podem chegar atrasados à sessão #%d (%s).%s",
                prova.getTitulo(),
                minutosAdicionados,
                minutosExtensaoTotal,
                qtdAlunosEmComum,
                sessaoSeguinteId,
                faixaSeguinteCodigo,
                sufixoJustificativa
        );
        return new WebPushPayload(
                titulo,
                mensagem,
                sessaoSeguinteId,
                "extensao-prova-" + prova.getId() + "-sessao-" + sessaoSeguinteId
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> resolverOfertasDoDocenteAutenticado() {
        final Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Set.of();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()));
        if (usuarioOpt.isEmpty() || usuarioOpt.get().getPapelPrincipal() != PapelUsuarioEnum.DOCENTE) {
            return Set.of();
        }
        Optional<PerfilDocente> perfilOpt = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));
        if (perfilOpt.isEmpty()) {
            return Set.of();
        }
        return ofertaDisciplinaRepository.findAtivasPorDocente(perfilOpt.get().getId()).stream()
                .map(OfertaDisciplina::getId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
    }
}
