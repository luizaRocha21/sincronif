package br.com.ifba.pessoal.service;

import br.com.ifba.auditoria.service.AuditoriaLogIService;
import br.com.ifba.classroom.entity.ClassroomAtividade;
import br.com.ifba.classroom.entity.ClassroomTurma;
import br.com.ifba.classroom.repository.ClassroomAtividadeRepository;
import br.com.ifba.classroom.repository.ClassroomTurmaRepository;
import br.com.ifba.curso.entity.Curso;
import br.com.ifba.curso.repository.CursoRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.evento.repository.EventoAcademicoRepository;
import br.com.ifba.infrastructure.enums.AcaoAuditoriaEnum;
import br.com.ifba.infrastructure.enums.CategoriaEventoPessoalEnum;
import br.com.ifba.infrastructure.enums.TipoEventoAcademicoEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.ScopedRbacService;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.periodoletivo.entity.PeriodoLetivo;
import br.com.ifba.periodoletivo.repository.PeriodoLetivoRepository;
import br.com.ifba.pessoal.dto.GerarMarcosTccRequestDto;
import br.com.ifba.pessoal.dto.ProgressoCategoriaComplementarDto;
import br.com.ifba.pessoal.dto.ProgressoComplementarResponseDto;
import br.com.ifba.pessoal.entity.EventoPessoal;
import br.com.ifba.pessoal.repository.EventoPessoalRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementação do serviço de regras de negócio para {@link EventoPessoal} (Camada 4),
 * garantindo isolamento estrito por {@code usuario_id}, geração idempotente de marcos
 * de TCC (Carta de Aceite +15d, Plano +30d, Preliminar -15d da defesa e Entrega Final)
 * e cálculo de progresso de Estágio (200h) e Atividades Complementares (100h) (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class EventoPessoalService implements EventoPessoalIService {

    private static final String CODIGO_TCC_CARTA_ACEITE = "TCC_CARTA_ACEITE";
    private static final String CODIGO_TCC_PLANO = "TCC_PLANO";
    private static final String CODIGO_TCC_PRELIMINAR = "TCC_PRELIMINAR";
    private static final String CODIGO_TCC_ENTREGA_FINAL = "TCC_ENTREGA_FINAL";

    private static final BigDecimal META_ESTAGIO_PADRAO_HORAS = new BigDecimal("200.00");
    private static final BigDecimal META_ATIVIDADES_COMPLEMENTARES_PADRAO_HORAS = new BigDecimal("100.00");
    private static final BigDecimal CEM = new BigDecimal("100.00");
    private static final BigDecimal SESSENTA = new BigDecimal("60");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private static final String CATEGORIA_CLASSROOM = "CLASSROOM";
    private static final ZoneId ZONA_BAHIA = ZoneId.of("America/Bahia");

    private final EventoPessoalRepository eventoPessoalRepository;
    private final ClassroomAtividadeRepository classroomAtividadeRepository;
    private final ClassroomTurmaRepository classroomTurmaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PeriodoLetivoRepository periodoLetivoRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final CursoRepository cursoRepository;
    private final EventoAcademicoRepository eventoAcademicoRepository;
    private final ScopedRbacService scopedRbacService;
    private final AuditoriaLogIService auditoriaLogService;

    @Override
    @Transactional(readOnly = true)
    public Page<EventoPessoal> findAllByUsuario(
            Long usuarioAutenticadoId,
            CategoriaEventoPessoalEnum categoria,
            LocalDate dataInicio,
            LocalDate dataFim,
            Pageable pageable) {
        validarUsuarioAtivo(usuarioAutenticadoId);

        if ((dataInicio != null && dataFim == null) || (dataInicio == null && dataFim != null)) {
            throw new BusinessException("Informe dataInicio e dataFim em conjunto para filtrar por período.");
        }
        if (dataInicio != null && dataFim.isBefore(dataInicio)) {
            throw new BusinessException("A data final do filtro não pode ser anterior à data inicial.");
        }

        log.info("Listando eventos pessoais do usuarioId={} categoria={} periodo={}..{}",
                usuarioAutenticadoId, categoria, dataInicio, dataFim);

        if (categoria != null && dataInicio != null) {
            return eventoPessoalRepository.findByUsuarioIdAndCategoriaAndDataEventoBetween(
                    usuarioAutenticadoId, categoria, dataInicio, dataFim, pageable);
        }
        if (categoria != null) {
            return eventoPessoalRepository.findByUsuarioIdAndCategoria(
                    usuarioAutenticadoId, categoria, pageable);
        }
        if (dataInicio != null) {
            return eventoPessoalRepository.findByUsuarioIdAndDataEventoBetween(
                    usuarioAutenticadoId, dataInicio, dataFim, pageable);
        }
        return eventoPessoalRepository.findByUsuarioId(usuarioAutenticadoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ItemAgendaPessoalIntegrada> consultarAgendaIntegrada(
            Long usuarioAutenticadoId,
            String categoria,
            LocalDate dataInicio,
            LocalDate dataFim,
            Pageable pageable) {
        validarUsuarioAtivo(usuarioAutenticadoId);
        validarIntervaloDatas(dataInicio, dataFim);

        String categoriaNormalizada = (categoria != null && !categoria.isBlank())
                ? categoria.trim().toUpperCase(Locale.ROOT)
                : null;

        if (categoriaNormalizada != null && !CATEGORIA_CLASSROOM.equals(categoriaNormalizada)) {
            CategoriaEventoPessoalEnum categoriaEnum = parseCategoriaPessoal(categoriaNormalizada);
            Page<EventoPessoal> pagina = findAllByUsuario(
                    usuarioAutenticadoId, categoriaEnum, dataInicio, dataFim, pageable);
            return pagina.map(evento -> new ItemAgendaPessoalIntegrada(
                    evento,
                    null,
                    null,
                    evento.getDataEvento(),
                    evento.getHoraInicio(),
                    evento.getTitulo()
            ));
        }

        List<ItemAgendaPessoalIntegrada> itensCombinados = new ArrayList<>();

        if (categoriaNormalizada == null) {
            List<EventoPessoal> eventosPessoais = (dataInicio != null)
                    ? eventoPessoalRepository.findByUsuarioIdAndDataEventoBetweenOrderByDataEventoAscHoraInicioAsc(
                            usuarioAutenticadoId, dataInicio, dataFim)
                    : eventoPessoalRepository.findByUsuarioIdOrderByDataEventoAscHoraInicioAsc(usuarioAutenticadoId);

            for (EventoPessoal evento : eventosPessoais) {
                itensCombinados.add(new ItemAgendaPessoalIntegrada(
                        evento,
                        null,
                        null,
                        evento.getDataEvento(),
                        evento.getHoraInicio(),
                        evento.getTitulo()
                ));
            }
        }

        List<ClassroomAtividade> atividadesClassroom = buscarAtividadesClassroomNoPeriodo(
                usuarioAutenticadoId, dataInicio, dataFim);

        if (!atividadesClassroom.isEmpty()) {
            Map<Long, String> nomesPorTurmaId = new HashMap<>();
            for (ClassroomTurma turma : classroomTurmaRepository.findByUsuarioIdOrderByNomeAsc(usuarioAutenticadoId)) {
                nomesPorTurmaId.put(turma.getId(), turma.getNome());
            }

            for (ClassroomAtividade atividade : atividadesClassroom) {
                if (atividade.getDataEntrega() == null) {
                    continue;
                }
                ZonedDateTime entregaBahia = atividade.getDataEntrega().atZoneSameInstant(ZONA_BAHIA);
                itensCombinados.add(new ItemAgendaPessoalIntegrada(
                        null,
                        atividade,
                        nomesPorTurmaId.get(atividade.getTurmaId()),
                        entregaBahia.toLocalDate(),
                        entregaBahia.toLocalTime(),
                        atividade.getTitulo()
                ));
            }
        }

        itensCombinados.sort(Comparator
                .comparing(ItemAgendaPessoalIntegrada::dataReferencia, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ItemAgendaPessoalIntegrada::horaReferencia, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ItemAgendaPessoalIntegrada::tituloOrdenacao, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));

        return paginarLista(itensCombinados, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public EventoPessoal findByIdAndUsuario(Long id, Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);
        return eventoPessoalRepository.findByIdAndUsuarioId(id, usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento pessoal não encontrado para o id: " + id));
    }

    @Override
    @Transactional
    public EventoPessoal save(EventoPessoal evento, Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);

        evento.setId(null);
        evento.setUsuarioId(usuarioAutenticadoId);
        evento.setGeradoPorIa(Boolean.FALSE);
        evento.setEditavel(Boolean.TRUE);
        evento.setCodigoMarcoTcc(null);
        normalizarEValidar(evento, usuarioAutenticadoId);

        log.info("Salvando evento pessoal na Camada 4 para usuarioId={} categoria={} data={}",
                usuarioAutenticadoId, evento.getCategoria(), evento.getDataEvento());
        return eventoPessoalRepository.save(evento);
    }

    @Override
    @Transactional
    public void update(EventoPessoal evento, Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);
        if (evento.getId() == null) {
            throw new BusinessException("O identificador do evento pessoal é obrigatório para atualização.");
        }
        if (evento.getId() < 0) {
            throw new BusinessException("Atividades sincronizadas do Google Classroom são gerenciadas diretamente no Classroom.");
        }

        EventoPessoal existente = eventoPessoalRepository.findByIdAndUsuarioId(evento.getId(), usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento pessoal não encontrado para o id: " + evento.getId()));

        if (Boolean.FALSE.equals(existente.getEditavel())) {
            boolean apenasConclusaoAlterada = Objects.equals(existente.getPeriodoLetivoId(), evento.getPeriodoLetivoId())
                    && Objects.equals(existente.getOfertaDisciplinaId(), evento.getOfertaDisciplinaId())
                    && (evento.getCategoria() == null || Objects.equals(existente.getCategoria(), evento.getCategoria()))
                    && Objects.equals(existente.getTitulo(), evento.getTitulo() != null ? evento.getTitulo().trim() : null)
                    && Objects.equals(existente.getDataEvento(), evento.getDataEvento())
                    && Objects.equals(existente.getHoraInicio(), evento.getHoraInicio())
                    && Objects.equals(existente.getHoraFim(), evento.getHoraFim());
            if (!apenasConclusaoAlterada) {
                throw new BusinessException("Este evento pessoal está bloqueado para edição.");
            }
            existente.setConcluido(evento.getConcluido() != null ? evento.getConcluido() : existente.getConcluido());
            log.info("Atualizando status concluido={} do evento pessoal bloqueado id={} do usuarioId={}",
                    existente.getConcluido(), existente.getId(), usuarioAutenticadoId);
            eventoPessoalRepository.save(existente);
            return;
        }

        existente.setPeriodoLetivoId(evento.getPeriodoLetivoId());
        existente.setOfertaDisciplinaId(evento.getOfertaDisciplinaId());
        existente.setCategoria(evento.getCategoria() != null ? evento.getCategoria() : existente.getCategoria());
        existente.setTitulo(evento.getTitulo());
        existente.setDescricao(evento.getDescricao());
        existente.setDataEvento(evento.getDataEvento());
        existente.setHoraInicio(evento.getHoraInicio());
        existente.setHoraFim(evento.getHoraFim());
        existente.setCargaHorariaHoras(evento.getCargaHorariaHoras());
        existente.setLembreteMinutosAntes(evento.getLembreteMinutosAntes() != null
                ? evento.getLembreteMinutosAntes() : existente.getLembreteMinutosAntes());
        existente.setConcluido(evento.getConcluido() != null ? evento.getConcluido() : existente.getConcluido());

        normalizarEValidar(existente, usuarioAutenticadoId);

        log.info("Atualizando evento pessoal id={} do usuarioId={}", existente.getId(), usuarioAutenticadoId);
        eventoPessoalRepository.save(existente);
    }

    @Override
    @Transactional
    public EventoPessoal alterarConcluido(Long id, Boolean concluido, Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);
        if (id == null) {
            throw new BusinessException("O identificador do evento pessoal é obrigatório.");
        }
        if (id < 0) {
            throw new BusinessException(
                    "Atividades sincronizadas do Google Classroom são gerenciadas diretamente no Classroom.");
        }
        if (concluido == null) {
            throw new BusinessException("O indicador 'concluido' é obrigatório.");
        }

        EventoPessoal existente = eventoPessoalRepository.findByIdAndUsuarioId(id, usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento pessoal não encontrado para o id: " + id));

        existente.setConcluido(concluido);
        log.info("Alterando status concluido={} do evento pessoal id={} para usuarioId={}",
                concluido, existente.getId(), usuarioAutenticadoId);
        return eventoPessoalRepository.save(existente);
    }

    @Override
    @Transactional
    public void delete(Long id, Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);
        if (id != null && id < 0) {
            throw new BusinessException("Atividades sincronizadas do Google Classroom são gerenciadas diretamente no Classroom.");
        }
        EventoPessoal existente = eventoPessoalRepository.findByIdAndUsuarioId(id, usuarioAutenticadoId)
                .orElseThrow(() -> new BusinessException(
                        "Evento pessoal não encontrado para o id: " + id));

        log.info("Removendo evento pessoal id={} do usuarioId={}", existente.getId(), usuarioAutenticadoId);
        eventoPessoalRepository.delete(existente);
    }

    private void validarIntervaloDatas(LocalDate dataInicio, LocalDate dataFim) {
        if ((dataInicio != null && dataFim == null) || (dataInicio == null && dataFim != null)) {
            throw new BusinessException("Informe dataInicio e dataFim em conjunto para filtrar por período.");
        }
        if (dataInicio != null && dataFim.isBefore(dataInicio)) {
            throw new BusinessException("A data final do filtro não pode ser anterior à data inicial.");
        }
    }

    private CategoriaEventoPessoalEnum parseCategoriaPessoal(String categoriaNormalizada) {
        try {
            return CategoriaEventoPessoalEnum.valueOf(categoriaNormalizada);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Categoria informada é inválida: " + categoriaNormalizada);
        }
    }

    private List<ClassroomAtividade> buscarAtividadesClassroomNoPeriodo(
            Long usuarioId,
            LocalDate dataInicio,
            LocalDate dataFim) {
        if (dataInicio != null && dataFim != null) {
            OffsetDateTime inicioPeriodo = ZonedDateTime.of(dataInicio, LocalTime.MIN, ZONA_BAHIA).toOffsetDateTime();
            OffsetDateTime fimPeriodo = ZonedDateTime.of(dataFim, LocalTime.MAX, ZONA_BAHIA).toOffsetDateTime();
            return classroomAtividadeRepository.listarComDataEntregaPorUsuarioNoPeriodo(
                    usuarioId, inicioPeriodo, fimPeriodo);
        }
        return classroomAtividadeRepository.listarComDataEntregaPorUsuario(usuarioId);
    }

    private <T> Page<T> paginarLista(List<T> itens, Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(itens);
        }
        int total = itens.size();
        int inicio = (int) Math.min(pageable.getOffset(), total);
        int fim = Math.min(inicio + pageable.getPageSize(), total);
        return new PageImpl<>(itens.subList(inicio, fim), pageable, total);
    }

    @Override
    @Transactional
    public MarcosTccGeradosResultado gerarMarcosTcc(
            Long periodoLetivoId,
            GerarMarcosTccRequestDto request,
            Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);

        if (periodoLetivoId == null) {
            throw new BusinessException("O identificador do período letivo é obrigatório.");
        }

        PeriodoLetivo periodo = periodoLetivoRepository.findById(periodoLetivoId)
                .orElseThrow(() -> new BusinessException(
                        "Período letivo não encontrado para o id: " + periodoLetivoId));

        LocalDate dataInicio = periodo.getDataInicio();
        LocalDate dataFim = periodo.getDataFim();
        if (dataInicio == null || dataFim == null || dataFim.isBefore(dataInicio)) {
            throw new BusinessException(
                    "O período letivo informado não possui intervalo de datas válido para geração de marcos de TCC.");
        }

        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioAutenticadoId);
        LocalDate dataDefesaReferencia = resolverDataDefesaReferencia(periodo, request, perfilOpt);

        LocalDate dataCartaAceite = limitarTeto(dataInicio.plusDays(15), dataFim);
        LocalDate dataPlanoTcc = limitarTeto(dataInicio.plusDays(30), dataFim);
        LocalDate dataPreliminar = limitarPiso(dataDefesaReferencia.minusDays(15), dataInicio);
        LocalDate dataEntregaFinal = resolverDataEntregaFinal(dataInicio, dataFim, dataDefesaReferencia, request);

        String sufixoContexto = montarSufixoContextoTcc(request);
        boolean sobrescrever = request != null && Boolean.TRUE.equals(request.getSobrescreverExistentes());

        List<DefinicaoMarcoTcc> definicoes = List.of(
                new DefinicaoMarcoTcc(
                        CODIGO_TCC_CARTA_ACEITE,
                        "TCC - Carta de Aceite (+15d)",
                        "Entrega da Carta de Aceite assinada pelo docente orientador (15 dias após o início do período "
                                + periodo.getCodigo() + ")." + sufixoContexto,
                        dataCartaAceite,
                        1440
                ),
                new DefinicaoMarcoTcc(
                        CODIGO_TCC_PLANO,
                        "TCC - Plano de Trabalho (+30d)",
                        "Submissão do Plano/Projeto de TCC com cronograma e escopo definido (30 dias após o início do período "
                                + periodo.getCodigo() + ")." + sufixoContexto,
                        dataPlanoTcc,
                        1440
                ),
                new DefinicaoMarcoTcc(
                        CODIGO_TCC_PRELIMINAR,
                        "TCC - Versão Preliminar (-15d da defesa)",
                        "Envio da versão preliminar do TCC para avaliação da banca examinadora (15 dias antes da defesa prevista em "
                                + dataDefesaReferencia + ")." + sufixoContexto,
                        dataPreliminar,
                        2880
                ),
                new DefinicaoMarcoTcc(
                        CODIGO_TCC_ENTREGA_FINAL,
                        "TCC - Entrega Final",
                        "Depósito da versão final corrigida do TCC com ata de defesa e termo de autorização no repositório institucional ("
                                + periodo.getCodigo() + ")." + sufixoContexto,
                        dataEntregaFinal,
                        2880
                )
        );

        List<EventoPessoal> marcosResultantes = new ArrayList<>(definicoes.size());
        int totalCriados = 0;
        int totalAtualizados = 0;
        int totalMantidos = 0;

        for (DefinicaoMarcoTcc def : definicoes) {
            Optional<EventoPessoal> existenteOpt = eventoPessoalRepository
                    .findByUsuarioIdAndPeriodoLetivoIdAndCodigoMarcoTcc(
                            usuarioAutenticadoId, periodo.getId(), def.codigo());

            if (existenteOpt.isPresent()) {
                EventoPessoal existente = existenteOpt.get();
                if (sobrescrever) {
                    existente.setTitulo(def.titulo());
                    existente.setDescricao(def.descricao());
                    existente.setDataEvento(def.dataEvento());
                    existente.setLembreteMinutosAntes(def.lembreteMinutos());
                    existente.setCategoria(CategoriaEventoPessoalEnum.MARCO_TCC);
                    marcosResultantes.add(eventoPessoalRepository.save(existente));
                    totalAtualizados++;
                } else {
                    marcosResultantes.add(existente);
                    totalMantidos++;
                }
            } else {
                EventoPessoal novo = new EventoPessoal();
                novo.setUsuarioId(usuarioAutenticadoId);
                novo.setPeriodoLetivoId(periodo.getId());
                novo.setCategoria(CategoriaEventoPessoalEnum.MARCO_TCC);
                novo.setCodigoMarcoTcc(def.codigo());
                novo.setTitulo(def.titulo());
                novo.setDescricao(def.descricao());
                novo.setDataEvento(def.dataEvento());
                novo.setLembreteMinutosAntes(def.lembreteMinutos());
                novo.setGeradoPorIa(Boolean.FALSE);
                novo.setEditavel(Boolean.TRUE);
                novo.setConcluido(Boolean.FALSE);
                marcosResultantes.add(eventoPessoalRepository.save(novo));
                totalCriados++;
            }
        }

        auditoriaLogService.registrar(
                usuarioAutenticadoId,
                perfilOpt.map(PerfilEstudante::getCursoId).orElse(null),
                periodo.getModalidadeId(),
                AcaoAuditoriaEnum.CREATE,
                "EVENTO_PESSOAL_MARCOS_TCC",
                periodo.getId(),
                null
        );

        log.info("Marcos de TCC gerados para usuarioId={} periodoLetivoId={} criados={} atualizados={} mantidos={}",
                usuarioAutenticadoId, periodo.getId(), totalCriados, totalAtualizados, totalMantidos);

        return new MarcosTccGeradosResultado(
                periodo.getId(),
                periodo.getCodigo(),
                dataInicio,
                dataFim,
                dataDefesaReferencia,
                totalCriados,
                totalAtualizados,
                totalMantidos,
                marcosResultantes
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ProgressoComplementarResponseDto obterProgressoComplementar(Long usuarioAutenticadoId) {
        validarUsuarioAtivo(usuarioAutenticadoId);

        Long cursoId = null;
        String cursoSigla = null;
        BigDecimal metaEstagio = META_ESTAGIO_PADRAO_HORAS;
        BigDecimal metaAtividades = META_ATIVIDADES_COMPLEMENTARES_PADRAO_HORAS;

        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioAutenticadoId);
        if (perfilOpt.isPresent()) {
            cursoId = perfilOpt.get().getCursoId();
            Optional<Curso> cursoOpt = cursoRepository.findById(cursoId);
            if (cursoOpt.isPresent()) {
                Curso curso = cursoOpt.get();
                cursoSigla = curso.getSigla();
                if (curso.getCargaHorariaEstagio() != null && curso.getCargaHorariaEstagio() > 0) {
                    metaEstagio = BigDecimal.valueOf(curso.getCargaHorariaEstagio()).setScale(2, RoundingMode.HALF_UP);
                }
                if (curso.getCargaHorariaAtividadesComplementares() != null
                        && curso.getCargaHorariaAtividadesComplementares() > 0) {
                    metaAtividades = BigDecimal.valueOf(curso.getCargaHorariaAtividadesComplementares())
                            .setScale(2, RoundingMode.HALF_UP);
                }
            }
        }

        List<EventoPessoal> registros = eventoPessoalRepository.findByUsuarioIdAndCategoriaIn(
                usuarioAutenticadoId,
                List.of(CategoriaEventoPessoalEnum.ESTAGIO, CategoriaEventoPessoalEnum.ATIVIDADE_COMPLEMENTAR)
        );

        List<EventoPessoal> registrosEstagio = new ArrayList<>();
        List<EventoPessoal> registrosAtividades = new ArrayList<>();
        for (EventoPessoal evento : registros) {
            if (evento.getCategoria() == CategoriaEventoPessoalEnum.ESTAGIO) {
                registrosEstagio.add(evento);
            } else if (evento.getCategoria() == CategoriaEventoPessoalEnum.ATIVIDADE_COMPLEMENTAR) {
                registrosAtividades.add(evento);
            }
        }

        ProgressoCategoriaComplementarDto estagioDto = calcularProgressoCategoria(
                CategoriaEventoPessoalEnum.ESTAGIO.name(), metaEstagio, registrosEstagio);
        ProgressoCategoriaComplementarDto atividadesDto = calcularProgressoCategoria(
                CategoriaEventoPessoalEnum.ATIVIDADE_COMPLEMENTAR.name(), metaAtividades, registrosAtividades);

        BigDecimal metaTotal = metaEstagio.add(metaAtividades).setScale(2, RoundingMode.HALF_UP);
        BigDecimal horasConcluidasTotal = estagioDto.getHorasConcluidas()
                .add(atividadesDto.getHorasConcluidas())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal horasRestantesTotal = estagioDto.getHorasRestantes()
                .add(atividadesDto.getHorasRestantes())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal percentualGeral = calcularPercentual(
                estagioDto.getHorasConcluidas().min(metaEstagio)
                        .add(atividadesDto.getHorasConcluidas().min(metaAtividades)),
                metaTotal
        );

        log.info("Progresso complementar calculado para usuarioId={} estagio={}/{}h atividades={}/{}h",
                usuarioAutenticadoId,
                estagioDto.getHorasConcluidas(), metaEstagio,
                atividadesDto.getHorasConcluidas(), metaAtividades);

        return new ProgressoComplementarResponseDto(
                usuarioAutenticadoId,
                cursoId,
                cursoSigla,
                estagioDto,
                atividadesDto,
                metaTotal,
                horasConcluidasTotal,
                horasRestantesTotal,
                percentualGeral
        );
    }

    private void normalizarEValidar(EventoPessoal evento, Long usuarioAutenticadoId) {
        if (evento.getTitulo() == null || evento.getTitulo().isBlank()) {
            throw new BusinessException("O título do evento pessoal é obrigatório.");
        }
        evento.setTitulo(evento.getTitulo().trim());

        if (evento.getDescricao() != null) {
            String limpa = evento.getDescricao().trim();
            evento.setDescricao(limpa.isEmpty() ? null : limpa);
        }

        if (evento.getDataEvento() == null) {
            throw new BusinessException("A data do evento pessoal é obrigatória.");
        }

        if (evento.getCategoria() == null) {
            evento.setCategoria(CategoriaEventoPessoalEnum.GERAL);
        }

        if (evento.getHoraInicio() != null && evento.getHoraFim() != null
                && !evento.getHoraFim().isAfter(evento.getHoraInicio())) {
            throw new BusinessException("O horário de término deve ser posterior ao horário de início.");
        }

        if (evento.getCargaHorariaHoras() != null && evento.getCargaHorariaHoras().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("A carga horária em horas não pode ser negativa.");
        }

        if (evento.getCargaHorariaHoras() == null
                && evento.getHoraInicio() != null
                && evento.getHoraFim() != null) {
            long minutos = Duration.between(evento.getHoraInicio(), evento.getHoraFim()).toMinutes();
            evento.setCargaHorariaHoras(
                    BigDecimal.valueOf(minutos).divide(SESSENTA, 2, RoundingMode.HALF_UP));
        }

        if (evento.getPeriodoLetivoId() != null
                && !periodoLetivoRepository.existsById(evento.getPeriodoLetivoId())) {
            throw new BusinessException(
                    "Período letivo não encontrado para o id: " + evento.getPeriodoLetivoId());
        }

        if (evento.getOfertaDisciplinaId() != null) {
            OfertaDisciplina oferta = ofertaDisciplinaRepository.findById(evento.getOfertaDisciplinaId())
                    .orElseThrow(() -> new BusinessException(
                            "Oferta de disciplina não encontrada para o id: " + evento.getOfertaDisciplinaId()));
            scopedRbacService.validarAcessoAoCurso(usuarioAutenticadoId, oferta.getCursoId());
        }
    }

    private Usuario validarUsuarioAtivo(Long usuarioId) {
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

    private LocalDate resolverDataDefesaReferencia(
            PeriodoLetivo periodo,
            GerarMarcosTccRequestDto request,
            Optional<PerfilEstudante> perfilOpt) {
        if (request != null && request.getDataDefesaPrevista() != null) {
            if (request.getDataDefesaPrevista().isBefore(periodo.getDataInicio())) {
                throw new BusinessException(
                        "A data prevista da defesa não pode ser anterior ao início do período letivo.");
            }
            return request.getDataDefesaPrevista();
        }

        if (perfilOpt.isPresent()) {
            List<EventoAcademico> defesas = eventoAcademicoRepository
                    .findByCursoIdAndTipoEventoAndDataEventoBetweenAndExcluidoEmIsNullOrderByDataEventoAsc(
                            perfilOpt.get().getCursoId(),
                            TipoEventoAcademicoEnum.DEFESA_TCC,
                            periodo.getDataInicio(),
                            periodo.getDataFim()
                    );
            if (!defesas.isEmpty()) {
                return defesas.get(0).getDataEvento();
            }
        }

        LocalDate padrao = periodo.getDataFim().minusDays(7);
        return padrao.isBefore(periodo.getDataInicio()) ? periodo.getDataFim() : padrao;
    }

    private LocalDate resolverDataEntregaFinal(
            LocalDate dataInicio,
            LocalDate dataFim,
            LocalDate dataDefesaReferencia,
            GerarMarcosTccRequestDto request) {
        if (request != null && request.getDataEntregaFinal() != null) {
            if (request.getDataEntregaFinal().isBefore(dataInicio)) {
                throw new BusinessException(
                        "A data de entrega final do TCC não pode ser anterior ao início do período letivo.");
            }
            return request.getDataEntregaFinal();
        }
        if (dataDefesaReferencia.isAfter(dataFim)) {
            return dataDefesaReferencia.plusDays(7);
        }
        return dataFim;
    }

    private String montarSufixoContextoTcc(GerarMarcosTccRequestDto request) {
        if (request == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (request.getTituloTcc() != null && !request.getTituloTcc().isBlank()) {
            sb.append(" Tema: ").append(request.getTituloTcc().trim()).append('.');
        }
        if (request.getOrientadorNome() != null && !request.getOrientadorNome().isBlank()) {
            sb.append(" Orientador(a): ").append(request.getOrientadorNome().trim()).append('.');
        }
        return sb.toString();
    }

    private ProgressoCategoriaComplementarDto calcularProgressoCategoria(
            String nomeCategoria,
            BigDecimal metaHoras,
            List<EventoPessoal> registros) {
        BigDecimal concluidas = ZERO;
        BigDecimal pendentes = ZERO;
        int totalRegistros = registros.size();
        int registrosConcluidos = 0;

        for (EventoPessoal evento : registros) {
            BigDecimal horas = extrairHorasEvento(evento);
            if (Boolean.TRUE.equals(evento.getConcluido())) {
                concluidas = concluidas.add(horas);
                registrosConcluidos++;
            } else {
                pendentes = pendentes.add(horas);
            }
        }

        concluidas = concluidas.setScale(2, RoundingMode.HALF_UP);
        pendentes = pendentes.setScale(2, RoundingMode.HALF_UP);
        BigDecimal restantes = metaHoras.subtract(concluidas).max(ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal percentual = calcularPercentual(concluidas, metaHoras);
        boolean metaAtingida = concluidas.compareTo(metaHoras) >= 0;

        return new ProgressoCategoriaComplementarDto(
                nomeCategoria,
                metaHoras,
                concluidas,
                pendentes,
                restantes,
                percentual,
                metaAtingida,
                totalRegistros,
                registrosConcluidos
        );
    }

    private BigDecimal extrairHorasEvento(EventoPessoal evento) {
        if (evento.getCargaHorariaHoras() != null && evento.getCargaHorariaHoras().compareTo(BigDecimal.ZERO) > 0) {
            return evento.getCargaHorariaHoras().setScale(2, RoundingMode.HALF_UP);
        }
        if (evento.getHoraInicio() != null && evento.getHoraFim() != null
                && evento.getHoraFim().isAfter(evento.getHoraInicio())) {
            long minutos = Duration.between(evento.getHoraInicio(), evento.getHoraFim()).toMinutes();
            return BigDecimal.valueOf(minutos).divide(SESSENTA, 2, RoundingMode.HALF_UP);
        }
        return ZERO;
    }

    private BigDecimal calcularPercentual(BigDecimal concluidas, BigDecimal meta) {
        if (meta == null || meta.compareTo(BigDecimal.ZERO) <= 0) {
            return CEM;
        }
        BigDecimal bruto = concluidas.multiply(CEM).divide(meta, 2, RoundingMode.HALF_UP);
        return bruto.min(CEM);
    }

    private LocalDate limitarTeto(LocalDate data, LocalDate teto) {
        return data.isAfter(teto) ? teto : data;
    }

    private LocalDate limitarPiso(LocalDate data, LocalDate piso) {
        return data.isBefore(piso) ? piso : data;
    }

    private record DefinicaoMarcoTcc(
            String codigo,
            String titulo,
            String descricao,
            LocalDate dataEvento,
            int lembreteMinutos
    ) {
    }
}
