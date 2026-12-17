package br.com.ifba.evento.controller;

import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.evento.dto.PublicAgendaEventoDto;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.DiaCalendarioBase;
import br.com.ifba.periodoletivo.repository.DiaCalendarioBaseRepository;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Controlador REST público e somente leitura para a Agenda Mensal Pública do IFBA (ADS e MIND).
 * <p>
 * Expõe exclusivamente registros não excluídos e não cancelados das camadas públicas
 * (Camada 1 institucional, Camada 2A de aulas e Camada 2B geral do curso / provas propagadas),
 * garantindo conformidade estrita com a LGPD (zero dados pessoais, zero Camada 4 e zero NAPNE).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/public")
@RequiredArgsConstructor
@Log4j2
public class PublicAgendaController {

    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 2100;
    private static final Pattern PADRAO_CODIGO_CURSO = Pattern.compile("^[A-Za-z0-9_-]{1,30}$");
    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_CANCELADOS = EnumSet.of(
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.NEGADA
    );

    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final CursoRepository cursoRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;

    /**
     * Consulta a Agenda Mensal Pública do IFBA (somente leitura) para o mês/ano e curso opcional.
     *
     * @author Equipe SincronIF
     * @apiNote Endpoint público LGPD-compliant (Camadas 1, 2A e 2B, zero dados pessoais, zero Camada 4, zero NAPNE).
     * @param ano Ano de referência opcional (padrão: ano corrente; intervalo 2000..2100).
     * @param mes Mês de referência opcional (padrão: mês corrente; intervalo 1..12).
     * @param cursoCodigo Código ou sigla opcional do curso ativo para filtro (ex.: ADS ou MIND).
     * @return ResponseEntity contendo os cursos ativos disponíveis para filtro e a lista de eventos públicos do mês (200 OK).
     */
    @GetMapping(path = "/agenda-mes", produces = MediaType.APPLICATION_JSON_VALUE)
    @Transactional(readOnly = true)
    public ResponseEntity<PublicAgendaMesResponseDto> consultarAgendaMes(
            @RequestParam(name = "ano", required = false) final Integer ano,
            @RequestParam(name = "mes", required = false) final Integer mes,
            @RequestParam(name = "cursoCodigo", required = false) final String cursoCodigo) {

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

        final List<PublicAgendaCursoDto> cursosPublicos = cursosAtivos.stream()
                .map(curso -> new PublicAgendaCursoDto(
                        extrairCodigoPublicoCurso(curso),
                        curso.getSigla(),
                        curso.getNome(),
                        curso.getCorTemaHex()
                ))
                .toList();

        final Curso cursoFiltrado = (cursoCodigoNormalizado == null)
                ? null
                : cursosAtivos.stream()
                        .filter(curso -> correspondeAoCodigoCurso(curso, cursoCodigoNormalizado))
                        .findFirst()
                        .orElse(null);

        if (cursoCodigoNormalizado != null && cursoFiltrado == null) {
            log.info("Consulta pública de agenda mensal sem curso ativo correspondente: ano={}, mes={}, cursoCodigo={}",
                    anoEfetivo, mesEfetivo, cursoCodigoNormalizado);
            final PublicAgendaMesResponseDto respostaVazia = new PublicAgendaMesResponseDto(
                    anoEfetivo,
                    mesEfetivo,
                    cursoCodigoNormalizado,
                    cursosPublicos,
                    List.of()
            );
            return ResponseEntity.status(HttpStatus.OK).body(respostaVazia);
        }

        final Long cursoFiltradoId = (cursoFiltrado != null) ? cursoFiltrado.getId() : null;
        final Long modalidadeFiltradaId = (cursoFiltrado != null) ? cursoFiltrado.getModalidadeId() : null;

        final Map<Long, String> faixasCodigoPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(faixa -> faixa.getId() != null && faixa.getCodigo() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, FaixaHorarioCampus::getCodigo, (a, b) -> a));

        final List<PublicAgendaEventoDto> eventosPublicos = new ArrayList<>();

        // Camada 1: Marcos do calendário acadêmico base institucional (ocultando datas anteriores a hoje)
        final List<PublicAgendaEventoDto> marcosCalendario = diaCalendarioBaseRepository.findAll().stream()
                .filter(dia -> dia.getDataReferencia() != null
                        && !dia.getDataReferencia().isBefore(dataInicio)
                        && !dia.getDataReferencia().isAfter(dataFim)
                        && !dia.getDataReferencia().isBefore(hoje))
                .filter(dia -> dia.getTipoDia() != TipoDiaCalendarioEnum.LETIVO
                        || (dia.getTitulo() != null && !dia.getTitulo().isBlank()))
                .filter(dia -> modalidadeFiltradaId == null
                        || modalidadeFiltradaId.equals(dia.getModalidadeId()))
                .map(this::mapearDiaCalendarioParaDto)
                .toList();
        eventosPublicos.addAll(marcosCalendario);

