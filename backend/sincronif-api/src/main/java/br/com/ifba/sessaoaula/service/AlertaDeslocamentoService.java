package br.com.ifba.sessaoaula.service;

import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import br.com.ifba.infrastructure.enums.PapelUsuarioEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.AuthContextHolder;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.oferta.entity.OfertaDisciplina;
import br.com.ifba.oferta.repository.OfertaDisciplinaRepository;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.AlertaDeslocamentoRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de alertas de deslocamento (1:1 com SessaoAula) e motor de
 * cálculo dinâmico em tempo real e recálculo em cascata de aula única (RF12), armazenando
 * exclusivamente contagens agregadas e menor horário de saída em conformidade com a LGPD (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@Service
@RequiredArgsConstructor
@Log4j2
public class AlertaDeslocamentoService implements AlertaDeslocamentoIService {

    private static final EnumSet<StatusSessaoAulaEnum> STATUS_INATIVOS_PRESENCIAL = EnumSet.of(
            StatusSessaoAulaEnum.NEGADA,
            StatusSessaoAulaEnum.ASSINCRONA,
            StatusSessaoAulaEnum.CANCELADA_DOCENTE,
            StatusSessaoAulaEnum.CANCELADA_INSTITUCIONAL,
            StatusSessaoAulaEnum.LIBERADA_ACORDO
    );

    private static final EnumSet<PapelUsuarioEnum> PAPEIS_ESTUDANTIS = EnumSet.of(
            PapelUsuarioEnum.ESTUDANTE,
            PapelUsuarioEnum.REPRESENTANTE_TURMA,
            PapelUsuarioEnum.MEMBRO_DA
    );

    private final AlertaDeslocamentoRepository alertaDeslocamentoRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final MatriculaRepository matriculaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final OfertaDisciplinaRepository ofertaDisciplinaRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findAll(Pageable pageable) {
        log.info("Listando alertas de deslocamento em tempo real paginados: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        List<SessaoAula> sessoesAtivas = sessaoAulaRepository.findByExcluidoEmIsNull(Pageable.unpaged()).getContent();
        return calcularFiltrarEPaginarParaSessoes(sessoesAtivas, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findByCursoId(Long cursoId, Pageable pageable) {
        log.info("Listando alertas de deslocamento em tempo real por cursoId={}", cursoId);
        List<SessaoAula> sessoesCurso = sessaoAulaRepository
                .findByCursoIdAndExcluidoEmIsNull(cursoId, Pageable.unpaged())
                .getContent();
        return calcularFiltrarEPaginarParaSessoes(sessoesCurso, cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findByDataReferencia(LocalDate dataReferencia, Pageable pageable) {
        log.info("Listando alertas de deslocamento em tempo real por dataReferencia={}", dataReferencia);
        List<AlertaDeslocamento> calculados = calcularAlertasTempoRealDoDia(dataReferencia);
        return filtrarParaDocenteEPaginar(calculados, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findByCursoIdAndDataReferencia(
            Long cursoId, LocalDate dataReferencia, Pageable pageable) {
        log.info("Listando alertas de deslocamento em tempo real por cursoId={} e dataReferencia={}",
                cursoId, dataReferencia);
        List<AlertaDeslocamento> calculados = calcularAlertasTempoRealDoDia(dataReferencia);
        return filtrarParaDocenteEPaginar(calculados, cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public AlertaDeslocamento findById(Long id) {
        AlertaDeslocamento existente = alertaDeslocamentoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Alerta de deslocamento não encontrado para o id: " + id));
        if (existente.getSessaoAulaId() != null) {
            return findBySessaoAulaId(existente.getSessaoAulaId());
        }
        return existente;
    }

    @Override
    @Transactional(readOnly = true)
    public AlertaDeslocamento findBySessaoAulaId(Long sessaoAulaId) {
        SessaoAula sessao = sessaoAulaRepository.findByIdAndExcluidoEmIsNull(sessaoAulaId)
                .orElseThrow(() -> new BusinessException(
                        "Alerta de deslocamento não encontrado para a sessão de aula id: " + sessaoAulaId));

        Optional<EscopoDocenteAlerta> escopoDocente = resolverEscopoDocenteAutenticado();
        if (escopoDocente.isPresent() && !escopoDocente.get().pertenceAoDocente(sessao)) {
            throw new BusinessException(
                    "Acesso negado: o docente autenticado não possui vínculo com esta sessão de aula.");
        }

        Optional<EscopoEstudanteAlerta> escopoEstudante = resolverEscopoEstudanteAutenticado();
        if (escopoEstudante.isPresent() && !escopoEstudante.get().pertenceAoEstudante(sessao)) {
            throw new BusinessException(
                    "Acesso negado: esta sessão de aula não pertence às suas matrículas ativas.");
        }

        return calcularAlertasTempoRealDoDia(sessao.getDataAula()).stream()
                .filter(a -> sessaoAulaId.equals(a.getSessaoAulaId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "Alerta de deslocamento não encontrado para a sessão de aula id: " + sessaoAulaId));
    }

    /**
     * Executa o recálculo em cascata (RF12) para todas as sessões não excluídas de uma data,
     * persistindo qtdAlunosTotal, qtdAlunosDeslocamento, qtdAlunosAulaUnica, menorHorarioSaida
     * e menorSaidaAulaUnica de forma 100% agregada (LGPD).
     *
     * @param dataAula Data de referência das sessões.
     * @return Lista de alertas de deslocamento atualizados para o dia.
     */
    @Override
    @Transactional
    public List<AlertaDeslocamento> recalcularCascataDoDia(LocalDate dataAula) {
        if (dataAula == null) {
            return List.of();
        }
        List<AlertaDeslocamento> calculados = calcularAlertasTempoRealDoDia(dataAula);
        if (calculados.isEmpty()) {
            return List.of();
        }

        List<AlertaDeslocamento> salvos = alertaDeslocamentoRepository.saveAll(calculados);
        log.info("Recálculo em cascata RF12 concluído para data={}: {} alerta(s) de deslocamento atualizado(s).",
                dataAula, salvos.size());
        return salvos;
    }

    /**
     * Calcula dinamicamente em tempo real, sem depender de cache pré-gravado em {@code alertas_deslocamento},
     * as métricas agregadas de deslocamento e aula única de todas as sessões não excluídas de uma data.
     *
     * @param dataAula Data de referência das sessões.
     * @return Lista de alertas calculados em tempo real (mesclando metadados persistidos se existirem).
     */
    @Override
    @Transactional(readOnly = true)
    public List<AlertaDeslocamento> calcularAlertasTempoRealDoDia(LocalDate dataAula) {
        if (dataAula == null) {
            return List.of();
        }

        List<SessaoAula> sessoesDoDia = sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(dataAula);
        if (sessoesDoDia.isEmpty()) {
            return List.of();
        }

        List<SessaoAula> sessoesPresenciaisAtivas = sessoesDoDia.stream()
                .filter(s -> !STATUS_INATIVOS_PRESENCIAL.contains(s.getStatus()))
                .toList();

        Set<Long> todasOfertasIds = sessoesDoDia.stream()
                .map(SessaoAula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<Matricula> matriculasCursando = todasOfertasIds.isEmpty()
                ? List.of()
                : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                        todasOfertasIds, StatusMatriculaEnum.CURSANDO);

        Map<Long, Set<Long>> estudantesPorOferta = new HashMap<>();
        Set<Long> todosEstudantesIds = new HashSet<>();
        for (Matricula m : matriculasCursando) {
            if (m.getOfertaDisciplinaId() == null || m.getPerfilEstudanteId() == null) {
                continue;
            }
            estudantesPorOferta
                    .computeIfAbsent(m.getOfertaDisciplinaId(), k -> new HashSet<>())
                    .add(m.getPerfilEstudanteId());
            todosEstudantesIds.add(m.getPerfilEstudanteId());
        }

        Map<Long, PerfilEstudante> perfisAtivosPorId = todosEstudantesIds.isEmpty()
                ? Map.of()
                : perfilEstudanteRepository.findAllById(todosEstudantesIds).stream()
                        .filter(p -> p.getId() != null && Boolean.TRUE.equals(p.getAtivo()))
                        .collect(Collectors.toMap(PerfilEstudante::getId, Function.identity(), (a, b) -> a));

        // Mapa de sessões presenciais ativas por estudante no dia (núcleo do RF12)
        Map<Long, Set<Long>> sessoesAtivasPorEstudante = new HashMap<>();
        for (SessaoAula sessaoAtiva : sessoesPresenciaisAtivas) {
            Set<Long> inscritos = estudantesPorOferta.getOrDefault(sessaoAtiva.getOfertaDisciplinaId(), Set.of());
            for (Long estudanteId : inscritos) {
                if (!perfisAtivosPorId.containsKey(estudanteId)) {
                    continue;
                }
                sessoesAtivasPorEstudante
                        .computeIfAbsent(estudanteId, k -> new HashSet<>())
                        .add(sessaoAtiva.getId());
            }
        }

        Map<Long, AlertaDeslocamento> existentesPorSessaoId = alertaDeslocamentoRepository
                .findByDataReferencia(dataAula).stream()
                .filter(a -> a.getSessaoAulaId() != null)
                .collect(Collectors.toMap(AlertaDeslocamento::getSessaoAulaId, Function.identity(), (a, b) -> a));

        List<AlertaDeslocamento> calculados = new ArrayList<>(sessoesDoDia.size());

        for (SessaoAula sessao : sessoesDoDia) {
            AlertaDeslocamento alerta = Optional.ofNullable(existentesPorSessaoId.get(sessao.getId()))
                    .orElseGet(() -> alertaDeslocamentoRepository.findBySessaoAulaId(sessao.getId())
                            .orElseGet(() -> {
                                AlertaDeslocamento novo = new AlertaDeslocamento();
                                novo.setSessaoAulaId(sessao.getId());
                                return novo;
                            }));

            alerta.setCursoId(sessao.getCursoId());
            alerta.setDataReferencia(sessao.getDataAula());

            Set<Long> inscritos = estudantesPorOferta.getOrDefault(sessao.getOfertaDisciplinaId(), Set.of());
            int qtdTotal = 0;
            int qtdDeslocamento = 0;
            int qtdAulaUnica = 0;
            LocalTime menorSaidaIntermunicipal = null;
            LocalTime menorSaidaTodos = null;
            LocalTime menorSaidaUnicaIntermunicipal = null;
            LocalTime menorSaidaUnicaTodos = null;

            boolean sessaoInativa = STATUS_INATIVOS_PRESENCIAL.contains(sessao.getStatus());

            for (Long estudanteId : inscritos) {
                PerfilEstudante perfil = perfisAtivosPorId.get(estudanteId);
                if (perfil == null) {
                    continue;
                }

                qtdTotal++;
                LocalTime horarioSaida = perfil.getHorarioSaidaCasa();
                boolean intermunicipal = Boolean.TRUE.equals(perfil.getUtilizaTransporteIntermunicipal());

                if (horarioSaida != null) {
                    menorSaidaTodos = minimoHorario(menorSaidaTodos, horarioSaida);
                    if (intermunicipal) {
                        menorSaidaIntermunicipal = minimoHorario(menorSaidaIntermunicipal, horarioSaida);
                    }
                }

                if (intermunicipal) {
                    qtdDeslocamento++;
                }

                if (!sessaoInativa) {
                    Set<Long> sessoesAtivasDoEstudante =
                            sessoesAtivasPorEstudante.getOrDefault(estudanteId, Set.of());
                    if (sessoesAtivasDoEstudante.size() == 1
                            && sessoesAtivasDoEstudante.contains(sessao.getId())) {
                        qtdAulaUnica++;
                        if (horarioSaida != null) {
                            menorSaidaUnicaTodos = minimoHorario(menorSaidaUnicaTodos, horarioSaida);
                            if (intermunicipal) {
                                menorSaidaUnicaIntermunicipal = minimoHorario(
                                        menorSaidaUnicaIntermunicipal, horarioSaida);
                            }
                        }
                    }
                }
            }

            LocalTime menorSaidaGeral = menorSaidaIntermunicipal != null
                    ? menorSaidaIntermunicipal
                    : menorSaidaTodos;
            LocalTime menorSaidaUnica = menorSaidaUnicaIntermunicipal != null
                    ? menorSaidaUnicaIntermunicipal
                    : menorSaidaUnicaTodos;

            alerta.setQtdAlunosTotal(qtdTotal);
            alerta.setQtdAlunosDeslocamento(qtdDeslocamento);
            alerta.setMenorHorarioSaida(menorSaidaGeral);

            if (sessaoInativa) {
                alerta.setQtdAlunosAulaUnica(0);
                alerta.setMenorSaidaAulaUnica(null);
                alerta.setNivelAlerta(NivelAlertaDeslocamentoEnum.VIAGEM_CANCELADA_TOTAL);
            } else {
                alerta.setQtdAlunosAulaUnica(qtdAulaUnica);
                alerta.setMenorSaidaAulaUnica(menorSaidaUnica);
                alerta.setNivelAlerta(qtdAulaUnica > 0
                        ? NivelAlertaDeslocamentoEnum.ATENCAO_AULA_UNICA
                        : NivelAlertaDeslocamentoEnum.NORMAL);
            }

            calculados.add(alerta);
        }

        return calculados;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, AlertaDeslocamento> calcularAlertasTempoRealParaDatas(Collection<LocalDate> datas) {
        if (datas == null || datas.isEmpty()) {
            return Map.of();
        }
        Set<LocalDate> datasUnicas = datas.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, AlertaDeslocamento> porSessaoId = new LinkedHashMap<>();
        for (LocalDate data : datasUnicas) {
            for (AlertaDeslocamento alerta : calcularAlertasTempoRealDoDia(data)) {
                if (alerta.getSessaoAulaId() != null) {
                    porSessaoId.put(alerta.getSessaoAulaId(), alerta);
                }
            }
        }
        return porSessaoId;
    }

    @Override
    @Transactional
    public AlertaDeslocamento marcarNotificacaoDisparada(Long alertaId) {
        AlertaDeslocamento alerta = alertaDeslocamentoRepository.findById(alertaId)
                .orElseThrow(() -> new BusinessException(
                        "Alerta de deslocamento não encontrado para o id: " + alertaId));
        alerta.setNotificacaoDisparada(Boolean.TRUE);
        alerta.setDisparadoEm(OffsetDateTime.now());
        return alertaDeslocamentoRepository.save(alerta);
    }

    private Page<AlertaDeslocamento> calcularFiltrarEPaginarParaSessoes(
            List<SessaoAula> sessoes, Long cursoIdFiltro, Pageable pageable) {
        if (sessoes == null || sessoes.isEmpty()) {
            return Page.empty(pageable);
        }

        Optional<EscopoDocenteAlerta> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        Optional<EscopoEstudanteAlerta> escopoEstudanteOpt = escopoDocenteOpt.isEmpty()
                ? resolverEscopoEstudanteAutenticado()
                : Optional.empty();
        if (escopoEstudanteOpt.isPresent() && escopoEstudanteOpt.get().ofertasMatriculadasIds().isEmpty()) {
            return Page.empty(pageable);
        }

        List<SessaoAula> sessoesEscopadas = sessoes.stream()
                .filter(s -> cursoIdFiltro == null || cursoIdFiltro.equals(s.getCursoId()))
                .filter(s -> escopoDocenteOpt.isEmpty() || escopoDocenteOpt.get().pertenceAoDocente(s))
                .filter(s -> escopoEstudanteOpt.isEmpty() || escopoEstudanteOpt.get().pertenceAoEstudante(s))
                .toList();

        if (sessoesEscopadas.isEmpty()) {
            return Page.empty(pageable);
        }

        Set<LocalDate> datas = sessoesEscopadas.stream()
                .map(SessaoAula::getDataAula)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Map<Long, AlertaDeslocamento> calculadosPorSessao = calcularAlertasTempoRealParaDatas(datas);
        List<AlertaDeslocamento> filtrados = sessoesEscopadas.stream()
                .map(s -> calculadosPorSessao.get(s.getId()))
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparing(AlertaDeslocamento::getDataReferencia, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AlertaDeslocamento::getSessaoAulaId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        return paginar(filtrados, pageable);
    }

    private Page<AlertaDeslocamento> filtrarParaDocenteEPaginar(
            List<AlertaDeslocamento> alertas, Long cursoIdFiltro, Pageable pageable) {
        if (alertas == null || alertas.isEmpty()) {
            return Page.empty(pageable);
        }

        Optional<EscopoDocenteAlerta> escopoDocenteOpt = resolverEscopoDocenteAutenticado();
        Optional<EscopoEstudanteAlerta> escopoEstudanteOpt = escopoDocenteOpt.isEmpty()
                ? resolverEscopoEstudanteAutenticado()
                : Optional.empty();
        if (escopoEstudanteOpt.isPresent() && escopoEstudanteOpt.get().ofertasMatriculadasIds().isEmpty()) {
            return Page.empty(pageable);
        }

        Set<Long> sessoesPermitidas = null;
        if (escopoDocenteOpt.isPresent() || escopoEstudanteOpt.isPresent()) {
            Set<Long> sessaoIds = alertas.stream()
                    .map(AlertaDeslocamento::getSessaoAulaId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            sessoesPermitidas = sessaoAulaRepository.findAllById(sessaoIds).stream()
                    .filter(s -> s.getExcluidoEm() == null)
                    .filter(s -> escopoDocenteOpt.isEmpty() || escopoDocenteOpt.get().pertenceAoDocente(s))
                    .filter(s -> escopoEstudanteOpt.isEmpty() || escopoEstudanteOpt.get().pertenceAoEstudante(s))
                    .map(SessaoAula::getId)
                    .collect(Collectors.toSet());
        }

        final Set<Long> sessoesAutorizadas = sessoesPermitidas;
        List<AlertaDeslocamento> filtrados = alertas.stream()
                .filter(a -> cursoIdFiltro == null || cursoIdFiltro.equals(a.getCursoId()))
                .filter(a -> sessoesAutorizadas == null
                        || (a.getSessaoAulaId() != null && sessoesAutorizadas.contains(a.getSessaoAulaId())))
                .sorted(Comparator
                        .comparing(AlertaDeslocamento::getDataReferencia, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AlertaDeslocamento::getSessaoAulaId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        return paginar(filtrados, pageable);
    }

    private Optional<EscopoDocenteAlerta> resolverEscopoDocenteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()));
        if (usuarioOpt.isEmpty() || usuarioOpt.get().getPapelPrincipal() != PapelUsuarioEnum.DOCENTE) {
            return Optional.empty();
        }
        Optional<PerfilDocente> perfilOpt = perfilDocenteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));
        if (perfilOpt.isEmpty()) {
            return Optional.of(new EscopoDocenteAlerta(null, Set.of()));
        }
        Long perfilDocenteId = perfilOpt.get().getId();
        Set<Long> ofertasIds = ofertaDisciplinaRepository.findAtivasPorDocente(perfilDocenteId).stream()
                .map(OfertaDisciplina::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return Optional.of(new EscopoDocenteAlerta(perfilDocenteId, ofertasIds));
    }

    private Optional<EscopoEstudanteAlerta> resolverEscopoEstudanteAutenticado() {
        Long usuarioId = AuthContextHolder.getUsuarioId();
        if (usuarioId == null) {
            return Optional.empty();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(usuarioId)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()));
        if (usuarioOpt.isEmpty()
                || usuarioOpt.get().getPapelPrincipal() == null
                || !PAPEIS_ESTUDANTIS.contains(usuarioOpt.get().getPapelPrincipal())) {
            return Optional.empty();
        }
        Optional<PerfilEstudante> perfilOpt = perfilEstudanteRepository.findByUsuarioId(usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()));
        if (perfilOpt.isEmpty() || perfilOpt.get().getId() == null) {
            return Optional.of(new EscopoEstudanteAlerta(Set.of()));
        }
        Set<Long> ofertasMatriculadasIds = matriculaRepository
                .findByPerfilEstudanteIdAndStatus(perfilOpt.get().getId(), StatusMatriculaEnum.CURSANDO)
                .stream()
                .map(Matricula::getOfertaDisciplinaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return Optional.of(new EscopoEstudanteAlerta(ofertasMatriculadasIds));
    }

    private Page<AlertaDeslocamento> paginar(List<AlertaDeslocamento> itens, Pageable pageable) {
        if (itens == null || itens.isEmpty()) {
            return Page.empty(pageable);
        }
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(itens, Pageable.unpaged(), itens.size());
        }
        int inicio = (int) Math.min(pageable.getOffset(), itens.size());
        int fim = Math.min(inicio + pageable.getPageSize(), itens.size());
        return new PageImpl<>(itens.subList(inicio, fim), pageable, itens.size());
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

    private record EscopoDocenteAlerta(Long perfilDocenteId, Set<Long> ofertasAtivasIds) {
        boolean pertenceAoDocente(SessaoAula sessao) {
            if (sessao == null || perfilDocenteId == null) {
                return false;
            }
            if (perfilDocenteId.equals(sessao.getDocenteEfetivoId())) {
                return true;
            }
            return sessao.getOfertaDisciplinaId() != null
                    && ofertasAtivasIds.contains(sessao.getOfertaDisciplinaId());
        }
    }

    private record EscopoEstudanteAlerta(Set<Long> ofertasMatriculadasIds) {
        boolean pertenceAoEstudante(SessaoAula sessao) {
            if (sessao == null || sessao.getOfertaDisciplinaId() == null) {
                return false;
            }
            return ofertasMatriculadasIds.contains(sessao.getOfertaDisciplinaId());
        }
    }
}
