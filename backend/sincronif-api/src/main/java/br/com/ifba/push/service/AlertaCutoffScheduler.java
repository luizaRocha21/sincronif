package br.com.ifba.push.service;

import br.com.ifba.client.WebPushPayload;
import br.com.ifba.client.WebPushWebClient;
import br.com.ifba.docente.entity.PerfilDocente;
import br.com.ifba.docente.repository.PerfilDocenteRepository;
import br.com.ifba.faixahorario.entity.FaixaHorarioCampus;
import br.com.ifba.faixahorario.repository.FaixaHorarioCampusRepository;
import br.com.ifba.infrastructure.enums.StatusSessaoAulaEnum;
import br.com.ifba.push.entity.AssinaturaPush;
import br.com.ifba.sessaoaula.entity.AlertaDeslocamento;
import br.com.ifba.sessaoaula.entity.SessaoAula;
import br.com.ifba.sessaoaula.repository.AlertaDeslocamentoRepository;
import br.com.ifba.sessaoaula.repository.SessaoAulaRepository;
import br.com.ifba.sessaoaula.service.AlertaDeslocamentoIService;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Agendador periódico (@Scheduled a cada 5 minutos) responsável por monitorar sessões
 * com status PENDENTE e disparar alertas de cutoff com margem configurável via WebPushWebClient,
 * utilizando exclusivamente dados agregados em conformidade com a LGPD.
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class AlertaCutoffScheduler {

    private static final DateTimeFormatter HORA_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final SessaoAulaRepository sessaoAulaRepository;
    private final AlertaDeslocamentoRepository alertaDeslocamentoRepository;
    private final AlertaDeslocamentoIService alertaDeslocamentoService;
    private final FaixaHorarioCampusRepository faixaHorarioCampusRepository;
    private final PerfilDocenteRepository perfilDocenteRepository;
    private final AssinaturaPushIService assinaturaPushService;
    private final WebPushWebClient webPushWebClient;
    private final long margemCutoffMinutos;

    public AlertaCutoffScheduler(
            SessaoAulaRepository sessaoAulaRepository,
            AlertaDeslocamentoRepository alertaDeslocamentoRepository,
            AlertaDeslocamentoIService alertaDeslocamentoService,
            FaixaHorarioCampusRepository faixaHorarioCampusRepository,
            PerfilDocenteRepository perfilDocenteRepository,
            AssinaturaPushIService assinaturaPushService,
            WebPushWebClient webPushWebClient,
            @Value("${app.push.cutoff.margem-minutos:30}") long margemCutoffMinutos) {
        this.sessaoAulaRepository = sessaoAulaRepository;
        this.alertaDeslocamentoRepository = alertaDeslocamentoRepository;
        this.alertaDeslocamentoService = alertaDeslocamentoService;
        this.faixaHorarioCampusRepository = faixaHorarioCampusRepository;
        this.perfilDocenteRepository = perfilDocenteRepository;
        this.assinaturaPushService = assinaturaPushService;
        this.webPushWebClient = webPushWebClient;
        this.margemCutoffMinutos = Math.max(0L, margemCutoffMinutos);
    }

    /**
     * Executa a cada 5 minutos (300.000 ms, configurável em application.properties) avaliando
     * sessões PENDENTE do dia corrente cujo horário de cutoff (menor saída ou início - margem)
     * já foi atingido.
     */
    @Scheduled(fixedRateString = "${app.push.cutoff.fixed-rate-ms:300000}")
    public void verificarEDispararAlertasCutoff() {
        LocalDateTime agora = LocalDateTime.now();
        LocalDate hoje = agora.toLocalDate();

        List<SessaoAula> sessoesPendentes = sessaoAulaRepository
                .findByDataAulaAndStatusAndExcluidoEmIsNull(hoje, StatusSessaoAulaEnum.PENDENTE);

        if (sessoesPendentes.isEmpty()) {
            return;
        }

        // Mantém contagens agregadas e menor saída atualizadas antes de avaliar o cutoff
        alertaDeslocamentoService.recalcularCascataDoDia(hoje);

        int totalAlertasDisparados = 0;

        for (SessaoAula sessao : sessoesPendentes) {
            Optional<AlertaDeslocamento> alertaOpt =
                    alertaDeslocamentoRepository.findBySessaoAulaId(sessao.getId());
            if (alertaOpt.isEmpty()) {
                continue;
            }

            AlertaDeslocamento alerta = alertaOpt.get();
            if (Boolean.TRUE.equals(alerta.getNotificacaoDisparada())) {
                continue;
            }

            LocalTime horarioReferencia = resolverHorarioReferenciaCutoff(sessao, alerta);
            if (horarioReferencia == null) {
                continue;
            }

            LocalDateTime momentoCutoff = LocalDateTime.of(hoje, horarioReferencia)
                    .minusMinutes(margemCutoffMinutos);
            if (agora.isBefore(momentoCutoff)) {
                continue;
            }

            Optional<PerfilDocente> docenteOpt = perfilDocenteRepository.findById(sessao.getDocenteEfetivoId());
            if (docenteOpt.isEmpty()) {
                continue;
            }

            List<AssinaturaPush> assinaturasAtivas =
                    assinaturaPushService.findAtivasByUsuarioId(docenteOpt.get().getUsuarioId());
            if (assinaturasAtivas.isEmpty()) {
                continue;
            }

            WebPushPayload payload = montarPayloadAgregadoLgpd(sessao, alerta, horarioReferencia);
            boolean algumEnviado = false;
            for (AssinaturaPush assinatura : assinaturasAtivas) {
                boolean enviado = webPushWebClient.enviarNotificacao(assinatura, payload);
                if (enviado) {
                    assinaturaPushService.registrarEnvio(assinatura.getId());
                    algumEnviado = true;
                }
            }

            if (algumEnviado) {
                alertaDeslocamentoService.marcarNotificacaoDisparada(alerta.getId());
                totalAlertasDisparados++;
            }
        }

        if (totalAlertasDisparados > 0) {
            log.info("Scheduler de cutoff concluído para data={}: {} alerta(s) disparado(s) com margem={}min.",
                    hoje, totalAlertasDisparados, margemCutoffMinutos);
        }
    }

    private LocalTime resolverHorarioReferenciaCutoff(SessaoAula sessao, AlertaDeslocamento alerta) {
        if (alerta.getMenorSaidaAulaUnica() != null) {
            return alerta.getMenorSaidaAulaUnica();
        }
        if (alerta.getMenorHorarioSaida() != null) {
            return alerta.getMenorHorarioSaida();
        }
        return faixaHorarioCampusRepository.findById(sessao.getFaixaHorarioId())
                .map(FaixaHorarioCampus::getHoraInicio)
                .orElse(null);
    }

    private WebPushPayload montarPayloadAgregadoLgpd(
            SessaoAula sessao, AlertaDeslocamento alerta, LocalTime horarioReferencia) {
        String titulo = "SincronIF — Confirmação de aula pendente";
        String mensagem;
        if (alerta.getQtdAlunosAulaUnica() != null && alerta.getQtdAlunosAulaUnica() > 0) {
            mensagem = String.format(
                    "Sessão #%d pendente: %d estudante(s) possuem apenas esta aula hoje (%d em deslocamento; menor saída às %s). Confirme ou atualize o status.",
                    sessao.getId(),
                    alerta.getQtdAlunosAulaUnica(),
                    alerta.getQtdAlunosDeslocamento(),
                    horarioReferencia.format(HORA_FORMATTER)
            );
        } else {
            mensagem = String.format(
                    "Sessão #%d pendente: %d estudante(s) em deslocamento (referência de saída às %s). Confirme ou atualize o status.",
                    sessao.getId(),
                    alerta.getQtdAlunosDeslocamento(),
                    horarioReferencia.format(HORA_FORMATTER)
            );
        }
        return new WebPushPayload(
                titulo,
                mensagem,
                sessao.getId(),
                "cutoff-sessao-" + sessao.getId()
        );
    }
}
