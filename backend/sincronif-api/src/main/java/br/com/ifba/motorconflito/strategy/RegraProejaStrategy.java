package br.com.ifba.motorconflito.strategy;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.enums.SeveridadeConflitoEnum;
import br.com.ifba.infrastructure.enums.StatusEventoAcademicoEnum;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Implementação da estratégia normativa da modalidade PROEJA (Educação Profissional
 * Integrada à Educação de Jovens e Adultos):
 * <ul>
 *     <li>Regime letivo semestral com mínimo de 100 dias letivos (Decreto nº 5.840/2006 e normas IFBA).</li>
 *     <li>Limite diário de 6 horas-aula/dia compatível com a jornada noturna de trabalhadores estudantes.</li>
 *     <li>Intervalo mínimo de 48h para devolução de avaliação antes da próxima prova da mesma oferta.</li>
 *     <li>Alerta agregado (LGPD) de acompanhamento NAPNE sem exposição de identidade estudantil.</li>
 * </ul>
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class RegraProejaStrategy implements IRegraModalidadeStrategy {

    public static final String CODIGO_MODALIDADE_PROEJA = "PROEJA";
    public static final String NORMA_PROEJA_IFBA =
            "Decreto nº 5.840/2006 e Diretrizes PROEJA/IFBA (Semestral - 100 dias letivos)";
    public static final String REGIME_LETIVO = "SEMESTRAL";
    public static final int MINIMO_DIAS_LETIVOS = 100;
    public static final int MAX_HORAS_AULA_DIA = 6;
    public static final int MIN_HORAS_DEVOLUCAO_PROVA = 48;

    @Override
    public String getCodigoModalidade() {
        return CODIGO_MODALIDADE_PROEJA;
    }

    @Override
    public boolean isAtiva() {
        return true;
    }

    @Override
    public int getMaxHorasAulaPorDia() {
        return MAX_HORAS_AULA_DIA;
    }

    @Override
    public int getMinHorasDevolucaoAntesProximaProva() {
        return MIN_HORAS_DEVOLUCAO_PROVA;
    }

    /**
     * Retorna o regime letivo padrão da modalidade ({@code SEMESTRAL}).
     *
     * @return Regime letivo semestral.
     */
    public String getRegimeLetivo() {
        return REGIME_LETIVO;
    }

    /**
     * Retorna o mínimo de dias letivos por semestre da modalidade ({@code 100}).
     *
     * @return Mínimo de dias letivos semestrais.
     */
    public int getMinimoDiasLetivos() {
        return MINIMO_DIAS_LETIVOS;
    }

    @Override
    public List<RegraModalidadeViolacao> avaliarRegrasEvento(ContextoRegraModalidade contexto) {
        if (contexto == null || contexto.eventoAvaliado() == null) {
            return Collections.emptyList();
        }

        List<RegraModalidadeViolacao> violacoes = new ArrayList<>();
        EventoAcademico evento = contexto.eventoAvaliado();

        // 1. Limite diário de 6 horas-aula/dia (regime semestral PROEJA - 100 dias letivos)
        if (contexto.horasAulaDiaMaximo() > MAX_HORAS_AULA_DIA
                || contexto.qtdEstudantesExcedendoLimiteDiario() > 0) {
            SeveridadeConflitoEnum severidade =
                    evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                            ? SeveridadeConflitoEnum.CRITICA
                            : SeveridadeConflitoEnum.MODERADA;
            violacoes.add(new RegraModalidadeViolacao(
                    "PROEJA_MAX_6H_DIA",
                    severidade,
                    NORMA_PROEJA_IFBA,
                    String.format(
                            "Limite diário do PROEJA excedido (%dh-aula/dia; máximo permitido: %dh-aula/dia no regime semestral de %d dias) para %d estudante(s).",
                            contexto.horasAulaDiaMaximo(),
                            MAX_HORAS_AULA_DIA,
                            MINIMO_DIAS_LETIVOS,
                            Math.max(1, contexto.qtdEstudantesExcedendoLimiteDiario())
                    ),
                    contexto.qtdEstudantesExcedendoLimiteDiario()
            ));
        }

        // 2. Devolução mínima de 48h antes da próxima avaliação da mesma oferta
        if (evento.ehProva() && evento.getDataEvento() != null && contexto.provasDaMesmaOferta() != null) {
            long minDias = MIN_HORAS_DEVOLUCAO_PROVA / 24L;
            for (EventoAcademico outraProva : contexto.provasDaMesmaOferta()) {
                if (outraProva == null || outraProva.getDataEvento() == null) {
                    continue;
                }
                if (evento.getId() != null && evento.getId().equals(outraProva.getId())) {
                    continue;
                }
                if (outraProva.getStatus() == StatusEventoAcademicoEnum.CANCELADO) {
                    continue;
                }

                long diferencaDias = Math.abs(
                        ChronoUnit.DAYS.between(outraProva.getDataEvento(), evento.getDataEvento()));
                if (diferencaDias < minDias) {
                    SeveridadeConflitoEnum severidade =
                            (evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                                    || outraProva.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO)
                                    ? SeveridadeConflitoEnum.CRITICA
                                    : SeveridadeConflitoEnum.MODERADA;

                    LocalDate dataReferencia = outraProva.getDataEvento();
                    violacoes.add(new RegraModalidadeViolacao(
                            "PROEJA_DEVOLUCAO_48H",
                            severidade,
                            NORMA_PROEJA_IFBA,
                            String.format(
                                    "Intervalo inferior a %dh entre avaliações da mesma oferta no PROEJA (prova \"%s\" em %s).",
                                    MIN_HORAS_DEVOLUCAO_PROVA,
                                    outraProva.getTitulo(),
                                    dataReferencia
                            ),
                            0
                    ));
                }
            }
        }

        // 3. Alerta agregado NAPNE (LGPD: apenas contagem, sem PII)
        if (contexto.qtdEstudantesNapne() > 0) {
            violacoes.add(new RegraModalidadeViolacao(
                    "PROEJA_ALERTA_NAPNE",
                    SeveridadeConflitoEnum.INFORMATIVA,
                    NORMA_PROEJA_IFBA,
                    String.format(
                            "Alerta NAPNE (LGPD): há %d estudante(s) do PROEJA com acompanhamento NAPNE. Preveja adaptações pedagógicas e acessibilidade.",
                            contexto.qtdEstudantesNapne()
                    ),
                    contexto.qtdEstudantesNapne()
            ));
        }

        log.debug("RegraProejaStrategy avaliada para evento data={}: {} ocorrência(s).",
                evento.getDataEvento(), violacoes.size());
        return Collections.unmodifiableList(violacoes);
    }
}
