package br.com.ifba.motorconflito.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService;
import br.com.ifba.docente.service.PerfilDocenteService;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.ClassificacaoSlotEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.motorconflito.dto.AlunoImpactadoDocenteDto;
import br.com.ifba.motorconflito.dto.AlunosImpactadosPorDocenteResponseDto;
import br.com.ifba.motorconflito.dto.DeteccaoConflitoResponseDto;
import br.com.ifba.motorconflito.dto.ItemConflitoDetectadoDto;
import br.com.ifba.motorconflito.dto.OpcaoSlotRanqueadoDto;
import br.com.ifba.motorconflito.dto.SugestaoSlotsResponseDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.motorconflito.strategy.ContextoRegraModalidade;
import br.com.ifba.motorconflito.strategy.IRegraModalidadeStrategy;
import br.com.ifba.motorconflito.strategy.RegraModalidadeFactory;
import br.com.ifba.motorconflito.strategy.RegraModalidadeViolacao;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Motor 100% determinístico de detecção de conflitos, validação normativa por modalidade
 * (Strategy + Factory), apuração RF14 de alunos impactados por docente e ranqueamento de
 * slots (0 a 100, VERDE ou AMARELO) para datas de prova e reposições — executado sempre
 * antes de qualquer chamada à IA (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class MotorConflitoEReposicaoService implements MotorConflitoEReposicaoIService {

    private static final int LIMITE_PADRAO_SUGESTOES = 15;
    private static final int LIMITE_MAXIMO_SUGESTOES = 50;
    private static final int JANELA_PADRAO_DIAS = 30;
    private static final int SCORE_CORTE_VERDE = 75;
    private static final long DURACAO_MAXIMA_FAIXA_SIMPLES_MIN = 120L;
    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");
    private static final DateTimeFormatter HORA_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> FAIXAS_NOTURNAS_OFICIAIS = Set.of("N12", "N34", "N56");
    private static final Pattern PADRAO_FAIXA_DOIS_DIGITOS = Pattern.compile("^([MNV])(\\d)(\\d)(?:_.*)?$");

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_INATIVOS = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private static final EnumSet<TipoEventoAcademicoEnum> TIPOS_AVALIATIVOS_EXTENSAO = EnumSet.of(
            TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
            TipoEventoAcademicoEnum.ENTREGA_TRABALHO,
            TipoEventoAcademicoEnum.SEMINARIO,
            TipoEventoAcademicoEnum.DEFESA_TCC
    );

    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final HorarioOfertaRepository horarioOfertaRepository;
    private final MatriculaRepository matriculaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final UsuarioRepository usuarioRepository;
    private final CursoRepository cursoRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final TurmaBaseRepository turmaBaseRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final EventoPessoalRepository eventoPessoalRepository;
    private final RegraModalidadeFactory regraModalidadeFactory;
    private final ScopedRbacService scopedRbacService;

    /**
     * Detecta determinísticamente todos os conflitos para um {@link EventoAcademico}:
     * <ul>
     *     <li>Colisões com outros eventos acadêmicos no mesmo dia/horário com severidade
     *         {@code MODERADA} (PREVISTO/EM_ALINHAMENTO) ou {@code CRITICA} (CONFIRMADO).</li>
     *     <li>Disponibilidade multi-curso do(s) docente(s) envolvido(s).</li>
     *     <li>Disponibilidade da agenda privada (Camada 4) do(s) docente(s), sem vazar conteúdo privado.</li>
     *     <li>Regras normativas da modalidade via {@link RegraModalidadeFactory} (Res. 23/2019:
     *         máx 7h-aula/dia, devolução 48h antes da próxima prova e alerta agregado NAPNE).</li>
     * </ul>
     */
    @Override
    @Transactional(readOnly = true)
    public DeteccaoConflitoResponseDto detectarConflitos(EventoAcademico evento, Long usuarioAutenticadoId) {
        if (evento == null) {
            throw new BusinessException("O evento acadêmico é obrigatório para detecção de conflitos.");
        }
        Long cursoEscopoId = resolverCursoEscopo(evento.getCursoId(), evento.getOfertaDisciplinaId());
        validarPermissaoDocenteOuGestao(usuarioAutenticadoId, cursoEscopoId);
        return detectarConflitos(evento);
    }

    @Override
    @Transactional(readOnly = true)
    public DeteccaoConflitoResponseDto detectarConflitos(EventoAcademico evento) {
        if (evento == null || evento.getDataEvento() == null) {
            throw new BusinessException("O evento acadêmico e sua data são obrigatórios para detecção de conflitos.");
        }
        if (evento.getStatus() == null) {
            evento.setStatus(StatusEventoAcademicoEnum.PREVISTO);
        }

        List<ItemConflitoDetectadoDto> conflitos = new ArrayList<>();
        LocalDate dataEvento = evento.getDataEvento();

        Map<Long, FaixaHorarioCampus> faixasPorId = carregarFaixasPorId();
        FaixaHorarioCampus faixaEvento = evento.getFaixaHorarioId() != null
                ? faixasPorId.get(evento.getFaixaHorarioId())
                : null;

        OfertaDisciplina ofertaEvento = evento.getOfertaDisciplinaId() != null
                ? ofertaDisciplinaRepository.findById(evento.getOfertaDisciplinaId())
                        .orElseThrow(() -> new BusinessException(
                                "Oferta de disciplina não encontrada para o id: " + evento.getOfertaDisciplinaId()))
                : null;

        Long cursoId = evento.getCursoId() != null
                ? evento.getCursoId()
                : (ofertaEvento != null ? ofertaEvento.getCursoId() : null);

        Set<Long> estudantesDoEvento = obterEstudantesDoEvento(evento);
        List<SessaoAula> sessoesAtivasDoDia = sessaoAulaRepository
                .findByDataAulaAndExcluidoEmIsNull(dataEvento)
                .stream()
                .filter(s -> !STATUS_SESSAO_INATIVOS.contains(s.getStatus()))
                .toList();

        // Mapa ofertaId -> estudantes CURSANDO para sessões e eventos do dia
        List<EventoAcademico> eventosDoDia = eventoAcademicoRepository
                .findByDataEventoAndExcluidoEmIsNull(dataEvento)
                .stream()
                .filter(e -> e.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                .filter(e -> evento.getId() == null || !evento.getId().equals(e.getId()))
                .toList();

        Set<Long> ofertasRelacionadasIds = new HashSet<>();
        sessoesAtivasDoDia.forEach(s -> ofertasRelacionadasIds.add(s.getOfertaDisciplinaId()));
        eventosDoDia.stream()
                .map(EventoAcademico::getOfertaDisciplinaId)
                .filter(id -> id != null)
                .forEach(ofertasRelacionadasIds::add);
        if (evento.getOfertaDisciplinaId() != null) {
            ofertasRelacionadasIds.add(evento.getOfertaDisciplinaId());
        }

        Map<Long, Set<Long>> estudantesPorOferta = mapearEstudantesCursandoPorOferta(ofertasRelacionadasIds);

        // 1. Conflitos com outros eventos acadêmicos no mesmo dia/horário (MODERADA para PREVISTO, CRITICA para CONFIRMADO)
        for (EventoAcademico outro : eventosDoDia) {
            Set<Long> estudantesOutro = obterEstudantesDeEventoExistente(outro, estudantesPorOferta);
            int alunosEmComum = contarIntersecao(estudantesDoEvento, estudantesOutro);
            boolean mesmoCursoSemOferta = alunosEmComum == 0
                    && cursoId != null
                    && cursoId.equals(outro.getCursoId())
                    && outro.getOfertaDisciplinaId() == null
                    && evento.getOfertaDisciplinaId() == null;

            if (alunosEmComum == 0 && !mesmoCursoSemOferta) {
                continue;
            }

            FaixaHorarioCampus faixaOutro = outro.getFaixaHorarioId() != null
                    ? faixasPorId.get(outro.getFaixaHorarioId())
                    : null;
            boolean sobreposicaoHorario = horariosSobrepoem(
                    evento.getFaixaHorarioId(), faixaEvento,
                    outro.getFaixaHorarioId(), faixaOutro
            );
            boolean ambosProvas = evento.ehProva() && outro.ehProva();
            boolean extensaoFaixaAnterior = eventoEstendeSobreFaixaPosterior(evento, faixaEvento, faixaOutro)
                    || eventoEstendeSobreFaixaPosterior(outro, faixaOutro, faixaEvento);

            if (!sobreposicaoHorario && !ambosProvas && !extensaoFaixaAnterior) {
                continue;
            }

            SeveridadeConflitoEnum severidade = resolverSeveridadePorStatus(evento.getStatus(), outro.getStatus());
            String codigo = ambosProvas
                    ? "CONFLITO_MULTIPLAS_PROVAS_MESMO_DIA"
                    : (sobreposicaoHorario ? "CONFLITO_HORARIO_EVENTO" : "CONFLITO_IMPACTO_EVENTO_MESMO_DIA");

            conflitos.add(new ItemConflitoDetectadoDto(
                    codigo,
                    "EVENTO_ACADEMICO",
                    severidade,
                    outro.getId(),
                    null,
                    alunosEmComum,
                    String.format(
                            "Conflito (%s) com o evento \"%s\" (status %s) na data %s afetando %d estudante(s) em comum.",
                            severidade, outro.getTitulo(), outro.getStatus(), dataEvento, alunosEmComum
                    )
            ));
        }

        // 2. Disponibilidade multi-curso e Camada 4 do(s) docente(s) da oferta
        boolean disponivelMultiCurso = true;
        boolean disponivelCamada4 = true;
        Set<Long> docentesDoEventoIds = resolverDocentesDoEvento(ofertaEvento);

        for (Long docenteId : docentesDoEventoIds) {
            // 2a. Verificação multi-curso (sessões ativas do docente em qualquer curso na mesma data/horário)
            List<SessaoAula> sessoesDocenteNoDia = sessaoAulaRepository
                    .findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(docenteId, dataEvento)
                    .stream()
                    .filter(s -> !STATUS_SESSAO_INATIVOS.contains(s.getStatus()))
                    .filter(s -> evento.getOfertaDisciplinaId() == null
                            || !evento.getOfertaDisciplinaId().equals(s.getOfertaDisciplinaId()))
                    .toList();

            Optional<PerfilDocente> perfilDocenteOpt = perfilDocenteRepository.findById(docenteId);
            String nomeDocenteConflito = resolverNomeDocentePorPerfil(perfilDocenteOpt.orElse(null), docenteId);

            for (SessaoAula sessaoDocente : sessoesDocenteNoDia) {
                FaixaHorarioCampus faixaSessao = faixasPorId.get(sessaoDocente.getFaixaHorarioId());
                if (horariosSobrepoem(
                        evento.getFaixaHorarioId(), faixaEvento,
                        sessaoDocente.getFaixaHorarioId(), faixaSessao)) {
                    disponivelMultiCurso = false;
                    boolean outroCurso = cursoId != null && !cursoId.equals(sessaoDocente.getCursoId());
                    SeveridadeConflitoEnum severidade =
                            (evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                                    || sessaoDocente.getStatus() == StatusSessaoAulaEnum.CONFIRMADA)
                                    ? SeveridadeConflitoEnum.CRITICA
                                    : SeveridadeConflitoEnum.MODERADA;

                    conflitos.add(new ItemConflitoDetectadoDto(
                            outroCurso ? "CONFLITO_DOCENTE_MULTICURSO" : "CONFLITO_DOCENTE_MESMO_CURSO",
                            "DISPONIBILIDADE_DOCENTE_MULTICURSO",
                            severidade,
                            sessaoDocente.getId(),
                            null,
                            0,
                            String.format(
                                    "%s já possui sessão ativa #%d (curso #%d%s, faixa %s) no mesmo horário em %s.",
                                    nomeDocenteConflito,
                                    sessaoDocente.getId(),
                                    sessaoDocente.getCursoId(),
                                    outroCurso ? " - atuação multi-curso" : "",
                                    faixaSessao != null ? faixaSessao.getCodigo() : String.valueOf(sessaoDocente.getFaixaHorarioId()),
                                    dataEvento
                            )
                    ));
                }
            }

            // 2b. Verificação da agenda pessoal Camada 4 do docente (LGPD/privacidade: sem expor título/descrição)
            if (perfilDocenteOpt.isPresent()) {
                Long usuarioDocenteId = perfilDocenteOpt.get().getUsuarioId();
                List<EventoPessoal> compromissosCamada4 = eventoPessoalRepository
                        .findByUsuarioIdAndDataEventoAndConcluidoFalse(usuarioDocenteId, dataEvento);

                for (EventoPessoal compromisso : compromissosCamada4) {
                    boolean sobrepoe = faixaEvento == null
                            || compromisso.sobrepoeIntervalo(faixaEvento.getHoraInicio(), faixaEvento.getHoraFim());
                    if (sobrepoe) {
                        disponivelCamada4 = false;
                        SeveridadeConflitoEnum severidade =
                                evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                                        ? SeveridadeConflitoEnum.CRITICA
                                        : SeveridadeConflitoEnum.MODERADA;

                        String janelaTexto = (compromisso.getHoraInicio() != null && compromisso.getHoraFim() != null)
                                ? compromisso.getHoraInicio().format(HORA_FORMATTER)
                                        + "-" + compromisso.getHoraFim().format(HORA_FORMATTER)
                                : "dia inteiro";

                        conflitos.add(new ItemConflitoDetectadoDto(
                                "INDISPONIBILIDADE_DOCENTE_CAMADA_4",
                                "DISPONIBILIDADE_DOCENTE_CAMADA_4",
                                severidade,
                                docenteId,
                                null,
                                0,
                                String.format(
                                        "%s possui indisponibilidade registrada na Camada 4 (agenda privada) em %s (%s).",
                                        nomeDocenteConflito, dataEvento, janelaTexto
                                )
                        ));
                    }
                }
            }
        }

        // 3. Regras normativas da modalidade via RegraModalidadeFactory (Strategy - ex.: Res. 23/2019 Superior)
        String modalidadeCodigo = null;
        int qtdEstudantesNapne = 0;

        if (cursoId != null) {
            Curso curso = cursoRepository.findById(cursoId)
                    .orElseThrow(() -> new BusinessException("Curso não encontrado para o id: " + cursoId));
            IRegraModalidadeStrategy strategy = regraModalidadeFactory.obterPorModalidadeId(curso.getModalidadeId());
            modalidadeCodigo = strategy.getCodigoModalidade();

            int temposEvento = faixaEvento != null && faixaEvento.getQuantidadeTempos() != null
                    ? faixaEvento.getQuantidadeTempos()
                    : 2;

            CargaHorariaDiaResumo cargaDia = calcularCargaHorariaMaximaDia(
                    evento,
                    estudantesDoEvento,
                    sessoesAtivasDoDia,
                    estudantesPorOferta,
                    faixasPorId,
                    temposEvento,
                    strategy.getMaxHorasAulaPorDia()
            );

            List<EventoAcademico> provasDaOferta = evento.getOfertaDisciplinaId() != null
                    ? eventoAcademicoRepository
                            .findByOfertaDisciplinaIdAndTipoEventoAndExcluidoEmIsNullOrderByDataEventoAsc(
                                    evento.getOfertaDisciplinaId(), TipoEventoAcademicoEnum.PROVA_PRESENCIAL)
                    : List.of();

            qtdEstudantesNapne = contarEstudantesNapne(estudantesDoEvento);

            ContextoRegraModalidade contexto = new ContextoRegraModalidade(
                    evento,
                    cargaDia.horasAulaMaximo(),
                    cargaDia.qtdEstudantesExcedendoLimite(),
                    provasDaOferta,
                    qtdEstudantesNapne
            );

            List<RegraModalidadeViolacao> violacoes = strategy.avaliarRegrasEvento(contexto);
            for (RegraModalidadeViolacao violacao : violacoes) {
                conflitos.add(new ItemConflitoDetectadoDto(
                        violacao.codigoRegra(),
                        "REGRA_MODALIDADE",
                        violacao.severidade(),
                        evento.getId(),
                        violacao.normaReferencia(),
                        violacao.qtdEstudantesAfetados(),
                        violacao.mensagem()
                ));
            }
        }

        int totalCriticos = (int) conflitos.stream()
                .filter(c -> c.getSeveridade() == SeveridadeConflitoEnum.CRITICA)
                .count();
        int totalModerados = (int) conflitos.stream()
                .filter(c -> c.getSeveridade() == SeveridadeConflitoEnum.MODERADA)
                .count();

        SeveridadeConflitoEnum severidadeMaxima = null;
        if (totalCriticos > 0) {
            severidadeMaxima = SeveridadeConflitoEnum.CRITICA;
        } else if (totalModerados > 0) {
            severidadeMaxima = SeveridadeConflitoEnum.MODERADA;
        } else if (!conflitos.isEmpty()) {
            severidadeMaxima = SeveridadeConflitoEnum.INFORMATIVA;
        }

        boolean possuiConflito = totalCriticos > 0 || totalModerados > 0;
        log.info("Detecção determinística concluída para data={} modalidade={}: criticos={} moderados={} napne={}",
                dataEvento, modalidadeCodigo, totalCriticos, totalModerados, qtdEstudantesNapne);

        return new DeteccaoConflitoResponseDto(
                evento.getId(),
                dataEvento,
                modalidadeCodigo,
                possuiConflito,
                severidadeMaxima,
                totalCriticos,
                totalModerados,
                disponivelMultiCurso,
                disponivelCamada4,
                qtdEstudantesNapne > 0,
                qtdEstudantesNapne,
                conflitos
        );
    }

    @Override
    @Transactional(readOnly = true)
    public DeteccaoConflitoResponseDto detectarConflitosPorEventoId(Long eventoId, Long usuarioAutenticadoId) {
        EventoAcademico evento = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(eventoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento acadêmico não encontrado para o id: " + eventoId));
        validarPermissaoDocenteOuGestao(usuarioAutenticadoId, evento.getCursoId());
        return detectarConflitos(evento);
    }

    @Override
    @Transactional(readOnly = true)
    public AlunosImpactadosPorDocenteResponseDto listarAlunosImpactadosPorDocente(
            Long eventoId, Long docenteId, Long usuarioAutenticadoId) {
        EventoAcademico evento = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(eventoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento acadêmico não encontrado para o id: " + eventoId));
        Long docenteAutorizadoId = resolverDocenteAutorizadoRf14(
                usuarioAutenticadoId, evento.getCursoId(), docenteId);
        return listarAlunosImpactadosPorDocente(eventoId, docenteAutorizadoId);
    }

    /**
     * RF14: Lista de forma determinística e minimizada (LGPD) quais estudantes vinculados às
     * aulas/ofertas de um docente específico são impactados por um determinado {@link EventoAcademico}.
     */
    @Override
    @Transactional(readOnly = true)
    public AlunosImpactadosPorDocenteResponseDto listarAlunosImpactadosPorDocente(
            Long eventoId, Long docenteId) {
        PerfilDocente perfilDocente = (docenteId != null)
                ? perfilDocenteRepository.findById(docenteId).orElse(null)
                : null;
        if (perfilDocente == null) {
            throw new BusinessException("Perfil docente não encontrado para o id: " + docenteId);
        }

        EventoAcademico evento = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(eventoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento acadêmico não encontrado para o id: " + eventoId));

        String docenteNome = resolverNomeDocentePorPerfil(perfilDocente, docenteId);
        String docenteSiape = perfilDocente.getSiape();
        String abrangenciaImpacto = classificarAbrangenciaImpacto(evento);
        boolean todosAlunosImpactados = "CAMPUS".equals(abrangenciaImpacto);

        // Ofertas ativas pertencentes exclusivamente ao docente autorizado
        List<OfertaDisciplina> ofertasAtivasDocente = ofertaDisciplinaRepository
                .findByDocenteResponsavelIdOrDocenteApoioId(docenteId, docenteId)
                .stream()
                .filter(o -> o.getId() != null && Boolean.TRUE.equals(o.getAtiva()))
                .toList();
        Set<Long> ofertasAtivasDocenteIds = ofertasAtivasDocente.stream()
                .map(OfertaDisciplina::getId)
                .collect(Collectors.toSet());

        boolean eventoDaPropriaOferta = evento.getOfertaDisciplinaId() != null
                && ofertasAtivasDocenteIds.contains(evento.getOfertaDisciplinaId());

        Set<Long> estudantesDoEvento = eventoDaPropriaOferta
                ? Set.of()
                : obterEstudantesDoEvento(evento);

        // Regra estrita de sobreposição de horário para eventos de outro docente / curso / campus
        if (!eventoDaPropriaOferta
                && (evento.getDataEvento() == null
                || evento.getFaixaHorarioId() == null
                || (!todosAlunosImpactados && estudantesDoEvento.isEmpty()))) {
            return new AlunosImpactadosPorDocenteResponseDto(
                    evento.getId(),
                    evento.getTitulo(),
                    evento.getDataEvento(),
                    docenteId,
                    docenteNome,
                    docenteSiape,
                    abrangenciaImpacto,
                    todosAlunosImpactados,
                    0,
                    0,
                    List.of());
        }

        Map<Long, FaixaHorarioCampus> faixasPorId = carregarFaixasPorId();

        // Sessões do próprio docente na data do evento (docente efetivo ou ofertas em que atua)
        List<SessaoAula> todasSessoesDocenteNoDia = new ArrayList<>();
        Set<Long> sessoesIdsVistas = new HashSet<>();
        if (evento.getDataEvento() != null) {
            List<SessaoAula> sessoesPorDocenteEfetivo = sessaoAulaRepository
                    .findByDocenteEfetivoIdAndDataAulaAndExcluidoEmIsNull(docenteId, evento.getDataEvento());
            if (sessoesPorDocenteEfetivo != null) {
                for (SessaoAula s : sessoesPorDocenteEfetivo) {
                    if (s != null && (s.getId() == null || sessoesIdsVistas.add(s.getId()))) {
                        todasSessoesDocenteNoDia.add(s);
                    }
                }
            }
            if (!ofertasAtivasDocenteIds.isEmpty()) {
                List<SessaoAula> sessoesPorOferta = sessaoAulaRepository
                        .findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                                ofertasAtivasDocenteIds, evento.getDataEvento(), evento.getDataEvento());
                if (sessoesPorOferta != null) {
                    for (SessaoAula s : sessoesPorOferta) {
                        if (s != null && (s.getId() == null || sessoesIdsVistas.add(s.getId()))) {
                            todasSessoesDocenteNoDia.add(s);
                        }
                    }
                }
            }
        }

        Set<Long> ofertasComSessaoMaterializadaNoDia = new HashSet<>();
        for (SessaoAula s : todasSessoesDocenteNoDia) {
            if (s.getOfertaDisciplinaId() != null) {
                ofertasComSessaoMaterializadaNoDia.add(s.getOfertaDisciplinaId());
            }
        }

        Map<Long, List<HorarioOferta>> horariosRegularesPorOferta = Map.of();
        DiaSemanaEnum diaSemanaEfetivo = null;
        if (!eventoDaPropriaOferta) {
            Set<Long> ofertasSemSessaoNoDiaIds = ofertasAtivasDocenteIds.stream()
                    .filter(id -> !ofertasComSessaoMaterializadaNoDia.contains(id))
                    .collect(Collectors.toSet());
            if (!ofertasSemSessaoNoDiaIds.isEmpty()) {
                diaSemanaEfetivo = resolverDiaSemanaEfetivoData(evento.getDataEvento());
                if (diaSemanaEfetivo != null) {
                    horariosRegularesPorOferta = DocenteImpactoEnriquecimentoService.agruparHorariosPorOferta(
                            horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(ofertasSemSessaoNoDiaIds));
                }
            }
        }

        List<DocenteImpactoEnriquecimentoService.VinculoImpactoDocente> vinculosDocente =
                DocenteImpactoEnriquecimentoService.resolverVinculosDocenteImpactadosPorEvento(
                        evento,
                        docenteId,
                        ofertasAtivasDocenteIds,
                        todasSessoesDocenteNoDia,
                        horariosRegularesPorOferta,
                        faixasPorId,
                        diaSemanaEfetivo
                );

        if (vinculosDocente.isEmpty()) {
            return new AlunosImpactadosPorDocenteResponseDto(
                    evento.getId(),
                    evento.getTitulo(),
                    evento.getDataEvento(),
                    docenteId,
                    docenteNome,
                    docenteSiape,
                    abrangenciaImpacto,
                    todosAlunosImpactados,
                    0,
                    0,
                    List.of());
        }

        Set<Long> ofertasDocenteIds = vinculosDocente.stream()
                .map(DocenteImpactoEnriquecimentoService.VinculoImpactoDocente::ofertaDisciplinaId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, Set<Long>> estudantesPorOfertaDocente = mapearEstudantesCursandoPorOferta(ofertasDocenteIds);

        List<DocenteImpactoEnriquecimentoService.EstudanteVinculoImpactoDocente> vinculosEstudantes =
                DocenteImpactoEnriquecimentoService.calcularEstudantesImpactadosPorEventoParaDocente(
                        evento,
                        vinculosDocente,
                        ofertasAtivasDocenteIds,
                        estudantesDoEvento,
                        estudantesPorOfertaDocente,
                        null
                );

        Set<Long> estudantesImpactadosIds = vinculosEstudantes.stream()
                .map(DocenteImpactoEnriquecimentoService.EstudanteVinculoImpactoDocente::perfilEstudanteId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (estudantesImpactadosIds.isEmpty()) {
            return new AlunosImpactadosPorDocenteResponseDto(
                    evento.getId(),
                    evento.getTitulo(),
                    evento.getDataEvento(),
                    docenteId,
                    docenteNome,
                    docenteSiape,
                    abrangenciaImpacto,
                    todosAlunosImpactados,
                    0,
                    0,
                    List.of());
        }

        Map<Long, PerfilEstudante> perfisPorId = perfilEstudanteRepository.findAllById(estudantesImpactadosIds)
                .stream()
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .collect(Collectors.toMap(PerfilEstudante::getId, Function.identity()));

        Set<Long> usuariosIds = perfisPorId.values().stream()
                .map(PerfilEstudante::getUsuarioId)
                .collect(Collectors.toSet());
        Map<Long, Usuario> usuariosPorId = usuarioRepository.findAllById(usuariosIds).stream()
                .collect(Collectors.toMap(Usuario::getId, Function.identity()));

        Map<Long, OfertaDisciplina> ofertasPorId = ofertasDocenteIds.isEmpty()
                ? Map.of()
                : ofertaDisciplinaRepository.findAllById(ofertasDocenteIds).stream()
                        .filter(o -> o.getId() != null)
                        .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));

        Set<Long> disciplinaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(d -> d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        Set<Long> turmaIds = new HashSet<>();
        ofertasPorId.values().stream()
                .map(OfertaDisciplina::getTurmaBaseId)
                .filter(id -> id != null)
                .forEach(turmaIds::add);
        perfisPorId.values().stream()
                .map(PerfilEstudante::getTurmaBaseId)
                .filter(id -> id != null)
                .forEach(turmaIds::add);
        Map<Long, TurmaBase> turmasPorId = turmaIds.isEmpty()
                ? Map.of()
                : turmaBaseRepository.findAllById(turmaIds).stream()
                        .filter(t -> t.getId() != null)
                        .collect(Collectors.toMap(TurmaBase::getId, Function.identity(), (a, b) -> a));

        Set<Long> cursoIds = new HashSet<>();
        ofertasPorId.values().stream()
                .map(OfertaDisciplina::getCursoId)
                .filter(id -> id != null)
                .forEach(cursoIds::add);
        perfisPorId.values().stream()
                .map(PerfilEstudante::getCursoId)
                .filter(id -> id != null)
                .forEach(cursoIds::add);
        Map<Long, Curso> cursosPorId = cursoIds.isEmpty()
                ? Map.of()
                : cursoRepository.findAllById(cursoIds).stream()
                        .filter(c -> c.getId() != null)
                        .collect(Collectors.toMap(Curso::getId, Function.identity(), (a, b) -> a));

        List<AlunoImpactadoDocenteDto> resultado = new ArrayList<>();

        for (DocenteImpactoEnriquecimentoService.EstudanteVinculoImpactoDocente vinculo : vinculosEstudantes) {
            PerfilEstudante perfil = perfisPorId.get(vinculo.perfilEstudanteId());
            if (perfil == null) {
                continue;
            }
            OfertaDisciplina oferta = ofertasPorId.get(vinculo.ofertaDisciplinaId());
            Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                    ? disciplinasPorId.get(oferta.getDisciplinaId())
                    : null;
            String disciplinaCodigo = extrairCodigoDisciplina(disciplina, oferta);
            String disciplinaNome = disciplina != null ? disciplina.getNome() : null;

            Usuario usuario = usuariosPorId.get(perfil.getUsuarioId());
            Long turmaEfetivaId = (oferta != null && oferta.getTurmaBaseId() != null)
                    ? oferta.getTurmaBaseId()
                    : perfil.getTurmaBaseId();
            TurmaBase turma = turmaEfetivaId != null ? turmasPorId.get(turmaEfetivaId) : null;
            String turmaNome = formatarNomeTurma(turma);
            Long cursoEfetivoId = (oferta != null && oferta.getCursoId() != null)
                    ? oferta.getCursoId()
                    : perfil.getCursoId();
            Curso curso = cursoEfetivoId != null ? cursosPorId.get(cursoEfetivoId) : null;
            String cursoSigla = (curso != null && curso.getSigla() != null && !curso.getSigla().isBlank())
                    ? curso.getSigla().trim().toUpperCase()
                    : (curso != null ? curso.getCodigo() : null);

            resultado.add(new AlunoImpactadoDocenteDto(
                    perfil.getId(),
                    perfil.getUsuarioId(),
                    usuario != null ? usuario.getNomeCompleto() : null,
                    usuario != null ? usuario.getNomeExibicao() : null,
                    perfil.getMatriculaSuap(),
                    perfil.getCursoId(),
                    perfil.getTurmaBaseId(),
                    vinculo.ofertaDisciplinaId(),
                    vinculo.sessaoAulaId(),
                    vinculo.faixaHorarioCodigo(),
                    vinculo.mesmoHorarioEvento(),
                    disciplinaCodigo,
                    disciplinaNome,
                    turmaNome,
                    cursoSigla
            ));
        }

        resultado.sort(Comparator.comparing(
                AlunoImpactadoDocenteDto::getNomeCompleto,
                Comparator.nullsLast(String::compareToIgnoreCase)
        ));

        int qtdImpactadosEfetiva = resultado.size();

        log.info("RF14 apurado para eventoId={} docenteId={} ({}): {} registro(s) de estudante(s) impactado(s), abrangencia={}.",
                eventoId, docenteId, docenteNome, resultado.size(), abrangenciaImpacto);

        return new AlunosImpactadosPorDocenteResponseDto(
                evento.getId(),
                evento.getTitulo(),
                evento.getDataEvento(),
                docenteId,
                docenteNome,
                docenteSiape,
                abrangenciaImpacto,
                todosAlunosImpactados,
                qtdImpactadosEfetiva,
                resultado.size(),
                resultado
        );
    }

    @Override
    @Transactional(readOnly = true)
    public SugestaoSlotsResponseDto sugerirMelhoresDatasProva(Long ofertaId) {
        return executarSugestaoMelhoresDatasProva(ofertaId, null, null, LIMITE_PADRAO_SUGESTOES);
    }

    /**
     * Ranqueia determinísticamente (score 0 a 100, {@code VERDE} ou {@code AMARELO}) os melhores
     * slots para aplicação de prova presencial de uma oferta, considerando dias regulares, dias
     * fora do horário regular e Sábados de Referência.
     */
    @Override
    @Transactional(readOnly = true)
    public SugestaoSlotsResponseDto sugerirMelhoresDatasProva(
            Long ofertaId, LocalDate dataInicio, LocalDate dataFim, Integer limite, Long usuarioAutenticadoId) {
        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(ofertaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaId));
        validarPermissaoDocenteOuGestao(usuarioAutenticadoId, oferta.getCursoId());
        return executarSugestaoMelhoresDatasProva(ofertaId, dataInicio, dataFim, limite);
    }

    private SugestaoSlotsResponseDto executarSugestaoMelhoresDatasProva(
            Long ofertaId, LocalDate dataInicio, LocalDate dataFim, Integer limite) {
        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(ofertaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaId));

        return calcularSlotsRanqueados(
                "MELHORES_DATAS_PROVA",
                ofertaId,
                oferta,
                oferta.getDocenteResponsavelId(),
                null,
                dataInicio,
                dataFim,
                limite,
                true
        );
    }

    @Override
    @Transactional(readOnly = true)
    public SugestaoSlotsResponseDto calcularOpcoesReposicao(Long sessaoOrigemId) {
        return executarCalculoOpcoesReposicao(sessaoOrigemId, null, null, LIMITE_PADRAO_SUGESTOES);
    }

    /**
     * Ranqueia determinísticamente (score 0 a 100, {@code VERDE} ou {@code AMARELO}) as melhores
     * opções de reposição para uma sessão de aula, avaliando dias regulares livres, dias fora do
     * dia regular da disciplina e Sábados de Referência.
     */
    @Override
    @Transactional(readOnly = true)
    public SugestaoSlotsResponseDto calcularOpcoesReposicao(
            Long sessaoOrigemId, LocalDate dataInicio, LocalDate dataFim, Integer limite, Long usuarioAutenticadoId) {
        SessaoAula sessaoOrigem = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(sessaoOrigemId)
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula de origem não encontrada para o id: " + sessaoOrigemId));
        validarPermissaoDocenteOuGestao(usuarioAutenticadoId, sessaoOrigem.getCursoId());
        return executarCalculoOpcoesReposicao(sessaoOrigemId, dataInicio, dataFim, limite);
    }

    private SugestaoSlotsResponseDto executarCalculoOpcoesReposicao(
            Long sessaoOrigemId, LocalDate dataInicio, LocalDate dataFim, Integer limite) {
        SessaoAula sessaoOrigem = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(sessaoOrigemId)
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula de origem não encontrada para o id: " + sessaoOrigemId));

        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(sessaoOrigem.getOfertaDisciplinaId())
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + sessaoOrigem.getOfertaDisciplinaId()));

        LocalDate inicioPadrao = dataInicio != null
                ? dataInicio
                : maxData(LocalDate.now(ZONA_BAHIA), sessaoOrigem.getDataAula().plusDays(1));

        return calcularSlotsRanqueados(
                "OPCOES_REPOSICAO",
                sessaoOrigemId,
                oferta,
                sessaoOrigem.getDocenteEfetivoId(),
                sessaoOrigem.getDataAula(),
                inicioPadrao,
                dataFim,
                limite,
                false
        );
    }

    private SugestaoSlotsResponseDto calcularSlotsRanqueados(
            String tipoSugestao,
            Long referenciaId,
            OfertaDisciplina oferta,
            Long docenteAlvoId,
            LocalDate dataSessaoOrigem,
            LocalDate dataInicioParam,
            LocalDate dataFimParam,
            Integer limiteParam,
            boolean modoProva) {
        Curso curso = cursoRepository.findById(oferta.getCursoId())
                .orElseThrow(() -> new BusinessException("Curso não encontrado para o id: " + oferta.getCursoId()));
        PeriodoLetivo periodo = periodoLetivoRepository.findById(oferta.getPeriodoLetivoId())
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o id: " + oferta.getPeriodoLetivoId()));

        IRegraModalidadeStrategy strategy = regraModalidadeFactory.obterPorModalidadeId(curso.getModalidadeId());

        LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        LocalDate inicioJanela = dataInicioParam != null
                ? dataInicioParam
                : maxData(hoje, periodo.getDataInicio());
        if (inicioJanela.isBefore(periodo.getDataInicio())) {
            inicioJanela = periodo.getDataInicio();
        }
        LocalDate fimJanela = dataFimParam != null
                ? dataFimParam
                : minData(periodo.getDataFim(), inicioJanela.plusDays(JANELA_PADRAO_DIAS));
        if (fimJanela.isAfter(periodo.getDataFim())) {
            fimJanela = periodo.getDataFim();
        }
        if (fimJanela.isBefore(inicioJanela)) {
            throw new BusinessException(
                    "Janela de busca inválida: a data final não pode ser anterior à data inicial dentro do período letivo.");
        }

        int limite = limiteParam == null
                ? LIMITE_PADRAO_SUGESTOES
                : Math.max(1, Math.min(LIMITE_MAXIMO_SUGESTOES, limiteParam));

        // 1. Apenas faixas simples oficiais do turno da turma (ex.: N12, N34, N56; descarta faixas compostas como N36)
        Map<Long, FaixaHorarioCampus> todasFaixasPorId = carregarFaixasPorId();
        List<FaixaHorarioCampus> faixasCandidatas = filtrarFaixasCandidatasSimples(
                todasFaixasPorId, curso.getTurnoPadrao());

        List<HorarioOferta> horariosRegulares = horarioOfertaRepository
                .findByOfertaDisciplinaIdAndAtivoTrue(oferta.getId());
        if (horariosRegulares == null) {
            horariosRegulares = List.of();
        }
        Set<String> chavesHorariosRegulares = horariosRegulares.stream()
                .filter(h -> h != null && h.getDiaSemana() != null && h.getFaixaHorarioId() != null)
                .map(h -> h.getDiaSemana().name() + "#" + h.getFaixaHorarioId())
                .collect(Collectors.toSet());

        Map<LocalDate, DiaCalendarioBase> calendarioPorData = diaCalendarioBaseRepository
                .findByPeriodoLetivoIdAndDataReferenciaBetween(periodo.getId(), inicioJanela, fimJanela)
                .stream()
                .collect(Collectors.toMap(
                        DiaCalendarioBase::getDataReferencia, Function.identity(), (a, b) -> a));

        Map<LocalDate, SabadoReferencia> sabadosPorData = sabadoReferenciaRepository
                .findByPeriodoLetivoIdAndDataSabadoBetween(periodo.getId(), inicioJanela, fimJanela)
                .stream()
                .collect(Collectors.toMap(
                        SabadoReferencia::getDataSabado, Function.identity(), (a, b) -> a));

        // 2. Estudantes com matrícula ATIVA (CURSANDO) na oferta alvo e TODAS as demais disciplinas em que estão matriculados
        Set<Long> estudantesDaOferta = matriculaRepository
                .findByOfertaDisciplinaIdAndStatus(oferta.getId(), StatusMatriculaEnum.CURSANDO)
                .stream()
                .map(Matricula::getPerfilEstudanteId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, PerfilEstudante> perfisEstudantesOferta = estudantesDaOferta.isEmpty()
                ? Map.of()
                : perfilEstudanteRepository.findAllById(estudantesDaOferta).stream()
                        .filter(p -> p != null && p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                        .collect(Collectors.toMap(PerfilEstudante::getId, Function.identity(), (a, b) -> a));

        Map<Long, Set<Long>> ofertasPorEstudante = new HashMap<>();
        Set<Long> todasOfertasDosEstudantes = new HashSet<>();
        todasOfertasDosEstudantes.add(oferta.getId());
        if (!estudantesDaOferta.isEmpty()) {
            List<Matricula> matriculasEstudantes = matriculaRepository
                    .findByPerfilEstudanteIdInAndStatus(estudantesDaOferta, StatusMatriculaEnum.CURSANDO);
            if (matriculasEstudantes != null) {
                for (Matricula m : matriculasEstudantes) {
                    if (m != null && m.getPerfilEstudanteId() != null && m.getOfertaDisciplinaId() != null) {
                        ofertasPorEstudante
                                .computeIfAbsent(m.getPerfilEstudanteId(), k -> new HashSet<>())
                                .add(m.getOfertaDisciplinaId());
                        todasOfertasDosEstudantes.add(m.getOfertaDisciplinaId());
                    }
                }
            }
        }

        // 3. Todas as ofertas ativas do docente alvo (para detectar choques de grade regular, ex.: POO vs PRG04)
        Set<Long> ofertasAtivasDocenteIds = new HashSet<>();
        ofertasAtivasDocenteIds.add(oferta.getId());
        if (docenteAlvoId != null) {
            List<OfertaDisciplina> ofertasDoc = ofertaDisciplinaRepository.findAtivasPorDocente(docenteAlvoId);
            if (ofertasDoc == null || ofertasDoc.isEmpty()) {
                List<OfertaDisciplina> ofertasDocFallback = ofertaDisciplinaRepository
                        .findByDocenteResponsavelIdOrDocenteApoioId(docenteAlvoId, docenteAlvoId);
                if (ofertasDocFallback != null) {
                    ofertasDoc = ofertasDocFallback.stream()
                            .filter(o -> o != null && Boolean.TRUE.equals(o.getAtiva()))
                            .toList();
                }
            }
            if (ofertasDoc != null) {
                ofertasDoc.stream()
                        .map(OfertaDisciplina::getId)
                        .filter(Objects::nonNull)
                        .forEach(ofertasAtivasDocenteIds::add);
            }
        }

        // 4. Sessões de aula na janela (ativas e canceladas, para respeitar cancelamentos pontuais na grade regular)
        List<SessaoAula> todasSessoesJanela = sessaoAulaRepository
                .findByDataAulaBetweenAndExcluidoEmIsNull(inicioJanela, fimJanela);
        if (todasSessoesJanela == null) {
            todasSessoesJanela = List.of();
        }
        List<SessaoAula> sessoesAtivasJanela = todasSessoesJanela.stream()
                .filter(s -> s != null && s.getDataAula() != null && !STATUS_SESSAO_INATIVOS.contains(s.getStatus()))
                .toList();
        List<SessaoAula> sessoesInativasJanela = todasSessoesJanela.stream()
                .filter(s -> s != null && s.getDataAula() != null && STATUS_SESSAO_INATIVOS.contains(s.getStatus()))
                .toList();

        Map<LocalDate, List<SessaoAula>> sessoesPorData = sessoesAtivasJanela.stream()
                .collect(Collectors.groupingBy(SessaoAula::getDataAula));
        Map<LocalDate, List<SessaoAula>> sessoesInativasPorData = sessoesInativasJanela.stream()
                .collect(Collectors.groupingBy(SessaoAula::getDataAula));

        // 5. Eventos acadêmicos ativos na janela (provas, entregas, seminários, eventos de curso/campus)
        List<EventoAcademico> eventosJanela = eventoAcademicoRepository
                .findByDataEventoBetweenAndExcluidoEmIsNull(inicioJanela, fimJanela)
                .stream()
                .filter(e -> e != null && e.getDataEvento() != null
                        && e.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                .toList();
        Map<LocalDate, List<EventoAcademico>> eventosPorData = eventosJanela.stream()
                .collect(Collectors.groupingBy(EventoAcademico::getDataEvento));

        // 6. Consolidação de ofertas relevantes, matrículas por oferta, horários regulares e rótulos de disciplinas
        Set<Long> ofertasNaJanela = new HashSet<>(todasOfertasDosEstudantes);
        ofertasNaJanela.addAll(ofertasAtivasDocenteIds);
        sessoesAtivasJanela.stream()
                .map(SessaoAula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .forEach(ofertasNaJanela::add);
        eventosJanela.stream()
                .map(EventoAcademico::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .forEach(ofertasNaJanela::add);

        Map<Long, Set<Long>> estudantesPorOferta = new HashMap<>(mapearEstudantesCursandoPorOferta(ofertasNaJanela));
        for (Map.Entry<Long, Set<Long>> entry : ofertasPorEstudante.entrySet()) {
            Long estId = entry.getKey();
            for (Long ofId : entry.getValue()) {
                estudantesPorOferta.computeIfAbsent(ofId, k -> new HashSet<>()).add(estId);
            }
        }
        // Garante mapa reverso estudante -> ofertas a partir de estudantesPorOferta (mesmo se mock não stubbar findByPerfilEstudanteIdIn)
        for (Map.Entry<Long, Set<Long>> entry : estudantesPorOferta.entrySet()) {
            Long ofId = entry.getKey();
            for (Long estId : entry.getValue()) {
                if (estudantesDaOferta.contains(estId)) {
                    ofertasPorEstudante.computeIfAbsent(estId, k -> new HashSet<>()).add(ofId);
                }
            }
        }

        Map<Long, List<HorarioOferta>> horariosRegularesPorOferta = new HashMap<>();
        List<HorarioOferta> horariosTodasOfertas = ofertasNaJanela.isEmpty()
                ? List.of()
                : horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(ofertasNaJanela);
        if (horariosTodasOfertas != null) {
            for (HorarioOferta h : horariosTodasOfertas) {
                if (h != null && h.getOfertaDisciplinaId() != null && !Boolean.FALSE.equals(h.getAtivo())) {
                    horariosRegularesPorOferta
                            .computeIfAbsent(h.getOfertaDisciplinaId(), k -> new ArrayList<>())
                            .add(h);
                }
            }
        }
        if (!horariosRegulares.isEmpty() && !horariosRegularesPorOferta.containsKey(oferta.getId())) {
            horariosRegularesPorOferta.put(oferta.getId(), horariosRegulares);
        }

        Map<Long, String> rotuloDisciplinaPorOfertaId = carregarRotulosDisciplinaPorOferta(ofertasNaJanela);

        List<EventoAcademico> provasExistentesDaOferta = modoProva
                ? eventoAcademicoRepository
                        .findByOfertaDisciplinaIdAndTipoEventoAndExcluidoEmIsNullOrderByDataEventoAsc(
                                oferta.getId(), TipoEventoAcademicoEnum.PROVA_PRESENCIAL)
                        .stream()
                        .filter(e -> e.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                        .toList()
                : List.of();

        // 7. Disponibilidade do docente alvo (sessões multi-curso + Camada 4) em toda a janela
        List<SessaoAula> sessoesDocenteJanela = docenteAlvoId != null
                ? sessaoAulaRepository
                        .findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(
                                docenteAlvoId, inicioJanela, fimJanela)
                        .stream()
                        .filter(s -> s != null && s.getDataAula() != null
                                && !STATUS_SESSAO_INATIVOS.contains(s.getStatus()))
                        .toList()
                : List.of();
        Map<LocalDate, List<SessaoAula>> sessoesDocentePorData = sessoesDocenteJanela.stream()
                .collect(Collectors.groupingBy(SessaoAula::getDataAula));

        Map<LocalDate, List<EventoPessoal>> camada4DocentePorData = Map.of();
        if (docenteAlvoId != null) {
            Optional<PerfilDocente> docenteOpt = perfilDocenteRepository.findById(docenteAlvoId);
            if (docenteOpt.isPresent()) {
                camada4DocentePorData = eventoPessoalRepository
                        .findByUsuarioIdAndDataEventoBetweenAndConcluidoFalse(
                                docenteOpt.get().getUsuarioId(), inicioJanela, fimJanela)
                        .stream()
                        .collect(Collectors.groupingBy(EventoPessoal::getDataEvento));
            }
        }

        List<OpcaoSlotRanqueadoDto> opcoesViaveis = new ArrayList<>();
        long minDiasEntreProvas = strategy.getMinHorasDevolucaoAntesProximaProva() / 24L;
        int totalEstudantesTurma = estudantesDaOferta.size();

        for (LocalDate data = inicioJanela; !data.isAfter(fimJanela); data = data.plusDays(1)) {
            final LocalDate dataAtual = data;
            if (!modoProva && dataSessaoOrigem != null && data.equals(dataSessaoOrigem)) {
                continue;
            }
            if (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            DiaCalendarioBase diaCalendario = calendarioPorData.get(data);
            SabadoReferencia sabadoRef = sabadosPorData.get(data);

            if (diaCalendario != null && !Boolean.TRUE.equals(diaCalendario.getEhDiaLetivo())) {
                continue;
            }

            boolean ehSabado = data.getDayOfWeek() == DayOfWeek.SATURDAY;
            if (ehSabado && sabadoRef == null && (diaCalendario == null || !Boolean.TRUE.equals(diaCalendario.getEhDiaLetivo()))) {
                continue;
            }

            DiaSemanaEnum diaSemanaCalendario = converterDayOfWeek(data.getDayOfWeek());
            DiaSemanaEnum diaSemanaEfetivo = (sabadoRef != null && sabadoRef.getDiaSemanaReferencia() != null)
                    ? sabadoRef.getDiaSemanaReferencia()
                    : diaSemanaCalendario;

            List<SessaoAula> sessoesDoDia = sessoesPorData.getOrDefault(data, List.of());
            List<SessaoAula> sessoesInativasDoDia = sessoesInativasPorData.getOrDefault(data, List.of());
            List<SessaoAula> sessoesDocenteDoDia = sessoesDocentePorData.getOrDefault(data, List.of());
            List<EventoPessoal> camada4DoDia = camada4DocentePorData.getOrDefault(data, List.of());
            List<EventoAcademico> eventosDoDia = eventosPorData.getOrDefault(data, List.of());

            for (FaixaHorarioCampus faixa : faixasCandidatas) {
                // Hard check 1a: disponibilidade multi-curso do docente por sessões materializadas
                boolean docenteOcupadoSessao = sessoesDocenteDoDia.stream()
                        .filter(s -> !modoProva || !oferta.getId().equals(s.getOfertaDisciplinaId()))
                        .anyMatch(s -> faixasSobrepoem(faixa, todasFaixasPorId.get(s.getFaixaHorarioId())));
                if (docenteOcupadoSessao) {
                    continue;
                }

                // Hard check 1b: disponibilidade do docente pela grade semanal regular (horarios_oferta)
                boolean docenteOcupadoGradeRegular = false;
                for (Long ofertaDocId : ofertasAtivasDocenteIds) {
                    if (modoProva && oferta.getId().equals(ofertaDocId)) {
                        continue;
                    }
                    if (ofertaOcupaFaixaNaData(
                            ofertaDocId,
                            faixa,
                            diaSemanaEfetivo,
                            sessoesDoDia,
                            sessoesInativasDoDia,
                            horariosRegularesPorOferta,
                            todasFaixasPorId)) {
                        docenteOcupadoGradeRegular = true;
                        break;
                    }
                }
                if (docenteOcupadoGradeRegular) {
                    continue;
                }

                // Hard check 2: disponibilidade Camada 4 do docente
                boolean docenteOcupadoCamada4 = camada4DoDia.stream()
                        .anyMatch(c -> c.sobrepoeIntervalo(faixa.getHoraInicio(), faixa.getHoraFim()));
                if (docenteOcupadoCamada4) {
                    continue;
                }

                // Hard check 3 (Reposição): oferta alvo não pode já ter aula ativa (sessão ou grade regular não cancelada) no mesmo dia/faixa
                if (!modoProva) {
                    boolean ofertaJaTemAulaNoSlot = ofertaOcupaFaixaNaData(
                            oferta.getId(),
                            faixa,
                            diaSemanaEfetivo,
                            sessoesDoDia,
                            sessoesInativasDoDia,
                            horariosRegularesPorOferta,
                            todasFaixasPorId);
                    if (ofertaJaTemAulaNoSlot) {
                        continue;
                    }
                }

                // Hard check 4 (Prova): não duplicar prova da mesma oferta na mesma data e faixa
                if (modoProva) {
                    boolean provaDuplicada = provasExistentesDaOferta.stream()
                            .anyMatch(p -> dataAtual.equals(p.getDataEvento())
                                    && (p.getFaixaHorarioId() == null || faixa.getId().equals(p.getFaixaHorarioId())));
                    if (provaDuplicada) {
                        continue;
                    }
                }

                int score = 100;
                boolean temFriccaoCritica = false;
                List<String> motivos = new ArrayList<>();

                boolean ehHorarioRegular = diaSemanaEfetivo != null
                        && chavesHorariosRegulares.contains(diaSemanaEfetivo.name() + "#" + faixa.getId());

                String origemSlot;
                if (sabadoRef != null) {
                    origemSlot = "SABADO_REFERENCIA";
                    if (ehHorarioRegular) {
                        score -= 5;
                        motivos.add("Sábado de Referência equivalente ao dia regular ("
                                + sabadoRef.getDiaSemanaReferencia() + ") da disciplina (-5).");
                    } else {
                        score -= 12;
                        motivos.add("Sábado de Referência (" + sabadoRef.getDiaSemanaReferencia()
                                + ") fora do horário regular da disciplina (-12).");
                    }
                } else if (ehHorarioRegular) {
                    origemSlot = "DIA_REGULAR";
                    motivos.add("Horário regular semanal da disciplina (+0).");
                } else {
                    origemSlot = "FORA_DIA_REGULAR";
                    int penalidadeFora = modoProva ? 10 : 6;
                    score -= penalidadeFora;
                    motivos.add(modoProva
                            ? "Slot disponível fora do dia regular da disciplina (-10)."
                            : "Horário livre fora do dia regular da disciplina (-6).");
                }

                // Fonte (a): Conflito direto de horário dos estudantes em TODAS as demais disciplinas (horarios_oferta + sessoes_aula) e eventos no mesmo slot
                Set<Long> estudantesConflitoSlot = new HashSet<>();
                Set<String> disciplinasConflitantesSet = new LinkedHashSet<>();

                // a1) Aulas de outras ofertas (sessões ativas ou grade regular não cancelada)
                for (Long estId : estudantesDaOferta) {
                    Set<Long> ofertasDoEstudante = ofertasPorEstudante.getOrDefault(estId, Set.of());
                    for (Long outraOfertaId : ofertasDoEstudante) {
                        if (outraOfertaId == null || oferta.getId().equals(outraOfertaId)) {
                            continue;
                        }
                        if (ofertaOcupaFaixaNaData(
                                outraOfertaId,
                                faixa,
                                diaSemanaEfetivo,
                                sessoesDoDia,
                                sessoesInativasDoDia,
                                horariosRegularesPorOferta,
                                todasFaixasPorId)) {
                            estudantesConflitoSlot.add(estId);
                            disciplinasConflitantesSet.add(
                                    rotuloDisciplinaPorOfertaId.getOrDefault(outraOfertaId, "Oferta #" + outraOfertaId));
                        }
                    }
                }

                // a2) Sessões ativas do dia cujas ofertas possam não estar em ofertasPorEstudante
                for (SessaoAula sessao : sessoesDoDia) {
                    if (sessao.getOfertaDisciplinaId() == null || oferta.getId().equals(sessao.getOfertaDisciplinaId())) {
                        continue;
                    }
                    if (!faixasSobrepoem(faixa, todasFaixasPorId.get(sessao.getFaixaHorarioId()))) {
                        continue;
                    }
                    Set<Long> inscritosOutra = estudantesPorOferta
                            .getOrDefault(sessao.getOfertaDisciplinaId(), Set.of());
                    boolean algumEmComum = false;
                    for (Long estId : estudantesDaOferta) {
                        if (inscritosOutra.contains(estId)) {
                            estudantesConflitoSlot.add(estId);
                            algumEmComum = true;
                        }
                    }
                    if (algumEmComum) {
                        disciplinasConflitantesSet.add(rotuloDisciplinaPorOfertaId.getOrDefault(
                                sessao.getOfertaDisciplinaId(), "Oferta #" + sessao.getOfertaDisciplinaId()));
                    }
                }

                // a3) Fonte (b1): Eventos acadêmicos/provas/entregas no MESMO SLOT (choque direto)
                for (EventoAcademico ev : eventosDoDia) {
                    if (ev.getOfertaDisciplinaId() != null && oferta.getId().equals(ev.getOfertaDisciplinaId())) {
                        continue;
                    }
                    if (ev.getFaixaHorarioId() == null) {
                        continue;
                    }
                    FaixaHorarioCampus faixaEv = todasFaixasPorId.get(ev.getFaixaHorarioId());
                    if (!faixasSobrepoem(faixa, faixaEv)) {
                        continue;
                    }
                    Set<Long> estEv = obterEstudantesDeEventoExistente(ev, estudantesPorOferta);
                    boolean algumEmComum = false;
                    for (Long estId : estudantesDaOferta) {
                        if (estEv.contains(estId)) {
                            estudantesConflitoSlot.add(estId);
                            algumEmComum = true;
                        }
                    }
                    if (algumEmComum) {
                        disciplinasConflitantesSet.add(rotuloEventoParaMotivo(ev, rotuloDisciplinaPorOfertaId));
                    }
                }

                int qtdAlunosConflitoSlot = estudantesConflitoSlot.size();
                int qtdAlunosLivres = Math.max(0, totalEstudantesTurma - qtdAlunosConflitoSlot);
                List<String> disciplinasConflitantes = new ArrayList<>(disciplinasConflitantesSet);

                if (qtdAlunosConflitoSlot > 0 && totalEstudantesTurma > 0) {
                    // Se 100% da turma está em outra aula/evento simultâneo, descarta slot inviável
                    if (qtdAlunosConflitoSlot >= totalEstudantesTurma) {
                        continue;
                    }
                    double proporcao = (double) qtdAlunosConflitoSlot / totalEstudantesTurma;
                    int penalidade = Math.max(35, (int) Math.round(65.0 * proporcao));
                    score -= penalidade;
                    temFriccaoCritica = true;
                    String resumoConflitos = disciplinasConflitantes.isEmpty()
                            ? "outra disciplina"
                            : String.join(", ", disciplinasConflitantes);
                    motivos.add(String.format(
                            "Conflito de horário para %d de %d estudante(s) (%s) (-%d).",
                            qtdAlunosConflitoSlot, totalEstudantesTurma, resumoConflitos, penalidade
                    ));
                } else if (totalEstudantesTurma > 0) {
                    motivos.add(String.format(
                            "100%% da turma livre neste horário (%d/%d estudantes sem choque).",
                            qtdAlunosLivres, totalEstudantesTurma
                    ));
                }

                // Fonte (b2): Outras provas/avaliações no MESMO DIA para estudantes em comum
                int qtdProvasConfirmadasMesmoDia = 0;
                int qtdProvasPrevistasMesmoDia = 0;
                List<String> detalhesProvasMesmoDia = new ArrayList<>();
                for (EventoAcademico ev : eventosDoDia) {
                    if (!ev.ehProva()) {
                        continue;
                    }
                    if (oferta.getId().equals(ev.getOfertaDisciplinaId())) {
                        continue;
                    }
                    Set<Long> estEv = obterEstudantesDeEventoExistente(ev, estudantesPorOferta);
                    int qtdEmComum = contarIntersecao(estudantesDaOferta, estEv);
                    if (qtdEmComum > 0) {
                        if (ev.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO) {
                            qtdProvasConfirmadasMesmoDia++;
                        } else {
                            qtdProvasPrevistasMesmoDia++;
                        }
                        String rotuloEv = rotuloEventoParaMotivo(ev, rotuloDisciplinaPorOfertaId);
                        detalhesProvasMesmoDia.add(String.format(
                                "%d aluno(s) já têm prova de %s neste dia",
                                qtdEmComum, rotuloEv
                        ));
                    }
                }

                int qtdProvasMesmoDia = qtdProvasConfirmadasMesmoDia + qtdProvasPrevistasMesmoDia;
                if (qtdProvasConfirmadasMesmoDia > 0) {
                    int penalidade = Math.min(45, qtdProvasConfirmadasMesmoDia * 30);
                    score -= penalidade;
                    temFriccaoCritica = true;
                }
                if (qtdProvasPrevistasMesmoDia > 0) {
                    int penalidade = Math.min(30, qtdProvasPrevistasMesmoDia * 15);
                    score -= penalidade;
                    if (modoProva) {
                        temFriccaoCritica = true;
                    }
                }
                if (!detalhesProvasMesmoDia.isEmpty()) {
                    motivos.add(String.join("; ", detalhesProvasMesmoDia) + ".");
                }

                // Res. 23/2019: devolução 48h antes da próxima prova da mesma oferta
                if (modoProva) {
                    boolean viola48h = provasExistentesDaOferta.stream()
                            .anyMatch(p -> Math.abs(ChronoUnit.DAYS.between(p.getDataEvento(), dataAtual)) < minDiasEntreProvas);
                    if (viola48h) {
                        score -= 30;
                        temFriccaoCritica = true;
                        motivos.add("Intervalo inferior a " + strategy.getMinHorasDevolucaoAntesProximaProva()
                                + "h em relação a outra prova da mesma oferta (Res. 23/2019) (-30).");
                    }
                }

                // Fonte (c): Carga horária máxima (7h/dia) e rotinas de deslocamento intermunicipal (horarios_oferta + sessoes_aula + perfis_estudante)
                int temposSlot = faixa.getQuantidadeTempos() != null ? faixa.getQuantidadeTempos() : 2;
                boolean ofertaJaComputadaNoDia = modoProva && ofertaOcupaFaixaNaData(
                        oferta.getId(),
                        faixa,
                        diaSemanaEfetivo,
                        sessoesDoDia,
                        sessoesInativasDoDia,
                        horariosRegularesPorOferta,
                        todasFaixasPorId);

                int qtdExcedendo7h = 0;
                int qtdAlunosJaNoCampus = 0;
                int qtdIntermunicipaisDeslocamentoExtra = 0;
                int qtdIntermunicipaisJaNoCampus = 0;
                LocalTime menorHorarioSaida = null;

                for (Long estId : estudantesDaOferta) {
                    int temposEstudante = ofertaJaComputadaNoDia ? 0 : temposSlot;
                    int outrasAulasNoDia = 0;
                    Set<String> slotsComputadosEstudante = new HashSet<>();

                    // Sessões ativas materializadas no dia
                    for (SessaoAula sessao : sessoesDoDia) {
                        Set<Long> inscritos = estudantesPorOferta
                                .getOrDefault(sessao.getOfertaDisciplinaId(), Set.of());
                        if (inscritos.contains(estId)) {
                            String chave = sessao.getOfertaDisciplinaId() + "#" + sessao.getFaixaHorarioId();
                            if (slotsComputadosEstudante.add(chave)) {
                                FaixaHorarioCampus fSessao = todasFaixasPorId.get(sessao.getFaixaHorarioId());
                                temposEstudante += (fSessao != null && fSessao.getQuantidadeTempos() != null)
                                        ? fSessao.getQuantidadeTempos()
                                        : 2;
                                if (!oferta.getId().equals(sessao.getOfertaDisciplinaId())) {
                                    outrasAulasNoDia++;
                                }
                            }
                        }
                    }

                    // Grade semanal regular (horarios_oferta) de todas as ofertas do estudante nesse dia efetivo (se não cancelada)
                    if (diaSemanaEfetivo != null) {
                        Set<Long> ofertasEst = ofertasPorEstudante.getOrDefault(estId, Set.of());
                        for (Long ofEstId : ofertasEst) {
                            List<HorarioOferta> hs = horariosRegularesPorOferta.getOrDefault(ofEstId, List.of());
                            for (HorarioOferta h : hs) {
                                if (h == null || h.getDiaSemana() != diaSemanaEfetivo || h.getFaixaHorarioId() == null) {
                                    continue;
                                }
                                FaixaHorarioCampus fHorario = todasFaixasPorId.get(h.getFaixaHorarioId());
                                if (sessaoFoiCanceladaNoSlot(ofEstId, fHorario, h.getFaixaHorarioId(), sessoesInativasDoDia, todasFaixasPorId)) {
                                    continue;
                                }
                                String chave = ofEstId + "#" + h.getFaixaHorarioId();
                                if (slotsComputadosEstudante.add(chave)) {
                                    temposEstudante += (fHorario != null && fHorario.getQuantidadeTempos() != null)
                                            ? fHorario.getQuantidadeTempos()
                                            : 2;
                                    if (!oferta.getId().equals(ofEstId)) {
                                        outrasAulasNoDia++;
                                    }
                                }
                            }
                        }
                    }

                    if (temposEstudante > strategy.getMaxHorasAulaPorDia()) {
                        qtdExcedendo7h++;
                    }
                    if (outrasAulasNoDia > 0) {
                        qtdAlunosJaNoCampus++;
                    }

                    PerfilEstudante perfil = perfisEstudantesOferta.get(estId);
                    if (perfil != null && Boolean.TRUE.equals(perfil.getUtilizaTransporteIntermunicipal())) {
                        if (outrasAulasNoDia > 0) {
                            qtdIntermunicipaisJaNoCampus++;
                        } else if (!modoProva || !ehHorarioRegular) {
                            qtdIntermunicipaisDeslocamentoExtra++;
                            menorHorarioSaida = minimoHorario(menorHorarioSaida, perfil.getHorarioSaidaCasa());
                        }
                    }
                }

                boolean excedeLimiteHorasDia = qtdExcedendo7h > 0;
                if (excedeLimiteHorasDia) {
                    score -= 35;
                    temFriccaoCritica = true;
                    motivos.add(String.format(
                            "Excede limite de %dh-aula/dia (Res. 23/2019) para %d estudante(s) (-35).",
                            strategy.getMaxHorasAulaPorDia(), qtdExcedendo7h
                    ));
                }

                if (qtdIntermunicipaisDeslocamentoExtra > 0) {
                    int penalidadeDeslocamento = modoProva ? 10 : 15;
                    score -= penalidadeDeslocamento;
                    String textoSaida = menorHorarioSaida != null
                            ? " · saída mais cedo às " + menorHorarioSaida.format(HORA_FORMATTER)
                            : "";
                    motivos.add(String.format(
                            "Geraria deslocamento exclusivo (aula única) para %d estudante(s) intermunicipal(is)%s (-%d).",
                            qtdIntermunicipaisDeslocamentoExtra, textoSaida, penalidadeDeslocamento
                    ));
                } else if (qtdIntermunicipaisJaNoCampus > 0) {
                    if (!modoProva) {
                        score += 6;
                    } else if (!ehHorarioRegular) {
                        score += 4;
                    }
                    motivos.add(String.format(
                            "%d estudante(s) intermunicipal(is) já estarão no campus neste dia (sem deslocamento extra).",
                            qtdIntermunicipaisJaNoCampus
                    ));
                } else if (!modoProva && qtdAlunosJaNoCampus > 0 && qtdAlunosConflitoSlot == 0) {
                    score += 4;
                    motivos.add("Slot adjacente a dia em que os estudantes já estão no campus (+4).");
                }

                int scoreFinal = Math.max(0, Math.min(100, score));
                ClassificacaoSlotEnum classificacao = (scoreFinal >= SCORE_CORTE_VERDE
                        && !temFriccaoCritica
                        && qtdAlunosConflitoSlot == 0)
                        ? ClassificacaoSlotEnum.VERDE
                        : ClassificacaoSlotEnum.AMARELO;

                opcoesViaveis.add(new OpcaoSlotRanqueadoDto(
                        data,
                        diaSemanaCalendario,
                        faixa.getId(),
                        faixa.getCodigo(),
                        faixa.getHoraInicio(),
                        faixa.getHoraFim(),
                        scoreFinal,
                        classificacao,
                        origemSlot,
                        sabadoRef != null,
                        sabadoRef != null ? sabadoRef.getDiaSemanaReferencia() : null,
                        qtdAlunosConflitoSlot,
                        qtdProvasMesmoDia,
                        excedeLimiteHorasDia,
                        motivos,
                        qtdAlunosLivres,
                        qtdAlunosConflitoSlot,
                        disciplinasConflitantes,
                        qtdIntermunicipaisDeslocamentoExtra,
                        qtdIntermunicipaisJaNoCampus,
                        menorHorarioSaida
                ));
            }
        }

        List<OpcaoSlotRanqueadoDto> ranqueadas = opcoesViaveis.stream()
                .sorted(Comparator
                        .comparingInt((OpcaoSlotRanqueadoDto o) -> (o.getQtdAlunosComConflito() != null && o.getQtdAlunosComConflito() > 0) ? 1 : 0)
                        .thenComparing(Comparator.comparingInt(OpcaoSlotRanqueadoDto::getScore).reversed())
                        .thenComparingInt(o -> o.getQtdIntermunicipaisDeslocamentoExtra() != null
                                ? o.getQtdIntermunicipaisDeslocamentoExtra()
                                : 0)
                        .thenComparing(OpcaoSlotRanqueadoDto::getData)
                        .thenComparing(OpcaoSlotRanqueadoDto::getHoraInicio))
                .limit(limite)
                .toList();

        int totalVerde = (int) ranqueadas.stream()
                .filter(o -> o.getClassificacao() == ClassificacaoSlotEnum.VERDE)
                .count();
        int totalAmarelo = (int) ranqueadas.stream()
                .filter(o -> o.getClassificacao() == ClassificacaoSlotEnum.AMARELO)
                .count();

        log.info("{} concluído para referenciaId={} ofertaId={} janela={}..{}: {} opção(ões) ({} VERDE, {} AMARELO).",
                tipoSugestao, referenciaId, oferta.getId(), inicioJanela, fimJanela,
                ranqueadas.size(), totalVerde, totalAmarelo);

        return new SugestaoSlotsResponseDto(
                tipoSugestao,
                referenciaId,
                oferta.getId(),
                oferta.getCursoId(),
                strategy.getCodigoModalidade(),
                inicioJanela,
                fimJanela,
                totalVerde,
                totalAmarelo,
                ranqueadas
        );
    }

    private List<FaixaHorarioCampus> filtrarFaixasCandidatasSimples(
            Map<Long, FaixaHorarioCampus> todasFaixasPorId, TurnoEnum turnoCurso) {
        List<FaixaHorarioCampus> simplesDoTurno = todasFaixasPorId.values().stream()
                .filter(this::ehFaixaSimplesOficial)
                .filter(f -> turnoCurso == null || turnoCurso == f.getTurno())
                .sorted(Comparator.comparing(FaixaHorarioCampus::getOrdem, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FaixaHorarioCampus::getHoraInicio, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        if (turnoCurso == TurnoEnum.NOTURNO) {
            List<FaixaHorarioCampus> noturnasOficiais = simplesDoTurno.stream()
                    .filter(f -> f.getCodigo() != null
                            && FAIXAS_NOTURNAS_OFICIAIS.contains(f.getCodigo().trim().toUpperCase(Locale.ROOT)))
                    .toList();
            if (!noturnasOficiais.isEmpty()) {
                return noturnasOficiais;
            }
        }

        if (!simplesDoTurno.isEmpty()) {
            return simplesDoTurno;
        }

        return todasFaixasPorId.values().stream()
                .filter(this::ehFaixaSimplesOficial)
                .sorted(Comparator.comparing(FaixaHorarioCampus::getOrdem, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FaixaHorarioCampus::getHoraInicio, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private boolean ehFaixaSimplesOficial(FaixaHorarioCampus faixa) {
        if (faixa == null || !Boolean.TRUE.equals(faixa.getAtiva())) {
            return false;
        }
        if (faixa.getQuantidadeTempos() != null && faixa.getQuantidadeTempos() > 2) {
            return false;
        }
        if (faixa.getHoraInicio() != null && faixa.getHoraFim() != null) {
            long duracaoMin = Duration.between(faixa.getHoraInicio(), faixa.getHoraFim()).toMinutes();
            if (duracaoMin <= 0 || duracaoMin > DURACAO_MAXIMA_FAIXA_SIMPLES_MIN) {
                return false;
            }
        }
        if (faixa.getCodigo() != null) {
            String codigoLimpo = faixa.getCodigo().trim().toUpperCase(Locale.ROOT);
            Matcher matcher = PADRAO_FAIXA_DOIS_DIGITOS.matcher(codigoLimpo);
            if (matcher.matches()) {
                int inicio = Integer.parseInt(matcher.group(2));
                int fim = Integer.parseInt(matcher.group(3));
                if (fim - inicio != 1) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean ofertaOcupaFaixaNaData(
            Long ofertaId,
            FaixaHorarioCampus faixaCandidata,
            DiaSemanaEnum diaSemanaEfetivo,
            List<SessaoAula> sessoesAtivasDoDia,
            List<SessaoAula> sessoesInativasDoDia,
            Map<Long, List<HorarioOferta>> horariosRegularesPorOferta,
            Map<Long, FaixaHorarioCampus> todasFaixasPorId) {
        if (ofertaId == null || faixaCandidata == null) {
            return false;
        }
        for (SessaoAula sessao : sessoesAtivasDoDia) {
            if (ofertaId.equals(sessao.getOfertaDisciplinaId())
                    && faixasSobrepoem(faixaCandidata, todasFaixasPorId.get(sessao.getFaixaHorarioId()))) {
                return true;
            }
        }
        if (diaSemanaEfetivo == null) {
            return false;
        }
        List<HorarioOferta> horariosOferta = horariosRegularesPorOferta.getOrDefault(ofertaId, List.of());
        for (HorarioOferta h : horariosOferta) {
            if (h == null || h.getDiaSemana() != diaSemanaEfetivo || Boolean.FALSE.equals(h.getAtivo())) {
                continue;
            }
            FaixaHorarioCampus faixaHorario = h.getFaixaHorarioId() != null
                    ? todasFaixasPorId.get(h.getFaixaHorarioId())
                    : null;
            boolean sobrepoe = (faixaHorario != null)
                    ? faixasSobrepoem(faixaCandidata, faixaHorario)
                    : Objects.equals(faixaCandidata.getId(), h.getFaixaHorarioId());
            if (sobrepoe && !sessaoFoiCanceladaNoSlot(
                    ofertaId, faixaHorario, h.getFaixaHorarioId(), sessoesInativasDoDia, todasFaixasPorId)) {
                return true;
            }
        }
        return false;
    }

    private boolean sessaoFoiCanceladaNoSlot(
            Long ofertaId,
            FaixaHorarioCampus faixaReferencia,
            Long faixaReferenciaId,
            List<SessaoAula> sessoesInativasDoDia,
            Map<Long, FaixaHorarioCampus> todasFaixasPorId) {
        if (ofertaId == null || sessoesInativasDoDia == null || sessoesInativasDoDia.isEmpty()) {
            return false;
        }
        for (SessaoAula inativa : sessoesInativasDoDia) {
            if (!ofertaId.equals(inativa.getOfertaDisciplinaId())) {
                continue;
            }
            if (faixaReferenciaId != null && faixaReferenciaId.equals(inativa.getFaixaHorarioId())) {
                return true;
            }
            if (faixaReferencia != null
                    && faixasSobrepoem(faixaReferencia, todasFaixasPorId.get(inativa.getFaixaHorarioId()))) {
                return true;
            }
        }
        return false;
    }

    private Map<Long, String> carregarRotulosDisciplinaPorOferta(Set<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return Map.of();
        }
        List<OfertaDisciplina> ofertas = ofertaDisciplinaRepository.findAllById(ofertaIds);
        if (ofertas == null || ofertas.isEmpty()) {
            return Map.of();
        }
        Set<Long> disciplinaIds = ofertas.stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(d -> d != null && d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        Map<Long, String> rotulos = new HashMap<>();
        for (OfertaDisciplina of : ofertas) {
            if (of == null || of.getId() == null) {
                continue;
            }
            Disciplina disc = of.getDisciplinaId() != null ? disciplinasPorId.get(of.getDisciplinaId()) : null;
            String codigo = extrairCodigoDisciplina(disc, of);
            if (codigo != null && !codigo.isBlank()) {
                rotulos.put(of.getId(), codigo);
            } else if (disc != null && disc.getNome() != null && !disc.getNome().isBlank()) {
                rotulos.put(of.getId(), disc.getNome().trim());
            } else {
                rotulos.put(of.getId(), "Oferta #" + of.getId());
            }
        }
        return rotulos;
    }

    private String rotuloEventoParaMotivo(EventoAcademico evento, Map<Long, String> rotuloDisciplinaPorOfertaId) {
        if (evento == null) {
            return "outra disciplina";
        }
        if (evento.getOfertaDisciplinaId() != null) {
            String rotulo = rotuloDisciplinaPorOfertaId.get(evento.getOfertaDisciplinaId());
            if (rotulo != null && !rotulo.isBlank()) {
                return rotulo;
            }
        }
        if (evento.getTitulo() != null && !evento.getTitulo().isBlank()) {
            return evento.getTitulo().trim();
        }
        return "outra disciplina";
    }

    private LocalTime minimoHorario(LocalTime atual, LocalTime candidato) {
        if (candidato == null) {
            return atual;
        }
        if (atual == null || candidato.isBefore(atual)) {
            return candidato;
        }
        return atual;
    }

    private SeveridadeConflitoEnum resolverSeveridadePorStatus(
            StatusEventoAcademicoEnum statusAvaliado, StatusEventoAcademicoEnum statusConflitante) {
        if (statusAvaliado == StatusEventoAcademicoEnum.CONFIRMADO
                || statusConflitante == StatusEventoAcademicoEnum.CONFIRMADO) {
            return SeveridadeConflitoEnum.CRITICA;
        }
        return SeveridadeConflitoEnum.MODERADA;
    }

    private Set<Long> resolverDocentesDoEvento(OfertaDisciplina oferta) {
        if (oferta == null) {
            return Set.of();
        }
        Set<Long> docentes = new LinkedHashSet<>();
        if (oferta.getDocenteResponsavelId() != null) {
            docentes.add(oferta.getDocenteResponsavelId());
        }
        if (oferta.getDocenteApoioId() != null) {
            docentes.add(oferta.getDocenteApoioId());
        }
        return docentes;
    }

    private Set<Long> obterEstudantesDoEvento(EventoAcademico evento) {
        if (evento.getOfertaDisciplinaId() != null) {
            return matriculaRepository
                    .findByOfertaDisciplinaIdAndStatus(evento.getOfertaDisciplinaId(), StatusMatriculaEnum.CURSANDO)
                    .stream()
                    .map(Matricula::getPerfilEstudanteId)
                    .collect(Collectors.toSet());
        }
        if (evento.getTurmaBaseId() != null) {
            return perfilEstudanteRepository
                    .findByTurmaBaseId(evento.getTurmaBaseId(), Pageable.unpaged())
                    .stream()
                    .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                    .map(PerfilEstudante::getId)
                    .collect(Collectors.toSet());
        }
        if (evento.getCursoId() != null) {
            return perfilEstudanteRepository
                    .findByCursoId(evento.getCursoId(), Pageable.unpaged())
                    .stream()
                    .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                    .map(PerfilEstudante::getId)
                    .collect(Collectors.toSet());
        }
        if (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS || evento.getCursoId() == null) {
            return perfilEstudanteRepository.findAll().stream()
                    .filter(p -> p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                    .map(PerfilEstudante::getId)
                    .collect(Collectors.toSet());
        }
        return Set.of();
    }

    private String resolverNomeDocentePorPerfil(PerfilDocente perfilDocente, Long docenteId) {
        if (perfilDocente != null && perfilDocente.getUsuarioId() != null) {
            Usuario usuario = usuarioRepository.findById(perfilDocente.getUsuarioId()).orElse(null);
            String nome = PerfilDocenteService.formatarNomeDocenteReal(usuario);
            if (nome != null && !nome.isBlank()) {
                return nome;
            }
        }
        return docenteId != null ? "Docente #" + docenteId : null;
    }

    private String classificarAbrangenciaImpacto(EventoAcademico evento) {
        if (evento == null) {
            return null;
        }
        if (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS || evento.getCursoId() == null) {
            return "CAMPUS";
        }
        if (evento.getOfertaDisciplinaId() != null) {
            return "DISCIPLINA";
        }
        return "CURSO";
    }

    private String extrairCodigoDisciplina(Disciplina disciplina, OfertaDisciplina oferta) {
        if (disciplina != null) {
            if (disciplina.getSigla() != null && !disciplina.getSigla().isBlank()) {
                return disciplina.getSigla().trim();
            }
            if (disciplina.getCodigo() != null && !disciplina.getCodigo().isBlank()) {
                return disciplina.getCodigo().trim();
            }
        }
        return (oferta != null && oferta.getCodigoOferta() != null && !oferta.getCodigoOferta().isBlank())
                ? oferta.getCodigoOferta().trim()
                : null;
    }

    private String formatarNomeTurma(TurmaBase turma) {
        if (turma == null) {
            return null;
        }
        if (turma.getNome() != null && !turma.getNome().isBlank()) {
            return turma.getNome().trim();
        }
        return (turma.getCodigo() != null && !turma.getCodigo().isBlank())
                ? turma.getCodigo().trim()
                : null;
    }

    private Set<Long> obterEstudantesDeEventoExistente(
            EventoAcademico evento, Map<Long, Set<Long>> estudantesPorOferta) {
        if (evento.getOfertaDisciplinaId() != null) {
            return estudantesPorOferta.getOrDefault(evento.getOfertaDisciplinaId(), Set.of());
        }
        return obterEstudantesDoEvento(evento);
    }

    private Map<Long, Set<Long>> mapearEstudantesCursandoPorOferta(Set<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Set<Long>> mapa = new HashMap<>();
        for (Matricula matricula : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                ofertaIds, StatusMatriculaEnum.CURSANDO)) {
            mapa.computeIfAbsent(matricula.getOfertaDisciplinaId(), k -> new HashSet<>())
                    .add(matricula.getPerfilEstudanteId());
        }
        return mapa;
    }

    private CargaHorariaDiaResumo calcularCargaHorariaMaximaDia(
            EventoAcademico evento,
            Set<Long> estudantesDoEvento,
            List<SessaoAula> sessoesAtivasDoDia,
            Map<Long, Set<Long>> estudantesPorOferta,
            Map<Long, FaixaHorarioCampus> faixasPorId,
            int temposEvento,
            int limiteHorasDia) {
        if (estudantesDoEvento.isEmpty()) {
            return new CargaHorariaDiaResumo(temposEvento, temposEvento > limiteHorasDia ? 1 : 0);
        }

        boolean ofertaJaTemSessaoNoSlot = evento.getOfertaDisciplinaId() != null
                && evento.getFaixaHorarioId() != null
                && sessoesAtivasDoDia.stream().anyMatch(s ->
                        evento.getOfertaDisciplinaId().equals(s.getOfertaDisciplinaId())
                                && evento.getFaixaHorarioId().equals(s.getFaixaHorarioId()));

        int maxHoras = 0;
        int qtdExcedendo = 0;

        for (Long estudanteId : estudantesDoEvento) {
            int horasDia = ofertaJaTemSessaoNoSlot ? 0 : temposEvento;
            for (SessaoAula sessao : sessoesAtivasDoDia) {
                Set<Long> inscritos = estudantesPorOferta.getOrDefault(sessao.getOfertaDisciplinaId(), Set.of());
                if (inscritos.contains(estudanteId)) {
                    FaixaHorarioCampus faixa = faixasPorId.get(sessao.getFaixaHorarioId());
                    horasDia += (faixa != null && faixa.getQuantidadeTempos() != null)
                            ? faixa.getQuantidadeTempos()
                            : 2;
                }
            }
            if (horasDia > maxHoras) {
                maxHoras = horasDia;
            }
            if (horasDia > limiteHorasDia) {
                qtdExcedendo++;
            }
        }

        return new CargaHorariaDiaResumo(maxHoras, qtdExcedendo);
    }

    private int contarEstudantesNapne(Set<Long> estudantesIds) {
        if (estudantesIds == null || estudantesIds.isEmpty()) {
            return 0;
        }
        return (int) perfilEstudanteRepository.findAllById(estudantesIds).stream()
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .filter(p -> Boolean.TRUE.equals(p.getAcompanhamentoNapne()))
                .count();
    }

    private Map<Long, FaixaHorarioCampus> carregarFaixasPorId() {
        Map<Long, FaixaHorarioCampus> mapa = new LinkedHashMap<>();
        for (FaixaHorarioCampus faixa : faixaHorarioCampusRepository.findAll()) {
            mapa.put(faixa.getId(), faixa);
        }
        return mapa;
    }

    private boolean horariosSobrepoem(
            Long faixaAId,
            FaixaHorarioCampus faixaA,
            Long faixaBId,
            FaixaHorarioCampus faixaB) {
        return DocenteImpactoEnriquecimentoService.horariosSobrepoem(
                faixaAId, faixaA, faixaBId, faixaB);
    }

    private boolean eventoEstendeSobreFaixaPosterior(
            EventoAcademico evento,
            FaixaHorarioCampus faixaEvento,
            FaixaHorarioCampus faixaPosterior) {
        if (evento == null || faixaEvento == null || faixaPosterior == null) {
            return false;
        }
        boolean temExtensaoExplicita = Boolean.TRUE.equals(evento.getImpactaOutrosHorarios())
                || (evento.getMinutosExtensaoProva() != null && evento.getMinutosExtensaoProva() > 0);
        if (!temExtensaoExplicita) {
            return false;
        }
        boolean ehProvaOuAvaliacao = evento.getTipoEvento() != null
                && TIPOS_AVALIATIVOS_EXTENSAO.contains(evento.getTipoEvento());
        if (!ehProvaOuAvaliacao) {
            return false;
        }
        return DocenteImpactoEnriquecimentoService.ehFaixaImediatamenteAnterior(faixaEvento, faixaPosterior);
    }

    private DiaSemanaEnum resolverDiaSemanaEfetivoData(LocalDate data) {
        if (data == null) {
            return null;
        }
        DiaSemanaEnum diaSemana = converterDayOfWeek(data.getDayOfWeek());
        if (diaSemana == DiaSemanaEnum.SABADO) {
            return sabadoReferenciaRepository.findAll().stream()
                    .filter(s -> s != null && data.equals(s.getDataSabado()) && s.getDiaSemanaReferencia() != null)
                    .map(SabadoReferencia::getDiaSemanaReferencia)
                    .findFirst()
                    .orElse(DiaSemanaEnum.SABADO);
        }
        return diaSemana;
    }

    private boolean faixasSobrepoem(FaixaHorarioCampus faixaA, FaixaHorarioCampus faixaB) {
        if (faixaA == null || faixaB == null) {
            return false;
        }
        if (faixaA.getId() != null && faixaA.getId().equals(faixaB.getId())) {
            return true;
        }
        return intervalosSobrepoem(
                faixaA.getHoraInicio(), faixaA.getHoraFim(),
                faixaB.getHoraInicio(), faixaB.getHoraFim()
        );
    }

    private boolean intervalosSobrepoem(
            LocalTime inicioA, LocalTime fimA, LocalTime inicioB, LocalTime fimB) {
        if (inicioA == null || fimA == null || inicioB == null || fimB == null) {
            return false;
        }
        return inicioA.isBefore(fimB) && inicioB.isBefore(fimA);
    }

    private int contarIntersecao(Set<Long> conjuntoA, Set<Long> conjuntoB) {
        if (conjuntoA == null || conjuntoB == null || conjuntoA.isEmpty() || conjuntoB.isEmpty()) {
            return 0;
        }
        Set<Long> menor = conjuntoA.size() <= conjuntoB.size() ? conjuntoA : conjuntoB;
        Set<Long> maior = menor == conjuntoA ? conjuntoB : conjuntoA;
        int total = 0;
        for (Long id : menor) {
            if (maior.contains(id)) {
                total++;
            }
        }
        return total;
    }

    private DiaSemanaEnum converterDayOfWeek(DayOfWeek dayOfWeek) {
        if (dayOfWeek == null) {
            return null;
        }
        return switch (dayOfWeek) {
            case MONDAY -> DiaSemanaEnum.SEGUNDA;
            case TUESDAY -> DiaSemanaEnum.TERCA;
            case WEDNESDAY -> DiaSemanaEnum.QUARTA;
            case THURSDAY -> DiaSemanaEnum.QUINTA;
            case FRIDAY -> DiaSemanaEnum.SEXTA;
            case SATURDAY -> DiaSemanaEnum.SABADO;
            case SUNDAY -> null;
        };
    }

    private LocalDate maxData(LocalDate a, LocalDate b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    private LocalDate minData(LocalDate a, LocalDate b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isBefore(b) ? a : b;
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

    private Long resolverCursoEscopo(Long cursoId, Long ofertaDisciplinaId) {
        if (cursoId != null) {
            return cursoId;
        }
        if (ofertaDisciplinaId != null) {
            return ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                    .map(OfertaDisciplina::getCursoId)
                    .orElse(null);
        }
        return null;
    }

    private void validarPermissaoDocenteOuGestao(Long usuarioAutenticadoId, Long cursoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        boolean autorizado = cursoId != null && (
                scopedRbacService.possuiPermissaoAdminCurso(usuario.getId(), cursoId)
                        || scopedRbacService.possuiPermissaoDocenteNoCurso(usuario.getId(), cursoId)
        );
        if (!autorizado) {
            throw new BusinessException(
                    "Acesso negado: o motor de conflitos e ranqueamento docente é restrito a docentes vinculados, coordenadores do curso ou SUPER_ADMIN.");
        }
    }

    private Long resolverDocenteAutorizadoRf14(Long usuarioAutenticadoId, Long cursoId, Long docenteIdSolicitado) {
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return docenteIdSolicitado;
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE) {
            PerfilDocente perfilProprio = perfilDocenteRepository.findByUsuarioId(usuario.getId())
                    .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                    .orElseThrow(() -> new BusinessException(
                            "Perfil docente ativo não encontrado para o usuário autenticado."));
            if (docenteIdSolicitado != null && !perfilProprio.getId().equals(docenteIdSolicitado)) {
                log.info("RF14: docente autenticado (usuarioId={}, perfilDocenteId={}) informou docenteId={}; consultando automaticamente as turmas do próprio docente.",
                        usuario.getId(), perfilProprio.getId(), docenteIdSolicitado);
            }
            return perfilProprio.getId();
        }
        if (cursoId != null && scopedRbacService.possuiPermissaoAdminCurso(usuario.getId(), cursoId)) {
            return docenteIdSolicitado;
        }
        PerfilDocente perfilProprio = perfilDocenteRepository.findByUsuarioId(usuario.getId())
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElse(null);
        if (perfilProprio != null && perfilProprio.getId() != null) {
            return perfilProprio.getId();
        }
        throw new BusinessException(
                "Acesso negado: a consulta de alunos impactados (RF14) é restrita a docentes ativos, coordenadores do curso ou SUPER_ADMIN.");
    }

    private record CargaHorariaDiaResumo(int horasAulaMaximo, int qtdEstudantesExcedendoLimite) {
    }
}
