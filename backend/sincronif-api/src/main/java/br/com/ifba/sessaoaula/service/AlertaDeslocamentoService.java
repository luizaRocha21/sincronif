package br.com.ifba.sessaoaula.service;

import br.com.ifba.estudante.entity.PerfilEstudante;
import br.com.ifba.estudante.repository.PerfilEstudanteRepository;
import br.com.ifba.infrastructure.enums.NivelAlertaDeslocamentoEnum;
import br.com.ifba.infrastructure.enums.StatusMatriculaEnum;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.matricula.entity.Matricula;
import br.com.ifba.matricula.repository.MatriculaRepository;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.AlertaDeslocamentoRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementação do serviço de alertas de deslocamento (1:1 com SessaoAula) e motor de
 * recálculo em cascata de aula única (RF12), armazenando exclusivamente contagens agregadas
 * e menor horário de saída em conformidade com a LGPD (padrão PRG04).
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

    private final AlertaDeslocamentoRepository alertaDeslocamentoRepository;
    private final SessaoAulaRepository sessaoAulaRepository;
    private final MatriculaRepository matriculaRepository;
    private final PerfilEstudanteRepository perfilEstudanteRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findAll(Pageable pageable) {
        log.info("Listando alertas de deslocamento paginados: pagina={}, tamanho={}",
                pageable.getPageNumber(), pageable.getPageSize());
        return alertaDeslocamentoRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findByCursoId(Long cursoId, Pageable pageable) {
        log.info("Listando alertas de deslocamento por cursoId={}", cursoId);
        return alertaDeslocamentoRepository.findByCursoId(cursoId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findByDataReferencia(LocalDate dataReferencia, Pageable pageable) {
        log.info("Listando alertas de deslocamento por dataReferencia={}", dataReferencia);
        return alertaDeslocamentoRepository.findByDataReferencia(dataReferencia, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertaDeslocamento> findByCursoIdAndDataReferencia(
            Long cursoId, LocalDate dataReferencia, Pageable pageable) {
        log.info("Listando alertas de deslocamento por cursoId={} e dataReferencia={}",
                cursoId, dataReferencia);
        return alertaDeslocamentoRepository.findByCursoIdAndDataReferencia(cursoId, dataReferencia, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public AlertaDeslocamento findById(Long id) {
        return alertaDeslocamentoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Alerta de deslocamento não encontrado para o id: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public AlertaDeslocamento findBySessaoAulaId(Long sessaoAulaId) {
        return alertaDeslocamentoRepository.findBySessaoAulaId(sessaoAulaId)
                .orElseThrow(() -> new BusinessException(
                        "Alerta de deslocamento não encontrado para a sessão de aula id: " + sessaoAulaId));
    }

    /**
     * Executa o recálculo em cascata (RF12) para todas as sessões não excluídas de uma data,
     * atualizando qtdAlunosTotal, qtdAlunosDeslocamento, qtdAlunosAulaUnica, menorHorarioSaida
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

        List<SessaoAula> sessoesDoDia = sessaoAulaRepository.findByDataAulaAndExcluidoEmIsNull(dataAula);
        if (sessoesDoDia.isEmpty()) {
            return List.of();
        }

        List<SessaoAula> sessoesPresenciaisAtivas = sessoesDoDia.stream()
                .filter(s -> !STATUS_INATIVOS_PRESENCIAL.contains(s.getStatus()))
                .toList();

        Set<Long> todasOfertasIds = sessoesDoDia.stream()
                .map(SessaoAula::getOfertaDisciplinaId)
                .collect(Collectors.toSet());

        List<Matricula> matriculasCursando = todasOfertasIds.isEmpty()
                ? List.of()
                : matriculaRepository.findByOfertaDisciplinaIdInAndStatus(
                        todasOfertasIds, StatusMatriculaEnum.CURSANDO);

        Map<Long, Set<Long>> estudantesPorOferta = new HashMap<>();
        Set<Long> todosEstudantesIds = new HashSet<>();
        for (Matricula m : matriculasCursando) {
            estudantesPorOferta
                    .computeIfAbsent(m.getOfertaDisciplinaId(), k -> new HashSet<>())
                    .add(m.getPerfilEstudanteId());
            todosEstudantesIds.add(m.getPerfilEstudanteId());
        }

        // Mapa de sessões presenciais ativas por estudante no dia (núcleo do RF12)
        Map<Long, Set<Long>> sessoesAtivasPorEstudante = new HashMap<>();
        for (SessaoAula sessaoAtiva : sessoesPresenciaisAtivas) {
            Set<Long> inscritos = estudantesPorOferta.getOrDefault(sessaoAtiva.getOfertaDisciplinaId(), Set.of());
            for (Long estudanteId : inscritos) {
                sessoesAtivasPorEstudante
                        .computeIfAbsent(estudanteId, k -> new HashSet<>())
                        .add(sessaoAtiva.getId());
            }
        }

        Map<Long, PerfilEstudante> perfisPorId = todosEstudantesIds.isEmpty()
                ? Map.of()
                : perfilEstudanteRepository.findAllById(todosEstudantesIds).stream()
                        .collect(Collectors.toMap(PerfilEstudante::getId, Function.identity()));

        List<AlertaDeslocamento> alertasParaSalvar = new ArrayList<>(sessoesDoDia.size());

        for (SessaoAula sessao : sessoesDoDia) {
            AlertaDeslocamento alerta = alertaDeslocamentoRepository.findBySessaoAulaId(sessao.getId())
                    .orElseGet(() -> {
                        AlertaDeslocamento novo = new AlertaDeslocamento();
                        novo.setSessaoAulaId(sessao.getId());
                        return novo;
                    });

            alerta.setCursoId(sessao.getCursoId());
            alerta.setDataReferencia(sessao.getDataAula());

            Set<Long> inscritos = estudantesPorOferta.getOrDefault(sessao.getOfertaDisciplinaId(), Set.of());
            int qtdTotal = inscritos.size();
            int qtdDeslocamento = 0;
            int qtdAulaUnica = 0;
            LocalTime menorSaidaGeral = null;
            LocalTime menorSaidaUnica = null;

            boolean sessaoInativa = STATUS_INATIVOS_PRESENCIAL.contains(sessao.getStatus());

            for (Long estudanteId : inscritos) {
                PerfilEstudante perfil = perfisPorId.get(estudanteId);
                if (perfil == null || !Boolean.TRUE.equals(perfil.getAtivo())) {
                    continue;
                }

                LocalTime horarioSaida = perfil.getHorarioSaidaCasa();
                boolean emDeslocamento = Boolean.TRUE.equals(perfil.getUtilizaTransporteIntermunicipal())
                        || horarioSaida != null;

                if (emDeslocamento) {
                    qtdDeslocamento++;
                    menorSaidaGeral = minimoHorario(menorSaidaGeral, horarioSaida);
                }

                if (!sessaoInativa) {
                    Set<Long> sessoesAtivasDoEstudante =
                            sessoesAtivasPorEstudante.getOrDefault(estudanteId, Set.of());
                    if (sessoesAtivasDoEstudante.size() == 1
                            && sessoesAtivasDoEstudante.contains(sessao.getId())) {
                        qtdAulaUnica++;
                        menorSaidaUnica = minimoHorario(menorSaidaUnica, horarioSaida);
                    }
                }
            }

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

            alertasParaSalvar.add(alerta);
        }

        List<AlertaDeslocamento> salvos = alertaDeslocamentoRepository.saveAll(alertasParaSalvar);
        log.info("Recálculo em cascata RF12 concluído para data={}: {} alerta(s) de deslocamento atualizado(s).",
                dataAula, salvos.size());
        return salvos;
    }

    @Override
    @Transactional
    public AlertaDeslocamento marcarNotificacaoDisparada(Long alertaId) {
        AlertaDeslocamento alerta = findById(alertaId);
        alerta.setNotificacaoDisparada(Boolean.TRUE);
        alerta.setDisparadoEm(OffsetDateTime.now());
        return alertaDeslocamentoRepository.save(alerta);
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
}
