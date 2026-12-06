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
 * Implementação ativa das normas acadêmicas da modalidade Superior conforme a
 * Resolução CONSUP/IFBA nº 23/2019:
 * <ul>
 *     <li>Limite máximo de 7 horas-aula por dia por estudante.</li>
 *     <li>Devolução obrigatória da avaliação com mínimo de 48h de antecedência antes da próxima prova.</li>
 *     <li>Alerta agregado (LGPD) de acompanhamento NAPNE para adaptações e tempo adicional.</li>
 * </ul>
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class RegraSuperiorStrategy implements IRegraModalidadeStrategy {

    public static final String CODIGO_MODALIDADE_SUPERIOR = "SUPERIOR";
    public static final String NORMA_RES_23_2019 = "Resolução CONSUP/IFBA nº 23/2019";
    public static final int MAX_HORAS_AULA_DIA = 7;
    public static final int MIN_HORAS_DEVOLUCAO_PROVA = 48;

    @Override
    public String getCodigoModalidade() {
        return CODIGO_MODALIDADE_SUPERIOR;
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

    @Override
    public List<RegraModalidadeViolacao> avaliarRegrasEvento(ContextoRegraModalidade contexto) {
        if (contexto == null || contexto.eventoAvaliado() == null) {
            return Collections.emptyList();
        }

        List<RegraModalidadeViolacao> violacoes = new ArrayList<>();
        EventoAcademico evento = contexto.eventoAvaliado();

        // 1. Limite diário de 7 horas-aula/dia (Res. 23/2019)
        if (contexto.horasAulaDiaMaximo() > MAX_HORAS_AULA_DIA
                || contexto.qtdEstudantesExcedendoLimiteDiario() > 0) {
            SeveridadeConflitoEnum severidade =
                    evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                            ? SeveridadeConflitoEnum.CRITICA
                            : SeveridadeConflitoEnum.MODERADA;
            violacoes.add(new RegraModalidadeViolacao(
                    "RES_23_2019_MAX_7H_DIA",
                    severidade,
                    NORMA_RES_23_2019,
                    String.format(
                            "Limite diário excedido (%dh-aula/dia; máximo permitido: %dh-aula/dia) para %d estudante(s).",
                            contexto.horasAulaDiaMaximo(),
                            MAX_HORAS_AULA_DIA,
                            Math.max(1, contexto.qtdEstudantesExcedendoLimiteDiario())
                    ),
                    contexto.qtdEstudantesExcedendoLimiteDiario()
            ));
        }

        // 2. Devolução mínima de 48h antes da próxima prova da mesma disciplina/oferta (Res. 23/2019)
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
                            "RES_23_2019_DEVOLUCAO_48H",
                            severidade,
                            NORMA_RES_23_2019,
                            String.format(
                                    "Intervalo inferior a %dh entre provas da mesma oferta (prova \"%s\" em %s). "
                                            + "A Res. 23/2019 exige devolução corrigida com no mínimo 48h antes da avaliação seguinte.",
                                    MIN_HORAS_DEVOLUCAO_PROVA,
                                    outraProva.getTitulo(),
                                    dataReferencia
                            ),
                            0
                    ));
                }
            }
        }

        // 3. Alerta agregado NAPNE (LGPD: apenas contagem, sem expor identidade estudantil)
        if (contexto.qtdEstudantesNapne() > 0) {
            violacoes.add(new RegraModalidadeViolacao(
                    "RES_23_2019_ALERTA_NAPNE",
                    SeveridadeConflitoEnum.INFORMATIVA,
                    NORMA_RES_23_2019,
                    String.format(
                            "Alerta NAPNE (LGPD): há %d estudante(s) com acompanhamento NAPNE vinculado(s). "
                                    + "Preveja adaptações pedagógicas, tempo adicional de avaliação e acessibilidade.",
                            contexto.qtdEstudantesNapne()
                    ),
                    contexto.qtdEstudantesNapne()
            ));
        }

        log.debug("RegraSuperiorStrategy avaliada para evento data={}: {} ocorrência(s).",
                evento.getDataEvento(), violacoes.size());
        return Collections.unmodifiableList(violacoes);
    }
}
