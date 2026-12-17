package br.com.ifba.docente.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.ConflitoProvaDetectadoDto;
import br.com.ifba.docente.dto.DocenteColegaDisciplinaDto;
import br.com.ifba.docente.dto.DocenteColegaDto;
import br.com.ifba.docente.dto.DocenteProvaRequestDto;
import br.com.ifba.docente.dto.DocenteProvaResponseDto;
import br.com.ifba.docente.dto.SugestaoDiaProvaItemDto;
import br.com.ifba.docente.dto.SugestaoDiasProvaResponseDto;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TurnoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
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
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Motor de Cálculo do Melhor Dia para Prova, CRUD de provas/avaliações do docente autenticado
 * e diretório de colegas docentes do mesmo curso (padrão PRG04).
 * <p>
 * Reutiliza estritamente as tabelas existentes ({@code eventos_academicos}, {@code sessoes_aula},
 * {@code horarios_oferta}, {@code matriculas}, {@code perfis_estudante}, {@code dias_calendario_base},
 * {@code sabados_referencia} e {@code docentes_cursos}) e resolve toda identidade exclusivamente
 * pelo JWT autenticado.
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class DocenteProvaService implements DocenteProvaIService {

    public static final String TIPO_CONFLITO_SOBRECARGA_MESMO_DIA = "SOBRECARGA_PROVAS_MESMO_DIA";
    public static final String TIPO_CONFLITO_EXTENSAO_AULA_SEGUINTE = "EXTENSAO_HORARIO_AULA_SEGUINTE";
    public static final String TIPO_CONFLITO_HORARIO_ALUNOS = "CONFLITO_HORARIO_ALUNOS";
    public static final String TIPO_CONFLITO_HORARIO_DOCENTE = "CONFLITO_HORARIO_DOCENTE";

    public static final String CLASSIFICACAO_IDEAL = "IDEAL";
    public static final String CLASSIFICACAO_ATENCAO = "ATENCAO";
    public static final String CLASSIFICACAO_CONFLITO = "CONFLITO";

    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");
    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final int JANELA_PADRAO_DIAS = 21;
    private static final int JANELA_MAXIMA_DIAS = 90;
    private static final String ENTIDADE_AUDITORIA_EVENTO = "EventoAcademico";

    private static final Set<String> CODIGOS_FAIXAS_NOTURNAS_OFICIAIS = Set.of("N12", "N34", "N56");

    private static final EnumSet<TipoEventoAcademicoEnum> TIPOS_AVALIATIVOS = EnumSet.of(
            TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
            TipoEventoAcademicoEnum.SEMINARIO,
            TipoEventoAcademicoEnum.ENTREGA_TRABALHO,
            TipoEventoAcademicoEnum.DEFESA_TCC
    );

    private static final EnumSet<TipoEventoAcademicoEnum> TIPOS_AVALIATIVOS_CRUD = EnumSet.of(
            TipoEventoAcademicoEnum.PROVA_PRESENCIAL,
            TipoEventoAcademicoEnum.SEMINARIO,
            TipoEventoAcademicoEnum.ENTREGA_TRABALHO,
            TipoEventoAcademicoEnum.DEFESA_TCC,
            TipoEventoAcademicoEnum.AULA_CAMPO
    );

    private static final EnumSet<TipoDiaCalendarioEnum> TIPOS_DIA_NAO_LETIVO = EnumSet.of(
            TipoDiaCalendarioEnum.FERIADO_NACIONAL,
            TipoDiaCalendarioEnum.FERIADO_ESTADUAL,
            TipoDiaCalendarioEnum.FERIADO_MUNICIPAL,
            TipoDiaCalendarioEnum.PONTO_FACULTATIVO,
            TipoDiaCalendarioEnum.RECESSO_ACADEMICO
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_INATIVOS = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final HorarioOfertaRepository horarioOfertaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final CursoRepository cursoRepository;
    private final MatriculaRepository matriculaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final AuditoriaLogIService auditoriaLogService;

    // ==================== 1. Motor de Sugestão do Melhor Dia para Prova ====================

    @Override
    @Transactional(readOnly = true)
    public SugestaoDiasProvaResponseDto sugerirMelhoresDiasProva(
            Long ofertaDisciplinaId,
            LocalDate dataInicio,
            LocalDate dataFim,
            boolean impactaOutrosHorarios,
            int minutosExtensaoProva,
            Long usuarioAutenticadoId) {

        if (ofertaDisciplinaId == null) {
            throw new BusinessException("O parâmetro ofertaDisciplinaId é obrigatório.");
        }
        int minutosExtensaoEfetivo = Math.max(0, minutosExtensaoProva);
        boolean impactaEfetivo = impactaOutrosHorarios || minutosExtensaoEfetivo > 0;

        PerfilDocente docente = resolverDocenteAtivoObrigatorio(usuarioAutenticadoId);
        OfertaDisciplina ofertaAlvo = validarEObterOfertaDoDocente(ofertaDisciplinaId, docente.getId());

        LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        LocalDate inicioEfetivo = (dataInicio == null || dataInicio.isBefore(hoje)) ? hoje : dataInicio;
        LocalDate fimEfetivo = (dataFim == null) ? inicioEfetivo.plusDays(JANELA_PADRAO_DIAS) : dataFim;
        if (fimEfetivo.isBefore(inicioEfetivo)) {
            throw new BusinessException("A data final não pode ser anterior à data inicial.");
        }
        if (inicioEfetivo.plusDays(JANELA_MAXIMA_DIAS).isBefore(fimEfetivo)) {
            fimEfetivo = inicioEfetivo.plusDays(JANELA_MAXIMA_DIAS);
        }

        Curso cursoAlvo = ofertaAlvo.getCursoId() != null
                ? cursoRepository.findById(ofertaAlvo.getCursoId()).orElse(null)
                : null;
        Disciplina disciplinaAlvo = ofertaAlvo.getDisciplinaId() != null
                ? disciplinaRepository.findById(ofertaAlvo.getDisciplinaId()).orElse(null)
                : null;

        ContextoAnaliseProva ctx = montarContextoAnalise(
                ofertaAlvo, docente, cursoAlvo, inicioEfetivo, fimEfetivo, null);

        List<SugestaoDiaProvaItemDto> sugestoes = new ArrayList<>();
        for (LocalDate data = inicioEfetivo; !data.isAfter(fimEfetivo); data = data.plusDays(1)) {
            if (!ehDataValidaParaProva(data, ctx)) {
                continue;
            }
            DiaSemanaEnum diaSemanaEfetivo = resolverDiaSemanaEfetivo(data, ctx.sabadosPorData());
            boolean ehSabadoLetivo = data.getDayOfWeek() == DayOfWeek.SATURDAY;

            for (FaixaHorarioCampus faixa : ctx.faixasOficiais()) {
                SugestaoDiaProvaItemDto item = avaliarCandidatoProva(
                        ofertaAlvo,
                        docente,
                        data,
                        diaSemanaEfetivo,
                        ehSabadoLetivo,
                        faixa,
                        impactaEfetivo,
                        minutosExtensaoEfetivo,
                        ctx
                );
                sugestoes.add(item);
            }
        }

        sugestoes.sort(Comparator
                .comparing(SugestaoDiaProvaItemDto::getPontuacao, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(s -> Boolean.TRUE.equals(s.getEhHorarioRegularDisciplina()) ? 0 : 1)
                .thenComparingInt(s -> s.getConflitosDetectados() != null ? s.getConflitosDetectados().size() : 0)
                .thenComparing(SugestaoDiaProvaItemDto::getData)
                .thenComparing(SugestaoDiaProvaItemDto::getHoraInicio, Comparator.nullsLast(Comparator.naturalOrder())));

        return SugestaoDiasProvaResponseDto.builder()
                .ofertaDisciplinaId(ofertaAlvo.getId())
                .disciplinaCodigo(disciplinaAlvo != null ? disciplinaAlvo.getCodigo() : ofertaAlvo.getCodigoOferta())
                .disciplinaNome(disciplinaAlvo != null ? disciplinaAlvo.getNome() : ofertaAlvo.getCodigoOferta())
                .cursoSigla(cursoAlvo != null ? cursoAlvo.getSigla() : null)
                .dataInicio(inicioEfetivo)
                .dataFim(fimEfetivo)
                .impactaOutrosHorarios(impactaEfetivo)
                .minutosExtensaoProva(minutosExtensaoEfetivo)
                .totalAlunosMatriculados(ctx.estudantesAlvoIds().size())
                .totalIntermunicipais(ctx.intermunicipaisIds().size())
                .sugestoes(sugestoes)
                .build();
    }

    // ==================== 2. CRUD de Provas / Avaliações do Docente ====================

    @Override
    @Transactional(readOnly = true)
    public List<DocenteProvaResponseDto> listarMinhasProvas(Long usuarioAutenticadoId, Long ofertaDisciplinaId) {
        PerfilDocente docente = resolverDocenteAtivoObrigatorio(usuarioAutenticadoId);
        List<OfertaDisciplina> minhasOfertas = ofertaDisciplinaRepository.findAtivasPorDocente(docente.getId());
        if (minhasOfertas == null || minhasOfertas.isEmpty()) {
            return List.of();
        }

        Map<Long, OfertaDisciplina> ofertasPorId = minhasOfertas.stream()
                .filter(o -> o.getId() != null)
                .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));

        Set<Long> ofertaIdsAlvo;
        if (ofertaDisciplinaId != null) {
            if (!ofertasPorId.containsKey(ofertaDisciplinaId)) {
                throw new BusinessException("Acesso negado: a oferta informada não pertence ao docente autenticado.");
            }
            ofertaIdsAlvo = Set.of(ofertaDisciplinaId);
        } else {
            ofertaIdsAlvo = ofertasPorId.keySet();
        }

        LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        List<EventoAcademico> eventos = new ArrayList<>();
        for (Long ofertaId : ofertaIdsAlvo) {
            List<EventoAcademico> daOferta = eventoAcademicoRepository
                    .findByOfertaDisciplinaIdAndExcluidoEmIsNullOrderByDataEventoAsc(ofertaId);
            if (daOferta != null) {
                for (EventoAcademico ev : daOferta) {
                    if (ev.getExcluidoEm() == null
                            && ev.getStatus() != StatusEventoAcademicoEnum.CANCELADO
                            && ev.getDataEvento() != null
                            && !ev.getDataEvento().isBefore(hoje)
                            && TIPOS_AVALIATIVOS_CRUD.contains(ev.getTipoEvento())) {
                        eventos.add(ev);
                    }
                }
            }
        }
        eventos.sort(Comparator.comparing(EventoAcademico::getDataEvento));

        Map<Long, FaixaHorarioCampus> faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));
        Set<Long> discIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Disciplina> discsPorId = discIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(discIds).stream()
                        .filter(d -> d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));
        Usuario usuarioDocente = usuarioRepository.findById(usuarioAutenticadoId).orElse(null);
        String docenteNome = PerfilDocenteService.formatarNomeDocenteReal(usuarioDocente);

        List<DocenteProvaResponseDto> resposta = new ArrayList<>();
        for (EventoAcademico ev : eventos) {
            OfertaDisciplina oferta = ofertasPorId.get(ev.getOfertaDisciplinaId());
            Disciplina disc = (oferta != null && oferta.getDisciplinaId() != null)
                    ? discsPorId.get(oferta.getDisciplinaId())
                    : null;
            FaixaHorarioCampus faixa = ev.getFaixaHorarioId() != null
                    ? faixasPorId.get(ev.getFaixaHorarioId())
                    : null;
            List<ConflitoProvaDetectadoDto> conflitos = (oferta != null && faixa != null)
                    ? detectarConflitosPontuais(
                            oferta,
                            docente,
                            ev.getDataEvento(),
                            faixa,
                            Boolean.TRUE.equals(ev.getImpactaOutrosHorarios()),
                            ev.getMinutosExtensaoProva() != null ? ev.getMinutosExtensaoProva() : 0,
                            ev.getId())
                    : List.of();
            resposta.add(montarProvaResponseDto(ev, oferta, disc, faixa, docenteNome, conflitos));
        }
        return resposta;
    }

    @Override
    @Transactional
    public DocenteProvaResponseDto criarProva(DocenteProvaRequestDto dto, Long usuarioAutenticadoId) {
        if (dto == null) {
            throw new BusinessException("Os dados da avaliação são obrigatórios.");
        }
        if (dto.getOfertaDisciplinaId() == null) {
            throw new BusinessException("A oferta de disciplina (ofertaDisciplinaId) é obrigatória.");
        }
        LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        if (dto.getDataEvento() == null || dto.getDataEvento().isBefore(hoje)) {
            throw new BusinessException("A data da avaliação deve ser igual ou posterior a hoje.");
        }

        PerfilDocente docente = resolverDocenteAtivoObrigatorio(usuarioAutenticadoId);
        OfertaDisciplina oferta = validarEObterOfertaDoDocente(dto.getOfertaDisciplinaId(), docente.getId());
        FaixaHorarioCampus faixa = resolverFaixaHorario(dto);
        TipoEventoAcademicoEnum tipoEvento = resolverTipoEvento(dto.getTipoEvento());

        int minutosExtensao = dto.getMinutosExtensaoProva() != null
                ? Math.max(0, dto.getMinutosExtensaoProva())
                : 0;
        boolean impactaOutros = Boolean.TRUE.equals(dto.getImpactaOutrosHorarios()) || minutosExtensao > 0;

        List<ConflitoProvaDetectadoDto> conflitos = faixa != null
                ? detectarConflitosPontuais(
                        oferta, docente, dto.getDataEvento(), faixa, impactaOutros, minutosExtensao, null)
                : List.of();

        EventoAcademico evento = new EventoAcademico();
        evento.setCursoId(oferta.getCursoId());
        evento.setOfertaDisciplinaId(oferta.getId());
        evento.setTurmaBaseId(oferta.getTurmaBaseId());
        evento.setCriadoPorUsuarioId(usuarioAutenticadoId);
        evento.setCamada(CamadaEventoEnum.DISCIPLINA);
        evento.setTipoEvento(tipoEvento);
        evento.setStatus(StatusEventoAcademicoEnum.CONFIRMADO);
        evento.setTitulo(dto.getTitulo().trim());
        evento.setDescricao(dto.getDescricao() != null && !dto.getDescricao().isBlank()
                ? dto.getDescricao().trim()
                : null);
        evento.setDataEvento(dto.getDataEvento());
        evento.setFaixaHorarioId(faixa != null ? faixa.getId() : null);
        evento.setPesoNota(dto.getPesoNota());
        evento.setLocalEvento(dto.getLocalEvento() != null && !dto.getLocalEvento().isBlank()
                ? dto.getLocalEvento().trim()
                : oferta.getSalaPadrao());
        evento.setImpactaOutrosHorarios(impactaOutros);
        evento.setMinutosExtensaoProva(minutosExtensao);
        evento.setPossuiConflitoDetectado(!conflitos.isEmpty());

        EventoAcademico salvo = eventoAcademicoRepository.save(evento);
        log.info("Prova/avaliação criada pelo docente id={} ofertaId={} data={} faixaId={} conflitos={}",
                salvo.getId(), oferta.getId(), salvo.getDataEvento(), salvo.getFaixaHorarioId(), conflitos.size());

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                salvo.getCursoId(),
                null,
                AcaoAuditoriaEnum.CREATE,
                ENTIDADE_AUDITORIA_EVENTO,
                salvo.getId(),
                null
        );

        Disciplina disciplina = oferta.getDisciplinaId() != null
                ? disciplinaRepository.findById(oferta.getDisciplinaId()).orElse(null)
                : null;
        Usuario usuarioDocente = usuarioRepository.findById(usuarioAutenticadoId).orElse(null);
        String docenteNome = PerfilDocenteService.formatarNomeDocenteReal(usuarioDocente);

        return montarProvaResponseDto(salvo, oferta, disciplina, faixa, docenteNome, conflitos);
    }

    @Override
    @Transactional
    public DocenteProvaResponseDto atualizarProva(Long eventoId, DocenteProvaRequestDto dto, Long usuarioAutenticadoId) {
        if (eventoId == null) {
            throw new BusinessException("O identificador da avaliação é obrigatório.");
        }
        if (dto == null) {
            throw new BusinessException("Os dados atualizados da avaliação são obrigatórios.");
        }
        LocalDate hoje = LocalDate.now(ZONA_BAHIA);
        if (dto.getDataEvento() == null || dto.getDataEvento().isBefore(hoje)) {
            throw new BusinessException("A data da avaliação deve ser igual ou posterior a hoje.");
        }

        PerfilDocente docente = resolverDocenteAtivoObrigatorio(usuarioAutenticadoId);
        EventoAcademico existente = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(eventoId)
                .orElseThrow(() -> new BusinessException("Avaliação não encontrada para o id: " + eventoId));

        if (existente.getOfertaDisciplinaId() == null) {
            throw new BusinessException("Acesso negado: este evento não pertence a uma oferta de disciplina docente.");
        }
        validarEObterOfertaDoDocente(existente.getOfertaDisciplinaId(), docente.getId());

        Long ofertaEfetivaId = dto.getOfertaDisciplinaId() != null
                ? dto.getOfertaDisciplinaId()
                : existente.getOfertaDisciplinaId();
        OfertaDisciplina oferta = validarEObterOfertaDoDocente(ofertaEfetivaId, docente.getId());

        FaixaHorarioCampus faixa = resolverFaixaHorario(dto);
        if (faixa == null && existente.getFaixaHorarioId() != null) {
            faixa = faixaHorarioCampusRepository.findById(existente.getFaixaHorarioId()).orElse(null);
        }

        TipoEventoAcademicoEnum tipoEvento = (dto.getTipoEvento() != null && !dto.getTipoEvento().isBlank())
                ? resolverTipoEvento(dto.getTipoEvento())
                : existente.getTipoEvento();

        int minutosExtensao = dto.getMinutosExtensaoProva() != null
                ? Math.max(0, dto.getMinutosExtensaoProva())
                : (existente.getMinutosExtensaoProva() != null ? existente.getMinutosExtensaoProva() : 0);
        boolean impactaOutros = Boolean.TRUE.equals(dto.getImpactaOutrosHorarios()) || minutosExtensao > 0;

        List<ConflitoProvaDetectadoDto> conflitos = faixa != null
                ? detectarConflitosPontuais(
                        oferta, docente, dto.getDataEvento(), faixa, impactaOutros, minutosExtensao, existente.getId())
                : List.of();

        existente.setCursoId(oferta.getCursoId());
        existente.setOfertaDisciplinaId(oferta.getId());
        existente.setTurmaBaseId(oferta.getTurmaBaseId());
        existente.setTipoEvento(tipoEvento);
        existente.setTitulo(dto.getTitulo().trim());
        existente.setDescricao(dto.getDescricao() != null && !dto.getDescricao().isBlank()
                ? dto.getDescricao().trim()
                : null);
        existente.setDataEvento(dto.getDataEvento());
        existente.setFaixaHorarioId(faixa != null ? faixa.getId() : null);
        existente.setPesoNota(dto.getPesoNota());
        existente.setLocalEvento(dto.getLocalEvento() != null && !dto.getLocalEvento().isBlank()
                ? dto.getLocalEvento().trim()
                : oferta.getSalaPadrao());
        existente.setImpactaOutrosHorarios(impactaOutros);
        existente.setMinutosExtensaoProva(minutosExtensao);
        existente.setPossuiConflitoDetectado(!conflitos.isEmpty());

        EventoAcademico salvo = eventoAcademicoRepository.save(existente);
        log.info("Prova/avaliação atualizada pelo docente id={} ofertaId={} data={} conflitos={}",
                salvo.getId(), oferta.getId(), salvo.getDataEvento(), conflitos.size());

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                salvo.getCursoId(),
                null,
                AcaoAuditoriaEnum.UPDATE,
                ENTIDADE_AUDITORIA_EVENTO,
                salvo.getId(),
                null
        );

        Disciplina disciplina = oferta.getDisciplinaId() != null
                ? disciplinaRepository.findById(oferta.getDisciplinaId()).orElse(null)
                : null;
        Usuario usuarioDocente = usuarioRepository.findById(usuarioAutenticadoId).orElse(null);
        String docenteNome = PerfilDocenteService.formatarNomeDocenteReal(usuarioDocente);

        return montarProvaResponseDto(salvo, oferta, disciplina, faixa, docenteNome, conflitos);
    }

    @Override
    @Transactional
    public void excluirProva(Long eventoId, Long usuarioAutenticadoId) {
        if (eventoId == null) {
            throw new BusinessException("O identificador da avaliação é obrigatório.");
        }
        PerfilDocente docente = resolverDocenteAtivoObrigatorio(usuarioAutenticadoId);
        EventoAcademico existente = eventoAcademicoRepository.findByIdAndExcluidoEmIsNull(eventoId)
                .orElseThrow(() -> new BusinessException("Avaliação não encontrada para o id: " + eventoId));

        if (existente.getOfertaDisciplinaId() == null) {
            throw new BusinessException("Acesso negado: este evento não pertence a uma oferta de disciplina docente.");
        }
        validarEObterOfertaDoDocente(existente.getOfertaDisciplinaId(), docente.getId());

        existente.setStatus(StatusEventoAcademicoEnum.CANCELADO);
        existente.setExcluidoEm(OffsetDateTime.now());
        eventoAcademicoRepository.save(existente);

        log.info("Prova/avaliação removida (soft delete) pelo docente id={} por usuarioId={}",
                eventoId, usuarioAutenticadoId);

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                existente.getCursoId(),
                null,
                AcaoAuditoriaEnum.SOFT_DELETE,
                ENTIDADE_AUDITORIA_EVENTO,
                eventoId,
                null
        );
    }

    // ==================== 3. Listagem de Colegas Docentes ====================

    @Override
    @Transactional(readOnly = true)
    public List<DocenteColegaDto> listarColegas(Long usuarioAutenticadoId) {
        PerfilDocente meuPerfil = resolverDocenteAtivoObrigatorio(usuarioAutenticadoId);

        Set<Long> meusCursosIds = docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(meuPerfil.getId()).stream()
                .map(DocenteCurso::getCursoId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (meusCursosIds.isEmpty()) {
            meusCursosIds = ofertaDisciplinaRepository.findAtivasPorDocente(meuPerfil.getId()).stream()
                    .map(OfertaDisciplina::getCursoId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        }
        if (meusCursosIds.isEmpty()) {
            return List.of();
        }

        List<DocenteCurso> vinculosMesmosCursos = docenteCursoRepository.findByCursoIdInAndAtivoTrue(meusCursosIds);
        Map<Long, Set<Long>> cursosPorColegaId = new LinkedHashMap<>();
        for (DocenteCurso dc : vinculosMesmosCursos) {
            if (dc.getPerfilDocenteId() == null || dc.getPerfilDocenteId().equals(meuPerfil.getId())) {
                continue;
            }
            cursosPorColegaId.computeIfAbsent(dc.getPerfilDocenteId(), k -> new LinkedHashSet<>())
                    .add(dc.getCursoId());
        }

        if (cursosPorColegaId.isEmpty()) {
            return List.of();
        }

        Map<Long, Curso> cursosPorId = cursoRepository.findAllById(meusCursosIds).stream()
                .filter(c -> c.getId() != null)
                .collect(Collectors.toMap(Curso::getId, Function.identity(), (a, b) -> a));

        List<PerfilDocente> perfisColegas = perfilDocenteRepository.findAllById(cursosPorColegaId.keySet()).stream()
                .filter(p -> p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                .toList();
        if (perfisColegas.isEmpty()) {
            return List.of();
        }

        Set<Long> usuarioIds = perfisColegas.stream()
                .map(PerfilDocente::getUsuarioId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(usuarioIds).stream()
                        .filter(u -> u.getId() != null && Boolean.TRUE.equals(u.getAtivo()))
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

        Map<Long, List<OfertaDisciplina>> ofertasPorColegaId = new HashMap<>();
        Set<Long> disciplinaIds = new HashSet<>();
        for (PerfilDocente colega : perfisColegas) {
            List<OfertaDisciplina> ativas = ofertaDisciplinaRepository.findAtivasPorDocente(colega.getId());
            if (ativas != null) {
                final Set<Long> cursosPermitidosIds = meusCursosIds;
                List<OfertaDisciplina> filtradas = ativas.stream()
                        .filter(o -> o.getCursoId() == null || cursosPermitidosIds.contains(o.getCursoId()))
                        .toList();
                ofertasPorColegaId.put(colega.getId(), filtradas);
                filtradas.stream().map(OfertaDisciplina::getDisciplinaId)
                        .filter(Objects::nonNull)
                        .forEach(disciplinaIds::add);
            }
        }

        Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(d -> d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        List<DocenteColegaDto> resultado = new ArrayList<>();
        for (PerfilDocente colega : perfisColegas) {
            Usuario usuario = usuariosPorId.get(colega.getUsuarioId());
            if (usuario == null) {
                continue;
            }
            String nomeCompleto = extrairNomeCompletoReal(usuario);
            String docenteNome = PerfilDocenteService.formatarNomeDocenteReal(usuario);
            List<String> siglas = cursosPorColegaId.getOrDefault(colega.getId(), Set.of()).stream()
                    .map(cursosPorId::get)
                    .filter(Objects::nonNull)
                    .map(Curso::getSigla)
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted()
                    .toList();

            List<DocenteColegaDisciplinaDto> disciplinasDtos = ofertasPorColegaId
                    .getOrDefault(colega.getId(), List.of()).stream()
                    .map(oferta -> {
                        Disciplina d = oferta.getDisciplinaId() != null
                                ? disciplinasPorId.get(oferta.getDisciplinaId())
                                : null;
                        Curso c = oferta.getCursoId() != null ? cursosPorId.get(oferta.getCursoId()) : null;
                        return DocenteColegaDisciplinaDto.builder()
                                .ofertaDisciplinaId(oferta.getId())
                                .disciplinaId(oferta.getDisciplinaId())
                                .disciplinaCodigo(d != null ? d.getCodigo() : oferta.getCodigoOferta())
                                .disciplinaNome(d != null ? d.getNome() : oferta.getCodigoOferta())
                                .cursoId(oferta.getCursoId())
                                .cursoSigla(c != null ? c.getSigla() : null)
                                .salaPadrao(oferta.getSalaPadrao())
                                .build();
                    })
                    .sorted(Comparator.comparing(
                            d -> d.getDisciplinaCodigo() != null ? d.getDisciplinaCodigo() : "",
                            String.CASE_INSENSITIVE_ORDER))
                    .toList();

            resultado.add(DocenteColegaDto.builder()
                    .id(colega.getId())
                    .perfilDocenteId(colega.getId())
                    .usuarioId(usuario.getId())
                    .nomeCompleto(nomeCompleto)
                    .docenteNome(docenteNome)
                    .email(usuario.getEmail())
                    .siape(colega.getSiape())
                    .titulacao(colega.getTitulacao())
                    .areaAtuacao(colega.getAreaAtuacao())
                    .cursosSiglas(siglas)
                    .disciplinas(disciplinasDtos)
                    .build());
        }

        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        collator.setStrength(Collator.PRIMARY);
        resultado.sort((a, b) -> collator.compare(
                a.getNomeCompleto() != null ? a.getNomeCompleto() : "",
                b.getNomeCompleto() != null ? b.getNomeCompleto() : ""));
        return resultado;
    }

    // ==================== Núcleo de Detecção de Conflitos e Pontuação ====================

    private List<ConflitoProvaDetectadoDto> detectarConflitosPontuais(
            OfertaDisciplina ofertaAlvo,
            PerfilDocente docente,
            LocalDate data,
            FaixaHorarioCampus faixa,
            boolean impactaOutrosHorarios,
            int minutosExtensaoProva,
            Long ignorarEventoId) {
        Curso cursoAlvo = ofertaAlvo.getCursoId() != null
                ? cursoRepository.findById(ofertaAlvo.getCursoId()).orElse(null)
                : null;
        ContextoAnaliseProva ctx = montarContextoAnalise(
                ofertaAlvo, docente, cursoAlvo, data, data, ignorarEventoId);
        DiaSemanaEnum diaSemanaEfetivo = resolverDiaSemanaEfetivo(data, ctx.sabadosPorData());
        boolean ehSabadoLetivo = data.getDayOfWeek() == DayOfWeek.SATURDAY;
        SugestaoDiaProvaItemDto avaliacao = avaliarCandidatoProva(
                ofertaAlvo,
                docente,
                data,
                diaSemanaEfetivo,
                ehSabadoLetivo,
                faixa,
                impactaOutrosHorarios,
                minutosExtensaoProva,
                ctx
        );
        return avaliacao.getConflitosDetectados() != null
                ? avaliacao.getConflitosDetectados()
                : List.of();
    }

    private ContextoAnaliseProva montarContextoAnalise(
            OfertaDisciplina ofertaAlvo,
            PerfilDocente docente,
            Curso cursoAlvo,
            LocalDate dataInicio,
            LocalDate dataFim,
            Long ignorarEventoId) {

        List<FaixaHorarioCampus> todasFaixasAtivas = faixaHorarioCampusRepository.findByAtivaTrueOrderByOrdemAsc();
        Map<Long, FaixaHorarioCampus> faixasPorId = todasFaixasAtivas.stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));
        List<FaixaHorarioCampus> faixasOficiais = filtrarFaixasOficiaisSimples(todasFaixasAtivas, cursoAlvo);

        // 1. Estudantes matriculados ativos na oferta alvo
        List<Matricula> matriculasAlvo = matriculaRepository
                .findByOfertaDisciplinaIdAndStatus(ofertaAlvo.getId(), StatusMatriculaEnum.CURSANDO);
        Set<Long> estudantesAlvoIds = matriculasAlvo.stream()
                .map(Matricula::getPerfilEstudanteId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // 2. Todas as matrículas ativas desses estudantes em TODAS as ofertas
        Map<Long, Set<Long>> ofertasPorEstudante = new HashMap<>();
        Map<Long, Set<Long>> estudantesEmComumPorOferta = new HashMap<>();
        if (!estudantesAlvoIds.isEmpty()) {
            List<Matricula> todasMatriculasEstudantes = matriculaRepository
                    .findByPerfilEstudanteIdInAndStatus(estudantesAlvoIds, StatusMatriculaEnum.CURSANDO);
            for (Matricula m : todasMatriculasEstudantes) {
                if (m.getPerfilEstudanteId() == null || m.getOfertaDisciplinaId() == null) {
                    continue;
                }
                ofertasPorEstudante.computeIfAbsent(m.getPerfilEstudanteId(), k -> new HashSet<>())
                        .add(m.getOfertaDisciplinaId());
                estudantesEmComumPorOferta.computeIfAbsent(m.getOfertaDisciplinaId(), k -> new HashSet<>())
                        .add(m.getPerfilEstudanteId());
            }
        }
        estudantesEmComumPorOferta.putIfAbsent(ofertaAlvo.getId(), estudantesAlvoIds);

        // 3. Perfis estudantis (deslocamento intermunicipal, horário de saída, turma/curso)
        Map<Long, PerfilEstudante> perfisEstudantesPorId = estudantesAlvoIds.isEmpty()
                ? Map.of()
                : perfilEstudanteRepository.findAllById(estudantesAlvoIds).stream()
                        .filter(p -> p.getId() != null)
                        .collect(Collectors.toMap(PerfilEstudante::getId, Function.identity(), (a, b) -> a));

        Set<Long> intermunicipaisIds = new LinkedHashSet<>();
        LocalTime menorHorarioSaida = null;
        for (Long estId : estudantesAlvoIds) {
            PerfilEstudante est = perfisEstudantesPorId.get(estId);
            if (est == null) {
                continue;
            }
            if (ehIntermunicipal(est)) {
                intermunicipaisIds.add(estId);
                if (est.getHorarioSaidaCasa() != null
                        && (menorHorarioSaida == null || est.getHorarioSaidaCasa().isBefore(menorHorarioSaida))) {
                    menorHorarioSaida = est.getHorarioSaidaCasa();
                }
            }
        }

        // 4. Ofertas do docente autenticado
        List<OfertaDisciplina> ofertasDoDocente = ofertaDisciplinaRepository.findAtivasPorDocente(docente.getId());
        Set<Long> ofertasDoDocenteIds = ofertasDoDocente.stream()
                .map(OfertaDisciplina::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // 5. Eventos acadêmicos ativos no período
        List<EventoAcademico> eventosPeriodo = eventoAcademicoRepository
                .findByDataEventoBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                .filter(e -> e.getExcluidoEm() == null)
                .filter(e -> e.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                .filter(e -> ignorarEventoId == null || !ignorarEventoId.equals(e.getId()))
                .toList();
        Map<LocalDate, List<EventoAcademico>> eventosPorData = eventosPeriodo.stream()
                .filter(e -> e.getDataEvento() != null)
                .collect(Collectors.groupingBy(EventoAcademico::getDataEvento));

        // 6. Sessões de aula no período (todas não excluídas, para saber ativas E canceladas)
        List<SessaoAula> sessoesPeriodo = sessaoAulaRepository
                .findByDataAulaBetweenAndExcluidoEmIsNull(dataInicio, dataFim);
        Map<LocalDate, List<SessaoAula>> sessoesPorData = sessoesPeriodo.stream()
                .filter(s -> s.getDataAula() != null)
                .collect(Collectors.groupingBy(SessaoAula::getDataAula));

        // 7. Universo completo de ofertas para metadados + horários regulares
        Set<Long> todasOfertaIds = new HashSet<>();
        todasOfertaIds.add(ofertaAlvo.getId());
        todasOfertaIds.addAll(estudantesEmComumPorOferta.keySet());
        todasOfertaIds.addAll(ofertasDoDocenteIds);
        eventosPeriodo.stream().map(EventoAcademico::getOfertaDisciplinaId)
                .filter(Objects::nonNull).forEach(todasOfertaIds::add);
        sessoesPeriodo.stream().map(SessaoAula::getOfertaDisciplinaId)
                .filter(Objects::nonNull).forEach(todasOfertaIds::add);

        Map<Long, OfertaDisciplina> ofertasPorId = todasOfertaIds.isEmpty()
                ? Map.of()
                : ofertaDisciplinaRepository.findAllById(todasOfertaIds).stream()
                        .filter(o -> o.getId() != null)
                        .collect(Collectors.toMap(OfertaDisciplina::getId, Function.identity(), (a, b) -> a));

        Map<Long, List<HorarioOferta>> horariosPorOferta = todasOfertaIds.isEmpty()
                ? Map.of()
                : horarioOfertaRepository.findByOfertaDisciplinaIdInAndAtivoTrue(todasOfertaIds).stream()
                        .filter(h -> h.getOfertaDisciplinaId() != null && !Boolean.FALSE.equals(h.getAtivo()))
                        .collect(Collectors.groupingBy(HorarioOferta::getOfertaDisciplinaId));

        Set<Long> disciplinaIds = ofertasPorId.values().stream()
                .map(OfertaDisciplina::getDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Disciplina> disciplinasPorId = disciplinaIds.isEmpty()
                ? Map.of()
                : disciplinaRepository.findAllById(disciplinaIds).stream()
                        .filter(d -> d.getId() != null)
                        .collect(Collectors.toMap(Disciplina::getId, Function.identity(), (a, b) -> a));

        Set<Long> perfilDocenteIds = new HashSet<>();
        perfilDocenteIds.add(docente.getId());
        ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteResponsavelId)
                .filter(Objects::nonNull).forEach(perfilDocenteIds::add);
        ofertasPorId.values().stream().map(OfertaDisciplina::getDocenteApoioId)
                .filter(Objects::nonNull).forEach(perfilDocenteIds::add);
        sessoesPeriodo.stream().map(SessaoAula::getDocenteEfetivoId)
                .filter(Objects::nonNull).forEach(perfilDocenteIds::add);

        Map<Long, PerfilDocente> perfisDocentesPorId = perfilDocenteIds.isEmpty()
                ? Map.of()
                : perfilDocenteRepository.findAllById(perfilDocenteIds).stream()
                        .filter(p -> p.getId() != null)
                        .collect(Collectors.toMap(PerfilDocente::getId, Function.identity(), (a, b) -> a));

        Set<Long> usuarioIds = new HashSet<>();
        perfisDocentesPorId.values().stream().map(PerfilDocente::getUsuarioId)
                .filter(Objects::nonNull).forEach(usuarioIds::add);
        eventosPeriodo.stream().map(EventoAcademico::getCriadoPorUsuarioId)
                .filter(Objects::nonNull).forEach(usuarioIds::add);

        Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(usuarioIds).stream()
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

        // 8. Calendário institucional base e sábados letivos
        List<DiaCalendarioBase> diasPeriodo = ofertaAlvo.getPeriodoLetivoId() != null
                ? diaCalendarioBaseRepository.findByPeriodoLetivoIdAndDataReferenciaBetween(
                        ofertaAlvo.getPeriodoLetivoId(), dataInicio, dataFim)
                : List.of();
        Map<LocalDate, DiaCalendarioBase> diasCalendarioPorData = diasPeriodo.stream()
                .filter(d -> d.getDataReferencia() != null)
                .collect(Collectors.toMap(DiaCalendarioBase::getDataReferencia, Function.identity(), (a, b) -> a));

        Map<LocalDate, DiaSemanaEnum> sabadosPorData = new HashMap<>();
        List<SabadoReferencia> sabados = sabadoReferenciaRepository.findAll();
        if (sabados != null) {
            for (SabadoReferencia s : sabados) {
                if (s.getDataSabado() != null && s.getDiaSemanaReferencia() != null) {
                    sabadosPorData.putIfAbsent(s.getDataSabado(), s.getDiaSemanaReferencia());
                }
            }
        }

        return new ContextoAnaliseProva(
                faixasOficiais,
                faixasPorId,
                estudantesAlvoIds,
                intermunicipaisIds,
                menorHorarioSaida,
                perfisEstudantesPorId,
                ofertasPorEstudante,
                estudantesEmComumPorOferta,
                ofertasDoDocenteIds,
                ofertasPorId,
                horariosPorOferta,
                disciplinasPorId,
                perfisDocentesPorId,
                usuariosPorId,
                eventosPorData,
                sessoesPorData,
                diasCalendarioPorData,
                sabadosPorData
        );
    }

    private SugestaoDiaProvaItemDto avaliarCandidatoProva(
            OfertaDisciplina ofertaAlvo,
            PerfilDocente docenteAlvo,
            LocalDate data,
            DiaSemanaEnum diaSemanaEfetivo,
            boolean ehSabadoLetivo,
            FaixaHorarioCampus faixa,
            boolean impactaOutrosHorarios,
            int minutosExtensaoProva,
            ContextoAnaliseProva ctx) {

        int pontuacao = 100;
        List<String> justificativas = new ArrayList<>();
        List<ConflitoProvaDetectadoDto> conflitos = new ArrayList<>();

        List<SessaoAula> sessoesDoDia = ctx.sessoesPorData().getOrDefault(data, List.of());

        // Mapear ofertas com sessões materializadas no dia (para respeitar cancelamentos explícitos)
        Map<Long, List<SessaoAula>> sessoesPorOfertaNoDia = new HashMap<>();
        for (SessaoAula s : sessoesDoDia) {
            if (s.getOfertaDisciplinaId() != null) {
                sessoesPorOfertaNoDia.computeIfAbsent(s.getOfertaDisciplinaId(), k -> new ArrayList<>()).add(s);
            }
        }

        // Verificar se é horário regular da disciplina alvo
        boolean ehHorarioRegular = ofertaPossuiAulaAtivaNaFaixa(
                ofertaAlvo.getId(), diaSemanaEfetivo, faixa, sessoesPorOfertaNoDia, ctx);
        if (ehHorarioRegular) {
            justificativas.add("Horário regular da disciplina (" + formatarFaixaResumo(faixa) + ").");
        } else {
            pontuacao -= 10;
            justificativas.add("Fora do horário regular da disciplina.");
            if (ehSabadoLetivo) {
                pontuacao -= 5;
                justificativas.add("Sábado letivo fora do horário regular.");
            }
        }

        // (a.1) Conflito de horário do próprio docente autenticado
        boolean conflitoDocente = false;
        for (Long outraOfertaDocenteId : ctx.ofertasDoDocenteIds()) {
            if (outraOfertaDocenteId.equals(ofertaAlvo.getId())) {
                continue;
            }
            if (ofertaPossuiAulaAtivaNaFaixa(outraOfertaDocenteId, diaSemanaEfetivo, faixa, sessoesPorOfertaNoDia, ctx)) {
                conflitoDocente = true;
                OfertaDisciplina outraOferta = ctx.ofertasPorId().get(outraOfertaDocenteId);
                String discCod = extrairCodigoDisciplina(outraOferta, ctx.disciplinasPorId());
                String discNome = extrairNomeDisciplina(outraOferta, ctx.disciplinasPorId());
                conflitos.add(ConflitoProvaDetectadoDto.builder()
                        .tipoConflito(TIPO_CONFLITO_HORARIO_DOCENTE)
                        .severidade("CRITICA")
                        .ofertaConflitanteId(outraOfertaDocenteId)
                        .disciplinaCodigo(discCod)
                        .disciplinaNome(discNome)
                        .docenteConflitoId(docenteAlvo.getId())
                        .docenteConflitoUsuarioId(docenteAlvo.getUsuarioId())
                        .docenteConflitoNome(resolverNomeDocentePorPerfilId(docenteAlvo.getId(), ctx))
                        .qtdAlunosEmComum(0)
                        .faixaHorarioId(faixa.getId())
                        .faixaHorario(formatarFaixaResumo(faixa))
                        .dataConflito(data)
                        .descricao("Você já possui aula de " + discCod + " nesta mesma faixa horária.")
                        .build());
                justificativas.add("Docente já possui aula de " + discCod + " nesta faixa.");
            }
        }
        if (conflitoDocente) {
            pontuacao -= 50;
        }

        // (a.2) Conflito de horário dos estudantes matriculados (horarios_oferta + sessoes_aula ativas)
        Set<Long> alunosComConflitoHorario = new HashSet<>();
        Map<Long, Set<Long>> conflitoHorarioPorOferta = new LinkedHashMap<>();
        Set<String> disciplinasConflitantes = new LinkedHashSet<>();

        for (Long estId : ctx.estudantesAlvoIds()) {
            Set<Long> ofertasDoAluno = ctx.ofertasPorEstudante().getOrDefault(estId, Set.of());
            for (Long outraOfertaId : ofertasDoAluno) {
                if (outraOfertaId.equals(ofertaAlvo.getId())) {
                    continue;
                }
                if (ofertaPossuiAulaAtivaNaFaixa(outraOfertaId, diaSemanaEfetivo, faixa, sessoesPorOfertaNoDia, ctx)) {
                    alunosComConflitoHorario.add(estId);
                    conflitoHorarioPorOferta.computeIfAbsent(outraOfertaId, k -> new HashSet<>()).add(estId);
                }
            }
        }

        int totalMatriculados = ctx.estudantesAlvoIds().size();
        int qtdConflitoHorario = alunosComConflitoHorario.size();
        int qtdLivres = Math.max(0, totalMatriculados - qtdConflitoHorario);

        if (qtdConflitoHorario > 0) {
            double proporcao = totalMatriculados > 0 ? (double) qtdConflitoHorario / totalMatriculados : 1.0;
            if (proporcao >= 0.5) {
                pontuacao -= 45;
            } else if (proporcao >= 0.2) {
                pontuacao -= 35;
            } else {
                pontuacao -= 25;
            }
            for (Map.Entry<Long, Set<Long>> entry : conflitoHorarioPorOferta.entrySet()) {
                Long ofertaConflitoId = entry.getKey();
                int qtdComum = entry.getValue().size();
                OfertaDisciplina ofertaConf = ctx.ofertasPorId().get(ofertaConflitoId);
                String discCod = extrairCodigoDisciplina(ofertaConf, ctx.disciplinasPorId());
                String discNome = extrairNomeDisciplina(ofertaConf, ctx.disciplinasPorId());
                disciplinasConflitantes.add(discCod);

                Long docenteConfId = ofertaConf != null ? ofertaConf.getDocenteResponsavelId() : null;
                PerfilDocente perfilConf = docenteConfId != null ? ctx.perfisDocentesPorId().get(docenteConfId) : null;
                String docenteConfNome = resolverNomeDocentePorPerfilId(docenteConfId, ctx);

                conflitos.add(ConflitoProvaDetectadoDto.builder()
                        .tipoConflito(TIPO_CONFLITO_HORARIO_ALUNOS)
                        .severidade("CRITICA")
                        .tituloEvento("Aula de " + discCod + (discNome != null ? " - " + discNome : ""))
                        .ofertaConflitanteId(ofertaConflitoId)
                        .disciplinaCodigo(discCod)
                        .disciplinaNome(discNome)
                        .docenteConflitoId(docenteConfId)
                        .docenteConflitoUsuarioId(perfilConf != null ? perfilConf.getUsuarioId() : null)
                        .docenteConflitoNome(docenteConfNome)
                        .qtdAlunosEmComum(qtdComum)
                        .faixaHorarioId(faixa.getId())
                        .faixaHorario(formatarFaixaResumo(faixa))
                        .dataConflito(data)
                        .descricao(qtdComum + " estudante(s) têm aula de " + discCod + " na faixa " + faixa.getCodigo() + ".")
                        .build());
            }
            justificativas.add(qtdConflitoHorario + " de " + totalMatriculados
                    + " estudante(s) possuem conflito de horário com: " + String.join(", ", disciplinasConflitantes) + ".");
        } else if (totalMatriculados > 0) {
            justificativas.add("100% dos " + totalMatriculados + " estudante(s) matriculados livres nesta faixa.");
        }

        // (b) Outras provas, seminários, entregas e TCCs no MESMO DIA (sobrecarga avaliativa)
        List<EventoAcademico> eventosNoDia = ctx.eventosPorData().getOrDefault(data, List.of());
        int sobrecargasDetectadas = 0;
        for (EventoAcademico evento : eventosNoDia) {
            if (evento.getTipoEvento() == null || !TIPOS_AVALIATIVOS.contains(evento.getTipoEvento())) {
                continue;
            }
            if (ofertaAlvo.getId().equals(evento.getOfertaDisciplinaId())) {
                continue;
            }
            int qtdEmComum = contarAlunosEmComumComEvento(evento, ctx);
            if (qtdEmComum <= 0) {
                continue;
            }
            sobrecargasDetectadas++;
            pontuacao -= 30;

            OfertaDisciplina ofertaConf = evento.getOfertaDisciplinaId() != null
                    ? ctx.ofertasPorId().get(evento.getOfertaDisciplinaId())
                    : null;
            String discCod = extrairCodigoDisciplina(ofertaConf, ctx.disciplinasPorId());
            String discNome = extrairNomeDisciplina(ofertaConf, ctx.disciplinasPorId());
            Long docenteConfId = ofertaConf != null ? ofertaConf.getDocenteResponsavelId() : null;
            PerfilDocente perfilConf = docenteConfId != null ? ctx.perfisDocentesPorId().get(docenteConfId) : null;
            Long docenteConfUsuarioId = perfilConf != null
                    ? perfilConf.getUsuarioId()
                    : evento.getCriadoPorUsuarioId();
            String docenteConfNome = resolverNomeDocenteEvento(docenteConfId, evento.getCriadoPorUsuarioId(), ctx);

            FaixaHorarioCampus faixaEvento = evento.getFaixaHorarioId() != null
                    ? ctx.faixasPorId().get(evento.getFaixaHorarioId())
                    : null;
            String faixaEventoLabel = faixaEvento != null ? formatarFaixaResumo(faixaEvento) : null;

            conflitos.add(ConflitoProvaDetectadoDto.builder()
                    .tipoConflito(TIPO_CONFLITO_SOBRECARGA_MESMO_DIA)
                    .severidade("ALTA")
                    .eventoConflitanteId(evento.getId())
                    .tituloEvento(evento.getTitulo())
                    .ofertaConflitanteId(evento.getOfertaDisciplinaId())
                    .disciplinaCodigo(discCod)
                    .disciplinaNome(discNome)
                    .docenteConflitoId(docenteConfId)
                    .docenteConflitoUsuarioId(docenteConfUsuarioId)
                    .docenteConflitoNome(docenteConfNome)
                    .qtdAlunosEmComum(qtdEmComum)
                    .faixaHorarioId(evento.getFaixaHorarioId())
                    .faixaHorario(faixaEventoLabel)
                    .dataConflito(data)
                    .descricao("Já existe avaliação (" + evento.getTitulo() + ") de "
                            + (docenteConfNome != null ? docenteConfNome : "outro docente")
                            + " no mesmo dia com " + qtdEmComum + " estudante(s) em comum.")
                    .build());

            justificativas.add("Sobrecarga no mesmo dia: " + evento.getTitulo()
                    + (discCod != null ? " (" + discCod + ")" : "")
                    + " — " + qtdEmComum + " aluno(s) em comum (-30 pts).");
        }
        if (sobrecargasDetectadas == 0) {
            justificativas.add("Sem outras provas ou avaliações dos alunos neste dia.");
        }

        // (c) Impacto de extensão de tempo sobre a aula imediatamente seguinte (N12 -> N34, N34 -> N56)
        if (impactaOutrosHorarios || minutosExtensaoProva > 0) {
            FaixaHorarioCampus faixaSeguinte = resolverFaixaImediatamenteSeguinte(faixa, ctx.faixasOficiais());
            if (faixaSeguinte != null) {
                Map<Long, Set<Long>> ofertasImpactadasNaSeguinte = new LinkedHashMap<>();
                for (Long estId : ctx.estudantesAlvoIds()) {
                    Set<Long> ofertasDoAluno = ctx.ofertasPorEstudante().getOrDefault(estId, Set.of());
                    for (Long outraOfertaId : ofertasDoAluno) {
                        if (outraOfertaId.equals(ofertaAlvo.getId())) {
                            continue;
                        }
                        if (ofertaPossuiAulaAtivaNaFaixa(
                                outraOfertaId, diaSemanaEfetivo, faixaSeguinte, sessoesPorOfertaNoDia, ctx)) {
                            ofertasImpactadasNaSeguinte
                                    .computeIfAbsent(outraOfertaId, k -> new HashSet<>())
                                    .add(estId);
                        }
                    }
                }
                for (Map.Entry<Long, Set<Long>> entry : ofertasImpactadasNaSeguinte.entrySet()) {
                    Long ofertaSeguinteId = entry.getKey();
                    int qtdComum = entry.getValue().size();
                    pontuacao -= 20;

                    OfertaDisciplina ofertaSeg = ctx.ofertasPorId().get(ofertaSeguinteId);
                    String discCod = extrairCodigoDisciplina(ofertaSeg, ctx.disciplinasPorId());
                    String discNome = extrairNomeDisciplina(ofertaSeg, ctx.disciplinasPorId());
                    Long docenteSegId = ofertaSeg != null ? ofertaSeg.getDocenteResponsavelId() : null;
                    PerfilDocente perfilSeg = docenteSegId != null ? ctx.perfisDocentesPorId().get(docenteSegId) : null;
                    String docenteSegNome = resolverNomeDocentePorPerfilId(docenteSegId, ctx);

                    String sufixoMin = minutosExtensaoProva > 0 ? " (+" + minutosExtensaoProva + " min)" : "";
                    conflitos.add(ConflitoProvaDetectadoDto.builder()
                            .tipoConflito(TIPO_CONFLITO_EXTENSAO_AULA_SEGUINTE)
                            .severidade("ALTA")
                            .tituloEvento("Aula seguinte: " + discCod + (discNome != null ? " — " + discNome : ""))
                            .ofertaConflitanteId(ofertaSeguinteId)
                            .disciplinaCodigo(discCod)
                            .disciplinaNome(discNome)
                            .docenteConflitoId(docenteSegId)
                            .docenteConflitoUsuarioId(perfilSeg != null ? perfilSeg.getUsuarioId() : null)
                            .docenteConflitoNome(docenteSegNome)
                            .qtdAlunosEmComum(qtdComum)
                            .faixaHorarioId(faixaSeguinte.getId())
                            .faixaHorario(formatarFaixaResumo(faixaSeguinte))
                            .dataConflito(data)
                            .descricao("Extensão da prova" + sufixoMin + " impacta a aula seguinte de "
                                    + discCod + " (" + faixaSeguinte.getCodigo() + ") com "
                                    + qtdComum + " estudante(s) em comum.")
                            .build());

                    justificativas.add("Extensão" + sufixoMin + " impacta aula seguinte de " + discCod
                            + " (" + faixaSeguinte.getCodigo() + ") — " + qtdComum + " aluno(s) em comum.");
                }
            }
        }

        // (d) Rotina logística e deslocamento dos estudantes intermunicipais
        int qtdIntermunicipais = ctx.intermunicipaisIds().size();
        boolean intermunicipalTemOutraAulaNoDia = false;
        if (qtdIntermunicipais > 0 && !ehHorarioRegular) {
            for (Long estInterId : ctx.intermunicipaisIds()) {
                Set<Long> ofertasEst = ctx.ofertasPorEstudante().getOrDefault(estInterId, Set.of());
                for (Long outraOfertaId : ofertasEst) {
                    if (outraOfertaId.equals(ofertaAlvo.getId())) {
                        continue;
                    }
                    if (ofertaPossuiAlgumaAulaAtivaNoDia(outraOfertaId, diaSemanaEfetivo, sessoesPorOfertaNoDia, ctx)) {
                        intermunicipalTemOutraAulaNoDia = true;
                        break;
                    }
                }
                if (intermunicipalTemOutraAulaNoDia) {
                    break;
                }
            }
        }

        boolean aproveitaDeslocamento = qtdIntermunicipais == 0
                || ehHorarioRegular
                || intermunicipalTemOutraAulaNoDia;
        boolean geraDeslocamentoExclusivo = qtdIntermunicipais > 0
                && !ehHorarioRegular
                && !intermunicipalTemOutraAulaNoDia;

        if (geraDeslocamentoExclusivo) {
            pontuacao -= 15;
            justificativas.add("Gera deslocamento exclusivo para " + qtdIntermunicipais
                    + " estudante(s) intermunicipal(is).");
        } else if (qtdIntermunicipais > 0 && !ehHorarioRegular && aproveitaDeslocamento) {
            pontuacao = Math.min(100, pontuacao + 5);
            justificativas.add("Aproveita deslocamento de " + qtdIntermunicipais
                    + " estudante(s) intermunicipal(is) que já possuem aula neste dia.");
        } else if (qtdIntermunicipais > 0 && ehHorarioRegular) {
            String saidaTxt = ctx.menorHorarioSaida() != null
                    ? " (menor saída de casa: " + ctx.menorHorarioSaida().format(HORA_FMT) + ")"
                    : "";
            justificativas.add("Aproveita o dia regular dos " + qtdIntermunicipais
                    + " estudante(s) intermunicipal(is)" + saidaTxt + ".");
        }

        pontuacao = Math.max(0, Math.min(100, pontuacao));

        String classificacao;
        if (conflitoDocente || qtdConflitoHorario > 0 || pontuacao < 50) {
            classificacao = CLASSIFICACAO_CONFLITO;
        } else if (!conflitos.isEmpty() || geraDeslocamentoExclusivo || pontuacao < 80) {
            classificacao = CLASSIFICACAO_ATENCAO;
        } else {
            classificacao = CLASSIFICACAO_IDEAL;
        }

        DiaSemanaEnum diaSemanaNormal = converterDiaSemana(data.getDayOfWeek());
        String diaSemanaCodigo = diaSemanaEfetivo != null
                ? diaSemanaEfetivo.name()
                : (diaSemanaNormal != null ? diaSemanaNormal.name() : "DOMINGO");

        return SugestaoDiaProvaItemDto.builder()
                .data(data)
                .diaSemana(diaSemanaCodigo)
                .diaSemanaLabel(formatarDiaSemanaLabel(data.getDayOfWeek(), ehSabadoLetivo, diaSemanaEfetivo))
                .faixaHorarioId(faixa.getId())
                .faixaHorarioCodigo(faixa.getCodigo())
                .horaInicio(faixa.getHoraInicio())
                .horaFim(faixa.getHoraFim())
                .ehHorarioRegularDisciplina(ehHorarioRegular)
                .ehSabadoLetivo(ehSabadoLetivo)
                .pontuacao(pontuacao)
                .classificacao(classificacao)
                .qtdAlunosMatriculados(totalMatriculados)
                .qtdAlunosLivres(qtdLivres)
                .qtdAlunosConflitoHorario(qtdConflitoHorario)
                .disciplinasConflitantes(new ArrayList<>(disciplinasConflitantes))
                .qtdIntermunicipais(qtdIntermunicipais)
                .menorHorarioSaida(ctx.menorHorarioSaida())
                .aproveitaDeslocamento(aproveitaDeslocamento)
                .geraDeslocamentoExclusivo(geraDeslocamentoExclusivo)
                .justificativas(justificativas)
                .conflitosDetectados(conflitos)
                .build();
    }

    // ==================== Auxiliares de Domínio ====================

    private boolean ehDataValidaParaProva(LocalDate data, ContextoAnaliseProva ctx) {
        if (data == null || data.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return false;
        }
        DiaCalendarioBase diaBase = ctx.diasCalendarioPorData().get(data);
        if (diaBase != null) {
            if (Boolean.FALSE.equals(diaBase.getEhDiaLetivo())) {
                return false;
            }
            if (diaBase.getTipoDia() != null && TIPOS_DIA_NAO_LETIVO.contains(diaBase.getTipoDia())) {
                return false;
            }
        }
        if (data.getDayOfWeek() == DayOfWeek.SATURDAY) {
            boolean temSabadoRef = ctx.sabadosPorData().containsKey(data);
            boolean ehSabadoLetivoCalendario = diaBase != null
                    && Boolean.TRUE.equals(diaBase.getEhDiaLetivo())
                    && diaBase.getTipoDia() == TipoDiaCalendarioEnum.SABADO_LETIVO;
            return temSabadoRef || ehSabadoLetivoCalendario;
        }
        return true;
    }

    private boolean ofertaPossuiAulaAtivaNaFaixa(
            Long ofertaId,
            DiaSemanaEnum diaSemanaEfetivo,
            FaixaHorarioCampus faixaAlvo,
            Map<Long, List<SessaoAula>> sessoesPorOfertaNoDia,
            ContextoAnaliseProva ctx) {
        List<SessaoAula> sessoesOferta = sessoesPorOfertaNoDia.get(ofertaId);
        if (sessoesOferta != null && !sessoesOferta.isEmpty()) {
            for (SessaoAula s : sessoesOferta) {
                if (s.getStatus() != null && STATUS_SESSAO_INATIVOS.contains(s.getStatus())) {
                    continue;
                }
                FaixaHorarioCampus faixaSessao = s.getFaixaHorarioId() != null
                        ? ctx.faixasPorId().get(s.getFaixaHorarioId())
                        : null;
                if (faixasSobrepoem(faixaAlvo, s.getFaixaHorarioId(), faixaSessao)) {
                    return true;
                }
            }
            return false;
        }
        if (diaSemanaEfetivo == null) {
            return false;
        }
        List<HorarioOferta> horarios = ctx.horariosPorOferta().getOrDefault(ofertaId, List.of());
        for (HorarioOferta h : horarios) {
            if (h.getDiaSemana() != diaSemanaEfetivo || Boolean.FALSE.equals(h.getAtivo())) {
                continue;
            }
            FaixaHorarioCampus faixaHorario = h.getFaixaHorarioId() != null
                    ? ctx.faixasPorId().get(h.getFaixaHorarioId())
                    : null;
            if (faixasSobrepoem(faixaAlvo, h.getFaixaHorarioId(), faixaHorario)) {
                return true;
            }
        }
        return false;
    }

    private boolean ofertaPossuiAlgumaAulaAtivaNoDia(
            Long ofertaId,
            DiaSemanaEnum diaSemanaEfetivo,
            Map<Long, List<SessaoAula>> sessoesPorOfertaNoDia,
            ContextoAnaliseProva ctx) {
        List<SessaoAula> sessoesOferta = sessoesPorOfertaNoDia.get(ofertaId);
        if (sessoesOferta != null && !sessoesOferta.isEmpty()) {
            return sessoesOferta.stream()
                    .anyMatch(s -> s.getStatus() == null || !STATUS_SESSAO_INATIVOS.contains(s.getStatus()));
        }
        if (diaSemanaEfetivo == null) {
            return false;
        }
        return ctx.horariosPorOferta().getOrDefault(ofertaId, List.of()).stream()
                .anyMatch(h -> !Boolean.FALSE.equals(h.getAtivo()) && h.getDiaSemana() == diaSemanaEfetivo);
    }

    private int contarAlunosEmComumComEvento(EventoAcademico evento, ContextoAnaliseProva ctx) {
        if (evento.getOfertaDisciplinaId() != null) {
            return ctx.estudantesEmComumPorOferta()
                    .getOrDefault(evento.getOfertaDisciplinaId(), Set.of())
                    .size();
        }
        if (evento.getTurmaBaseId() != null) {
            int count = 0;
            for (Long estId : ctx.estudantesAlvoIds()) {
                PerfilEstudante est = ctx.perfisEstudantesPorId().get(estId);
                if (est != null && evento.getTurmaBaseId().equals(est.getTurmaBaseId())) {
                    count++;
                }
            }
            return count;
        }
        if (evento.getCursoId() != null) {
            int count = 0;
            for (Long estId : ctx.estudantesAlvoIds()) {
                PerfilEstudante est = ctx.perfisEstudantesPorId().get(estId);
                if (est != null && evento.getCursoId().equals(est.getCursoId())) {
                    count++;
                }
            }
            return count;
        }
        return 0;
    }

    private FaixaHorarioCampus resolverFaixaImediatamenteSeguinte(
            FaixaHorarioCampus faixaAtual, List<FaixaHorarioCampus> faixasOficiais) {
        if (faixaAtual == null || faixasOficiais == null || faixasOficiais.isEmpty()) {
            return null;
        }
        String codigoAtual = faixaAtual.getCodigo() != null
                ? faixaAtual.getCodigo().trim().toUpperCase(Locale.ROOT)
                : "";
        if ("N12".equals(codigoAtual)) {
            return faixasOficiais.stream()
                    .filter(f -> "N34".equalsIgnoreCase(f.getCodigo()))
                    .findFirst()
                    .orElse(null);
        }
        if ("N34".equals(codigoAtual)) {
            return faixasOficiais.stream()
                    .filter(f -> "N56".equalsIgnoreCase(f.getCodigo()))
                    .findFirst()
                    .orElse(null);
        }
        if ("N56".equals(codigoAtual)) {
            return null;
        }
        for (FaixaHorarioCampus candidata : faixasOficiais) {
            if (DocenteImpactoEnriquecimentoService.ehFaixaImediatamenteAnterior(faixaAtual, candidata)) {
                return candidata;
            }
        }
        return null;
    }

    private List<FaixaHorarioCampus> filtrarFaixasOficiaisSimples(
            List<FaixaHorarioCampus> todasAtivas, Curso curso) {
        if (todasAtivas == null || todasAtivas.isEmpty()) {
            return List.of();
        }
        TurnoEnum turnoPreferencial = (curso != null && curso.getTurnoPadrao() != null)
                ? curso.getTurnoPadrao()
                : TurnoEnum.NOTURNO;

        if (turnoPreferencial == TurnoEnum.NOTURNO) {
            List<FaixaHorarioCampus> noturnasOficiais = todasAtivas.stream()
                    .filter(f -> f.getCodigo() != null
                            && CODIGOS_FAIXAS_NOTURNAS_OFICIAIS.contains(f.getCodigo().trim().toUpperCase(Locale.ROOT)))
                    .sorted(Comparator.comparing(
                            FaixaHorarioCampus::getOrdem, Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            if (!noturnasOficiais.isEmpty()) {
                return noturnasOficiais;
            }
        }

        List<FaixaHorarioCampus> doTurnoSimples = todasAtivas.stream()
                .filter(f -> f.getTurno() == turnoPreferencial)
                .filter(f -> f.getQuantidadeTempos() == null || f.getQuantidadeTempos() <= 2)
                .sorted(Comparator.comparing(
                        FaixaHorarioCampus::getOrdem, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        if (!doTurnoSimples.isEmpty()) {
            return doTurnoSimples;
        }

        return todasAtivas.stream()
                .filter(f -> f.getQuantidadeTempos() == null || f.getQuantidadeTempos() <= 2)
                .sorted(Comparator.comparing(
                        FaixaHorarioCampus::getOrdem, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private boolean faixasSobrepoem(
            FaixaHorarioCampus faixaA, Long faixaBId, FaixaHorarioCampus faixaB) {
        if (faixaA == null) {
            return false;
        }
        if (faixaA.getId() != null && faixaA.getId().equals(faixaBId)) {
            return true;
        }
        if (faixaB != null
                && faixaA.getHoraInicio() != null && faixaA.getHoraFim() != null
                && faixaB.getHoraInicio() != null && faixaB.getHoraFim() != null) {
            return faixaA.getHoraInicio().isBefore(faixaB.getHoraFim())
                    && faixaB.getHoraInicio().isBefore(faixaA.getHoraFim());
        }
        return false;
    }

    private FaixaHorarioCampus resolverFaixaHorario(DocenteProvaRequestDto dto) {
        if (dto.getFaixaHorarioId() != null) {
            return faixaHorarioCampusRepository.findById(dto.getFaixaHorarioId())
                    .orElseThrow(() -> new BusinessException(
                            "Faixa de horário não encontrada para o id: " + dto.getFaixaHorarioId()));
        }
        if (dto.getFaixaHorarioCodigo() != null && !dto.getFaixaHorarioCodigo().isBlank()) {
            return faixaHorarioCampusRepository.findByCodigoIgnoreCase(dto.getFaixaHorarioCodigo().trim())
                    .orElseThrow(() -> new BusinessException(
                            "Faixa de horário não encontrada para o código: " + dto.getFaixaHorarioCodigo()));
        }
        if (dto.getHoraInicio() != null) {
            List<FaixaHorarioCampus> ativas = faixaHorarioCampusRepository.findByAtivaTrueOrderByOrdemAsc();
            for (FaixaHorarioCampus f : ativas) {
                if (dto.getHoraInicio().equals(f.getHoraInicio())
                        && (dto.getHoraFim() == null || dto.getHoraFim().equals(f.getHoraFim()))) {
                    return f;
                }
            }
            for (FaixaHorarioCampus f : ativas) {
                if (f.getHoraInicio() != null && f.getHoraFim() != null
                        && !dto.getHoraInicio().isBefore(f.getHoraInicio())
                        && dto.getHoraInicio().isBefore(f.getHoraFim())
                        && (f.getQuantidadeTempos() == null || f.getQuantidadeTempos() <= 2)) {
                    return f;
                }
            }
        }
        return null;
    }

    private TipoEventoAcademicoEnum resolverTipoEvento(String tipoBruto) {
        if (tipoBruto == null || tipoBruto.isBlank()) {
            return TipoEventoAcademicoEnum.PROVA_PRESENCIAL;
        }
        String norm = Normalizer.normalize(tipoBruto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        return switch (norm) {
            case "PROVA", "PROVA_PRESENCIAL", "AVALIACAO", "EXAME" -> TipoEventoAcademicoEnum.PROVA_PRESENCIAL;
            case "APRESENTACAO", "SEMINARIO" -> TipoEventoAcademicoEnum.SEMINARIO;
            case "ENTREGA", "ENTREGA_TRABALHO", "TRABALHO", "ATIVIDADE" -> TipoEventoAcademicoEnum.ENTREGA_TRABALHO;
            case "DEFESA_TCC", "TCC" -> TipoEventoAcademicoEnum.DEFESA_TCC;
            case "AULA_CAMPO" -> TipoEventoAcademicoEnum.AULA_CAMPO;
            default -> throw new BusinessException(
                    "Tipo de avaliação inválido: '" + tipoBruto
                            + "'. Valores aceitos: PROVA_PRESENCIAL, SEMINARIO, ENTREGA_TRABALHO, DEFESA_TCC ou AULA_CAMPO.");
        };
    }

    private PerfilDocente resolverDocenteAtivoObrigatorio(Long usuarioAutenticadoId) {
        if (usuarioAutenticadoId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException("Usuário autenticado não encontrado."));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        PerfilDocente perfil = perfilDocenteRepository.findByUsuarioId(usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException(
                        "Acesso restrito a docentes com perfil ativo cadastrado."));
        if (!Boolean.TRUE.equals(perfil.getAtivo())) {
            throw new BusinessException("Perfil docente inativo.");
        }
        return perfil;
    }

    private OfertaDisciplina validarEObterOfertaDoDocente(Long ofertaDisciplinaId, Long perfilDocenteId) {
        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(ofertaDisciplinaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaDisciplinaId));
        if (Boolean.FALSE.equals(oferta.getAtiva())) {
            throw new BusinessException("A oferta de disciplina informada está inativa.");
        }
        boolean pertence = perfilDocenteId.equals(oferta.getDocenteResponsavelId())
                || perfilDocenteId.equals(oferta.getDocenteApoioId());
        if (!pertence) {
            throw new BusinessException(
                    "Acesso negado: a oferta de disciplina informada não pertence ao docente autenticado.");
        }
        return oferta;
    }

    private DocenteProvaResponseDto montarProvaResponseDto(
            EventoAcademico evento,
            OfertaDisciplina oferta,
            Disciplina disciplina,
            FaixaHorarioCampus faixa,
            String docenteNome,
            List<ConflitoProvaDetectadoDto> conflitos) {
        return DocenteProvaResponseDto.builder()
                .id(evento.getId())
                .cursoId(evento.getCursoId())
                .ofertaDisciplinaId(evento.getOfertaDisciplinaId())
                .turmaBaseId(evento.getTurmaBaseId())
                .criadoPorUsuarioId(evento.getCriadoPorUsuarioId())
                .camada(evento.getCamada())
                .tipoEvento(evento.getTipoEvento())
                .status(evento.getStatus())
                .titulo(evento.getTitulo())
                .descricao(evento.getDescricao())
                .dataEvento(evento.getDataEvento())
                .faixaHorarioId(evento.getFaixaHorarioId())
                .faixaHorarioCodigo(faixa != null ? faixa.getCodigo() : null)
                .horaInicio(faixa != null ? faixa.getHoraInicio() : null)
                .horaFim(faixa != null ? faixa.getHoraFim() : null)
                .pesoNota(evento.getPesoNota())
                .localEvento(evento.getLocalEvento())
                .impactaOutrosHorarios(evento.getImpactaOutrosHorarios())
                .minutosExtensaoProva(evento.getMinutosExtensaoProva())
                .possuiConflitoDetectado(evento.getPossuiConflitoDetectado())
                .disciplinaCodigo(disciplina != null
                        ? disciplina.getCodigo()
                        : (oferta != null ? oferta.getCodigoOferta() : null))
                .disciplinaNome(disciplina != null ? disciplina.getNome() : null)
                .docenteNome(docenteNome)
                .conflitosDetectados(conflitos != null ? conflitos : List.of())
                .build();
    }

    private boolean ehIntermunicipal(PerfilEstudante est) {
        if (Boolean.TRUE.equals(est.getUtilizaTransporteIntermunicipal())) {
            return true;
        }
        if (est.getCidadeResidencia() == null || est.getCidadeResidencia().isBlank()) {
            return false;
        }
        String norm = Normalizer.normalize(est.getCidadeResidencia().trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT);
        return !norm.equals("irece");
    }

    private String extrairCodigoDisciplina(OfertaDisciplina oferta, Map<Long, Disciplina> disciplinasPorId) {
        if (oferta == null) {
            return null;
        }
        Disciplina d = oferta.getDisciplinaId() != null ? disciplinasPorId.get(oferta.getDisciplinaId()) : null;
        if (d != null && d.getCodigo() != null && !d.getCodigo().isBlank()) {
            return d.getCodigo().trim();
        }
        return oferta.getCodigoOferta();
    }

    private String extrairNomeDisciplina(OfertaDisciplina oferta, Map<Long, Disciplina> disciplinasPorId) {
        if (oferta == null) {
            return null;
        }
        Disciplina d = oferta.getDisciplinaId() != null ? disciplinasPorId.get(oferta.getDisciplinaId()) : null;
        return d != null ? d.getNome() : oferta.getCodigoOferta();
    }

    private String resolverNomeDocentePorPerfilId(Long perfilDocenteId, ContextoAnaliseProva ctx) {
        if (perfilDocenteId == null) {
            return null;
        }
        PerfilDocente perfil = ctx.perfisDocentesPorId().get(perfilDocenteId);
        if (perfil == null || perfil.getUsuarioId() == null) {
            return null;
        }
        Usuario usuario = ctx.usuariosPorId().get(perfil.getUsuarioId());
        return PerfilDocenteService.formatarNomeDocenteReal(usuario);
    }

    private String resolverNomeDocenteEvento(
            Long perfilDocenteId, Long criadoPorUsuarioId, ContextoAnaliseProva ctx) {
        String porPerfil = resolverNomeDocentePorPerfilId(perfilDocenteId, ctx);
        if (porPerfil != null) {
            return porPerfil;
        }
        if (criadoPorUsuarioId != null) {
            Usuario u = ctx.usuariosPorId().get(criadoPorUsuarioId);
            return PerfilDocenteService.formatarNomeDocenteReal(u);
        }
        return null;
    }

    private String extrairNomeCompletoReal(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        if (usuario.getNomeCompleto() != null && !usuario.getNomeCompleto().isBlank()) {
            return usuario.getNomeCompleto().trim();
        }
        if (usuario.getNomeExibicao() != null && !usuario.getNomeExibicao().isBlank()) {
            return usuario.getNomeExibicao().trim();
        }
        return usuario.getLogin();
    }

    private String formatarFaixaResumo(FaixaHorarioCampus faixa) {
        if (faixa == null) {
            return null;
        }
        if (faixa.getHoraInicio() != null && faixa.getHoraFim() != null) {
            return faixa.getCodigo() + " (" + faixa.getHoraInicio().format(HORA_FMT)
                    + "–" + faixa.getHoraFim().format(HORA_FMT) + ")";
        }
        return faixa.getCodigo();
    }

    private DiaSemanaEnum resolverDiaSemanaEfetivo(
            LocalDate data, Map<LocalDate, DiaSemanaEnum> sabadosPorData) {
        if (data == null) {
            return null;
        }
        if (data.getDayOfWeek() == DayOfWeek.SATURDAY && sabadosPorData.containsKey(data)) {
            return sabadosPorData.get(data);
        }
        return converterDiaSemana(data.getDayOfWeek());
    }

    private DiaSemanaEnum converterDiaSemana(DayOfWeek dow) {
        return switch (dow) {
            case MONDAY -> DiaSemanaEnum.SEGUNDA;
            case TUESDAY -> DiaSemanaEnum.TERCA;
            case WEDNESDAY -> DiaSemanaEnum.QUARTA;
            case THURSDAY -> DiaSemanaEnum.QUINTA;
            case FRIDAY -> DiaSemanaEnum.SEXTA;
            case SATURDAY -> DiaSemanaEnum.SABADO;
            case SUNDAY -> null;
        };
    }

    private String formatarDiaSemanaLabel(
            DayOfWeek dow, boolean ehSabadoLetivo, DiaSemanaEnum diaRef) {
        if (ehSabadoLetivo && diaRef != null && diaRef != DiaSemanaEnum.SABADO) {
            return "Sábado letivo (ref. " + labelDiaEnum(diaRef) + ")";
        }
        return switch (dow) {
            case MONDAY -> "Segunda-feira";
            case TUESDAY -> "Terça-feira";
            case WEDNESDAY -> "Quarta-feira";
            case THURSDAY -> "Quinta-feira";
            case FRIDAY -> "Sexta-feira";
            case SATURDAY -> "Sábado";
            case SUNDAY -> "Domingo";
        };
    }

    private String labelDiaEnum(DiaSemanaEnum dia) {
        return switch (dia) {
            case SEGUNDA -> "Segunda";
            case TERCA -> "Terça";
            case QUARTA -> "Quarta";
            case QUINTA -> "Quinta";
            case SEXTA -> "Sexta";
            case SABADO -> "Sábado";
        };
    }

    private record ContextoAnaliseProva(
            List<FaixaHorarioCampus> faixasOficiais,
            Map<Long, FaixaHorarioCampus> faixasPorId,
            Set<Long> estudantesAlvoIds,
            Set<Long> intermunicipaisIds,
            LocalTime menorHorarioSaida,
            Map<Long, PerfilEstudante> perfisEstudantesPorId,
            Map<Long, Set<Long>> ofertasPorEstudante,
            Map<Long, Set<Long>> estudantesEmComumPorOferta,
            Set<Long> ofertasDoDocenteIds,
            Map<Long, OfertaDisciplina> ofertasPorId,
            Map<Long, List<HorarioOferta>> horariosPorOferta,
            Map<Long, Disciplina> disciplinasPorId,
            Map<Long, PerfilDocente> perfisDocentesPorId,
            Map<Long, Usuario> usuariosPorId,
            Map<LocalDate, List<EventoAcademico>> eventosPorData,
            Map<LocalDate, List<SessaoAula>> sessoesPorData,
            Map<LocalDate, DiaCalendarioBase> diasCalendarioPorData,
            Map<LocalDate, DiaSemanaEnum> sabadosPorData
    ) {
    }
}