        // Camada 1 (GERAL_CAMPUS) e Camada 2B (GERAL_CURSO + provas/impactos propagados da Camada 3)
        final List<EventoAcademico> eventosAcademicosEntidades = eventoAcademicoRepository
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

        // Camada 2A: Sessões diárias de aula (não excluídas, não passadas — preservando NEGADA/CANCELADA visíveis em vermelho)
        final List<SessaoAula> sessoesPublicas = sessaoAulaRepository
                .findByDataAulaBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                .filter(sessao -> sessao.getExcluidoEm() == null)
                .filter(sessao -> sessao.getDataAula() != null && !sessao.getDataAula().isBefore(hoje))
                .filter(sessao -> sessao.getCursoId() != null && cursosAtivosPorId.containsKey(sessao.getCursoId()))
                .filter(sessao -> cursoFiltradoId == null || cursoFiltradoId.equals(sessao.getCursoId()))
                .toList();

        final Set<Long> ofertaIds = new java.util.HashSet<>();
        eventosAcademicosEntidades.stream()
                .map(EventoAcademico::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .forEach(ofertaIds::add);
        sessoesPublicas.stream()
                .map(SessaoAula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .forEach(ofertaIds::add);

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

        final List<PublicAgendaEventoDto> eventosAcademicosPublicos = eventosAcademicosEntidades.stream()
                .map(evento -> mapearEventoAcademicoParaDto(
                        evento,
                        cursosAtivosPorId,
                        faixasCodigoPorId,
                        ofertasPorId,
                        disciplinasPorId))
                .toList();
        eventosPublicos.addAll(eventosAcademicosPublicos);

        if (!sessoesPublicas.isEmpty()) {
            final List<PublicAgendaEventoDto> sessoesDto = sessoesPublicas.stream()
                    .map(sessao -> mapearSessaoAulaParaDto(
                            sessao,
                            cursosAtivosPorId,
                            faixasCodigoPorId,
                            ofertasPorId,
                            disciplinasPorId))
                    .toList();
            eventosPublicos.addAll(sessoesDto);
        }

        final List<PublicAgendaEventoDto> eventosOrdenados = eventosPublicos.stream()
                .sorted(Comparator
                        .comparing(PublicAgendaEventoDto::dataEvento, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PublicAgendaEventoDto::faixaHorarioCodigo, Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(PublicAgendaEventoDto::camada, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(PublicAgendaEventoDto::titulo, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();

        final String cursoCodigoResposta = (cursoFiltrado != null)
                ? extrairCodigoPublicoCurso(cursoFiltrado)
                : null;

        log.info("Agenda mensal pública consultada: ano={}, mes={}, curso={}, totalEventos={}",
                anoEfetivo, mesEfetivo, cursoCodigoResposta, eventosOrdenados.size());

        final PublicAgendaMesResponseDto resposta = new PublicAgendaMesResponseDto(
                anoEfetivo,
                mesEfetivo,
                cursoCodigoResposta,
                cursosPublicos,
                eventosOrdenados
        );
        return ResponseEntity.status(HttpStatus.OK).body(resposta);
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
        return curso.getCodigo() != null ? curso.getCodigo().trim().toUpperCase(Locale.ROOT) : null;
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

    private PublicAgendaEventoDto mapearDiaCalendarioParaDto(final DiaCalendarioBase dia) {
        final String tipoDia = (dia.getTipoDia() != null)
                ? dia.getTipoDia().name()
                : TipoDiaCalendarioEnum.EVENTO_INSTITUCIONAL.name();
        final String titulo = (dia.getTitulo() != null && !dia.getTitulo().isBlank())
                ? dia.getTitulo().trim()
                : formatarRotuloTipoDia(dia.getTipoDia());

        return new PublicAgendaEventoDto(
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
                Boolean.FALSE,
                Boolean.FALSE,
                null
        );
    }

    private PublicAgendaEventoDto mapearEventoAcademicoParaDto(
            final EventoAcademico evento,
            final Map<Long, Curso> cursosAtivosPorId,
            final Map<Long, String> faixasCodigoPorId,
            final Map<Long, OfertaDisciplina> ofertasPorId,
            final Map<Long, Disciplina> disciplinasPorId) {
        final Curso curso = (evento.getCursoId() != null) ? cursosAtivosPorId.get(evento.getCursoId()) : null;
        final String cursoSigla = extrairCodigoPublicoCurso(curso);
        final String camadaPublica = (evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS)
                ? "CAMADA_1"
                : "CAMADA_2B";
        final String faixaCodigo = (evento.getFaixaHorarioId() != null)
                ? faixasCodigoPorId.get(evento.getFaixaHorarioId())
                : null;
        final boolean ehEventoDa = evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL;
        final boolean ehDaConjunto = ehEventoDa && evento.getCursoId() == null;
        final String escopoDa = ehEventoDa ? (ehDaConjunto ? "CONJUNTO" : "CURSO") : null;
        final OfertaDisciplina oferta = (evento.getOfertaDisciplinaId() != null)
                ? ofertasPorId.get(evento.getOfertaDisciplinaId())
                : null;
        final Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;
        final String disciplinaCodigo = extrairCodigoDisciplina(disciplina, oferta);
        final String disciplinaNome = (disciplina != null && disciplina.getNome() != null)
                ? disciplina.getNome().trim()
                : null;

        return new PublicAgendaEventoDto(
                "evento-" + evento.getId(),
                evento.getTitulo(),
                evento.getDataEvento(),
                evento.getTipoEvento() != null ? evento.getTipoEvento().name() : null,
                camadaPublica,
                evento.getStatus() != null ? evento.getStatus().name() : null,
                cursoSigla,
                cursoSigla,
                curso != null ? curso.getNome() : null,
                faixaCodigo,
                ehEventoDa,
                ehDaConjunto,
                escopoDa,
                disciplinaCodigo,
                disciplinaNome
        );
    }

    private PublicAgendaEventoDto mapearSessaoAulaParaDto(
            final SessaoAula sessao,
            final Map<Long, Curso> cursosAtivosPorId,
            final Map<Long, String> faixasCodigoPorId,
            final Map<Long, OfertaDisciplina> ofertasPorId,
            final Map<Long, Disciplina> disciplinasPorId) {
        final Curso curso = cursosAtivosPorId.get(sessao.getCursoId());
        final String cursoSigla = extrairCodigoPublicoCurso(curso);
        final OfertaDisciplina oferta = (sessao.getOfertaDisciplinaId() != null)
                ? ofertasPorId.get(sessao.getOfertaDisciplinaId())
                : null;
        final Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                ? disciplinasPorId.get(oferta.getDisciplinaId())
                : null;

        final String tituloAula = formatarTituloDisciplina(disciplina);
        final String faixaCodigo = (sessao.getFaixaHorarioId() != null)
                ? faixasCodigoPorId.get(sessao.getFaixaHorarioId())
                : null;
        final String disciplinaCodigo = extrairCodigoDisciplina(disciplina, oferta);
        final String disciplinaNome = (disciplina != null && disciplina.getNome() != null)
                ? disciplina.getNome().trim()
                : null;

        final boolean ehCancelada = sessao.getStatus() != null
                && STATUS_SESSAO_CANCELADOS.contains(sessao.getStatus());
        final String categoriaSessao = ehCancelada ? "AULA_CANCELADA" : "AULA";

        return new PublicAgendaEventoDto(
                "sessao-" + sessao.getId(),
                tituloAula,
                sessao.getDataAula(),
                "AULA",
                "CAMADA_2A",
                sessao.getStatus() != null ? sessao.getStatus().name() : null,
                cursoSigla,
                cursoSigla,
                curso != null ? curso.getNome() : null,
                faixaCodigo,
                Boolean.FALSE,
                Boolean.FALSE,
                null,
                disciplinaCodigo,
                disciplinaNome,
                categoriaSessao,
                sessao.getComentarioDocente(),
                sessao.getComentarioDocente()
        );
    }

    private String extrairCodigoDisciplina(final Disciplina disciplina, final OfertaDisciplina oferta) {
        if (disciplina != null) {
            if (disciplina.getCodigo() != null && !disciplina.getCodigo().isBlank()) {
                return disciplina.getCodigo().trim().toUpperCase(Locale.ROOT);
            }
            if (disciplina.getSigla() != null && !disciplina.getSigla().isBlank()) {
                return disciplina.getSigla().trim().toUpperCase(Locale.ROOT);
            }
        }
        if (oferta != null && oferta.getCodigoOferta() != null && !oferta.getCodigoOferta().isBlank()) {
            return oferta.getCodigoOferta().trim().toUpperCase(Locale.ROOT);
        }
        return null;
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

    /**
     * DTO público mínimo de curso ativo para composição do filtro da Agenda Mensal Pública.
     *
     * @author Equipe SincronIF
     */
    public record PublicAgendaCursoDto(
            @JsonProperty("codigo")
            String codigo,

            @JsonProperty("sigla")
            String sigla,

            @JsonProperty("nome")
            String nome,

            @JsonProperty("corTemaHex")
            String corTemaHex
    ) {
    }

    /**
     * Envelope de resposta da Agenda Mensal Pública contendo competência, cursos ativos
     * para filtro e a lista de eventos públicos mínimos das Camadas 1, 2A e 2B.
     *
     * @author Equipe SincronIF
     */
    public record PublicAgendaMesResponseDto(
            @JsonProperty("ano")
            int ano,

            @JsonProperty("mes")
            int mes,

            @JsonProperty("cursoCodigo")
            String cursoCodigo,

            @JsonProperty("cursos")
            List<PublicAgendaCursoDto> cursos,

            @JsonProperty("eventos")
            List<PublicAgendaEventoDto> eventos
    ) {
    }
}
