package br.com.ifba.motorconflito.strategy;

import br.com.ifba.evento.entity.EventoAcademico;
import br.com.ifba.infrastructure.enums.CamadaEventoEnum;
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
 * Implementação da estratégia normativa da modalidade Ensino Técnico Integrado ao Ensino Médio:
 * <ul>
 *     <li>Regime letivo anual com mínimo de 200 dias letivos (LDB nº 9.394/1996).</li>
 *     <li>Organização avaliativa em 3 unidades letivas por ano.</li>
 *     <li>Vínculo estrutural por {@code TurmaBase} nas atividades de curso e disciplina.</li>
 *     <li>Limite diário de 8 horas-aula/dia e intervalo mínimo de 48h entre provas da mesma oferta.</li>
 *     <li>Alerta agregado (LGPD) de acompanhamento NAPNE para adaptações pedagógicas.</li>
 * </ul>
 *
 * @author Equipe SincronIF
 */
@Component
@Log4j2
public class RegraIntegradoStrategy implements IRegraModalidadeStrategy {

    public static final String CODIGO_MODALIDADE_INTEGRADO = "TECNICO_INTEGRADO";
    public static final String NORMA_INTEGRADO_IFBA =
            "LDB nº 9.394/1996 e Normas Acadêmicas do Ensino Técnico Integrado (Anual - 200 dias / 3 unidades)";
    public static final String REGIME_LETIVO = "ANUAL";
    public static final int MINIMO_DIAS_LETIVOS = 200;
    public static final int QUANTIDADE_UNIDADES = 3;
    public static final boolean EXIGE_TURMA_BASE = true;
    public static final int MAX_HORAS_AULA_DIA = 8;
    public static final int MIN_HORAS_DEVOLUCAO_PROVA = 48;

    @Override
    public String getCodigoModalidade() {
        return CODIGO_MODALIDADE_INTEGRADO;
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
     * Retorna o regime letivo padrão da modalidade ({@code ANUAL}).
     *
     * @return Regime letivo anual.
     */
    public String getRegimeLetivo() {
        return REGIME_LETIVO;
    }

    /**
     * Retorna o mínimo legal de dias letivos da modalidade ({@code 200}).
     *
     * @return Mínimo de dias letivos no ano.
     */
    public int getMinimoDiasLetivos() {
        return MINIMO_DIAS_LETIVOS;
    }

    /**
     * Retorna a quantidade padrão de unidades avaliativas da modalidade ({@code 3}).
     *
     * @return Quantidade de unidades no período anual.
     */
    public int getQuantidadeUnidades() {
        return QUANTIDADE_UNIDADES;
    }

    /**
     * Indica que o Técnico Integrado organiza suas turmas obrigatoriamente por {@code TurmaBase}.
     *
     * @return {@code true}.
     */
    public boolean isExigeTurmaBase() {
        return EXIGE_TURMA_BASE;
    }

    @Override
    public List<RegraModalidadeViolacao> avaliarRegrasEvento(ContextoRegraModalidade contexto) {
        if (contexto == null || contexto.eventoAvaliado() == null) {
            return Collections.emptyList();
        }

        List<RegraModalidadeViolacao> violacoes = new ArrayList<>();
        EventoAcademico evento = contexto.eventoAvaliado();

        // 1. Exigência estrutural de TurmaBase no regime anual do Técnico Integrado (exceto eventos globais de campus)
        if (EXIGE_TURMA_BASE
                && evento.getCamada() != CamadaEventoEnum.GERAL_CAMPUS
                && evento.getTurmaBaseId() == null) {
            SeveridadeConflitoEnum severidade =
                    evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                            ? SeveridadeConflitoEnum.CRITICA
                            : SeveridadeConflitoEnum.MODERADA;
            violacoes.add(new RegraModalidadeViolacao(
                    "INTEGRADO_EXIGE_TURMA_BASE",
                    severidade,
                    NORMA_INTEGRADO_IFBA,
                    "No Ensino Técnico Integrado (regime anual, 200 dias letivos, 3 unidades), eventos de curso/disciplina devem estar vinculados a uma TurmaBase.",
                    0
            ));
        }

        // 2. Limite diário de 8 horas-aula/dia para turmas integradas
        if (contexto.horasAulaDiaMaximo() > MAX_HORAS_AULA_DIA
                || contexto.qtdEstudantesExcedendoLimiteDiario() > 0) {
            SeveridadeConflitoEnum severidade =
                    evento.getStatus() == StatusEventoAcademicoEnum.CONFIRMADO
                            ? SeveridadeConflitoEnum.CRITICA
                            : SeveridadeConflitoEnum.MODERADA;
            violacoes.add(new RegraModalidadeViolacao(
                    "INTEGRADO_MAX_8H_DIA",
                    severidade,
                    NORMA_INTEGRADO_IFBA,
                    String.format(
                            "Limite diário do Técnico Integrado excedido (%dh-aula/dia; máximo permitido: %dh-aula/dia) para %d estudante(s).",
                            contexto.horasAulaDiaMaximo(),
                            MAX_HORAS_AULA_DIA,
                            Math.max(1, contexto.qtdEstudantesExcedendoLimiteDiario())
                    ),
                    contexto.qtdEstudantesExcedendoLimiteDiario()
            ));
        }

        // 3. Devolução mínima de 48h antes da próxima prova da mesma disciplina/oferta nas 3 unidades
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
                            "INTEGRADO_DEVOLUCAO_48H",
                            severidade,
                            NORMA_INTEGRADO_IFBA,
                            String.format(
                                    "Intervalo inferior a %dh entre avaliações da mesma oferta no Técnico Integrado (prova \"%s\" em %s).",
                                    MIN_HORAS_DEVOLUCAO_PROVA,
                                    outraProva.getTitulo(),
                                    dataReferencia
                            ),
                            0
                    ));
                }
            }
        }

        // 4. Alerta agregado NAPNE (LGPD: apenas contagem, sem PII)
        if (contexto.qtdEstudantesNapne() > 0) {
            violacoes.add(new RegraModalidadeViolacao(
                    "INTEGRADO_ALERTA_NAPNE",
                    SeveridadeConflitoEnum.INFORMATIVA,
                    NORMA_INTEGRADO_IFBA,
                    String.format(
                            "Alerta NAPNE (LGPD): há %d estudante(s) do Técnico Integrado com acompanhamento NAPNE. Preveja adaptações pedagógicas e tempo adicional.",
                            contexto.qtdEstudantesNapne()
                    ),
                    contexto.qtdEstudantesNapne()
            ));
        }

        log.debug("RegraIntegradoStrategy avaliada para evento data={}: {} ocorrência(s).",
                evento.getDataEvento(), violacoes.size());
        return Collections.unmodifiableList(violacoes);
    }
}
