package br.com.ifba.docente.service;

import br.com.ifba.agenda.dto.MinhaAgendaEventoDto;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.disciplina.entity.Disciplina;
import br.com.ifba.disciplina.repository.DisciplinaRepository;
import br.com.ifba.docente.dto.AlunoHorarioDeslocamentoDto;
import br.com.ifba.docente.dto.CalendarioTurmasDocenteResponseDto;
import br.com.ifba.docente.dto.DocenteMaterialPostRequestDto;
import br.com.ifba.docente.dto.OfertaAlunosResponseDto;
import br.com.ifba.docente.dto.SessaoAlunosHorariosResponseDto;
import br.com.ifba.docente.entity.DocenteCurso;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.DocenteCursoRepository;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.controller.PublicAgendaController;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
import br.com.ifba.infrastructure.enums.DiaSemanaEnum;
import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.enums.TipoDiaCalendarioEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.enums.TipoMaterialClassroomEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.material.entity.MaterialClassroom;
import br.com.ifba.material.repository.MaterialClassroomRepository;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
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
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementação do serviço operacional dedicado ao perfil DOCENTE (padrão PRG04).
 * <p>
 * Garante validação estrita de propriedade de ofertas/sessões, cálculo em tempo real de
 * horários de deslocamento e aula única dos alunos matriculados, publicação/remoção de
 * materiais em {@code materiais_classroom} e consulta do Calendário das Turmas restrita
 * aos cursos vinculados em {@code docentes_cursos}.
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class DocenteOperacionalService implements DocenteOperacionalIService {

    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 2100;

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_INATIVOS_PRESENCIAL = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_SESSAO_CANCELADOS = EnumSet.of(
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.NEGADA
    );

    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final DocenteCursoRepository docenteCursoRepository;
    private final CursoRepository cursoRepository;
    private final DisciplinaRepository disciplinaRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final MatriculaRepository matriculaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final MaterialClassroomRepository materialClassroomRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final DiaCalendarioBaseRepository diaCalendarioBaseRepository;
    private final SabadoReferenciaRepository sabadoReferenciaRepository;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final ScopedRbacService scopedRbacService;

    @Override
    @Transactional(readOnly = true)
    public SessaoAlunosHorariosResponseDto listarAlunosHorariosDaSessao(
            Long sessaoId, Long usuarioAutenticadoId) {
        if (sessaoId == null) {
            throw new BusinessException("O identificador da sessão de aula é obrigatório.");
        }
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        SessaoAula sessao = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(sessaoId)
                .orElseThrow(() -> new BusinessException(
                        "Sessão de aula não encontrada para o id: " + sessaoId));

        OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(sessao.getOfertaDisciplinaId())
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + sessao.getOfertaDisciplinaId()));

        validarAutorizacaoSessao(usuario, sessao, oferta);

        Disciplina disciplina = oferta.getDisciplinaId() != null
                ? disciplinaRepository.findById(oferta.getDisciplinaId()).orElse(null)
                : null;

        boolean sessaoInativa = STATUS_INATIVOS_PRESENCIAL.contains(sessao.getStatus());
        CalculoDeslocamentoOferta calculo = calcularDeslocamentoDaOfertaNaData(
                oferta.getId(), sessao.getDataAula(), sessao.getId(), sessaoInativa);

        NivelAlertaDeslocamentoEnum nivelAlerta;
        if (sessaoInativa) {
            nivelAlerta = NivelAlertaDeslocamentoEnum.VIAGEM_CANCELADA_TOTAL;
        } else if (calculo.qtdAlunosAulaUnica() > 0) {
            nivelAlerta = NivelAlertaDeslocamentoEnum.ATENCAO_AULA_UNICA;
        } else {
            nivelAlerta = NivelAlertaDeslocamentoEnum.NORMAL;
        }

        log.info("Consulta de alunos/horários da sessão id={} (ofertaId={}): total={}, deslocamento={}, aulaUnica={}",
                sessaoId, oferta.getId(), calculo.qtdAlunosTotal(),
                calculo.qtdAlunosDeslocamento(), calculo.qtdAlunosAulaUnica());

        return new SessaoAlunosHorariosResponseDto(
                sessao.getId(),
                oferta.getId(),
                disciplina != null ? disciplina.getCodigo() : null,
                disciplina != null ? disciplina.getNome() : null,
                sessao.getDataAula(),
                sessao.getStatus(),
                calculo.qtdAlunosTotal(),
                calculo.qtdAlunosDeslocamento(),
                calculo.menorHorarioSaida(),
                sessaoInativa ? 0 : calculo.qtdAlunosAulaUnica(),
                sessaoInativa ? null : calculo.menorSaidaAulaUnica(),
                nivelAlerta,
                calculo.alunos()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public OfertaAlunosResponseDto listarAlunosDaOferta(
            Long ofertaId, LocalDate dataReferencia, Long usuarioAutenticadoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        OfertaDisciplina oferta = obterOfertaExistente(ofertaId);
        validarAutorizacaoOferta(usuario, oferta);

        LocalDate dataEfetiva = (dataReferencia != null) ? dataReferencia : LocalDate.now();
        Disciplina disciplina = oferta.getDisciplinaId() != null
                ? disciplinaRepository.findById(oferta.getDisciplinaId()).orElse(null)
                : null;

        List<SessaoAula> sessoesOfertaNoDia = sessaoAulaRepository
                .findByDataAulaAndExcluidoEmIsNull(dataEfetiva).stream()
                .filter(s -> oferta.getId().equals(s.getOfertaDisciplinaId()))
                .filter(s -> !STATUS_INATIVOS_PRESENCIAL.contains(s.getStatus()))
                .toList();

        Long sessaoReferenciaId = sessoesOfertaNoDia.isEmpty() ? null : sessoesOfertaNoDia.get(0).getId();
        boolean sessaoInativa = sessaoReferenciaId == null;

        CalculoDeslocamentoOferta calculo = calcularDeslocamentoDaOfertaNaData(
                oferta.getId(), dataEfetiva, sessaoReferenciaId, sessaoInativa);

        log.info("Consulta de alunos da oferta id={} (data={}): total={}, deslocamento={}",
                ofertaId, dataEfetiva, calculo.qtdAlunosTotal(), calculo.qtdAlunosDeslocamento());

        return new OfertaAlunosResponseDto(
                oferta.getId(),
                oferta.getCursoId(),
                disciplina != null ? disciplina.getCodigo() : null,
                disciplina != null ? disciplina.getNome() : null,
                oferta.getDiarioSuap(),
                dataEfetiva,
                calculo.qtdAlunosTotal(),
                calculo.qtdAlunosDeslocamento(),
                calculo.menorHorarioSaida(),
                calculo.qtdAlunosAulaUnica(),
                calculo.menorSaidaAulaUnica(),
                calculo.alunos()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaterialClassroom> listarMateriaisDaOferta(Long ofertaId, Long usuarioAutenticadoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        OfertaDisciplina oferta = obterOfertaExistente(ofertaId);
        validarAutorizacaoOferta(usuario, oferta);

        List<MaterialClassroom> materiais = new ArrayList<>(
                materialClassroomRepository.findByOfertaDisciplinaId(ofertaId, Pageable.unpaged()).getContent());

        materiais.sort(Comparator
                .comparing(MaterialClassroom::getAtualizadoEm, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(MaterialClassroom::getId, Comparator.nullsLast(Comparator.reverseOrder())));

        enriquecerStatusEmbedding(materiais);
        log.info("Listando {} material(is) da oferta id={} para usuarioId={}",
                materiais.size(), ofertaId, usuarioAutenticadoId);
        return materiais;
    }

    @Override
    @Transactional
    public MaterialClassroom publicarMaterialNaOferta(
            Long ofertaId, DocenteMaterialPostRequestDto dto, Long usuarioAutenticadoId) {
        if (dto == null) {
            throw new BusinessException("Os dados do material são obrigatórios.");
        }
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        OfertaDisciplina oferta = obterOfertaExistente(ofertaId);
        validarAutorizacaoOferta(usuario, oferta);

        String titulo = dto.getTitulo() != null ? dto.getTitulo().trim() : "";
        if (titulo.isBlank()) {
            throw new BusinessException("O título do material é obrigatório.");
        }

        String conteudo = dto.getConteudoExtraido() != null ? dto.getConteudoExtraido().trim() : "";
        if (conteudo.isBlank()) {
            throw new BusinessException("O conteúdo ou resumo do material é obrigatório.");
        }

        String urlValidada = null;
        if (dto.getUrlOriginal() != null && !dto.getUrlOriginal().isBlank()) {
            urlValidada = validarUrlHttpSegura(dto.getUrlOriginal());
        }

        String externalId = (dto.getExternalActivityId() != null && !dto.getExternalActivityId().isBlank())
                ? dto.getExternalActivityId().trim()
                : "DOCENTE-" + UUID.randomUUID();

        if (materialClassroomRepository.existsByOfertaDisciplinaIdAndExternalActivityId(ofertaId, externalId)) {
            throw new BusinessException(
                    "Já existe um material cadastrado para esta oferta com o identificador externo informado.");
        }

        MaterialClassroom material = new MaterialClassroom();
        material.setOfertaDisciplinaId(ofertaId);
        material.setExternalActivityId(externalId);
        material.setTipoMaterial(dto.getTipoMaterial() != null
                ? dto.getTipoMaterial()
                : TipoMaterialClassroomEnum.MATERIAL_APOIO);
        material.setTitulo(titulo);
        material.setConteudoExtraido(conteudo);
        material.setResumoIa(dto.getResumoIa() != null && !dto.getResumoIa().isBlank()
                ? dto.getResumoIa().trim()
                : null);
        material.setUrlOriginal(urlValidada);
        material.setDataPublicacaoOrigem(OffsetDateTime.now());
        material.setDataEntregaLimite(dto.getDataEntregaLimite());

        MaterialClassroom salvo = materialClassroomRepository.save(material);
        salvo.setEmbeddingIndexado(Boolean.FALSE);
        log.info("Material id={} publicado pelo docente usuarioId={} na ofertaId={}",
                salvo.getId(), usuarioAutenticadoId, ofertaId);
        return salvo;
    }

    @Override
    @Transactional
    public void removerMaterialDoDocente(Long materialId, Long usuarioAutenticadoId) {
        if (materialId == null) {
            throw new BusinessException("O identificador do material é obrigatório.");
        }
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);
        MaterialClassroom material = materialClassroomRepository.findById(materialId)
                .orElseThrow(() -> new BusinessException(
                        "Material da turma não encontrado para o id: " + materialId));

        OfertaDisciplina oferta = obterOfertaExistente(material.getOfertaDisciplinaId());
        validarAutorizacaoOferta(usuario, oferta);

        materialClassroomRepository.delete(material);
        log.info("Material id={} removido pelo docente usuarioId={} na ofertaId={}",
                materialId, usuarioAutenticadoId, oferta.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarioTurmasDocenteResponseDto consultarCalendarioTurmas(
            Long usuarioAutenticadoId, Integer ano, Integer mes, Long cursoId) {
        Usuario usuario = obterUsuarioAtivo(usuarioAutenticadoId);

        LocalDate hoje = LocalDate.now();
        int anoEfetivo = (ano != null) ? ano : hoje.getYear();
        int mesEfetivo = (mes != null) ? mes : hoje.getMonthValue();
        if (anoEfetivo < ANO_MINIMO || anoEfetivo > ANO_MAXIMO) {
            throw new BusinessException("O parâmetro 'ano' deve estar entre 2000 e 2100.");
        }
        if (mesEfetivo < 1 || mesEfetivo > 12) {
            throw new BusinessException("O parâmetro 'mes' deve estar entre 1 e 12.");
        }

        YearMonth competencia = YearMonth.of(anoEfetivo, mesEfetivo);
        LocalDate dataInicio = competencia.atDay(1);
        LocalDate dataFim = competencia.atEndOfMonth();

        PerfilDocente perfilDocente = perfilDocenteRepository.findByUsuarioId(usuarioAutenticadoId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElse(null);

        Set<Long> cursosPermitidosIds;
        Set<Long> minhasOfertasIds;
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            cursosPermitidosIds = cursoRepository.findAll().stream()
                    .filter(c -> Boolean.TRUE.equals(c.getAtivo()))
                    .map(Curso::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            minhasOfertasIds = Set.of();
        } else if (usuario.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE) {
            if (perfilDocente == null) {
                return new CalendarioTurmasDocenteResponseDto(anoEfetivo, mesEfetivo, cursoId, List.of(), List.of());
            }
            cursosPermitidosIds = docenteCursoRepository.findByPerfilDocenteIdAndAtivoTrue(perfilDocente.getId())
                    .stream()
                    .map(DocenteCurso::getCursoId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            minhasOfertasIds = ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocente.getId())
                    .stream()
                    .map(OfertaDisciplina::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        } else {
            cursosPermitidosIds = scopedRbacService.obterCursosPermitidos(usuarioAutenticadoId);
            minhasOfertasIds = Set.of();
        }

        if (cursoId != null && !cursosPermitidosIds.contains(cursoId)) {
            throw new BusinessException(
                    "Acesso negado: o docente não possui vínculo ativo com o curso ID: " + cursoId);
        }

        List<Curso> cursosDisponiveisEntidades = cursosPermitidosIds.isEmpty()
                ? List.of()
                : cursoRepository.findAllById(cursosPermitidosIds).stream()
                        .filter(c -> Boolean.TRUE.equals(c.getAtivo()))
                        .sorted(Comparator.comparing(
                                c -> c.getSigla() != null ? c.getSigla() : "",
                                String.CASE_INSENSITIVE_ORDER))
                        .toList();

        Map<Long, Curso> cursosPorId = cursosDisponiveisEntidades.stream()
                .filter(c -> c.getId() != null)
                .collect(Collectors.toMap(Curso::getId, Function.identity(), (a, b) -> a));

        Set<Long> cursosConsultaIds = (cursoId != null)
                ? Set.of(cursoId)
                : cursosPorId.keySet();

        Set<Long> modalidadesConsultaIds = cursosDisponiveisEntidades.stream()
                .filter(c -> cursosConsultaIds.contains(c.getId()))
                .map(Curso::getModalidadeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, FaixaHorarioCampus> faixasPorId = faixaHorarioCampusRepository.findAll().stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(FaixaHorarioCampus::getId, Function.identity(), (a, b) -> a));

        List<MinhaAgendaEventoDto> itens = new ArrayList<>();

        // 1. Dias institucionais e Sábados Letivos SEM DUPLICIDADE por data
        if (!modalidadesConsultaIds.isEmpty()) {
            Map<LocalDate, SabadoReferencia> sabadosPorData = new LinkedHashMap<>();
            sabadoReferenciaRepository.findAll().stream()
                    .filter(s -> s.getDataSabado() != null
                            && !s.getDataSabado().isBefore(dataInicio)
                            && !s.getDataSabado().isAfter(dataFim))
                    .filter(s -> s.getModalidadeId() != null
                            && modalidadesConsultaIds.contains(s.getModalidadeId()))
                    .sorted(Comparator.comparing(SabadoReferencia::getDataSabado)
                            .thenComparing(SabadoReferencia::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .forEach(s -> sabadosPorData.putIfAbsent(s.getDataSabado(), s));

            for (SabadoReferencia sabado : sabadosPorData.values()) {
                itens.add(new MinhaAgendaEventoDto(
                        "sabado-" + sabado.getId(),
                        formatarTituloSabado(sabado),
                        sabado.getDataSabado(),
                        TipoDiaCalendarioEnum.SABADO_LETIVO.name(),
                        "CAMADA_1",
                        "CONFIRMADO",
                        null,
                        null,
                        null,
                        null,
                        "INSTITUCIONAL",
                        TipoDiaCalendarioEnum.SABADO_LETIVO.name(),
                        null,
                        null,
                        sabado.getObservacao(),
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
                ));
            }

            Map<String, DiaCalendarioBase> diasUnicos = new LinkedHashMap<>();
            diaCalendarioBaseRepository.findAll().stream()
                    .filter(d -> d.getDataReferencia() != null
                            && !d.getDataReferencia().isBefore(dataInicio)
                            && !d.getDataReferencia().isAfter(dataFim))
                    .filter(d -> d.getModalidadeId() != null
                            && modalidadesConsultaIds.contains(d.getModalidadeId()))
                    .filter(d -> d.getTipoDia() != TipoDiaCalendarioEnum.LETIVO
                            || (d.getTitulo() != null && !d.getTitulo().isBlank()))
                    .filter(d -> !(d.getTipoDia() == TipoDiaCalendarioEnum.SABADO_LETIVO
                            && sabadosPorData.containsKey(d.getDataReferencia())))
                    .sorted(Comparator.comparing(DiaCalendarioBase::getDataReferencia)
                            .thenComparing(DiaCalendarioBase::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .forEach(d -> {
                        String chave = d.getTipoDia() == TipoDiaCalendarioEnum.SABADO_LETIVO
                                ? d.getDataReferencia() + "|SABADO_LETIVO"
                                : d.getDataReferencia() + "|" + d.getTipoDia() + "|"
                                        + (d.getTitulo() != null ? d.getTitulo().trim().toUpperCase(Locale.ROOT) : "");
                        diasUnicos.putIfAbsent(chave, d);
                    });

            for (DiaCalendarioBase dia : diasUnicos.values()) {
                String tipoDia = dia.getTipoDia() != null
                        ? dia.getTipoDia().name()
                        : TipoDiaCalendarioEnum.EVENTO_INSTITUCIONAL.name();
                String titulo = (dia.getTitulo() != null && !dia.getTitulo().isBlank())
                        ? dia.getTitulo().trim()
                        : tipoDia;
                itens.add(new MinhaAgendaEventoDto(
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
                        "INSTITUCIONAL",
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
                ));
            }
        }

        // 2. Eventos acadêmicos dos cursos do docente (inclui provas/atividades de outros docentes para evitar conflitos)
        List<EventoAcademico> eventosCursos = eventoAcademicoRepository
                .findByDataEventoBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                .filter(e -> e.getExcluidoEm() == null)
                .filter(e -> e.getStatus() != StatusEventoAcademicoEnum.CANCELADO)
                .filter(e -> {
                    if (e.getCursoId() != null) {
                        return cursosConsultaIds.contains(e.getCursoId());
                    }
                    return e.getCamada() == CamadaEventoEnum.GERAL_CAMPUS
                            || e.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL;
                })
                .toList();

        for (EventoAcademico evento : eventosCursos) {
            Curso curso = evento.getCursoId() != null ? cursosPorId.get(evento.getCursoId()) : null;
            String cursoSigla = extrairCodigoPublicoCurso(curso);
            FaixaHorarioCampus faixa = evento.getFaixaHorarioId() != null
                    ? faixasPorId.get(evento.getFaixaHorarioId())
                    : null;
            boolean ehMinha = (evento.getOfertaDisciplinaId() != null
                    && minhasOfertasIds.contains(evento.getOfertaDisciplinaId()))
                    || usuarioAutenticadoId.equals(evento.getCriadoPorUsuarioId());
            boolean ehEventoDa = evento.getTipoEvento() == TipoEventoAcademicoEnum.EVENTO_ESTUDANTIL;
            boolean ehDaConjunto = ehEventoDa && evento.getCursoId() == null;
            String camadaAgenda = evento.getCamada() == CamadaEventoEnum.GERAL_CAMPUS
                    ? "CAMADA_1"
                    : (evento.getCamada() == CamadaEventoEnum.DISCIPLINA ? "CAMADA_3" : "CAMADA_2B");

            itens.add(new MinhaAgendaEventoDto(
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
                    "ACADEMICO",
                    evento.getTipoEvento() != null ? evento.getTipoEvento().name() : null,
                    evento.getOfertaDisciplinaId(),
                    null,
                    evento.getDescricao(),
                    faixa != null ? faixa.getHoraInicio() : null,
                    faixa != null ? faixa.getHoraFim() : null,
                    null,
                    Boolean.FALSE,
                    Boolean.FALSE,
                    Boolean.FALSE,
                    ehEventoDa,
                    ehDaConjunto,
                    ehEventoDa ? (ehDaConjunto ? "CONJUNTO" : "CURSO") : null,
                    ehMinha
            ));
        }

        // 3. Sessões de aula dos cursos do docente, marcando claramente ehMinhaDisciplina
        List<SessaoAula> sessoesCursos = sessaoAulaRepository
                .findByDataAulaBetweenAndExcluidoEmIsNull(dataInicio, dataFim).stream()
                .filter(s -> s.getExcluidoEm() == null)
                .filter(s -> s.getStatus() != null && !STATUS_SESSAO_CANCELADOS.contains(s.getStatus()))
                .filter(s -> s.getCursoId() != null && cursosConsultaIds.contains(s.getCursoId()))
                .toList();

        if (!sessoesCursos.isEmpty()) {
            Set<Long> ofertaIds = sessoesCursos.stream()
                    .map(SessaoAula::getOfertaDisciplinaId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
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

            Long perfilDocenteId = perfilDocente != null ? perfilDocente.getId() : null;
            for (SessaoAula sessao : sessoesCursos) {
                Curso curso = cursosPorId.get(sessao.getCursoId());
                String cursoSigla = extrairCodigoPublicoCurso(curso);
                OfertaDisciplina oferta = sessao.getOfertaDisciplinaId() != null
                        ? ofertasPorId.get(sessao.getOfertaDisciplinaId())
                        : null;
                Disciplina disciplina = (oferta != null && oferta.getDisciplinaId() != null)
                        ? disciplinasPorId.get(oferta.getDisciplinaId())
                        : null;
                FaixaHorarioCampus faixa = sessao.getFaixaHorarioId() != null
                        ? faixasPorId.get(sessao.getFaixaHorarioId())
                        : null;

                boolean ehMinha = (perfilDocenteId != null && perfilDocenteId.equals(sessao.getDocenteEfetivoId()))
                        || (sessao.getOfertaDisciplinaId() != null
                        && minhasOfertasIds.contains(sessao.getOfertaDisciplinaId()));

                itens.add(new MinhaAgendaEventoDto(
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
                        "AULA",
                        "AULA",
                        sessao.getOfertaDisciplinaId(),
                        disciplina != null ? disciplina.getNome() : null,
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
                        ehMinha
                ));
            }
        }

        List<MinhaAgendaEventoDto> ordenados = itens.stream()
                .sorted(Comparator
                        .comparing(MinhaAgendaEventoDto::dataEvento, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(MinhaAgendaEventoDto::horaInicio, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(MinhaAgendaEventoDto::camada, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(MinhaAgendaEventoDto::titulo, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();

        List<PublicAgendaController.PublicAgendaCursoDto> cursosDtos = cursosDisponiveisEntidades.stream()
                .map(c -> new PublicAgendaController.PublicAgendaCursoDto(
                        extrairCodigoPublicoCurso(c),
                        c.getSigla(),
                        c.getNome(),
                        c.getCorTemaHex()
                ))
                .toList();

        log.info("Calendário das Turmas consultado: usuarioId={}, cursos={}, ano={}, mes={}, totalItens={}",
                usuarioAutenticadoId, cursosPermitidosIds.size(), anoEfetivo, mesEfetivo, ordenados.size());

        return new CalendarioTurmasDocenteResponseDto(
                anoEfetivo,
                mesEfetivo,
                cursoId,
                cursosDtos,
                ordenados
        );
    }

    private CalculoDeslocamentoOferta calcularDeslocamentoDaOfertaNaData(
            Long ofertaId, LocalDate dataReferencia, Long sessaoAlvoId, boolean sessaoAlvoInativa) {
        List<Matricula> matriculasOferta = matriculaRepository
                .findByOfertaDisciplinaIdAndStatus(ofertaId, StatusMatriculaEnum.CURSANDO);

        if (matriculasOferta.isEmpty()) {
            return new CalculoDeslocamentoOferta(0, 0, null, 0, null, List.of());
        }

        Set<Long> estudantesOfertaIds = matriculasOferta.stream()
                .map(Matricula::getPerfilEstudanteId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, PerfilEstudante> perfisAtivosPorId = estudantesOfertaIds.isEmpty()
                ? Map.of()
                : perfilEstudanteRepository.findAllById(estudantesOfertaIds).stream()
                        .filter(p -> p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                        .collect(Collectors.toMap(PerfilEstudante::getId, Function.identity(), (a, b) -> a));

        if (perfisAtivosPorId.isEmpty()) {
            return new CalculoDeslocamentoOferta(0, 0, null, 0, null, List.of());
        }

        Set<Long> usuarioIds = perfisAtivosPorId.values().stream()
                .map(PerfilEstudante::getUsuarioId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Usuario> usuariosPorId = usuarioIds.isEmpty()
                ? Map.of()
                : usuarioRepository.findAllById(usuarioIds).stream()
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));

        // Apura todas as sessões presenciais ativas na dataReferencia para identificar aulaUnicaHoje
        Map<Long, Set<Long>> sessoesAtivasPorEstudante = new HashMap<>();
        if (dataReferencia != null && !sessaoAlvoInativa && sessaoAlvoId != null) {
            List<SessaoAula> sessoesAtivasNoDia = sessaoAulaRepository
                    .findByDataAulaAndExcluidoEmIsNull(dataReferencia).stream()
                    .filter(s -> !STATUS_INATIVOS_PRESENCIAL.contains(s.getStatus()))
                    .toList();

            Set<Long> todasOfertasDoDia = sessoesAtivasNoDia.stream()
                    .map(SessaoAula::getOfertaDisciplinaId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            Map<Long, Set<Long>> estudantesPorOfertaDoDia = new HashMap<>();
            if (!todasOfertasDoDia.isEmpty()) {
                for (Matricula m : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                        todasOfertasDoDia, StatusMatriculaEnum.CURSANDO)) {
                    if (m.getOfertaDisciplinaId() != null && m.getPerfilEstudanteId() != null) {
                        estudantesPorOfertaDoDia
                                .computeIfAbsent(m.getOfertaDisciplinaId(), k -> new HashSet<>())
                                .add(m.getPerfilEstudanteId());
                    }
                }
            }

            for (SessaoAula sessaoAtiva : sessoesAtivasNoDia) {
                Set<Long> inscritos = estudantesPorOfertaDoDia.getOrDefault(
                        sessaoAtiva.getOfertaDisciplinaId(), Set.of());
                for (Long estudanteId : inscritos) {
                    if (perfisAtivosPorId.containsKey(estudanteId)) {
                        sessoesAtivasPorEstudante
                                .computeIfAbsent(estudanteId, k -> new HashSet<>())
                                .add(sessaoAtiva.getId());
                    }
                }
            }
        }

        int qtdTotal = 0;
        int qtdDeslocamento = 0;
        int qtdAulaUnica = 0;
        LocalTime menorSaidaGeral = null;
        LocalTime menorSaidaUnica = null;
        List<AlunoHorarioDeslocamentoDto> alunos = new ArrayList<>();

        for (PerfilEstudante perfil : perfisAtivosPorId.values()) {
            qtdTotal++;
            LocalTime horarioSaida = perfil.getHorarioSaidaCasa();
            boolean intermunicipal = Boolean.TRUE.equals(perfil.getUtilizaTransporteIntermunicipal());
            boolean emDeslocamento = intermunicipal || horarioSaida != null;

            if (horarioSaida != null) {
                menorSaidaGeral = minimoHorario(menorSaidaGeral, horarioSaida);
            }
            if (emDeslocamento) {
                qtdDeslocamento++;
            }

            boolean aulaUnicaHoje = false;
            if (!sessaoAlvoInativa && sessaoAlvoId != null) {
                Set<Long> sessoesDoAluno = sessoesAtivasPorEstudante.getOrDefault(perfil.getId(), Set.of());
                if (sessoesDoAluno.size() == 1 && sessoesDoAluno.contains(sessaoAlvoId)) {
                    aulaUnicaHoje = true;
                    qtdAulaUnica++;
                    menorSaidaUnica = minimoHorario(menorSaidaUnica, horarioSaida);
                }
            }

            Usuario usuarioEstudante = usuariosPorId.get(perfil.getUsuarioId());
            String nome = (usuarioEstudante != null && usuarioEstudante.getNomeCompleto() != null
                    && !usuarioEstudante.getNomeCompleto().isBlank())
                    ? usuarioEstudante.getNomeCompleto()
                    : (usuarioEstudante != null ? usuarioEstudante.getNomeExibicao() : "Estudante #" + perfil.getId());

            alunos.add(new AlunoHorarioDeslocamentoDto(
                    perfil.getId(),
                    perfil.getUsuarioId(),
                    nome,
                    perfil.getCidadeResidencia(),
                    horarioSaida,
                    perfil.getTempoMedioDeslocamentoMin(),
                    perfil.getMeioTransporte(),
                    intermunicipal,
                    aulaUnicaHoje
            ));
        }

        alunos.sort(Comparator
                .comparing(AlunoHorarioDeslocamentoDto::getHorarioSaidaCasa,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(AlunoHorarioDeslocamentoDto::getNome,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));

        return new CalculoDeslocamentoOferta(
                qtdTotal, qtdDeslocamento, menorSaidaGeral, qtdAulaUnica, menorSaidaUnica, alunos);
    }

    private void validarAutorizacaoSessao(Usuario usuario, SessaoAula sessao, OfertaDisciplina oferta) {
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO
                && scopedRbacService.possuiPermissaoAdminCurso(usuario.getId(), oferta.getCursoId())) {
            return;
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE) {
            PerfilDocente perfilDocente = obterPerfilDocenteAtivo(usuario.getId());
            Long docenteId = perfilDocente.getId();
            boolean donoSessao = docenteId.equals(sessao.getDocenteEfetivoId())
                    || docenteId.equals(oferta.getDocenteResponsavelId())
                    || docenteId.equals(oferta.getDocenteApoioId());
            if (donoSessao) {
                return;
            }
        }
        throw new BusinessException(
                "Acesso negado: o docente autenticado não possui vínculo com esta sessão de aula.");
    }

    private void validarAutorizacaoOferta(Usuario usuario, OfertaDisciplina oferta) {
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.SUPER_ADMIN) {
            return;
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.ADMIN_CURSO
                && scopedRbacService.possuiPermissaoAdminCurso(usuario.getId(), oferta.getCursoId())) {
            return;
        }
        if (usuario.getPapelPrincipal() == PapelUsuarioEnum.DOCENTE) {
            PerfilDocente perfilDocente = obterPerfilDocenteAtivo(usuario.getId());
            Long docenteId = perfilDocente.getId();
            boolean donoOferta = docenteId.equals(oferta.getDocenteResponsavelId())
                    || docenteId.equals(oferta.getDocenteApoioId());
            if (donoOferta) {
                return;
            }
        }
        throw new BusinessException(
                "Acesso negado: o docente autenticado não é responsável nem docente de apoio desta oferta.");
    }

    private Usuario obterUsuarioAtivo(Long usuarioId) {
        if (usuarioId == null) {
            throw new BusinessException("Usuário não autenticado.");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException("Usuário não encontrado para o id: " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessException("Conta de usuário inativa.");
        }
        return usuario;
    }

    private PerfilDocente obterPerfilDocenteAtivo(Long usuarioId) {
        return perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElseThrow(() -> new BusinessException(
                        "Perfil docente ativo não encontrado para o usuário autenticado."));
    }

    private OfertaDisciplina obterOfertaExistente(Long ofertaId) {
        if (ofertaId == null) {
            throw new BusinessException("O identificador da oferta de disciplina é obrigatório.");
        }
        return ofertaDisciplinaRepository.findById(ofertaId)
                .orElseThrow(() -> new BusinessException(
                        "Oferta de disciplina não encontrada para o id: " + ofertaId));
    }

    private String validarUrlHttpSegura(String url) {
        String limpa = url.trim();
        try {
            URI uri = URI.create(limpa);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if (!"https".equals(scheme) && !"http".equals(scheme)) {
                throw new BusinessException("A URL original do material deve utilizar protocolo HTTP ou HTTPS.");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BusinessException("A URL original informada para o material é inválida.");
            }
            return limpa;
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("A URL original informada para o material é inválida.");
        }
    }

    private void enriquecerStatusEmbedding(List<MaterialClassroom> materiais) {
        if (materiais == null || materiais.isEmpty()) {
            return;
        }
        List<Long> ids = materiais.stream()
                .map(MaterialClassroom::getId)
                .filter(Objects::nonNull)
                .toList();
        if (ids.isEmpty()) {
            return;
        }
        Set<Long> indexados = new HashSet<>(materialClassroomRepository.findIdsComEmbeddingIndexado(ids));
        for (MaterialClassroom material : materiais) {
            material.setEmbeddingIndexado(indexados.contains(material.getId()));
        }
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

    private String extrairCodigoPublicoCurso(Curso curso) {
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

    private String formatarTituloDisciplina(Disciplina disciplina) {
        if (disciplina == null) {
            return "Sessão de Aula";
        }
        String sigla = disciplina.getSigla() != null ? disciplina.getSigla().trim() : "";
        String nome = disciplina.getNome() != null ? disciplina.getNome().trim() : "";
        if (!sigla.isEmpty() && !nome.isEmpty()) {
            return sigla + " · " + nome;
        }
        return !nome.isEmpty() ? nome : (!sigla.isEmpty() ? sigla : "Sessão de Aula");
    }

    private String formatarTituloSabado(SabadoReferencia sabado) {
        DiaSemanaEnum diaRef = sabado.getDiaSemanaReferencia();
        if (diaRef == null) {
            return "Sábado Letivo";
        }
        String rotuloDia = switch (diaRef) {
            case SEGUNDA -> "Segunda-feira";
            case TERCA -> "Terça-feira";
            case QUARTA -> "Quarta-feira";
            case QUINTA -> "Quinta-feira";
            case SEXTA -> "Sexta-feira";
            case SABADO -> "Sábado";
        };
        return "Sábado Letivo (horário de " + rotuloDia + ")";
    }

    private record CalculoDeslocamentoOferta(
            int qtdAlunosTotal,
            int qtdAlunosDeslocamento,
            LocalTime menorHorarioSaida,
            int qtdAlunosAulaUnica,
            LocalTime menorSaidaAulaUnica,
            List<AlunoHorarioDeslocamentoDto> alunos
    ) {
    }
}
