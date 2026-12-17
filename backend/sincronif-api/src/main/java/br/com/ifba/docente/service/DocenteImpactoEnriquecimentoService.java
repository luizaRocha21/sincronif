package br.com.ifba.docente.service;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.dto.EventoAcademicoGetResponseDto;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.HorarioOferta;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.HorarioOfertaRepository;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.entity.SabadoReferencia;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.periodoletivo.repository.SabadoReferenciaRepository;
import br.com.ifba.sessaoaula.dto.SessaoAulaGetResponseDto;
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

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Serviço de enriquecimento de metadados reais (docente, disciplina, turma), abrangência de
 * impacto ({@code CAMPUS}, {@code CURSO}, {@code DISCIPLINA}) e avaliação em tempo real de
 * impacto sobre sessões de aula do docente (Painel do Dia, Minha Agenda e Mediação & Provas).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class DocenteImpactoEnriquecimentoService implements DocenteImpactoEnriquecimentoIService {

    public static final String ABRANGENCIA_CAMPUS = "CAMPUS";
    public static final String ABRANGENCIA_CURSO = "CURSO";
    public static final String ABRANGENCIA_DISCIPLINA = "DISCIPLINA";

    private static final long TOLERANCIA_INTERVALO_MINUTOS = 30L;

    private static final EnumSet<TipoEventoAcademicoEnum> TIPOS_AVALIATIVOS_IMPACTANTES = EnumSet.of(
            TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
            TipoEventoAcademicoEnum.ENTREGA_TRABALHO,
            TipoEventoAcademicoEnum.SEMINARIO,
            TipoEventoAcademicoEnum.DEFESA_TCC
    );

    private static final EnumSet<TipoDiaCalendarioEnum> TIPOS_DIA_BLOQUEADORES = EnumSet.of(
            TipoDiaCalendarioEnum.FERIADO_NACIONAL,
            TipoDiaCalendarioEnum.FERIADO_ESTADUAL,
            TipoDiaCalendarioEnum.FERIADO_MUNICIPAL,
            TipoDiaCalendarioEnum.PONTO_FACULTATIVO,
            TipoDiaCalendarioEnum.RECESSO_ACADEMICO,
            TipoDiaCalendarioEnum.EVENTO_INSTITUCIONAL
    );

    private static final EnumSet<TipoEventoAcademicoEnum> TIPOS_PROVA_OU_APRESENTACAO = EnumSet.of(
            TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
            TipoEventoAcademicoEnum.SEMINARIO,
            TipoEventoAcademicoEnum.DEFESA_TCC
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_INATIVOS_IMPACTO = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final HorarioOfertaRepository horarioOfertaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final TurmaBaseRepository turmaBaseRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MatriculaRepository matriculaRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final CursoRepository cursoRepository;

    @Override
    @Transactional(readOnly = true)
    public void enriquecerSessoesDto(
            List<SessaoAula> sessoes,
            List<SessaoAulaGetResponseDto> dtos,
            Long usuarioAutenticadoId) {
        if (sessoes == null || sessoes.isEmpty() || dtos == null || dtos.isEmpty()) {
            return;
        }

        LocalDate dataMin = sessoes.stream()
                .map(SessaoAula::getDataAula)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(null);
        LocalDate dataMax = sessoes.stream()
                .map(SessaoAula::getDataAula)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(null);

        List<EventoAcademico> eventosPeriodo = (dataMin != null && dataMax != null)
                ? eventoAcademicoRepository.findByDataEventoBetweenAndExcluidoEmIsNull(dataMin, dataMax).stream()
                        .filter(e -> e.getExcluidoEm() == null)
                        .filter(e -> e.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                        .toList()
                : List.of();

        List<DiaCalendarioBase> diasPeriodo = (dataMin != null && dataMax != null)
                ? diaCalendarioBaseRepository.findAll().stream()
                        .filter(d -> d.getDataReferencia() != null
                                && !d.getDataReferencia().isBefore(dataMin)
                                && !d.getDataReferencia().isAfter(dataMax))
                        .toList()
                : List.of();

        Map<Long, FaixaHorarioCampus> faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));

        Set<Long> ofertaIds = new HashSet<>();
        sessoes.stream().map(SessaoAula::getOfertaDisciplinaId).filter(Objects::nonNull).forEach(ofertaIds::add);
        eventosPeriodo.stream().map(EventoAcademico::getOfertaDisciplinaId).filter(Objects::nonNull).forEach(ofertaIds::add);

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

        Set<Long> turmaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getTurmaBaseId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, TurmaBase> turmasPorId = turmaIds.isEmpty()
                ? Map.of()
                : turmaBaseRepository.findAllById(turmaIds).stream()
                        .filter(t -> t.getId() != null)
                        .collect(Collectors.toMap(TurmaBase::getId, Function.identity(), (a, b) -> a));

        Set<Long> cursoIds = new HashSet<>();
        sessoes.stream().map(SessaoAula::getCursoId).filter(Objects::nonNull).forEach(cursoIds::add);
        ofertasPorId.values().stream().map(OfertaDisciplina::getCursoId).filter(Objects::nonNull).forEach(cursoIds::add);
        Map<Long, Curso> cursosPorId = cursoIds.isEmpty()
                ? Map.of()
                : cursoRepository.findAllById(cursoIds).stream()
                        .filter(c -> c.getId() != null)
                        .collect(Collectors.toMap(Curso::getId, Function.identity(), (a, b) -> a));

        Set<Long> perfilDocenteIds = new HashSet<>();
        sessoes.stream().map(SessaoAula::getDocenteEfetivoId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);
        ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteResponsavelId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);
        ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteApoioId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);

        Map<Long, PerfilDocente> perfisDocentesPorId = perfilDocenteIds.isEmpty()
                ? Map.of()
                : perfilDocenteRepository.findAllById(perfilDocenteIds).stream()
                        .filter(p -> p.getId() != null)
                        .collect(Collectors.toMap(PerfilDocente::getId, Function.identity(), (a, b) -> a));

        Set<Long> usuarioIds = new HashSet<>();
        perfisDocentesPorId.values().stream().map(PerfilDocente::getUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);
        eventosPeriodo.stream().map(EventoAcademico::getCriadoPorUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);

        Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(usuarioIds).stream()
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

        Map<Long, Set<Long>> estudantesPorOferta = mapearEstudantesPorOferta(ofertaIds);
        Map<Long, Set<Long>> estudantesPorCurso = mapearEstudantesAtivosPorCurso();
        Map<Long, List<HorarioOferta>> horariosRegularesPorOferta = mapearHorariosRegularesPorOferta(ofertaIds);

        PerfilDocente perfilDocenteLogado = usuarioAutenticadoId != null
                ? perfilDocenteRepository.findByUsuarioId(usuarioAutenticadoId)
                        .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                        .orElse(null)
                : null;
        Long perfilDocenteLogadoId = perfilDocenteLogado != null ? perfilDocenteLogado.getId() : null;
        Set<Long> minhasOfertasIds = perfilDocenteLogadoId != null
                ? ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteLogadoId).stream()
                        .map(OfertaDisciplina::getId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet())
                : Set.of();

        int limite = Math.min(sessoes.size(), dtos.size());
        for (int i = 0; i < limite; i++) {
            SessaoAula sessao = sessoes.get(i);
            SessaoAulaGetResponseDto dto = dtos.get(i);
            OfertaDisciplina oferta = sessao.getOfertaDisciplinaId() != null
                    ? ofertasPorId.get(sessao.getOfertaDisciplinaId())
                    : null;
            Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                    ? disciplinasPorId.get(oferta.getDisciplinaId())
                    : null;
            TurmaBase turma = (oferta != null && oferta.getTurmaBaseId() != null)
                    ? turmasPorId.get(oferta.getTurmaBaseId())
                    : null;
            Long docenteId = sessao.getDocenteEfetivoId() != null
                    ? sessao.getDocenteEfetivoId()
                    : (oferta != null ? oferta.getDocenteResponsavelId() : null);

            FaixaHorarioCampus faixa = sessao.getFaixaHorarioId() != null
                    ? faixasPorId.get(sessao.getFaixaHorarioId())
                    : null;

            dto.setFaixaHorarioCodigo(faixa != null ? faixa.getCodigo() : null);
            dto.setFaixaHorario(formatarFaixaHorarioCompleta(faixa));
            dto.setDocenteNome(resolverNomeDocente(docenteId, perfisDocentesPorId, usuariosPorId));
            dto.setDisciplinaCodigo(extrairCodigoDisciplina(disciplina, oferta));
            dto.setDisciplinaNome(disciplina != null ? disciplina.getNome() : null);
            dto.setTurmaNome(formatarNomeTurma(turma));
            dto.setAbrangenciaImpacto(ABRANGENCIA_DISCIPLINA);
            dto.setTodosAlunosImpactados(Boolean.FALSE);

            int qtdMatriculados = dto.getQtdAlunosTotal() != null
                    ? dto.getQtdAlunosTotal()
                    : estudantesPorOferta.getOrDefault(sessao.getOfertaDisciplinaId(), Set.of()).size();
            dto.setQtdAlunosImpactados(qtdMatriculados);

            ImpactoSessaoResultado impacto = avaliarImpactoSessao(
                    sessao,
                    cursosPorId.get(sessao.getCursoId()),
                    faixasPorId,
                    eventosPeriodo,
                    diasPeriodo,
                    ofertasPorId,
                    disciplinasPorId,
                    perfisDocentesPorId,
                    usuariosPorId,
                    estudantesPorOferta,
                    estudantesPorCurso,
                    horariosRegularesPorOferta,
                    perfilDocenteLogadoId,
                    usuarioAutenticadoId,
                    minhasOfertasIds
            );
            dto.setAulaImpactada(impacto.aulaImpactada());
            dto.setMotivoImpacto(impacto.motivoImpacto());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void enriquecerEventosDto(
            List<EventoAcademico> eventos,
            List<EventoAcademicoGetResponseDto> dtos,
            Long usuarioAutenticadoId,
            Set<Long> ofertasDocenteIds) {
        if (eventos == null || eventos.isEmpty() || dtos == null || dtos.isEmpty()) {
            return;
        }

        Set<Long> ofertaIds = eventos.stream()
                .map(EventoAcademico::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ofertasDocenteIds != null) {
            ofertaIds.addAll(ofertasDocenteIds);
        }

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

        Set<Long> turmaIds = new HashSet<>();
        eventos.stream().map(EventoAcademico::getTurmaBaseId).filter(Objects::nonNull).forEach(turmaIds::add);
        ofertasPorId.values().stream().map(OfertaDisciplina::getTurmaBaseId).filter(Objects::nonNull).forEach(turmaIds::add);
        Map<Long, TurmaBase> turmasPorId = turmaIds.isEmpty()
                ? Map.of()
                : turmaBaseRepository.findAllById(turmaIds).stream()
                        .filter(t -> t.getId() != null)
                        .collect(Collectors.toMap(TurmaBase::getId, Function.identity(), (a, b) -> a));

        Set<Long> perfilDocenteIds = new HashSet<>();
        ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteResponsavelId).filter(Objects::nonNull).forEach(perfilDocenteIds::add);
        Map<Long, PerfilDocente> perfisDocentesPorId = perfilDocenteIds.isEmpty()
                ? Map.of()
                : perfilDocenteRepository.findAllById(perfilDocenteIds).stream()
                        .filter(p -> p.getId() != null)
                        .collect(Collectors.toMap(PerfilDocente::getId, Function.identity(), (a, b) -> a));

        Set<Long> usuarioIds = new HashSet<>();
        perfisDocentesPorId.values().stream().map(PerfilDocente::getUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);
        eventos.stream().map(EventoAcademico::getCriadoPorUsuarioId).filter(Objects::nonNull).forEach(usuarioIds::add);
        Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(usuarioIds).stream()
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

        List<PerfilEstudante> estudantesAtivos = perfilEstudanteRepository.findAll().stream()
                .filter(p -> p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                .toList();
        int totalEstudantesCampus = estudantesAtivos.size();
        Set<Long> estudantesAtivosIds = new HashSet<>();
        Map<Long, Set<Long>> estudantesPorCurso = new HashMap<>();
        Map<Long, Set<Long>> estudantesPorTurma = new HashMap<>();
        for (PerfilEstudante est : estudantesAtivos) {
            estudantesAtivosIds.add(est.getId());
            if (est.getCursoId() != null) {
                estudantesPorCurso.computeIfAbsent(est.getCursoId(), k -> new HashSet<>()).add(est.getId());
            }
            if (est.getTurmaBaseId() != null) {
                estudantesPorTurma.computeIfAbsent(est.getTurmaBaseId(), k -> new HashSet<>()).add(est.getId());
            }
        }
        Map<Long, Set<Long>> estudantesPorOferta = mapearEstudantesPorOferta(ofertaIds);
        Set<Long> estudantesMinhasOfertas = new HashSet<>();
        if (ofertasDocenteIds != null) {
            for (Long minhaOfertaId : ofertasDocenteIds) {
                estudantesMinhasOfertas.addAll(estudantesPorOferta.getOrDefault(minhaOfertaId, Set.of()));
            }
        }

        PerfilDocente perfilDocenteLogado = usuarioAutenticadoId != null
                ? perfilDocenteRepository.findByUsuarioId(usuarioAutenticadoId)
                        .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                        .orElse(null)
                : null;
        Long perfilDocenteLogadoId = perfilDocenteLogado != null ? perfilDocenteLogado.getId() : null;
        Set<Long> minhasOfertasEfetivas = (ofertasDocenteIds != null && !ofertasDocenteIds.isEmpty())
                ? ofertasDocenteIds
                : (perfilDocenteLogadoId != null
                        ? ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteLogadoId).stream()
                                .map(OfertaDisciplina::getId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet())
                        : Set.of());
        boolean contextoDocente = perfilDocenteLogadoId != null || !minhasOfertasEfetivas.isEmpty();

        Map<Long, FaixaHorarioCampus> faixasPorId = Map.of();
        Map<LocalDate, List<SessaoAula>> sessoesDocentePorData = Map.of();
        Map<Long, List<HorarioOferta>> horariosRegularesPorOferta = Map.of();
        Map<LocalDate, DiaSemanaEnum> sabadosDiaRefPorData = Map.of();

        if (contextoDocente) {
            if (!minhasOfertasEfetivas.isEmpty()) {
                final Map<Long, Set<Long>> estudantesPorOfertaAtual = estudantesPorOferta;
                Set<Long> faltantes = minhasOfertasEfetivas.stream()
                        .filter(id -> !estudantesPorOfertaAtual.containsKey(id))
                        .collect(Collectors.toSet());
                if (!faltantes.isEmpty()) {
                    estudantesPorOferta = new HashMap<>(estudantesPorOferta);
                    estudantesPorOferta.putAll(mapearEstudantesPorOferta(faltantes));
                }
            }
            faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                    .filter(f -> f.getId() != null)
                    .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));

            LocalDate dataMin = eventos.stream()
                    .map(EventoAcademico::getDataEvento)
                    .filter(Objects::nonNull)
                    .min(LocalDate::compareTo)
                    .orElse(null);
            LocalDate dataMax = eventos.stream()
                    .map(EventoAcademico::getDataEvento)
                    .filter(Objects::nonNull)
                    .max(LocalDate::compareTo)
                    .orElse(null);

            if (dataMin != null && dataMax != null && sessaoAulaRepository != null) {
                Map<Long, SessaoAula> sessoesUnicas = new HashMap<>();
                if (perfilDocenteLogadoId != null) {
                    List<SessaoAula> porDocente = sessaoAulaRepository
                            .findByDocenteEfetivoIdAndDataAulaBetweenAndExcluidoEmIsNull(
                                    perfilDocenteLogadoId, dataMin, dataMax);
                    if (porDocente != null) {
                        for (SessaoAula s : porDocente) {
                            if (s != null && s.getId() != null) {
                                sessoesUnicas.put(s.getId(), s);
                            }
                        }
                    }
                }
                if (!minhasOfertasEfetivas.isEmpty()) {
                    List<SessaoAula> porOfertas = sessaoAulaRepository
                            .findByOfertaDisciplinaIdInAndDataAulaBetweenAndExcluidoEmIsNull(
                                    minhasOfertasEfetivas, dataMin, dataMax);
                    if (porOfertas != null) {
                        for (SessaoAula s : porOfertas) {
                            if (s != null && s.getId() != null) {
                                sessoesUnicas.put(s.getId(), s);
                            }
                        }
                    }
                }
                Map<LocalDate, List<SessaoAula>> agrupadas = new HashMap<>();
                for (SessaoAula s : sessoesUnicas.values()) {
                    if (s.getDataAula() != null) {
                        agrupadas.computeIfAbsent(s.getDataAula(), k -> new ArrayList<>()).add(s);
                    }
                }
                sessoesDocentePorData = agrupadas;
            }

            if (!minhasOfertasEfetivas.isEmpty()) {
                horariosRegularesPorOferta = mapearHorariosRegularesPorOferta(minhasOfertasEfetivas);
            }
            if (sabadoReferenciaRepository != null) {
                sabadosDiaRefPorData = mapearSabadosPorData(sabadoReferenciaRepository.findAll());
            }
        }

        int limite = Math.min(eventos.size(), dtos.size());
        for (int i = 0; i < limite; i++) {
            EventoAcademico evento = eventos.get(i);
            EventoAcademicoGetResponseDto dto = dtos.get(i);
            OfertaDisciplina oferta = evento.getOfertaDisciplinaId() != null
                    ? ofertasPorId.get(evento.getOfertaDisciplinaId())
                    : null;
            Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                    ? disciplinasPorId.get(oferta.getDisciplinaId())
                    : null;
            Long turmaEfetivaId = evento.getTurmaBaseId() != null
                    ? evento.getTurmaBaseId()
                    : (oferta != null ? oferta.getTurmaBaseId() : null);
            TurmaBase turma = turmaEfetivaId != null ? turmasPorId.get(turmaEfetivaId) : null;

            String docenteNome = resolverNomeDocenteEvento(evento, oferta, perfisDocentesPorId, usuariosPorId);
            String abrangencia = classificarAbrangencia(evento);
            boolean todosCampus = ABRANGENCIA_CAMPUS.equals(abrangencia);
            int qtdImpactados = contextoDocente
                    ? calcularQtdAlunosImpactadosParaDocente(
                            evento,
                            perfilDocenteLogadoId,
                            minhasOfertasEfetivas,
                            evento.getDataEvento() != null
                                    ? sessoesDocentePorData.getOrDefault(evento.getDataEvento(), List.of())
                                    : List.of(),
                            horariosRegularesPorOferta,
                            faixasPorId,
                            estudantesPorOferta,
                            estudantesPorTurma,
                            estudantesPorCurso,
                            estudantesAtivosIds,
                            resolverDiaSemanaEfetivoData(evento.getDataEvento(), sabadosDiaRefPorData)
                    )
                    : calcularQtdAlunosImpactadosEvento(
                            evento,
                            abrangencia,
                            Boolean.TRUE.equals(dto.getEhMinhaDisciplina()),
                            totalEstudantesCampus,
                            estudantesPorCurso,
                            estudantesPorOferta,
                            estudantesMinhasOfertas
                    );

            dto.setDocenteNome(docenteNome);
            dto.setDisciplinaCodigo(extrairCodigoDisciplina(disciplina, oferta));
            dto.setDisciplinaNome(disciplina != null ? disciplina.getNome() : null);
            dto.setTurmaNome(formatarNomeTurma(turma));
            dto.setAbrangenciaImpacto(abrangencia);
            dto.setTodosAlunosImpactados(todosCampus);
            dto.setQtdAlunosImpactados(qtdImpactados);
        }
    }

    private Map<Long, Set<Long>> mapearEstudantesPorOferta(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Set<Long>> mapa = new HashMap<>();
        for (Matricula matricula : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                ofertaIds, StatusMatriculaEnum.CURSANDO)) {
            if (matricula.getOfertaDisciplinaId() != null && matricula.getPerfilEstudanteId() != null) {
                mapa.computeIfAbsent(matricula.getOfertaDisciplinaId(), k -> new HashSet<>())
                        .add(matricula.getPerfilEstudanteId());
            }
        }
        return mapa;
    }

    private Map<Long, Set<Long>> mapearEstudantesAtivosPorCurso() {
        Map<Long, Set<Long>> mapa = new HashMap<>();
        for (PerfilEstudante est : perfilEstudanteRepository.findAll()) {
            if (est.getId() != null && Boolean.TRUE.equals(est.getAtivo()) && est.getCursoId() != null) {
                mapa.computeIfAbsent(est.getCursoId(), k -> new HashSet<>()).add(est.getId());
            }
        }
        return mapa;
    }

    private Map<Long, List<HorarioOferta>> mapearHorariosRegularesPorOferta(Collection<Long> ofertaIds) {
        if (horarioOfertaRepository == null || ofertaIds == null || ofertaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return agruparHorariosPorOferta(horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(ofertaIds));
    }

    public static Map<Long, List<HorarioOferta>> agruparHorariosPorOferta(Collection<HorarioOferta> horarios) {
        if (horarios == null || horarios.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, List<HorarioOferta>> mapa = new HashMap<>();
        for (HorarioOferta horario : horarios) {
            if (horario != null
                    && horario.getOfertaDisciplinaId() != null
                    && !Boolean.FALSE.equals(horario.getAtivo())) {
                mapa.computeIfAbsent(horario.getOfertaDisciplinaId(), k -> new ArrayList<>()).add(horario);
            }
        }
        return mapa;
    }

    // ==================== Métodos utilitários puros (reutilizáveis) ====================

    public static String classificarAbrangencia(EventoAcademico evento) {
        if (evento == null) {
            return null;
        }
        if (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS || evento.getCursoId() == null) {
            return ABRANGENCIA_CAMPUS;
        }
        if (evento.getOfertaDisciplinaId() != null) {
            return ABRANGENCIA_DISCIPLINA;
        }
        return ABRANGENCIA_CURSO;
    }

    public static int calcularQtdAlunosImpactadosEvento(
            EventoAcademico evento,
            String abrangencia,
            boolean ehMinhaDisciplina,
            int totalEstudantesCampus,
            Map<Long, Set<Long>> estudantesPorCurso,
            Map<Long, Set<Long>> estudantesPorOferta,
            Set<Long> estudantesMinhasOfertas) {
        if (evento == null) {
            return 0;
        }
        if (ABRANGENCIA_CAMPUS.equals(abrangencia)) {
            return totalEstudantesCampus;
        }
        if (ABRANGENCIA_CURSO.equals(abrangencia)) {
            return estudantesPorCurso.getOrDefault(evento.getCursoId(), Set.of()).size();
        }
        Set<Long> estudantesEvento = evento.getOfertaDisciplinaId() != null
                ? estudantesPorOferta.getOrDefault(evento.getOfertaDisciplinaId(), Set.of())
                : Set.of();
        if (!ehMinhaDisciplina && estudantesMinhasOfertas != null && !estudantesMinhasOfertas.isEmpty()) {
            int emComum = contarIntersecao(estudantesEvento, estudantesMinhasOfertas);
            return emComum > 0 ? emComum : estudantesEvento.size();
        }
        return estudantesEvento.size();
    }

    /**
     * Regra única canônica (compartilhada entre o card do calendário e o modal "Estudantes Impactados")
     * para determinar quais ofertas/sessões do docente autenticado são atingidas por um evento:
     * <ul>
     *     <li>(a) Se {@code evento.ofertaDisciplinaId} pertence às ofertas ativas do próprio docente,
     *         mantém a própria oferta (sem descartá-la) com {@code mesmoHorarioEvento = true}.</li>
     *     <li>(b) Caso contrário (evento de outro docente, de curso ou do campus), exige sobreposição
     *         real de horário {@code [horaInicio, horaFim]} com sessão/horário do docente na data ou
     *         extensão explícita de prova ({@code impactaOutrosHorarios == true} ou
     *         {@code minutosExtensaoProva > 0}) na faixa imediatamente anterior.</li>
     * </ul>
     */
    public static List<VinculoImpactoDocente> resolverVinculosDocenteImpactadosPorEvento(
            EventoAcademico evento,
            Long perfilDocenteId,
            Set<Long> ofertasAtivasDocenteIds,
            List<SessaoAula> todasSessoesDocenteNoDia,
            Map<Long, List<HorarioOferta>> horariosRegularesPorOferta,
            Map<Long, FaixaHorarioCampus> faixasPorId,
            DiaSemanaEnum diaSemanaEfetivoEvento) {
        if (evento == null) {
            return List.of();
        }
        Set<Long> minhasOfertas = ofertasAtivasDocenteIds != null ? ofertasAtivasDocenteIds : Set.of();
        FaixaHorarioCampus faixaEvento = (evento.getFaixaHorarioId() != null && faixasPorId != null)
                ? faixasPorId.get(evento.getFaixaHorarioId())
                : null;

        // Regra (a): Evento pertence a uma oferta ativa do PRÓPRIO docente logado
        if (evento.getOfertaDisciplinaId() != null && minhasOfertas.contains(evento.getOfertaDisciplinaId())) {
            Long ofertaEventoId = evento.getOfertaDisciplinaId();
            SessaoAula sessaoCorrespondente = null;
            if (todasSessoesDocenteNoDia != null && evento.getDataEvento() != null) {
                for (SessaoAula sessao : todasSessoesDocenteNoDia) {
                    if (sessao == null || sessao.getExcluidoEm() != null) {
                        continue;
                    }
                    if (!evento.getDataEvento().equals(sessao.getDataAula())) {
                        continue;
                    }
                    if (!ofertaEventoId.equals(sessao.getOfertaDisciplinaId())) {
                        continue;
                    }
                    if (sessao.getStatus() != null && STATUS_SESSAO_INATIVOS_IMPACTO.contains(sessao.getStatus())) {
                        continue;
                    }
                    if (evento.getFaixaHorarioId() != null
                            && evento.getFaixaHorarioId().equals(sessao.getFaixaHorarioId())) {
                        sessaoCorrespondente = sessao;
                        break;
                    }
                    if (sessaoCorrespondente == null) {
                        sessaoCorrespondente = sessao;
                    }
                }
            }
            String faixaCodigo = faixaEvento != null
                    ? faixaEvento.getCodigo()
                    : (sessaoCorrespondente != null
                            && sessaoCorrespondente.getFaixaHorarioId() != null
                            && faixasPorId != null
                            && faixasPorId.get(sessaoCorrespondente.getFaixaHorarioId()) != null
                            ? faixasPorId.get(sessaoCorrespondente.getFaixaHorarioId()).getCodigo()
                            : null);
            return List.of(new VinculoImpactoDocente(
                    ofertaEventoId,
                    sessaoCorrespondente != null ? sessaoCorrespondente.getId() : null,
                    faixaCodigo,
                    true
            ));
        }

        // Regra (b): Evento de outro docente ou evento de curso/campus -> exige sobreposição real de horário
        if (evento.getDataEvento() == null || evento.getFaixaHorarioId() == null) {
            return List.of();
        }

        Set<Long> ofertasComSessaoMaterializadaNoDia = new HashSet<>();
        List<SessaoAula> sessoesAtivasDocenteNoDia = new ArrayList<>();
        Set<Long> sessoesIdsVistas = new HashSet<>();

        if (todasSessoesDocenteNoDia != null) {
            for (SessaoAula sessao : todasSessoesDocenteNoDia) {
                if (sessao == null || sessao.getExcluidoEm() != null) {
                    continue;
                }
                if (!evento.getDataEvento().equals(sessao.getDataAula())) {
                    continue;
                }
                boolean pertenceAoDocente = (perfilDocenteId != null
                        && perfilDocenteId.equals(sessao.getDocenteEfetivoId()))
                        || (sessao.getOfertaDisciplinaId() != null
                        && minhasOfertas.contains(sessao.getOfertaDisciplinaId()));
                if (!pertenceAoDocente) {
                    continue;
                }
                if (sessao.getId() != null && !sessoesIdsVistas.add(sessao.getId())) {
                    continue;
                }
                if (sessao.getOfertaDisciplinaId() != null) {
                    ofertasComSessaoMaterializadaNoDia.add(sessao.getOfertaDisciplinaId());
                }
                if (sessao.getStatus() == null || !STATUS_SESSAO_INATIVOS_IMPACTO.contains(sessao.getStatus())) {
                    sessoesAtivasDocenteNoDia.add(sessao);
                }
            }
        }

        List<VinculoImpactoDocente> vinculos = new ArrayList<>();
        for (SessaoAula sessao : sessoesAtivasDocenteNoDia) {
            FaixaHorarioCampus faixaSessao = (sessao.getFaixaHorarioId() != null && faixasPorId != null)
                    ? faixasPorId.get(sessao.getFaixaHorarioId())
                    : null;
            boolean sobrepoeHorario = horariosSobrepoem(
                    evento.getFaixaHorarioId(), faixaEvento,
                    sessao.getFaixaHorarioId(), faixaSessao
            );
            boolean impactadoPorExtensaoAnterior = !sobrepoeHorario
                    && eventoEstendeSobreFaixaPosterior(evento, faixaEvento, faixaSessao);

            if (sobrepoeHorario || impactadoPorExtensaoAnterior) {
                vinculos.add(new VinculoImpactoDocente(
                        sessao.getOfertaDisciplinaId(),
                        sessao.getId(),
                        faixaSessao != null ? faixaSessao.getCodigo() : null,
                        true
                ));
            }
        }

        // Para ofertas ativas do docente sem sessão materializada nessa data, avalia horários regulares sobrepostos
        if (diaSemanaEfetivoEvento != null && horariosRegularesPorOferta != null && !minhasOfertas.isEmpty()) {
            for (Long ofertaId : minhasOfertas) {
                if (ofertaId == null || ofertasComSessaoMaterializadaNoDia.contains(ofertaId)) {
                    continue;
                }
                List<HorarioOferta> horariosOferta = horariosRegularesPorOferta.getOrDefault(ofertaId, List.of());
                for (HorarioOferta horario : horariosOferta) {
                    if (horario == null || Boolean.FALSE.equals(horario.getAtivo())
                            || horario.getDiaSemana() != diaSemanaEfetivoEvento) {
                        continue;
                    }
                    FaixaHorarioCampus faixaHorario = (horario.getFaixaHorarioId() != null && faixasPorId != null)
                            ? faixasPorId.get(horario.getFaixaHorarioId())
                            : null;
                    boolean sobrepoeHorario = horariosSobrepoem(
                            evento.getFaixaHorarioId(), faixaEvento,
                            horario.getFaixaHorarioId(), faixaHorario
                    );
                    boolean impactadoPorExtensaoAnterior = !sobrepoeHorario
                            && eventoEstendeSobreFaixaPosterior(evento, faixaEvento, faixaHorario);

                    if (sobrepoeHorario || impactadoPorExtensaoAnterior) {
                        vinculos.add(new VinculoImpactoDocente(
                                ofertaId,
                                null,
                                faixaHorario != null ? faixaHorario.getCodigo() : null,
                                true
                        ));
                    }
                }
            }
        }

        return vinculos;
    }

    /**
     * Resolve a lista determinística e deduplicada de vínculos (estudante, oferta, sessão) impactados
     * por um evento para o docente autenticado, reutilizando exatamente a mesma regra tanto no card
     * do calendário quanto no modal RF14.
     */
    public static List<EstudanteVinculoImpactoDocente> calcularEstudantesImpactadosPorEventoParaDocente(
            EventoAcademico evento,
            List<VinculoImpactoDocente> vinculosDocente,
            Set<Long> ofertasAtivasDocenteIds,
            Set<Long> estudantesDoEvento,
            Map<Long, Set<Long>> estudantesPorOfertaDocente,
            Set<Long> estudantesAtivosIds) {
        if (evento == null || vinculosDocente == null || vinculosDocente.isEmpty()
                || estudantesPorOfertaDocente == null) {
            return List.of();
        }

        boolean eventoDaPropriaOferta = evento.getOfertaDisciplinaId() != null
                && ofertasAtivasDocenteIds != null
                && ofertasAtivasDocenteIds.contains(evento.getOfertaDisciplinaId());
        boolean todosAlunosCampus = ABRANGENCIA_CAMPUS.equals(classificarAbrangencia(evento));
        boolean exigirIntersecaoEvento = !eventoDaPropriaOferta && !todosAlunosCampus;

        if (exigirIntersecaoEvento && (estudantesDoEvento == null || estudantesDoEvento.isEmpty())) {
            return List.of();
        }

        boolean filtrarAtivos = estudantesAtivosIds != null && !estudantesAtivosIds.isEmpty();
        List<EstudanteVinculoImpactoDocente> resultado = new ArrayList<>();
        Set<String> chavesUnicas = new HashSet<>();

        for (VinculoImpactoDocente vinculo : vinculosDocente) {
            if (vinculo == null || vinculo.ofertaDisciplinaId() == null) {
                continue;
            }
            Set<Long> inscritos = estudantesPorOfertaDocente.getOrDefault(vinculo.ofertaDisciplinaId(), Set.of());
            for (Long estudanteId : inscritos) {
                if (estudanteId == null) {
                    continue;
                }
                if (exigirIntersecaoEvento && !estudantesDoEvento.contains(estudanteId)) {
                    continue;
                }
                if (filtrarAtivos && !estudantesAtivosIds.contains(estudanteId)) {
                    continue;
                }
                String chave = estudanteId + "-" + vinculo.ofertaDisciplinaId() + "-" + vinculo.sessaoAulaId();
                if (!chavesUnicas.add(chave)) {
                    continue;
                }
                resultado.add(new EstudanteVinculoImpactoDocente(
                        estudanteId,
                        vinculo.ofertaDisciplinaId(),
                        vinculo.sessaoAulaId(),
                        vinculo.faixaHorarioCodigo(),
                        vinculo.mesmoHorarioEvento()
                ));
            }
        }

        return resultado;
    }

    /**
     * Calcula a quantidade exata de estudantes impactados de um evento na perspectiva do docente,
     * utilizando a mesma regra unificada do endpoint do modal "Estudantes Impactados".
     */
    public static int calcularQtdAlunosImpactadosParaDocente(
            EventoAcademico evento,
            Long perfilDocenteId,
            Set<Long> ofertasAtivasDocenteIds,
            List<SessaoAula> todasSessoesDocenteNoDia,
            Map<Long, List<HorarioOferta>> horariosRegularesPorOferta,
            Map<Long, FaixaHorarioCampus> faixasPorId,
            Map<Long, Set<Long>> estudantesPorOferta,
            Map<Long, Set<Long>> estudantesPorTurma,
            Map<Long, Set<Long>> estudantesPorCurso,
            Set<Long> estudantesAtivosIds,
            DiaSemanaEnum diaSemanaEfetivoEvento) {
        List<VinculoImpactoDocente> vinculos = resolverVinculosDocenteImpactadosPorEvento(
                evento,
                perfilDocenteId,
                ofertasAtivasDocenteIds,
                todasSessoesDocenteNoDia,
                horariosRegularesPorOferta,
                faixasPorId,
                diaSemanaEfetivoEvento
        );
        if (vinculos.isEmpty()) {
            return 0;
        }
        Set<Long> estudantesEvento = resolverEstudantesDoEvento(
                evento, estudantesPorOferta, estudantesPorTurma, estudantesPorCurso);
        return calcularEstudantesImpactadosPorEventoParaDocente(
                evento,
                vinculos,
                ofertasAtivasDocenteIds,
                estudantesEvento,
                estudantesPorOferta,
                estudantesAtivosIds
        ).size();
    }

    public static boolean eventoEstendeSobreFaixaPosterior(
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
        if (!ehTipoProvaOuAvaliacao(evento)) {
            return false;
        }
        return ehFaixaImediatamenteAnterior(faixaEvento, faixaPosterior);
    }

    public static Map<LocalDate, DiaSemanaEnum> mapearSabadosPorData(Collection<SabadoReferencia> sabados) {
        if (sabados == null || sabados.isEmpty()) {
            return Map.of();
        }
        Map<LocalDate, DiaSemanaEnum> mapa = new HashMap<>();
        for (SabadoReferencia s : sabados) {
            if (s != null && s.getDataSabado() != null && s.getDiaSemanaReferencia() != null) {
                mapa.putIfAbsent(s.getDataSabado(), s.getDiaSemanaReferencia());
            }
        }
        return mapa;
    }

    public static DiaSemanaEnum resolverDiaSemanaEfetivoData(
            LocalDate data, Map<LocalDate, DiaSemanaEnum> sabadosDiaRefPorData) {
        if (data == null) {
            return null;
        }
        DiaSemanaEnum diaSemana = converterDiaSemana(data.getDayOfWeek());
        if (diaSemana == DiaSemanaEnum.SABADO && sabadosDiaRefPorData != null) {
            return sabadosDiaRefPorData.getOrDefault(data, DiaSemanaEnum.SABADO);
        }
        return diaSemana;
    }

    public static ImpactoSessaoResultado avaliarImpactoSessao(
            SessaoAula sessao,
            Curso cursoSessao,
            Map<Long, FaixaHorarioCampus> faixasPorId,
            List<EventoAcademico> eventosAtivos,
            List<DiaCalendarioBase> diasCalendarioBase,
            Map<Long, OfertaDisciplina> ofertasPorId,
            Map<Long, Disciplina> disciplinasPorId,
            Map<Long, PerfilDocente> perfisDocentesPorId,
            Map<Long, Usuario> usuariosPorId,
            Map<Long, Set<Long>> estudantesPorOferta,
            Map<Long, Set<Long>> estudantesPorCurso,
            Long perfilDocenteLogadoId,
            Long usuarioLogadoId,
            Set<Long> minhasOfertasIds) {
        return avaliarImpactoSessao(
                sessao,
                cursoSessao,
                faixasPorId,
                eventosAtivos,
                diasCalendarioBase,
                ofertasPorId,
                disciplinasPorId,
                perfisDocentesPorId,
                usuariosPorId,
                estudantesPorOferta,
                estudantesPorCurso,
                Map.of(),
                perfilDocenteLogadoId,
                usuarioLogadoId,
                minhasOfertasIds
        );
    }

    /**
     * Avalia se uma sessão de aula do docente possui impacto real coerente com a grade do SUAP,
     * considerando exclusivamente os 3 cenários reais:
     * <ol>
     *     <li>(a) Evento geral do campus ou do curso/DA (sem ofertaDisciplinaId) coincidindo com o horário ou dia institucional bloqueador.</li>
     *     <li>(b) Prova, apresentação ou avaliação de outro docente com extensão explícita na faixa imediatamente anterior com alunos em comum.</li>
     *     <li>(c) Prova ou apresentação remarcada/extra de outro docente na mesma faixa horária, fora da grade regular daquela disciplina, com alunos em comum.</li>
     * </ol>
     */
    public static ImpactoSessaoResultado avaliarImpactoSessao(
            SessaoAula sessao,
            Curso cursoSessao,
            Map<Long, FaixaHorarioCampus> faixasPorId,
            List<EventoAcademico> eventosAtivos,
            List<DiaCalendarioBase> diasCalendarioBase,
            Map<Long, OfertaDisciplina> ofertasPorId,
            Map<Long, Disciplina> disciplinasPorId,
            Map<Long, PerfilDocente> perfisDocentesPorId,
            Map<Long, Usuario> usuariosPorId,
            Map<Long, Set<Long>> estudantesPorOferta,
            Map<Long, Set<Long>> estudantesPorCurso,
            Map<Long, List<HorarioOferta>> horariosRegularesPorOferta,
            Long perfilDocenteLogadoId,
            Long usuarioLogadoId,
            Set<Long> minhasOfertasIds) {
        if (sessao == null || sessao.getDataAula() == null) {
            return ImpactoSessaoResultado.SEM_IMPACTO;
        }
        if (sessao.getStatus() != null && STATUS_SESSAO_INATIVOS_IMPACTO.contains(sessao.getStatus())) {
            return ImpactoSessaoResultado.SEM_IMPACTO;
        }

        LocalDate dataAula = sessao.getDataAula();
        FaixaHorarioCampus faixaSessao = sessao.getFaixaHorarioId() != null
                ? faixasPorId.get(sessao.getFaixaHorarioId())
                : null;
        Long modalidadeCurso = cursoSessao != null ? cursoSessao.getModalidadeId() : null;

        // Cenário (a1): Dia institucional / feriado / recesso que impede a aula
        if (diasCalendarioBase != null) {
            for (DiaCalendarioBase dia : diasCalendarioBase) {
                if (!dataAula.equals(dia.getDataReferencia())) {
                    continue;
                }
                if (modalidadeCurso != null && dia.getModalidadeId() != null
                        && !modalidadeCurso.equals(dia.getModalidadeId())) {
                    continue;
                }
                boolean bloqueiaAula = Boolean.FALSE.equals(dia.getEhDiaLetivo())
                        || (dia.getTipoDia() != null && TIPOS_DIA_BLOQUEADORES.contains(dia.getTipoDia()));
                if (bloqueiaAula) {
                    String tituloDia = (dia.getTitulo() != null && !dia.getTitulo().isBlank())
                            ? dia.getTitulo().trim()
                            : formatarRotuloTipoDia(dia.getTipoDia());
                    return new ImpactoSessaoResultado(
                            true,
                            "Evento do campus/curso no horário: " + tituloDia
                    );
                }
            }
        }

        // Cenário (a2): Evento geral do campus ou do curso/DA (abrangenciaImpacto == CAMPUS ou sem ofertaDisciplinaId)
        if (eventosAtivos != null) {
            for (EventoAcademico evento : eventosAtivos) {
                if (!dataAula.equals(evento.getDataEvento())) {
                    continue;
                }
                if (evento.getStatus() == StatusEventoAcademicoEnum.CANCELADO) {
                    continue;
                }
                String abrangencia = classificarAbrangencia(evento);
                boolean ehCampus = ABRANGENCIA_CAMPUS.equals(abrangencia);
                boolean ehCursoOuDaSemOferta = evento.getOfertaDisciplinaId() == null
                        && evento.getTipoEvento() != TipoEventoAcademicoEnum.REUNIAO_COLEGIADO
                        && (evento.getCursoId() == null || evento.getCursoId().equals(sessao.getCursoId()));

                if (!ehCampus && !ehCursoOuDaSemOferta) {
                    continue;
                }

                FaixaHorarioCampus faixaEvento = evento.getFaixaHorarioId() != null
                        ? faixasPorId.get(evento.getFaixaHorarioId())
                        : null;
                boolean coincideHorario = horariosSobrepoem(
                        evento.getFaixaHorarioId(),
                        faixaEvento,
                        sessao.getFaixaHorarioId(),
                        faixaSessao
                );

                if (coincideHorario) {
                    String titulo = (evento.getTitulo() != null && !evento.getTitulo().isBlank())
                            ? evento.getTitulo().trim()
                            : "Evento do Campus";
                    return new ImpactoSessaoResultado(
                            true,
                            "Evento do campus/curso no horário: " + titulo
                    );
                }
            }

            // Cenários (b) e (c): Somente eventos de OUTRO docente com alunos em comum
            Set<Long> estudantesDaSessao = sessao.getOfertaDisciplinaId() != null
                    ? estudantesPorOferta.getOrDefault(sessao.getOfertaDisciplinaId(), Set.of())
                    : Set.of();

            if (!estudantesDaSessao.isEmpty()) {
                ImpactoSessaoResultado impactoExtensaoAnterior = null;

                for (EventoAcademico evento : eventosAtivos) {
                    if (!dataAula.equals(evento.getDataEvento())) {
                        continue;
                    }
                    if (evento.getStatus() == StatusEventoAcademicoEnum.CANCELADO) {
                        continue;
                    }
                    if (evento.getOfertaDisciplinaId() == null) {
                        continue;
                    }
                    if (pertenceAoMesmoDocenteOuOferta(
                            evento, sessao, ofertasPorId, perfilDocenteLogadoId, usuarioLogadoId, minhasOfertasIds)) {
                        continue;
                    }

                    if (evento.getFaixaHorarioId() == null || sessao.getFaixaHorarioId() == null) {
                        continue;
                    }
                    FaixaHorarioCampus faixaEvento = faixasPorId.get(evento.getFaixaHorarioId());

                    boolean mesmoHorario = horariosSobrepoem(
                            evento.getFaixaHorarioId(),
                            faixaEvento,
                            sessao.getFaixaHorarioId(),
                            faixaSessao
                    );
                    boolean temExtensaoExplicita = Boolean.TRUE.equals(evento.getImpactaOutrosHorarios())
                            || (evento.getMinutosExtensaoProva() != null && evento.getMinutosExtensaoProva() > 0);
                    boolean faixaImediatamenteAnterior = !mesmoHorario
                            && faixaEvento != null
                            && faixaSessao != null
                            && ehFaixaImediatamenteAnterior(faixaEvento, faixaSessao);

                    // Cenário (c): Prova ou apresentação remarcada/extra de OUTRO docente no mesmo horário, fora da grade regular daquela disciplina
                    boolean qualificaCenarioC = mesmoHorario
                            && ehProvaOuApresentacao(evento)
                            && ehForaDaGradeRegularOuRemarcado(evento, faixaEvento, horariosRegularesPorOferta, faixasPorId);

                    // Cenário (b): Prova/avaliação de OUTRO docente com extensão explícita na faixa imediatamente anterior
                    boolean qualificaCenarioB = faixaImediatamenteAnterior
                            && temExtensaoExplicita
                            && ehTipoProvaOuAvaliacao(evento);

                    if (!qualificaCenarioC && !qualificaCenarioB) {
                        continue;
                    }

                    Set<Long> estudantesDoEvento = resolverEstudantesDoEvento(
                            evento, estudantesPorOferta, estudantesPorCurso);
                    int qtdEmComum = contarIntersecao(estudantesDaSessao, estudantesDoEvento);
                    if (qtdEmComum <= 0) {
                        continue;
                    }

                    OfertaDisciplina ofertaEvento = ofertasPorId.get(evento.getOfertaDisciplinaId());
                    Disciplina discEvento = (ofertaEvento != null && ofertaEvento.getDisciplinaId() != null)
                            ? disciplinasPorId.get(ofertaEvento.getDisciplinaId())
                            : null;

                    String tipoFmt = formatarTipoEventoParaMotivo(evento);
                    String disciplinaFmt = formatarRotuloDisciplinaEvento(discEvento, ofertaEvento, evento);
                    String docenteNomeFmt = resolverNomeDocenteEvento(
                            evento, ofertaEvento, perfisDocentesPorId, usuariosPorId);
                    if (docenteNomeFmt == null || docenteNomeFmt.isBlank()) {
                        docenteNomeFmt = "outro docente";
                    }

                    if (qualificaCenarioC) {
                        String motivo = String.format(
                                "%s remarcada de %s (%s) no mesmo horário · %d aluno(s) em comum",
                                tipoFmt,
                                disciplinaFmt,
                                docenteNomeFmt,
                                qtdEmComum
                        );
                        return new ImpactoSessaoResultado(true, motivo);
                    }

                    if (qualificaCenarioB && impactoExtensaoAnterior == null) {
                        String motivo = String.format(
                                "Extensão de %s em %s (%s) pode atrasar o início · %d aluno(s) em comum",
                                tipoFmt,
                                disciplinaFmt,
                                docenteNomeFmt,
                                qtdEmComum
                        );
                        impactoExtensaoAnterior = new ImpactoSessaoResultado(true, motivo);
                    }
                }

                if (impactoExtensaoAnterior != null) {
                    return impactoExtensaoAnterior;
                }
            }
        }

        return ImpactoSessaoResultado.SEM_IMPACTO;
    }

    private static boolean ehProvaOuApresentacao(EventoAcademico evento) {
        if (evento == null || evento.getTipoEvento() == null) {
            return false;
        }
        if (TIPOS_PROVA_OU_APRESENTACAO.contains(evento.getTipoEvento())) {
            return true;
        }
        if (evento.getTipoEvento() == TipoEventoAcademicoEnum.ENTREGA_TRABALHO) {
            String titulo = evento.getTitulo() != null ? evento.getTitulo().toLowerCase() : "";
            return titulo.contains("apresenta")
                    || titulo.contains("semin")
                    || titulo.contains("defesa")
                    || titulo.contains("banca");
        }
        return false;
    }

    private static boolean ehForaDaGradeRegularOuRemarcado(
            EventoAcademico evento,
            FaixaHorarioCampus faixaEvento,
            Map<Long, List<HorarioOferta>> horariosRegularesPorOferta,
            Map<Long, FaixaHorarioCampus> faixasPorId) {
        if (evento == null) {
            return false;
        }
        if (evento.getStatus() == StatusEventoAcademicoEnum.REMARCADO) {
            return true;
        }
        Long ofertaId = evento.getOfertaDisciplinaId();
        List<HorarioOferta> horariosDaOferta = (ofertaId != null && horariosRegularesPorOferta != null)
                ? horariosRegularesPorOferta.getOrDefault(ofertaId, List.of())
                : List.of();

        if (horariosDaOferta.isEmpty()) {
            // Sem grade cadastrada, não gera falso positivo em atividade regular: exige marcação explícita de impacto
            return Boolean.TRUE.equals(evento.getImpactaOutrosHorarios());
        }

        DiaSemanaEnum diaEvento = converterDiaSemana(evento.getDataEvento() != null
                ? evento.getDataEvento().getDayOfWeek()
                : null);
        if (diaEvento == null) {
            return true;
        }

        for (HorarioOferta horario : horariosDaOferta) {
            if (horario == null || Boolean.FALSE.equals(horario.getAtivo())) {
                continue;
            }
            if (horario.getDiaSemana() != diaEvento) {
                continue;
            }
            if (Objects.equals(horario.getFaixaHorarioId(), evento.getFaixaHorarioId())) {
                return false;
            }
            FaixaHorarioCampus faixaRegular = (horario.getFaixaHorarioId() != null && faixasPorId != null)
                    ? faixasPorId.get(horario.getFaixaHorarioId())
                    : null;
            if (faixasSobrepoem(faixaRegular, faixaEvento)) {
                return false;
            }
        }
        return true;
    }

    private static DiaSemanaEnum converterDiaSemana(DayOfWeek dayOfWeek) {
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

    private static String formatarTipoEventoParaMotivo(EventoAcademico evento) {
        if (evento == null || evento.getTipoEvento() == null) {
            return "Avaliação";
        }
        String tituloLower = evento.getTitulo() != null ? evento.getTitulo().toLowerCase() : "";
        return switch (evento.getTipoEvento()) {
            case PROVA_PRESENCIAL -> "Prova";
            case SEMINARIO -> tituloLower.contains("apresenta") ? "Apresentação" : "Seminário";
            case DEFESA_TCC -> "Apresentação";
            case ENTREGA_TRABALHO -> tituloLower.contains("apresenta") ? "Apresentação" : "Avaliação";
            default -> formatarTipoEvento(evento.getTipoEvento());
        };
    }

    private static boolean pertenceAoMesmoDocenteOuOferta(
            EventoAcademico evento,
            SessaoAula sessao,
            Map<Long, OfertaDisciplina> ofertasPorId,
            Long perfilDocenteLogadoId,
            Long usuarioLogadoId,
            Set<Long> minhasOfertasIds) {
        if (evento.getOfertaDisciplinaId() != null) {
            if (evento.getOfertaDisciplinaId().equals(sessao.getOfertaDisciplinaId())) {
                return true;
            }
            if (minhasOfertasIds != null && minhasOfertasIds.contains(evento.getOfertaDisciplinaId())) {
                return true;
            }
            OfertaDisciplina ofertaEvento = ofertasPorId.get(evento.getOfertaDisciplinaId());
            Long docenteRefId = perfilDocenteLogadoId != null ? perfilDocenteLogadoId : sessao.getDocenteEfetivoId();
            if (ofertaEvento != null && docenteRefId != null) {
                if (docenteRefId.equals(ofertaEvento.getDocenteResponsavelId())
                        || docenteRefId.equals(ofertaEvento.getDocenteApoioId())) {
                    return true;
                }
            }
        }
        return usuarioLogadoId != null
                && evento.getOfertaDisciplinaId() == null
                && usuarioLogadoId.equals(evento.getCriadoPorUsuarioId());
    }

    private static Set<Long> resolverEstudantesDoEvento(
            EventoAcademico evento,
            Map<Long, Set<Long>> estudantesPorOferta,
            Map<Long, Set<Long>> estudantesPorCurso) {
        return resolverEstudantesDoEvento(evento, estudantesPorOferta, Map.of(), estudantesPorCurso);
    }

    private static Set<Long> resolverEstudantesDoEvento(
            EventoAcademico evento,
            Map<Long, Set<Long>> estudantesPorOferta,
            Map<Long, Set<Long>> estudantesPorTurma,
            Map<Long, Set<Long>> estudantesPorCurso) {
        if (evento == null) {
            return Set.of();
        }
        if (evento.getOfertaDisciplinaId() != null) {
            return estudantesPorOferta != null
                    ? estudantesPorOferta.getOrDefault(evento.getOfertaDisciplinaId(), Set.of())
                    : Set.of();
        }
        if (evento.getTurmaBaseId() != null && estudantesPorTurma != null && !estudantesPorTurma.isEmpty()) {
            return estudantesPorTurma.getOrDefault(evento.getTurmaBaseId(), Set.of());
        }
        if (evento.getCursoId() != null) {
            return estudantesPorCurso != null
                    ? estudantesPorCurso.getOrDefault(evento.getCursoId(), Set.of())
                    : Set.of();
        }
        return Set.of();
    }

    public static boolean ehTipoProvaOuAvaliacao(EventoAcademico evento) {
        return evento != null
                && evento.getTipoEvento() != null
                && TIPOS_AVALIATIVOS_IMPACTANTES.contains(evento.getTipoEvento());
    }

    public static boolean ehEventoAvaliativoOuImpactante(EventoAcademico evento) {
        if (evento == null) {
            return false;
        }
        if (ehTipoProvaOuAvaliacao(evento)) {
            return true;
        }
        if (Boolean.TRUE.equals(evento.getImpactaOutrosHorarios())) {
            return true;
        }
        return evento.getMinutosExtensaoProva() != null && evento.getMinutosExtensaoProva() > 0;
    }

    public static boolean horariosSobrepoem(
            Long faixaEventoId,
            FaixaHorarioCampus faixaEvento,
            Long faixaSessaoId,
            FaixaHorarioCampus faixaSessao) {
        if (faixaEventoId == null || faixaSessaoId == null) {
            return false;
        }
        if (faixaEvento != null && faixaSessao != null) {
            return faixasSobrepoem(faixaEvento, faixaSessao);
        }
        return faixaEventoId.equals(faixaSessaoId);
    }

    public static boolean faixasSobrepoem(FaixaHorarioCampus f1, FaixaHorarioCampus f2) {
        if (f1 == null || f2 == null) {
            return false;
        }
        if (f1.getId() != null && f1.getId().equals(f2.getId())) {
            return true;
        }
        if (f1.getHoraInicio() == null || f1.getHoraFim() == null
                || f2.getHoraInicio() == null || f2.getHoraFim() == null) {
            return false;
        }
        return f1.getHoraInicio().isBefore(f2.getHoraFim())
                && f2.getHoraInicio().isBefore(f1.getHoraFim());
    }

    public static boolean ehFaixaImediatamenteAnterior(
            FaixaHorarioCampus anterior, FaixaHorarioCampus posterior) {
        if (anterior == null || posterior == null) {
            return false;
        }
        if (faixasSobrepoem(anterior, posterior)) {
            return false;
        }
        if (anterior.getTurno() != null && anterior.getTurno() == posterior.getTurno()
                && anterior.getOrdem() != null && posterior.getOrdem() != null
                && posterior.getOrdem().equals(anterior.getOrdem() + 1)) {
            return true;
        }
        if (anterior.getHoraFim() != null && posterior.getHoraInicio() != null
                && !anterior.getHoraFim().isAfter(posterior.getHoraInicio())) {
            long minutosIntervalo = Duration.between(anterior.getHoraFim(), posterior.getHoraInicio()).toMinutes();
            return minutosIntervalo >= 0 && minutosIntervalo <= TOLERANCIA_INTERVALO_MINUTOS;
        }
        return false;
    }

    public static int contarIntersecao(Set<Long> a, Set<Long> b) {
        if (a == null || a.isEmpty() || b == null || b.isEmpty()) {
            return 0;
        }
        Set<Long> menor = a.size() <= b.size() ? a : b;
        Set<Long> maior = a.size() <= b.size() ? b : a;
        int count = 0;
        for (Long id : menor) {
            if (maior.contains(id)) {
                count++;
            }
        }
        return count;
    }

    public static String resolverNomeDocente(
            Long perfilDocenteId,
            Map<Long, PerfilDocente> perfisDocentesPorId,
            Map<Long, Usuario> usuariosPorId) {
        if (perfilDocenteId == null) {
            return null;
        }
        PerfilDocente perfil = perfisDocentesPorId != null ? perfisDocentesPorId.get(perfilDocenteId) : null;
        if (perfil != null && perfil.getUsuarioId() != null && usuariosPorId != null) {
            Usuario usuario = usuariosPorId.get(perfil.getUsuarioId());
            String nome = PerfilDocenteService.formatarNomeDocenteReal(usuario);
            if (nome != null && !nome.isBlank()) {
                return nome;
            }
        }
        return null;
    }

    public static String resolverNomeDocenteEvento(
            EventoAcademico evento,
            OfertaDisciplina oferta,
            Map<Long, PerfilDocente> perfisDocentesPorId,
            Map<Long, Usuario> usuariosPorId) {
        if (oferta != null && oferta.getDocenteResponsavelId() != null) {
            String nomeOferta = resolverNomeDocente(
                    oferta.getDocenteResponsavelId(), perfisDocentesPorId, usuariosPorId);
            if (nomeOferta != null && !nomeOferta.isBlank()) {
                return nomeOferta;
            }
        }
        if (evento != null && evento.getCriadoPorUsuarioId() != null && usuariosPorId != null) {
            Usuario criador = usuariosPorId.get(evento.getCriadoPorUsuarioId());
            if (criador != null) {
                if (criador.getPapelPrincipal() == br.com.ifba.infrastructure.enums.PapelUsuarioEnum.DOCENTE) {
                    return PerfilDocenteService.formatarNomeDocenteReal(criador);
                }
                if (criador.getNomeCompleto() != null && !criador.getNomeCompleto().isBlank()) {
                    return criador.getNomeCompleto().trim();
                }
                if (criador.getNomeExibicao() != null && !criador.getNomeExibicao().isBlank()) {
                    return criador.getNomeExibicao().trim();
                }
            }
        }
        return null;
    }

    public static String extrairCodigoDisciplina(Disciplina disciplina, OfertaDisciplina oferta) {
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

    public static String formatarNomeTurma(TurmaBase turma) {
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

    public static String formatarRotuloDisciplinaEvento(
            Disciplina disciplina, OfertaDisciplina oferta, EventoAcademico evento) {
        String codigo = extrairCodigoDisciplina(disciplina, oferta);
        String nome = (disciplina != null && disciplina.getNome() != null && !disciplina.getNome().isBlank())
                ? disciplina.getNome().trim()
                : null;
        if (codigo != null && nome != null) {
            return codigo + " — " + nome;
        }
        if (nome != null) {
            return nome;
        }
        if (codigo != null) {
            return codigo;
        }
        return (evento != null && evento.getTitulo() != null && !evento.getTitulo().isBlank())
                ? evento.getTitulo().trim()
                : "outra disciplina";
    }

    public static String formatarTipoEvento(TipoEventoAcademicoEnum tipo) {
        if (tipo == null) {
            return "Avaliação";
        }
        return switch (tipo) {
            case PROVA_PRESENCIAL -> "Prova";
            case ENTREGA_TRABALHO -> "Entrega de trabalho";
            case SEMINARIO -> "Seminário";
            case DEFESA_TCC -> "Defesa de TCC";
            case AULA_CAMPO -> "Aula de campo";
            case EVENTO_CURSO -> "Evento do curso";
            case EVENTO_ESTUDANTIL -> "Evento estudantil";
            case REUNIAO_COLEGIADO -> "Reunião de colegiado";
        };
    }

    public static String formatarHorarioFaixa(FaixaHorarioCampus faixa) {
        if (faixa == null) {
            return null;
        }
        LocalTime inicio = faixa.getHoraInicio();
        LocalTime fim = faixa.getHoraFim();
        if (inicio != null && fim != null) {
            return String.format("%02d:%02d–%02d:%02d",
                    inicio.getHour(), inicio.getMinute(), fim.getHour(), fim.getMinute());
        }
        return faixa.getCodigo();
    }

    public static String formatarFaixaHorarioCompleta(FaixaHorarioCampus faixa) {
        if (faixa == null) {
            return null;
        }
        String codigo = (faixa.getCodigo() != null && !faixa.getCodigo().isBlank())
                ? faixa.getCodigo().trim()
                : null;
        LocalTime inicio = faixa.getHoraInicio();
        LocalTime fim = faixa.getHoraFim();
        if (inicio != null && fim != null) {
            String intervalo = String.format("%02d:%02d-%02d:%02d",
                    inicio.getHour(), inicio.getMinute(), fim.getHour(), fim.getMinute());
            return codigo != null ? codigo + " · " + intervalo : intervalo;
        }
        return codigo;
    }

    private static String formatarRotuloTipoDia(TipoDiaCalendarioEnum tipoDia) {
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

    public record ImpactoSessaoResultado(boolean aulaImpactada, String motivoImpacto) {
        public static final ImpactoSessaoResultado SEM_IMPACTO = new ImpactoSessaoResultado(false, null);
    }

    public record VinculoImpactoDocente(
            Long ofertaDisciplinaId,
            Long sessaoAulaId,
            String faixaHorarioCodigo,
            boolean mesmoHorarioEvento
    ) {
    }

    public record EstudanteVinculoImpactoDocente(
            Long perfilEstudanteId,
            Long ofertaDisciplinaId,
            Long sessaoAulaId,
            String faixaHorarioCodigo,
            boolean mesmoHorarioEvento
    ) {
    }
}
