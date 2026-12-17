package br.com.ifba.agenda.service;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.agenda.dto.MinhaAgendaMesResponseDto;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.client.GoogleClassroomWebClient;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.docente.service.DocenteImpactoEnriquecimentoService;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.controller.PublicAgendaController;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.turmabase.entity.TurmaBase;
import br.com.ifba.turmabase.repository.TurmaBaseRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Implementação do serviço da Minha Agenda mensal autenticada do SincronIF (padrão PRG04).
 * <p>
 * Quando o usuário autenticado possui perfil estudantil ativo ({@code ESTUDANTE},
 * {@code REPRESENTANTE_TURMA} ou {@code MEMBRO_DA} com {@link PerfilEstudante} ativo),
 * restringe estritamente os itens retornados ao seu curso, modalidade e matrículas ativas
 * ({@code CURSANDO}), preservando intacto o comportamento atual para {@code DOCENTE},
 * {@code ADMIN_CURSO}, {@code SUPER_ADMIN} ou usuários sem {@link PerfilEstudante}.
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class MinhaAgendaService implements MinhaAgendaIService {

    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 2100;
    private static final Pattern PADRAO_CODIGO_CURSO = Pattern.compile("^[A-Za-z0-9_-]{1,30}$");
    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    private static final String ORIGEM_INSTITUCIONAL = "INSTITUCIONAL";
    private static final String ORIGEM_ACADEMICO = "ACADEMICO";
    private static final String ORIGEM_AULA = "AULA";
    private static final String ORIGEM_PESSOAL = "PESSOAL";
    private static final String ORIGEM_CLASSROOM = "CLASSROOM";

    private static final EnumSet<PapelUsuarioEnum> PAPEIS_ESTUDANTIS = EnumSet.of(
            PapelUsuarioEnum.ESTUDANTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_CANCELADOS = EnumSet.of(
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.NEGADA
    );

    private final UsuarioRepository usuarioRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;
    private final MatriculaRepository matriculaRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final HorarioOfertaRepository horarioOfertaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final CursoRepository cursoRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final EventoPessoalRepository eventoPessoalRepository;
    private final ClassroomAtividadeRepository classroomAtividadeRepository;
    private final ClassroomTurmaRepository classroomTurmaRepository;
    private final TurmaBaseRepository turmaBaseRepository;

    @Override
    @Transactional(readOnly = true)
    public MinhaAgendaMesResponseDto consultarMinhaAgendaMes(
            final Long usuarioAutenticadoId,
            final Integer ano,
            final Integer mes,
            final String cursoCodigo) {

        final Usuario usuario = validarUsuarioAtivo(usuarioAutenticadoId);

        final LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        final int anoEfetivo = (ano != null) ? ano : hoje.getYear();
        final int mesEfetivo = (mes != null) ? mes : hoje.getMonthValue();

        if (anoEfetivo < ANO_MINIMO || anoEfetivo > ANO_MAXIMO) {
            throw new BusinessException("O parâmetro 'ano' deve estar entre 2000 e 2100.");
        }
        if (mesEfetivo < 1 || mesEfetivo > 12) {
            throw new BusinessException("O parâmetro 'mes' deve estar entre 1 e 12.");
        }

        final String cursoCodigoNormalizado = normalizarCursoCodigo(cursoCodigo);
        final YearMonth competencia = YearMonth.of(anoEfetivo, mesEfetivo);
        final LocalDate dataInicio = competencia.atDay(1);
        final LocalDate dataFim = competencia.atEndOfMonth();

        final List<Curso> cursosAtivos = cursoRepository.findAll().stream()
                .filter(curso -> Boolean.TRUE.equals(curso.getAtivo()))
                .sorted(Comparator.comparing(
                        curso -> extrairCodigoPublicoCurso(curso) != null
                                ? extrairCodigoPublicoCurso(curso)
                                : "",
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();

        final Map<Long, Curso> cursosAtivosPorId = cursosAtivos.stream()
                .filter(curso -> curso.getId() != null)
                .collect(Collectors.toMap(Curso::getId, Function.identity(), (a, b) -> a));

        final List<PublicAgendaController.PublicAgendaCursoDto> cursosPublicos = cursosAtivos.stream()
                .map(curso -> new PublicAgendaController.PublicAgendaCursoDto(
                        extrairCodigoPublicoCurso(curso),
                        curso.getSigla(),
                        curso.getNome(),
                        curso.getCorTemaHex()
                ))
                .toList();

        final Map<Long, FaixaHorarioCampus> faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(faixa -> faixa.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));

        if (usuario.getPapelPrincipal() != null && PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
            final Optional<PerfilEstudante> perfilEstudanteOpt = resolverPerfilEstudanteEscopado(usuario);
            return montarAgendaEstudante(
                    usuarioAutenticadoId,
                    perfilEstudanteOpt.orElse(null),
                    anoEfetivo,
                    mesEfetivo,
                    dataInicio,
                    dataFim,
                    hoje,
                    cursosAtivosPorId,
                    faixasPorId
            );
        }

        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE) {
            return montarAgendaDocente(
                    usuarioAutenticadoId,
                    anoEfetivo,
                    mesEfetivo,
                    dataInicio,
                    dataFim,
                    hoje,
                    cursoCodigoNormalizado,
                    cursosAtivos,
                    cursosAtivosPorId,
                    faixasPorId
            );
        }

        return montarAgendaPerfilGeral(
                usuarioAutenticadoId,
                anoEfetivo,
                mesEfetivo,
                dataInicio,
                dataFim,
                hoje,
                cursoCodigoNormalizado,
                cursosAtivos,
                cursosAtivosPorId,
                cursosPublicos,
                faixasPorId
        );
    }

    private MinhaAgendaMesResponseDto montarAgendaDocente(
            final Long usuarioAutenticadoId,
            final int anoEfetivo,
            final int mesEfetivo,
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final LocalDate hoje,
            final String cursoCodigoNormalizado,
            final List<Curso> cursosAtivos,
            final Map<Long, Curso> cursosAtivosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId) {

        final Optional<PerfilDocente> perfilDocenteOpt = perfilDocenteRepository
                .findByUsuarioId(usuarioAutenticadoId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));

        final Long perfilDocenteId = perfilDocenteOpt.map(PerfilDocente::getId).orElse(null);

        final Set<Long> cursosDocenteIds = (perfilDocenteId != null)
                ? docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(perfilDocenteId).stream()
                        .map(DocenteCurso::getCursoId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet())
                : Set.of();

        final List<Curso> cursosDoDocente = cursosAtivos.stream()
                .filter(curso -> curso.getId() != null && cursosDocenteIds.contains(curso.getId()))
                .toList();

        final List<PublicAgendaController.PublicAgendaCursoDto> cursosDocentePublicos = cursosDoDocente.stream()
                .map(curso -> new PublicAgendaController.PublicAgendaCursoDto(
                        extrairCodigoPublicoCurso(curso),
                        curso.getSigla(),
                        curso.getNome(),
                        curso.getCorTemaHex()
                ))
                .toList();

        final Curso cursoFiltrado = (cursoCodigoNormalizado == null)
                ? null
                : cursosDoDocente.stream()
                        .filter(curso -> correspondeAoCodigoCurso(curso, cursoCodigoNormalizado))
                        .findFirst()
                        .orElse(null);

        final Set<Long> ofertasDocenteIds = (perfilDocenteId != null)
                ? ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteId).stream()
                        .map(OfertaDisciplina::getId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet())
                : Set.of();

        final Set<Long> modalidadesPermitidas = (cursoFiltrado != null)
                ? (cursoFiltrado.getModalidadeId() != null ? Set.of(cursoFiltrado.getModalidadeId()) : Set.of())
                : cursosDoDocente.stream()
                        .map(Curso::getModalidadeId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

        final List<MinhaAgendaEventoDto> eventos = new ArrayList<>();

        if (cursoCodigoNormalizado == null || cursoFiltrado != null) {
            final Long cursoFiltradoId = (cursoFiltrado != null) ? cursoFiltrado.getId() : null;

            final List<PerfilEstudante> estudantesAtivosCampus = perfilEstudanteRepository.findAll().stream()
                    .filter(p -> p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                    .toList();
            final int totalEstudantesCampus = estudantesAtivosCampus.size();
            final Set<Long> estudantesAtivosIds = new java.util.HashSet<>();
            final Map<Long, Set<Long>> estudantesPorCurso = new HashMap<>();
            final Map<Long, Set<Long>> estudantesPorTurma = new HashMap<>();
            for (final PerfilEstudante est : estudantesAtivosCampus) {
                estudantesAtivosIds.add(est.getId());
                if (est.getCursoId() != null) {
                    estudantesPorCurso.computeIfAbsent(est.getCursoId(), k -> new java.util.HashSet<>()).add(est.getId());
                }
                if (est.getTurmaBaseId() != null) {
                    estudantesPorTurma.computeIfAbsent(est.getTurmaBaseId(), k -> new java.util.HashSet<>()).add(est.getId());
                }
            }

            // 1. Dias institucionais (feriados, sábados letivos futuros etc.) apenas das modalidades dos cursos do docente, sem duplicar e sem datas passadas
            final List<DiaCalendarioBase> diasBaseDocente = new ArrayList<>();
            if (!modalidadesPermitidas.isEmpty()) {
                final Map<String, DiaCalendarioBase> diasUnicos = new java.util.LinkedHashMap<>();
                diaCalendarioBaseRepository.findAll().stream()
                        .filter(dia -> dia.getDataReferencia() != null
                                && !dia.getDataReferencia().isBefore(dataInicio)
                                && !dia.getDataReferencia().isAfter(dataFim)
                                && !dia.getDataReferencia().isBefore(hoje))
                        .filter(dia -> dia.getModalidadeId() != null
                                && modalidadesPermitidas.contains(dia.getModalidadeId()))
                        .filter(dia -> dia.getTipoDia() != TipoDiaCalendarioEnum.LETIVO
                                || (dia.getTitulo() != null && !dia.getTitulo().isBlank()))
                        .sorted(Comparator.comparing(DiaCalendarioBase::getDataReferencia)
                                .thenComparing(DiaCalendarioBase::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                        .forEach(dia -> {
                            final String chave = dia.getTipoDia() == TipoDiaCalendarioEnum.SABADO_LETIVO
                                    ? dia.getDataReferencia() + "|SABADO_LETIVO"
                                    : dia.getDataReferencia() + "|" + dia.getTipoDia() + "|"
                                            + (dia.getTitulo() != null ? dia.getTitulo().trim().toUpperCase(Locale.ROOT) : "");
                            diasUnicos.putIfAbsent(chave, dia);
                        });
                diasBaseDocente.addAll(diasUnicos.values());
                for (final DiaCalendarioBase dia : diasUnicos.values()) {
                    eventos.add(mapearDiaCalendarioDocenteParaDto(dia, totalEstudantesCampus));
                }
            }

            // 2. Eventos acadêmicos: APENAS os vinculados às ofertas do docente OU criados pelo próprio docente (sem eventos passados)
            if (perfilDocenteId != null) {
                final List<EventoAcademico> todosEventosAtivosPeriodo = eventoAcademicoRepository
                        .findByDataEventoBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                        .filter(evento -> evento.getExcluidoEm() == null)
                        .filter(evento -> evento.getDataEvento() != null && !evento.getDataEvento().isBefore(hoje))
                        .filter(evento -> evento.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                        .toList();

                final List<EventoAcademico> eventosDoDocenteBrutos = todosEventosAtivosPeriodo.stream()
                        .filter(evento -> {
                            boolean daMinhaOferta = evento.getOfertaDisciplinaId() != null
                                    && ofertasDocenteIds.contains(evento.getOfertaDisciplinaId());
                            boolean criadoPorMim = usuarioAutenticadoId.equals(evento.getCriadoPorUsuarioId());
                            if (!daMinhaOferta && !criadoPorMim) {
                                return false;
                            }
                            if (evento.getCursoId() != null && !cursosDocenteIds.contains(evento.getCursoId())) {
                                return false;
                            }
                            return cursoFiltradoId == null
                                    || evento.getCursoId() == null
                                    || cursoFiltradoId.equals(evento.getCursoId());
                        })
                        .toList();

                final List<EventoAcademico> eventosDoDocente = deduplicarEventosDocente(eventosDoDocenteBrutos);

                // 3. Sessões de aula: APENAS as das ofertas ministradas pelo docente ou onde docenteEfetivoId == perfilDocenteId
                final Map<Long, SessaoAula> sessoesDocenteUnicas = new HashMap<>();
                for (final SessaoAula sessao : sessaoAulaRepository
                        .findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(
                                perfilDocenteId, dataInicio, dataFim)) {
                    if (sessao.getId() != null) {
                        sessoesDocenteUnicas.put(sessao.getId(), sessao);
                    }
                }
                if (!ofertasDocenteIds.isEmpty()) {
                    for (final SessaoAula sessao : sessaoAulaRepository
                            .findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                                    ofertasDocenteIds, dataInicio, dataFim)) {
                        if (sessao.getId() != null) {
                            sessoesDocenteUnicas.put(sessao.getId(), sessao);
                        }
                    }
                }

                final Map<LocalDate, List<SessaoAula>> sessoesDocentePorData = new HashMap<>();
                for (final SessaoAula sessao : sessoesDocenteUnicas.values()) {
                    if (sessao.getExcluidoEm() == null && sessao.getDataAula() != null) {
                        sessoesDocentePorData
                                .computeIfAbsent(sessao.getDataAula(), k -> new ArrayList<>())
                                .add(sessao);
                    }
                }

                final List<SessaoAula> sessoesFiltradas = sessoesDocenteUnicas.values().stream()
                        .filter(sessao -> sessao.getExcluidoEm() == null)
                        .filter(sessao -> sessao.getDataAula() != null && !sessao.getDataAula().isBefore(hoje))
                        .filter(sessao -> cursoFiltradoId == null
                                || cursoFiltradoId.equals(sessao.getCursoId()))
                        .toList();

                final Set<LocalDate> datasDasSessoes = sessoesFiltradas.stream()
                        .map(SessaoAula::getDataAula)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

                final List<EventoAcademico> eventosImpactoMesmoDia = todosEventosAtivosPeriodo.stream()
                        .filter(e -> e.getDataEvento() != null && datasDasSessoes.contains(e.getDataEvento()))
                        .toList();

                final Set<Long> ofertaIdsNecessarias = new java.util.HashSet<>();
                sessoesFiltradas.stream().map(SessaoAula::getOfertaDisciplinaId).filter(Objects::nonNull).forEach(ofertaIdsNecessarias::add);
                eventosDoDocente.stream().map(EventoAcademico::getOfertaDisciplinaId).filter(Objects::nonNull).forEach(ofertaIdsNecessarias::add);
                eventosImpactoMesmoDia.stream().map(EventoAcademico::getOfertaDisciplinaId).filter(Objects::nonNull).forEach(ofertaIdsNecessarias::add);

                final Map<Long, OfertaDisciplina> ofertasPorId = ofertaIdsNecessarias.isEmpty()
                        ? Map.of()
                        : ofertaDisciplinaRepository.findAllById(ofertaIdsNecessarias).stream()
                                .filter(oferta -> oferta.getId() != null)
                                .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));

                final Set<Long> disciplinaIds = ofertasPorId.values().stream()
                        .map(OfertaDisciplina::getDisciplinaId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                final Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                        ? Map.of()
                        : disciplinaRepository.findAllById(disciplinaIds).stream()
                                .filter(disciplina -> disciplina.getId() != null)
                                .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

                final Set<Long> turmaIds = new java.util.HashSet<>();
                eventosDoDocente.stream().map(EventoAcademico::getTurmaBaseId).filter(Objects::nonNull).forEach(turmaIds::add);
                ofertasPorId.values().stream().map(OfertaDisciplina::getTurmaBaseId).filter(Objects::nonNull).forEach(turmaIds::add);
                final Map<Long, TurmaBase> turmasPorId = (turmaIds.isEmpty() || turmaBaseRepository == null)
                        ? Map.of()
                        : turmaBaseRepository.findAllById(turmaIds).stream()
                                .filter(t -> t.getId() != null)
                                .collect(Collectors.toMap(TurmaBase::getId, Function.identity(), (a, b) -> a));

                final Set<Long> perfilDocenteIds = new java.util.HashSet<>();
                perfilDocenteIds.add(perfilDocenteId);
                sessoesFiltradas.stream().map(SessaoAula::getDocenteEfetivoId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);
                ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteResponsavelId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);
                ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteApoioId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);

                final Map<Long, PerfilDocente> perfisDocentesPorId = new HashMap<>();
                perfilDocenteOpt.ifPresent(p -> perfisDocentesPorId.put(p.getId(), p));
                final Set<Long> outrosDocentesIds = perfilDocenteIds.stream()
                        .filter(id -> !perfisDocentesPorId.containsKey(id))
                        .collect(Collectors.toSet());
                if (!outrosDocentesIds.isEmpty()) {
                    for (final PerfilDocente pd : perfilDocenteRepository.findAllById(outrosDocentesIds)) {
                        if (pd.getId() != null) {
                            perfisDocentesPorId.put(pd.getId(), pd);
                        }
                    }
                }

                final Set<Long> usuarioIds = new java.util.HashSet<>();
                perfisDocentesPorId.values().stream().map(PerfilDocente::getUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);
                eventosDoDocente.stream().map(EventoAcademico::getCriadoPorUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);
                eventosImpactoMesmoDia.stream().map(EventoAcademico::getCriadoPorUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);
                final Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                        ? Map.of()
                        : usuarioRepository.findAllById(usuarioIds).stream()
                                .filter(u -> u.getId() != null)
                                .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

                final Map<Long, Set<Long>> estudantesPorOferta = new HashMap<>();
                if (!ofertaIdsNecessarias.isEmpty()) {
                    for (final Matricula m : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                            ofertaIdsNecessarias, StatusMatriculaEnum.CURSANDO)) {
                        if (m.getOfertaDisciplinaId() != null && m.getPerfilEstudanteId() != null) {
                            estudantesPorOferta.computeIfAbsent(m.getOfertaDisciplinaId(), k -> new java.util.HashSet<>())
                                    .add(m.getPerfilEstudanteId());
                        }
                    }
                }
                final Map<Long, List<HorarioOferta>> horariosRegularesPorOferta =
                        (ofertaIdsNecessarias.isEmpty() || horarioOfertaRepository == null)
                                ? Map.of()
                                : DocenteImpactoEnriquecimentoService.agruparHorariosPorOferta(
                                        horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(ofertaIdsNecessarias));

                final Set<String> slotsOcupadosPorEventoOferta = new java.util.HashSet<>();
                for (final EventoAcademico evento : eventosDoDocente) {
                    if (evento.getOfertaDisciplinaId() != null
                            && evento.getDataEvento() != null
                            && evento.getFaixaHorarioId() != null) {
                        slotsOcupadosPorEventoOferta.add(
                                evento.getOfertaDisciplinaId() + "|" + evento.getDataEvento() + "|" + evento.getFaixaHorarioId());
                    }
                    eventos.add(mapearEventoAcademicoDocenteParaDto(
                            evento,
                            cursosAtivosPorId,
                            faixasPorId,
                            ofertasPorId,
                            disciplinasPorId,
                            turmasPorId,
                            perfisDocentesPorId,
                            usuariosPorId,
                            perfilDocenteId,
                            ofertasDocenteIds,
                            sessoesDocentePorData,
                            horariosRegularesPorOferta,
                            estudantesPorOferta,
                            estudantesPorTurma,
                            estudantesPorCurso,
                            estudantesAtivosIds
                    ));
                }

                for (final SessaoAula sessao : sessoesFiltradas) {
                    if (sessao.getOfertaDisciplinaId() != null
                            && sessao.getDataAula() != null
                            && sessao.getFaixaHorarioId() != null) {
                        final String chaveSlot = sessao.getOfertaDisciplinaId()
                                + "|" + sessao.getDataAula() + "|" + sessao.getFaixaHorarioId();
                        if (slotsOcupadosPorEventoOferta.contains(chaveSlot)) {
                            continue;
                        }
                    }
                    eventos.add(mapearSessaoAulaDocenteParaDto(
                            sessao,
                            cursosAtivosPorId,
                            faixasPorId,
                            ofertasPorId,
                            disciplinasPorId,
                            turmasPorId,
                            perfisDocentesPorId,
                            usuariosPorId,
                            eventosImpactoMesmoDia,
                            diasBaseDocente,
                            estudantesPorOferta,
                            estudantesPorCurso,
                            perfilDocenteId,
                            usuarioAutenticadoId,
                            ofertasDocenteIds,
                            horariosRegularesPorOferta
                    ));
                }
            }
        }

        // 4. Apenas eventos pessoais futuros/de hoje do próprio docente (sem atividades de estudantes / Classroom estudantil)
        eventos.addAll(carregarSomenteEventosPessoais(usuarioAutenticadoId, dataInicio, dataFim, hoje, false));

        final List<MinhaAgendaEventoDto> ordenados = ordenarEventos(eventos);
        final String cursoUnicoSigla = (cursoFiltrado != null)
                ? extrairCodigoPublicoCurso(cursoFiltrado)
                : (cursosDoDocente.size() == 1 ? extrairCodigoPublicoCurso(cursosDoDocente.get(0)) : null);
        final String cursoUnicoNome = (cursoFiltrado != null)
                ? cursoFiltrado.getNome()
                : (cursosDoDocente.size() == 1 ? cursosDoDocente.get(0).getNome() : null);

        log.info("Minha Agenda (docente) consultada: usuarioId={}, perfilDocenteId={}, cursos={}, ofertas={}, ano={}, mes={}, totalEventos={}",
                usuarioAutenticadoId, perfilDocenteId, cursosDocenteIds.size(), ofertasDocenteIds.size(),
                anoEfetivo, mesEfetivo, ordenados.size());

        return new MinhaAgendaMesResponseDto(
                anoEfetivo,
                mesEfetivo,
                cursoUnicoSigla,
                cursoUnicoSigla,
                cursoUnicoNome,
                false,
                cursosDocentePublicos,
                ordenados
        );
    }

    private MinhaAgendaMesResponseDto montarAgendaEstudante(
            final Long usuarioAutenticadoId,
            final PerfilEstudante perfilEstudante,
            final int anoEfetivo,
            final int mesEfetivo,
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final LocalDate hoje,
            final Map<Long, Curso> cursosAtivosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId) {

        final Long cursoEstudanteId = (perfilEstudante != null) ? perfilEstudante.getCursoId() : null;
        final Curso cursoEstudante = (cursoEstudanteId != null)
                ? Optional.ofNullable(cursosAtivosPorId.get(cursoEstudanteId))
                        .orElseGet(() -> cursoRepository.findById(cursoEstudanteId).orElse(null))
                : null;

        final Map<Long, Curso> cursosConhecidosPorId = new HashMap<>(cursosAtivosPorId);
        if (cursoEstudante != null && cursoEstudante.getId() != null) {
            cursosConhecidosPorId.putIfAbsent(cursoEstudante.getId(), cursoEstudante);
        }

        final Long modalidadeEstudanteId = (cursoEstudante != null) ? cursoEstudante.getModalidadeId() : null;
        final String cursoSigla = extrairCodigoPublicoCurso(cursoEstudante);
        final String cursoNome = (cursoEstudante != null) ? cursoEstudante.getNome() : null;

        final Set<Long> ofertasMatriculadasIds = (perfilEstudante != null && perfilEstudante.getId() != null)
                ? matriculaRepository
                        .findByPerfilEstudanteIdAndStatus(perfilEstudante.getId(), StatusMatriculaEnum.CURSANDO)
                        .stream()
                        .map(Matricula::getOfertaDisciplinaId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet())
                : Set.of();

        final List<MinhaAgendaEventoDto> eventos = new ArrayList<>();

        // d) Dias do calendário base compatíveis com a modalidade do curso do estudante (sem datas passadas)
        eventos.addAll(carregarDiasCalendarioBase(dataInicio, dataFim, modalidadeEstudanteId, hoje));

        // c) Eventos acadêmicos filtrados estritamente por matrícula ativa ou curso/campus do estudante (sem datas passadas)
        final List<EventoAcademico> eventosAcademicosFiltrados = eventoAcademicoRepository
                .findByDataEventoBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                .filter(evento -> evento.getExcluidoEm() == null)
                .filter(evento -> evento.getDataEvento() != null && !evento.getDataEvento().isBefore(hoje))
                .filter(evento -> evento.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                .filter(evento -> eventoAcademicoVisivelParaEstudante(evento, cursoEstudanteId, ofertasMatriculadasIds))
                .toList();

        eventos.addAll(mapearEventosAcademicosComDisciplina(
                eventosAcademicosFiltrados, cursosConhecidosPorId, faixasPorId, Boolean.FALSE));

        // b) Sessões de aula: APENAS aulas cuja ofertaDisciplinaId está nas matrículas ativas do estudante (sem datas passadas)
        if (!ofertasMatriculadasIds.isEmpty()) {
            final List<SessaoAula> sessoesMatriculadas = sessaoAulaRepository
                    .findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                            ofertasMatriculadasIds, dataInicio, dataFim)
                    .stream()
                    .filter(sessao -> sessao.getExcluidoEm() == null)
                    .filter(sessao -> sessao.getDataAula() != null && !sessao.getDataAula().isBefore(hoje))
                    .filter(sessao -> sessao.getOfertaDisciplinaId() != null
                            && ofertasMatriculadasIds.contains(sessao.getOfertaDisciplinaId()))
                    .toList();
            eventos.addAll(mapearSessoesParaDtos(sessoesMatriculadas, cursosConhecidosPorId, faixasPorId));
        }

        // e) Eventos pessoais e atividades do Google Classroom exclusivos do usuarioId logado
        // Exceção exclusiva do estudante: preserva tarefas pessoais/TCC não concluídas e Classroom PENDENTE em atraso
        eventos.addAll(carregarEventosPessoaisEClassroom(usuarioAutenticadoId, dataInicio, dataFim, hoje, true));

        final List<MinhaAgendaEventoDto> ordenados = ordenarEventos(eventos);

        final List<PublicAgendaController.PublicAgendaCursoDto> cursosEstudanteLista = (cursoEstudante != null)
                ? List.of(new PublicAgendaController.PublicAgendaCursoDto(
                        cursoSigla,
                        cursoEstudante.getSigla(),
                        cursoNome,
                        cursoEstudante.getCorTemaHex()
                ))
                : List.of();

        log.info("Minha Agenda (estudante) consultada: usuarioId={}, curso={}, matriculasAtivas={}, ano={}, mes={}, totalEventos={}",
                usuarioAutenticadoId, cursoSigla, ofertasMatriculadasIds.size(), anoEfetivo, mesEfetivo, ordenados.size());

        return new MinhaAgendaMesResponseDto(
                anoEfetivo,
                mesEfetivo,
                cursoSigla,
                cursoSigla,
                cursoNome,
                true,
                cursosEstudanteLista,
                ordenados
        );
    }

    private MinhaAgendaMesResponseDto montarAgendaPerfilGeral(
            final Long usuarioAutenticadoId,
            final int anoEfetivo,
            final int mesEfetivo,
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final LocalDate hoje,
            final String cursoCodigoNormalizado,
            final List<Curso> cursosAtivos,
            final Map<Long, Curso> cursosAtivosPorId,
            final List<PublicAgendaController.PublicAgendaCursoDto> cursosPublicos,
            final Map<Long, FaixaHorarioCampus> faixasPorId) {

        final Curso cursoFiltrado = (cursoCodigoNormalizado == null)
                ? null
                : cursosAtivos.stream()
                        .filter(curso -> correspondeAoCodigoCurso(curso, cursoCodigoNormalizado))
                        .findFirst()
                        .orElse(null);

        final List<MinhaAgendaEventoDto> eventos = new ArrayList<>();

        if (cursoCodigoNormalizado == null || cursoFiltrado != null) {
            final Long cursoFiltradoId = (cursoFiltrado != null) ? cursoFiltrado.getId() : null;
            final Long modalidadeFiltradaId = (cursoFiltrado != null) ? cursoFiltrado.getModalidadeId() : null;

            eventos.addAll(carregarDiasCalendarioBase(dataInicio, dataFim, modalidadeFiltradaId, hoje));

            final List<EventoAcademico> eventosAcademicos = eventoAcademicoRepository
                    .findByDataEventoBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                    .filter(evento -> evento.getExcluidoEm() == null)
                    .filter(evento -> evento.getDataEvento() != null && !evento.getDataEvento().isBefore(hoje))
                    .filter(evento -> evento.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                    .filter(evento -> evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS
                            || evento.getCamada() == CamadaEventoEnum.GERAL_CURSO
                            || evento.propagaParaCamada2B())
                    .filter(evento -> evento.getCursoId() == null
                            || cursosAtivosPorId.containsKey(evento.getCursoId()))
                    .filter(evento -> pertenceAoFiltroCursoEvento(evento, cursoFiltradoId))
                    .toList();

            eventos.addAll(mapearEventosAcademicosComDisciplina(
                    eventosAcademicos, cursosAtivosPorId, faixasPorId, Boolean.FALSE));

            final List<SessaoAula> sessoes = sessaoAulaRepository
                    .findByDataAulaBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                    .filter(sessao -> sessao.getExcluidoEm() == null)
                    .filter(sessao -> sessao.getDataAula() != null && !sessao.getDataAula().isBefore(hoje))
                    .filter(sessao -> sessao.getCursoId() != null && cursosAtivosPorId.containsKey(sessao.getCursoId()))
                    .filter(sessao -> cursoFiltradoId == null || cursoFiltradoId.equals(sessao.getCursoId()))
                    .toList();

            eventos.addAll(mapearSessoesParaDtos(sessoes, cursosAtivosPorId, faixasPorId));
        }

        // Eventos pessoais e atividades do Classroom (sem datas passadas para perfis não estudantis)
        eventos.addAll(carregarEventosPessoaisEClassroom(usuarioAutenticadoId, dataInicio, dataFim, hoje, false));

        final List<MinhaAgendaEventoDto> ordenados = ordenarEventos(eventos);
        final String cursoCodigoResposta = (cursoFiltrado != null)
                ? extrairCodigoPublicoCurso(cursoFiltrado)
                : cursoCodigoNormalizado;

        log.info("Minha Agenda (perfil geral) consultada: usuarioId={}, curso={}, ano={}, mes={}, totalEventos={}",
                usuarioAutenticadoId, cursoCodigoResposta, anoEfetivo, mesEfetivo, ordenados.size());

        return new MinhaAgendaMesResponseDto(
                anoEfetivo,
                mesEfetivo,
                cursoCodigoResposta,
                cursoFiltrado != null ? extrairCodigoPublicoCurso(cursoFiltrado) : null,
                cursoFiltrado != null ? cursoFiltrado.getNome() : null,
                false,
                cursosPublicos,
                ordenados
        );
    }

    private Optional<PerfilEstudante> resolverPerfilEstudanteEscopado(final Usuario usuario) {
        if (usuario == null || usuario.getPapelPrincipal() == null
                || !PAPEIS_ESTUDANTIS.contains(usuario.getPapelPrincipal())) {
            return Optional.empty();
        }
        return perfilEstudanteRepository.findByUsuarioId(usuario.getId())
                .filter(perfil -> Boolean.TRUE.equals(perfil.getAtivo()));
    }

    private boolean eventoAcademicoVisivelParaEstudante(
            final EventoAcademico evento,
            final Long cursoEstudanteId,
            final Set<Long> ofertasMatriculadasIds) {
        if (evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL) {
            if (evento.getCursoId() == null) {
                return true;
            }
            return cursoEstudanteId != null && cursoEstudanteId.equals(evento.getCursoId());
        }
        if (evento.getOfertaDisciplinaId() != null) {
            return ofertasMatriculadasIds.contains(evento.getOfertaDisciplinaId());
        }
        if (evento.getCursoId() == null) {
            return true;
        }
        return cursoEstudanteId != null && cursoEstudanteId.equals(evento.getCursoId());
    }

    private List<MinhaAgendaEventoDto> carregarDiasCalendarioBase(
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final Long modalidadeFiltradaId,
            final LocalDate hoje) {
        final Set<Long> modalidades = (modalidadeFiltradaId != null) ? Set.of(modalidadeFiltradaId) : null;
        return carregarDiasCalendarioBasePorModalidades(dataInicio, dataFim, modalidades, hoje);
    }

    private List<MinhaAgendaEventoDto> carregarDiasCalendarioBasePorModalidades(
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final Set<Long> modalidadesPermitidas,
            final LocalDate hoje) {
        final Map<String, DiaCalendarioBase> unicos = new java.util.LinkedHashMap<>();
        diaCalendarioBaseRepository.findAll().stream()
                .filter(dia -> dia.getDataReferencia() != null
                        && !dia.getDataReferencia().isBefore(dataInicio)
                        && !dia.getDataReferencia().isAfter(dataFim)
                        && !dia.getDataReferencia().isBefore(hoje))
                .filter(dia -> dia.getTipoDia() != TipoDiaCalendarioEnum.LETIVO
                        || (dia.getTitulo() != null && !dia.getTitulo().isBlank()))
                .filter(dia -> modalidadesPermitidas == null
                        || (dia.getModalidadeId() != null && modalidadesPermitidas.contains(dia.getModalidadeId())))
                .sorted(Comparator
                        .comparing(DiaCalendarioBase::getDataReferencia, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(DiaCalendarioBase::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(dia -> {
                    final String chave = dia.getTipoDia() == TipoDiaCalendarioEnum.SABADO_LETIVO
                            ? dia.getDataReferencia() + "|SABADO_LETIVO"
                            : dia.getDataReferencia() + "|" + dia.getTipoDia() + "|"
                                    + (dia.getTitulo() != null ? dia.getTitulo().trim().toUpperCase(Locale.ROOT) : "");
                    unicos.putIfAbsent(chave, dia);
                });
        return unicos.values().stream()
                .map(this::mapearDiaCalendarioParaDto)
                .toList();
    }

    private List<MinhaAgendaEventoDto> mapearSessoesParaDtos(
            final List<SessaoAula> sessoes,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId) {
        return mapearSessoesParaDtos(sessoes, cursosPorId, faixasPorId, Boolean.FALSE);
    }

    private List<MinhaAgendaEventoDto> mapearSessoesParaDtos(
            final List<SessaoAula> sessoes,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId,
            final Boolean ehMinhaDisciplina) {
        if (sessoes.isEmpty()) {
            return List.of();
        }

        final Set<Long> ofertaIds = sessoes.stream()
                .map(SessaoAula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        final Map<Long, OfertaDisciplina> ofertasPorId = ofertaIds.isEmpty()
                ? Map.of()
                : ofertaDisciplinaRepository.findAllById(ofertaIds).stream()
                        .filter(oferta -> oferta.getId() != null)
                        .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));

        final Set<Long> disciplinaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        final Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(disciplina -> disciplina.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        return sessoes.stream()
                .map(sessao -> mapearSessaoAulaParaDto(
                        sessao, cursosPorId, faixasPorId, ofertasPorId, disciplinasPorId, ehMinhaDisciplina))
                .toList();
    }

    private List<MinhaAgendaEventoDto> carregarSomenteEventosPessoais(
            final Long usuarioAutenticadoId,
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final LocalDate hoje,
            final boolean preservarAtrasadasNaoConcluidas) {
        final List<MinhaAgendaEventoDto> resultado = new ArrayList<>();

        final List<EventoPessoal> pessoais = eventoPessoalRepository
                .findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                        usuarioAutenticadoId, dataInicio, dataFim);

        for (final EventoPessoal evento : pessoais) {
            if (evento.getDataEvento() == null) {
                continue;
            }
            final boolean passado = evento.getDataEvento().isBefore(hoje);
            final boolean concluido = Boolean.TRUE.equals(evento.getConcluido());
            if (passado && (!preservarAtrasadasNaoConcluidas || concluido)) {
                continue;
            }
            final String categoria = (evento.getCategoria() != null)
                    ? evento.getCategoria().name()
                    : "GERAL";
            resultado.add(new MinhaAgendaEventoDto(
                    "pessoal-" + evento.getId(),
                    evento.getTitulo(),
                    evento.getDataEvento(),
                    categoria,
                    "CAMADA_4",
                    concluido ? "CONCLUIDO" : "PENDENTE",
                    null,
                    null,
                    null,
                    formatarIntervaloHora(evento.getHoraInicio(), evento.getHoraFim()),
                    ORIGEM_PESSOAL,
                    categoria,
                    evento.getOfertaDisciplinaId(),
                    null,
                    evento.getDescricao(),
                    evento.getHoraInicio(),
                    evento.getHoraFim(),
                    null,
                    concluido,
                    Boolean.FALSE,
                    !Boolean.FALSE.equals(evento.getEditavel()),
                    Boolean.FALSE,
                    Boolean.FALSE,
                    null,
                    Boolean.FALSE
            ));
        }

        return resultado;
    }

    private List<MinhaAgendaEventoDto> carregarEventosPessoaisEClassroom(
            final Long usuarioAutenticadoId,
            final LocalDate dataInicio,
            final LocalDate dataFim,
            final LocalDate hoje,
            final boolean preservarPendenciasAtrasadasEstudante) {
        final List<MinhaAgendaEventoDto> resultado = new ArrayList<>(
                carregarSomenteEventosPessoais(
                        usuarioAutenticadoId, dataInicio, dataFim, hoje, preservarPendenciasAtrasadasEstudante));

        final OffsetDateTime inicioPeriodo = ZonedDateTime.of(dataInicio, LocalTime.MIN, ZONA_BAHIA).toOffsetDateTime();
        final OffsetDateTime fimPeriodo = ZonedDateTime.of(dataFim, LocalTime.MAX, ZONA_BAHIA).toOffsetDateTime();

        final List<ClassroomAtividade> atividadesClassroom = classroomAtividadeRepository
                .listarComDataEntregaPorUsuarioNoPeriodo(usuarioAutenticadoId, inicioPeriodo, fimPeriodo);

        if (!atividadesClassroom.isEmpty()) {
            final Map<Long, String> nomesPorTurmaId = new HashMap<>();
            for (final ClassroomTurma turma : classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioAutenticadoId)) {
                nomesPorTurmaId.put(turma.getId(), turma.getNome());
            }

            for (final ClassroomAtividade atividade : atividadesClassroom) {
                if (atividade.getDataEntrega() == null) {
                    continue;
                }
                final ZonedDateTime entregaBahia = atividade.getDataEntrega().atZoneSameInstant(ZONA_BAHIA);
                final LocalDate dataEntrega = entregaBahia.toLocalDate();
                final LocalTime horaEntrega = entregaBahia.toLocalTime();
                final boolean entregue = GoogleClassroomWebClient.STATUS_ENTREGUE
                        .equalsIgnoreCase(atividade.getStatusEntrega());
                final boolean pendente = GoogleClassroomWebClient.STATUS_PENDENTE
                        .equalsIgnoreCase(atividade.getStatusEntrega());
                if (dataEntrega.isBefore(hoje) && (!preservarPendenciasAtrasadasEstudante || !pendente)) {
                    continue;
                }

                resultado.add(new MinhaAgendaEventoDto(
                        "classroom-" + atividade.getId(),
                        atividade.getTitulo(),
                        dataEntrega,
                        ORIGEM_CLASSROOM,
                        "CAMADA_4",
                        atividade.getStatusEntrega(),
                        null,
                        null,
                        null,
                        formatarIntervaloHora(horaEntrega, null),
                        ORIGEM_CLASSROOM,
                        ORIGEM_CLASSROOM,
                        null,
                        nomesPorTurmaId.get(atividade.getTurmaId()),
                        atividade.getDescricao(),
                        horaEntrega,
                        null,
                        atividade.getLinkClassroom(),
                        entregue,
                        Boolean.TRUE,
                        Boolean.FALSE,
                        Boolean.FALSE,
                        Boolean.FALSE,
                        null,
                        Boolean.FALSE
                ));
            }
        }

        return resultado;
    }

    private MinhaAgendaEventoDto mapearDiaCalendarioParaDto(final DiaCalendarioBase dia) {
        final String tipoDia = (dia.getTipoDia() != null)
                ? dia.getTipoDia().name()
                : TipoDiaCalendarioEnum.EVENTO_INSTITUCIONAL.name();
        final String titulo = (dia.getTitulo() != null && !dia.getTitulo().isBlank())
                ? dia.getTitulo().trim()
                : formatarRotuloTipoDia(dia.getTipoDia());

        return new MinhaAgendaEventoDto(
                "calendario-" + dia.getId(),
                titulo,
                dia.getDataReferencia(),
                tipoDia,
                "CAMADA_1",
                "CONFIRMADO",
                null,
                null,
                null,
                null,
                ORIGEM_INSTITUCIONAL,
                tipoDia,
                null,
                null,
                dia.getDescricao(),
                null,
                null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                null,
                Boolean.FALSE
        );
    }

    private List<MinhaAgendaEventoDto> mapearEventosAcademicosComDisciplina(
            final List<EventoAcademico> eventosAcademicos,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId,
            final Boolean ehMinhaDisciplina) {
        if (eventosAcademicos == null || eventosAcademicos.isEmpty()) {
            return List.of();
        }
        final Set<Long> ofertaIds = eventosAcademicos.stream()
                .map(EventoAcademico::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        final Map<Long, OfertaDisciplina> ofertasPorId = ofertaIds.isEmpty()
                ? Map.of()
                : ofertaDisciplinaRepository.findAllById(ofertaIds).stream()
                        .filter(oferta -> oferta.getId() != null)
                        .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));
        final Set<Long> disciplinaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        final Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(disciplina -> disciplina.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        return eventosAcademicos.stream()
                .map(evento -> mapearEventoAcademicoParaDto(
                        evento, cursosPorId, faixasPorId, ofertasPorId, disciplinasPorId, ehMinhaDisciplina))
                .toList();
    }

    private MinhaAgendaEventoDto mapearEventoAcademicoParaDto(
            final EventoAcademico evento,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId,
            final Map<Long, OfertaDisciplina> ofertasPorId,
            final Map<Long, Disciplina> disciplinasPorId,
            final Boolean ehMinhaDisciplina) {
        final Curso curso = (evento.getCursoId() != null) ? cursosPorId.get(evento.getCursoId()) : null;
        final String cursoSigla = extrairCodigoPublicoCurso(curso);
        final String camadaAgenda;
        if (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS) {
            camadaAgenda = "CAMADA_1";
        } else if (evento.getCamada() == CamadaEventoEnum.DISCIPLINA) {
            camadaAgenda = "CAMADA_3";
        } else {
            camadaAgenda = "CAMADA_2B";
        }

        final FaixaHorarioCampus faixa = (evento.getFaixaHorarioId() != null)
                ? faixasPorId.get(evento.getFaixaHorarioId())
                : null;
        final OfertaDisciplina oferta = (evento.getOfertaDisciplinaId() != null && ofertasPorId != null)
                ? ofertasPorId.get(evento.getOfertaDisciplinaId())
                : null;
        final Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null && disciplinasPorId != null)
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;
        final String disciplinaCodigo = DocenteImpactoEnriquecimentoService.extrairCodigoDisciplina(disciplina, oferta);
        final String disciplinaNome = (disciplina != null && disciplina.getNome() != null)
                ? disciplina.getNome().trim()
                : null;
        final boolean ehEventoDa = evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL;
        final boolean ehDaConjunto = ehEventoDa && evento.getCursoId() == null;
        final String escopoDa = ehEventoDa ? (ehDaConjunto ? "CONJUNTO" : "CURSO") : null;

        return new MinhaAgendaEventoDto(
                "evento-" + evento.getId(),
                evento.getTitulo(),
                evento.getDataEvento(),
                evento.getTipoEvento() != null ? evento.getTipoEvento().name() : null,
                camadaAgenda,
                evento.getStatus() != null ? evento.getStatus().name() : null,
                cursoSigla,
                cursoSigla,
                curso != null ? curso.getNome() : null,
                faixa != null ? faixa.getCodigo() : null,
                ORIGEM_ACADEMICO,
                evento.getTipoEvento() != null ? evento.getTipoEvento().name() : null,
                evento.getOfertaDisciplinaId(),
                disciplinaNome,
                evento.getDescricao(),
                faixa != null ? faixa.getHoraInicio() : null,
                faixa != null ? faixa.getHoraFim() : null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                ehEventoDa,
                ehDaConjunto,
                escopoDa,
                Boolean.TRUE.equals(ehMinhaDisciplina),
                null,
                disciplinaCodigo,
                disciplinaNome,
                null,
                null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                null
        );
    }

    private MinhaAgendaEventoDto mapearSessaoAulaParaDto(
            final SessaoAula sessao,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId,
            final Map<Long, OfertaDisciplina> ofertasPorId,
            final Map<Long, Disciplina> disciplinasPorId,
            final Boolean ehMinhaDisciplina) {
        final Curso curso = (sessao.getCursoId() != null) ? cursosPorId.get(sessao.getCursoId()) : null;
        final String cursoSigla = extrairCodigoPublicoCurso(curso);
        final OfertaDisciplina oferta = (sessao.getOfertaDisciplinaId() != null)
                ? ofertasPorId.get(sessao.getOfertaDisciplinaId())
                : null;
        final Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;

        final String tituloAula = formatarTituloDisciplina(disciplina);
        final String disciplinaCodigo = DocenteImpactoEnriquecimentoService.extrairCodigoDisciplina(disciplina, oferta);
        final String disciplinaNome = (disciplina != null && disciplina.getNome() != null)
                ? disciplina.getNome().trim()
                : null;
        final FaixaHorarioCampus faixa = (sessao.getFaixaHorarioId() != null)
                ? faixasPorId.get(sessao.getFaixaHorarioId())
                : null;

        final boolean ehCancelada = sessao.getStatus() != null
                && STATUS_SESSAO_CANCELADOS.contains(sessao.getStatus());
        final String categoriaSessao = ehCancelada ? "AULA_CANCELADA" : "AULA";

        return new MinhaAgendaEventoDto(
                "sessao-" + sessao.getId(),
                tituloAula,
                sessao.getDataAula(),
                "AULA",
                "CAMADA_2A",
                sessao.getStatus() != null ? sessao.getStatus().name() : null,
                cursoSigla,
                cursoSigla,
                curso != null ? curso.getNome() : null,
                faixa != null ? faixa.getCodigo() : null,
                ORIGEM_AULA,
                categoriaSessao,
                sessao.getOfertaDisciplinaId(),
                disciplinaNome,
                sessao.getComentarioDocente(),
                faixa != null ? faixa.getHoraInicio() : null,
                faixa != null ? faixa.getHoraFim() : null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                null,
                Boolean.TRUE.equals(ehMinhaDisciplina),
                null,
                disciplinaCodigo,
                disciplinaNome,
                null,
                null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                null
        );
    }

    private MinhaAgendaEventoDto mapearDiaCalendarioDocenteParaDto(
            final DiaCalendarioBase dia, final int totalEstudantesCampus) {
        final String tipoDia = (dia.getTipoDia() != null)
                ? dia.getTipoDia().name()
                : TipoDiaCalendarioEnum.EVENTO_INSTITUCIONAL.name();
        final String titulo = (dia.getTitulo() != null && !dia.getTitulo().isBlank())
                ? dia.getTitulo().trim()
                : formatarRotuloTipoDia(dia.getTipoDia());

        return new MinhaAgendaEventoDto(
                "calendario-" + dia.getId(),
                titulo,
                dia.getDataReferencia(),
                tipoDia,
                "CAMADA_1",
                "CONFIRMADO",
                null,
                null,
                null,
                null,
                ORIGEM_INSTITUCIONAL,
                tipoDia,
                null,
                null,
                dia.getDescricao(),
                null,
                null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                null,
                Boolean.FALSE,
                null,
                null,
                null,
                null,
                DocenteImpactoEnriquecimentoService.ABRANGENCIA_CAMPUS,
                totalEstudantesCampus,
                Boolean.TRUE,
                Boolean.FALSE,
                null
        );
    }

    private MinhaAgendaEventoDto mapearEventoAcademicoDocenteParaDto(
            final EventoAcademico evento,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId,
            final Map<Long, OfertaDisciplina> ofertasPorId,
            final Map<Long, Disciplina> disciplinasPorId,
            final Map<Long, TurmaBase> turmasPorId,
            final Map<Long, PerfilDocente> perfisDocentesPorId,
            final Map<Long, Usuario> usuariosPorId,
            final Long perfilDocenteId,
            final Set<Long> ofertasDocenteIds,
            final Map<LocalDate, List<SessaoAula>> sessoesDocentePorData,
            final Map<Long, List<HorarioOferta>> horariosRegularesPorOferta,
            final Map<Long, Set<Long>> estudantesPorOferta,
            final Map<Long, Set<Long>> estudantesPorTurma,
            final Map<Long, Set<Long>> estudantesPorCurso,
            final Set<Long> estudantesAtivosIds) {
        final Curso curso = (evento.getCursoId() != null) ? cursosPorId.get(evento.getCursoId()) : null;
        final String cursoSigla = extrairCodigoPublicoCurso(curso);
        final String camadaAgenda;
        if (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS) {
            camadaAgenda = "CAMADA_1";
        } else if (evento.getCamada() == CamadaEventoEnum.DISCIPLINA) {
            camadaAgenda = "CAMADA_3";
        } else {
            camadaAgenda = "CAMADA_2B";
        }

        final FaixaHorarioCampus faixa = (evento.getFaixaHorarioId() != null)
                ? faixasPorId.get(evento.getFaixaHorarioId())
                : null;
        final OfertaDisciplina oferta = (evento.getOfertaDisciplinaId() != null)
                ? ofertasPorId.get(evento.getOfertaDisciplinaId())
                : null;
        final Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;
        final Long turmaEfetivaId = evento.getTurmaBaseId() != null
                ? evento.getTurmaBaseId()
                : (oferta != null ? oferta.getTurmaBaseId() : null);
        final TurmaBase turma = turmaEfetivaId != null ? turmasPorId.get(turmaEfetivaId) : null;

        final boolean ehEventoDa = evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL;
        final boolean ehDaConjunto = ehEventoDa && evento.getCursoId() == null;
        final String escopoDa = ehEventoDa ? (ehDaConjunto ? "CONJUNTO" : "CURSO") : null;

        final String docenteNome = DocenteImpactoEnriquecimentoService.resolverNomeDocenteEvento(
                evento, oferta, perfisDocentesPorId, usuariosPorId);
        final String disciplinaCodigo = DocenteImpactoEnriquecimentoService.extrairCodigoDisciplina(disciplina, oferta);
        final String disciplinaNome = disciplina != null ? disciplina.getNome() : null;
        final String turmaNome = DocenteImpactoEnriquecimentoService.formatarNomeTurma(turma);
        final String abrangencia = DocenteImpactoEnriquecimentoService.classificarAbrangencia(evento);
        final boolean todosCampus = DocenteImpactoEnriquecimentoService.ABRANGENCIA_CAMPUS.equals(abrangencia);
        final int qtdImpactados = DocenteImpactoEnriquecimentoService.calcularQtdAlunosImpactadosParaDocente(
                evento,
                perfilDocenteId,
                ofertasDocenteIds,
                evento.getDataEvento() != null
                        ? sessoesDocentePorData.getOrDefault(evento.getDataEvento(), List.of())
                        : List.of(),
                horariosRegularesPorOferta,
                faixasPorId,
                estudantesPorOferta,
                estudantesPorTurma,
                estudantesPorCurso,
                estudantesAtivosIds,
                DocenteImpactoEnriquecimentoService.resolverDiaSemanaEfetivoData(evento.getDataEvento(), Map.of())
        );

        return new MinhaAgendaEventoDto(
                "evento-" + evento.getId(),
                evento.getTitulo(),
                evento.getDataEvento(),
                evento.getTipoEvento() != null ? evento.getTipoEvento().name() : null,
                camadaAgenda,
                evento.getStatus() != null ? evento.getStatus().name() : null,
                cursoSigla,
                cursoSigla,
                curso != null ? curso.getNome() : null,
                faixa != null ? faixa.getCodigo() : null,
                ORIGEM_ACADEMICO,
                evento.getTipoEvento() != null ? evento.getTipoEvento().name() : null,
                evento.getOfertaDisciplinaId(),
                disciplinaNome,
                evento.getDescricao(),
                faixa != null ? faixa.getHoraInicio() : null,
                faixa != null ? faixa.getHoraFim() : null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                ehEventoDa,
                ehDaConjunto,
                escopoDa,
                Boolean.TRUE,
                docenteNome,
                disciplinaCodigo,
                disciplinaNome,
                turmaNome,
                abrangencia,
                qtdImpactados,
                todosCampus,
                Boolean.FALSE,
                null
        );
    }

    private MinhaAgendaEventoDto mapearSessaoAulaDocenteParaDto(
            final SessaoAula sessao,
            final Map<Long, Curso> cursosPorId,
            final Map<Long, FaixaHorarioCampus> faixasPorId,
            final Map<Long, OfertaDisciplina> ofertasPorId,
            final Map<Long, Disciplina> disciplinasPorId,
            final Map<Long, TurmaBase> turmasPorId,
            final Map<Long, PerfilDocente> perfisDocentesPorId,
            final Map<Long, Usuario> usuariosPorId,
            final List<EventoAcademico> eventosImpactoMesmoDia,
            final List<DiaCalendarioBase> diasBaseDocente,
            final Map<Long, Set<Long>> estudantesPorOferta,
            final Map<Long, Set<Long>> estudantesPorCurso,
            final Long perfilDocenteId,
            final Long usuarioAutenticadoId,
            final Set<Long> ofertasDocenteIds,
            final Map<Long, List<HorarioOferta>> horariosRegularesPorOferta) {
        final Curso curso = (sessao.getCursoId() != null) ? cursosPorId.get(sessao.getCursoId()) : null;
        final String cursoSigla = extrairCodigoPublicoCurso(curso);
        final OfertaDisciplina oferta = (sessao.getOfertaDisciplinaId() != null)
                ? ofertasPorId.get(sessao.getOfertaDisciplinaId())
                : null;
        final Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;
        final TurmaBase turma = (oferta != null && oferta.getTurmaBaseId() != null)
                ? turmasPorId.get(oferta.getTurmaBaseId())
                : null;
        final FaixaHorarioCampus faixa = (sessao.getFaixaHorarioId() != null)
                ? faixasPorId.get(sessao.getFaixaHorarioId())
                : null;

        final Long docenteSessaoId = sessao.getDocenteEfetivoId() != null
                ? sessao.getDocenteEfetivoId()
                : (oferta != null ? oferta.getDocenteResponsavelId() : null);
        final String docenteNome = DocenteImpactoEnriquecimentoService.resolverNomeDocente(
                docenteSessaoId, perfisDocentesPorId, usuariosPorId);
        final String disciplinaCodigo = DocenteImpactoEnriquecimentoService.extrairCodigoDisciplina(disciplina, oferta);
        final String disciplinaNome = disciplina != null ? disciplina.getNome() : null;
        final String turmaNome = DocenteImpactoEnriquecimentoService.formatarNomeTurma(turma);
        final int qtdMatriculados = sessao.getOfertaDisciplinaId() != null
                ? estudantesPorOferta.getOrDefault(sessao.getOfertaDisciplinaId(), Set.of()).size()
                : 0;

        final boolean ehCancelada = sessao.getStatus() != null
                && STATUS_SESSAO_CANCELADOS.contains(sessao.getStatus());
        final String categoriaSessao = ehCancelada ? "AULA_CANCELADA" : "AULA";

        final DocenteImpactoEnriquecimentoService.ImpactoSessaoResultado impacto = ehCancelada
                ? DocenteImpactoEnriquecimentoService.ImpactoSessaoResultado.SEM_IMPACTO
                : DocenteImpactoEnriquecimentoService.avaliarImpactoSessao(
                        sessao,
                        curso,
                        faixasPorId,
                        eventosImpactoMesmoDia,
                        diasBaseDocente,
                        ofertasPorId,
                        disciplinasPorId,
                        perfisDocentesPorId,
                        usuariosPorId,
                        estudantesPorOferta,
                        estudantesPorCurso,
                        horariosRegularesPorOferta,
                        perfilDocenteId,
                        usuarioAutenticadoId,
                        ofertasDocenteIds
                );

        return new MinhaAgendaEventoDto(
                "sessao-" + sessao.getId(),
                formatarTituloDisciplina(disciplina),
                sessao.getDataAula(),
                "AULA",
                "CAMADA_2A",
                sessao.getStatus() != null ? sessao.getStatus().name() : null,
                cursoSigla,
                cursoSigla,
                curso != null ? curso.getNome() : null,
                faixa != null ? faixa.getCodigo() : null,
                ORIGEM_AULA,
                categoriaSessao,
                sessao.getOfertaDisciplinaId(),
                disciplinaNome,
                sessao.getComentarioDocente(),
                faixa != null ? faixa.getHoraInicio() : null,
                faixa != null ? faixa.getHoraFim() : null,
                null,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                Boolean.FALSE,
                null,
                Boolean.TRUE,
                docenteNome,
                disciplinaCodigo,
                disciplinaNome,
                turmaNome,
                DocenteImpactoEnriquecimentoService.ABRANGENCIA_DISCIPLINA,
                qtdMatriculados,
                Boolean.FALSE,
                impacto.aulaImpactada(),
                impacto.motivoImpacto()
        );
    }

    private List<EventoAcademico> deduplicarEventosDocente(final List<EventoAcademico> eventos) {
        if (eventos == null || eventos.isEmpty()) {
            return List.of();
        }
        final Map<String, EventoAcademico> unicos = new java.util.LinkedHashMap<>();
        final List<EventoAcademico> ordenados = eventos.stream()
                .sorted(Comparator
                        .comparing((EventoAcademico e) -> e.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO ? 0 : 1)
                        .thenComparing(EventoAcademico::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        for (final EventoAcademico evento : ordenados) {
            final String tituloNorm = evento.getTitulo() != null
                    ? evento.getTitulo().trim().toUpperCase(Locale.ROOT)
                    : "";
            final String chave = evento.getDataEvento()
                    + "|" + evento.getFaixaHorarioId()
                    + "|" + evento.getOfertaDisciplinaId()
                    + "|" + evento.getCursoId()
                    + "|" + tituloNorm;
            unicos.putIfAbsent(chave, evento);
        }
        return new ArrayList<>(unicos.values());
    }

    private List<MinhaAgendaEventoDto> ordenarEventos(final List<MinhaAgendaEventoDto> eventos) {
        return eventos.stream()
                .sorted(Comparator
                        .comparing(MinhaAgendaEventoDto::dataEvento, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(MinhaAgendaEventoDto::horaInicio, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(MinhaAgendaEventoDto::faixaHorarioCodigo, Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(MinhaAgendaEventoDto::camada, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(MinhaAgendaEventoDto::titulo, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private Usuario validarUsuarioAtivo(final Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        final Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o id: " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }

    private String normalizarCursoCodigo(final String cursoCodigo) {
        if (cursoCodigo == null || cursoCodigo.isBlank()) {
            return null;
        }
        final String limpo = cursoCodigo.trim().toUpperCase(Locale.ROOT);
        if (!PADRAO_CODIGO_CURSO.matcher(limpo).matches()) {
            throw new BusinessException("O parâmetro 'cursoCodigo' possui formato inválido.");
        }
        return limpo;
    }

    private boolean correspondeAoCodigoCurso(final Curso curso, final String cursoCodigoNormalizado) {
        if (curso == null || cursoCodigoNormalizado == null) {
            return false;
        }
        final boolean bateSigla = curso.getSigla() != null
                && cursoCodigoNormalizado.equalsIgnoreCase(curso.getSigla().trim());
        final boolean bateCodigo = curso.getCodigo() != null
                && cursoCodigoNormalizado.equalsIgnoreCase(curso.getCodigo().trim());
        return bateSigla || bateCodigo;
    }

    private String extrairCodigoPublicoCurso(final Curso curso) {
        if (curso == null) {
            return null;
        }
        if (curso.getSigla() != null && !curso.getSigla().isBlank()) {
            return curso.getSigla().trim().toUpperCase(Locale.ROOT);
        }
        return (curso.getCodigo() != null && !curso.getCodigo().isBlank())
                ? curso.getCodigo().trim().toUpperCase(Locale.ROOT)
                : null;
    }

    private boolean pertenceAoFiltroCursoEvento(final EventoAcademico evento, final Long cursoFiltradoId) {
        if (cursoFiltradoId == null) {
            return true;
        }
        if (evento.getCursoId() == null
                && (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS
                        || evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL)) {
            return true;
        }
        return cursoFiltradoId.equals(evento.getCursoId());
    }

    private String formatarTituloDisciplina(final Disciplina disciplina) {
        if (disciplina == null) {
            return "Sessão de Aula";
        }
        final String sigla = (disciplina.getSigla() != null) ? disciplina.getSigla().trim() : "";
        final String nome = (disciplina.getNome() != null) ? disciplina.getNome().trim() : "";
        if (!sigla.isEmpty() && !nome.isEmpty()) {
            return sigla + " · " + nome;
        }
        if (!nome.isEmpty()) {
            return nome;
        }
        return !sigla.isEmpty() ? sigla : "Sessão de Aula";
    }

    private String formatarIntervaloHora(final LocalTime inicio, final LocalTime fim) {
        if (inicio == null) {
            return null;
        }
        final String inicioFmt = String.format("%02d:%02d", inicio.getHour(), inicio.getMinute());
        if (fim == null) {
            return inicioFmt;
        }
        final String fimFmt = String.format("%02d:%02d", fim.getHour(), fim.getMinute());
        return inicioFmt + "–" + fimFmt;
    }

    private String formatarRotuloTipoDia(final TipoDiaCalendarioEnum tipoDia) {
        if (tipoDia == null) {
            return "Evento Institucional";
        }
        return switch (tipoDia) {
            case SABADO_LETIVO -> "Sábado Letivo";
            case FERIADO_NACIONAL -> "Feriado Nacional";
            case FERIADO_ESTADUAL -> "Feriado Estadual";
            case FERIADO_MUNICIPAL -> "Feriado Municipal";
            case PONTO_FACULTATIVO -> "Ponto Facultativo";
            case RECESSO_ACADEMICO -> "Recesso Acadêmico";
            case CONSELHO_CLASSE -> "Conselho de Classe";
            case EVENTO_INSTITUCIONAL -> "Evento Institucional";
            case LETIVO -> "Dia Letivo";
        };
    }
}
